/**
 * StockHome — Multi-Business & Multi-Outlet Smart Inventory Demand Predictor
 * Browser Interactive Studio (ES6+, Vanilla JS, Inline SVG Visualizations)
 *
 * Mirrors Java backend logic (DemandPredictor, InventoryManager, Product subclasses):
 *   - Simple ADS = (Sum of recorded sales history / Recorded days) * demandMultiplier
 *   - Stockout Days = floor(stock / ADS)  [0 if stock==0, 999 if ADS==0]
 *   - Perishable: leadTime = 2d, safetyStock = ceil(ADS * 1.5)
 *   - Non-Perishable: leadTime = 5d, safetyStock = ceil(ADS * 3.0)
 *   - ROP = (ADS * leadTime) + safetyStock
 *   - Suggested Order = max(0, ceil(ROP - stock))
 */

(function () {
  'use strict';

  // =========================================================================
  // 1. STORAGE KEYS & SEED DATA (DEMO KEPT STRICTLY SEPARATE FROM CUSTOM)
  // =========================================================================

  const STORAGE_KEYS = {
    demo: 'stockhome_demo_store_v3',
    custom: 'stockhome_custom_store_v3',
    prefs: 'stockhome_workspace_prefs_v3'
  };

  const BUSINESS_TYPES = [
    { id: 'Grocery', label: 'Grocery & Fresh', desc: 'Dairy, produce, staples & chillers', defaultUnit: 'pack' },
    { id: 'Clothing', label: 'Clothing & Apparel', desc: 'Garments, seasonal knitwear & accessories', defaultUnit: 'pcs' },
    { id: 'Electronics', label: 'Electronics & Tech', desc: 'Audio, wearables, keyboards & devices', defaultUnit: 'pcs' },
    { id: 'Pharmacy', label: 'Pharmacy & Wellness', desc: 'OTC packs, supplements & medical care', defaultUnit: 'box' },
    { id: 'Bakery', label: 'Artisan Bakery', desc: 'Daily loaves, pastries & specialty coffee', defaultUnit: 'loaf' },
    { id: 'Cosmetics', label: 'Cosmetics & Care', desc: 'Skincare serums, fragrances & kits', defaultUnit: 'bottle' },
    { id: 'Stationery', label: 'Stationery & Print', desc: 'Notebooks, pens, studio & paper goods', defaultUnit: 'set' },
    { id: 'Furniture', label: 'Furniture & Home', desc: 'Seating, modular desks & home decor', defaultUnit: 'pcs' },
    { id: 'Custom', label: 'Custom Retail', desc: 'Flexible multi-outlet catalog', defaultUnit: 'pcs' }
  ];

  function createDemoSeed() {
    return {
      currentDay: 1,
      demandMultiplier: 1.0,
      businesses: [
        { businessId: 'BIZ-FRESH', name: 'FreshMart Grocery', businessType: 'Grocery', ownerName: 'Aarav Sharma' },
        { businessId: 'BIZ-URBAN', name: 'UrbanWear Clothing', businessType: 'Clothing', ownerName: 'Aarav Sharma' },
        { businessId: 'BIZ-TECH', name: 'TechHub Electronics', businessType: 'Electronics', ownerName: 'Aarav Sharma' }
      ],
      outlets: [
        { outletCode: 'FM-NORTH', businessId: 'BIZ-FRESH', name: 'FreshMart North', location: 'Sector 17 Plaza' },
        { outletCode: 'FM-CENT', businessId: 'BIZ-FRESH', name: 'FreshMart Central', location: 'Elante Promenade' },
        { outletCode: 'FM-SOUTH', businessId: 'BIZ-FRESH', name: 'FreshMart South', location: 'Phase 7 Market' },
        { outletCode: 'UW-MAIN', businessId: 'BIZ-URBAN', name: 'UrbanWear Flagship', location: 'High Street Galleria' },
        { outletCode: 'UW-EAST', businessId: 'BIZ-URBAN', name: 'UrbanWear Eastside', location: 'IT Park Square' },
        { outletCode: 'TH-HUB', businessId: 'BIZ-TECH', name: 'TechHub City Center', location: 'Sector 22 Electronics Hub' }
      ],
      products: [
        {
          id: 'FMN-MILK1L', sku: 'MILK1L', outletCode: 'FM-NORTH', name: 'Farm Fresh A2 Milk 1L',
          productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack',
          attributeNote: 'Expiry: +3 Days', price: 75, stock: 22, todaysSales: 0, extraParam: 3,
          history: [18, 20, 19, 22, 21, 24, 23, 25, 22, 24, 25, 26, 24, 27]
        },
        {
          id: 'FMC-MILK1L', sku: 'MILK1L', outletCode: 'FM-CENT', name: 'Farm Fresh A2 Milk 1L',
          productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack',
          attributeNote: 'Expiry: +4 Days', price: 75, stock: 185, todaysSales: 0, extraParam: 4,
          history: [10, 11, 10, 12, 11, 12, 13, 12, 11, 12, 13, 12, 12, 13]
        },
        {
          id: 'FMS-MILK1L', sku: 'MILK1L', outletCode: 'FM-SOUTH', name: 'Farm Fresh A2 Milk 1L',
          productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack',
          attributeNote: 'Expiry: +3 Days', price: 75, stock: 56, todaysSales: 0, extraParam: 3,
          history: [14, 15, 16, 15, 14, 16, 17, 16, 15, 16, 17, 18, 16, 17]
        },
        {
          id: 'FMN-BREAD', sku: 'BREAD-S', outletCode: 'FM-NORTH', name: 'Ancient Grain Sourdough',
          productType: 'PERISHABLE', category: 'Artisan Bakery', unit: 'loaf',
          attributeNote: 'Expiry: +2 Days', price: 140, stock: 42, todaysSales: 0, extraParam: 2,
          history: [8, 9, 10, 9, 11, 10, 12, 11, 10, 12, 13, 12, 11, 12]
        },
        {
          id: 'FMC-BREAD', sku: 'BREAD-S', outletCode: 'FM-CENT', name: 'Ancient Grain Sourdough',
          productType: 'PERISHABLE', category: 'Artisan Bakery', unit: 'loaf',
          attributeNote: 'Expiry: +2 Days', price: 140, stock: 12, todaysSales: 0, extraParam: 2,
          history: [8, 9, 10, 9, 11, 10, 12, 11, 10, 12, 13, 12, 11, 12]
        },
        {
          id: 'FMN-RICE5K', sku: 'RICE5K', outletCode: 'FM-NORTH', name: 'Royal Basmati Rice 5kg',
          productType: 'NON_PERISHABLE', category: 'Pantry Staples', unit: 'bag',
          attributeNote: 'Packaged Harvest 2026', price: 540, stock: 155, todaysSales: 0, extraParam: 18,
          history: [5, 6, 5, 6, 7, 6, 5, 6, 7, 6, 7, 6, 8, 7]
        },
        {
          id: 'FMS-RICE5K', sku: 'RICE5K', outletCode: 'FM-SOUTH', name: 'Royal Basmati Rice 5kg',
          productType: 'NON_PERISHABLE', category: 'Pantry Staples', unit: 'bag',
          attributeNote: 'Packaged Harvest 2026', price: 540, stock: 18, todaysSales: 0, extraParam: 18,
          history: [5, 6, 5, 6, 7, 6, 5, 6, 7, 6, 7, 6, 8, 7]
        },
        {
          id: 'FMC-TRUF', sku: 'TRUF-G', outletCode: 'FM-CENT', name: 'Artisan Pistachio Fudge',
          productType: 'PERISHABLE', category: 'Confectionery', unit: 'box',
          attributeNote: 'Expiry: +14 Days', price: 260, stock: 48, todaysSales: 0, extraParam: 14,
          history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
        },
        {
          id: 'UWM-LINEN', sku: 'LINEN-M', outletCode: 'UW-MAIN', name: 'Washed Linen Overshirt',
          productType: 'NON_PERISHABLE', category: "Men's Outerwear", unit: 'pcs',
          attributeNote: 'Size M · Forest Sage', price: 1999, stock: 14, todaysSales: 0, extraParam: 12,
          history: [7, 8, 9, 8, 10, 9, 11, 10, 11, 12, 10, 12, 13, 12]
        },
        {
          id: 'UWE-LINEN', sku: 'LINEN-M', outletCode: 'UW-EAST', name: 'Washed Linen Overshirt',
          productType: 'NON_PERISHABLE', category: "Men's Outerwear", unit: 'pcs',
          attributeNote: 'Size M · Forest Sage', price: 1999, stock: 135, todaysSales: 0, extraParam: 12,
          history: [4, 5, 4, 5, 6, 5, 5, 6, 5, 6, 5, 6, 6, 5]
        },
        {
          id: 'UWM-TEE', sku: 'COTN-L', outletCode: 'UW-MAIN', name: 'Organic Raw Cotton Tee',
          productType: 'NON_PERISHABLE', category: 'Core Essentials', unit: 'pcs',
          attributeNote: 'Size L · Warm Ivory', price: 699, stock: 140, todaysSales: 0, extraParam: 6,
          history: [9, 10, 11, 10, 12, 11, 12, 13, 12, 11, 13, 12, 14, 15]
        },
        {
          id: 'UWE-KNIT', sku: 'WOOL-HD', outletCode: 'UW-EAST', name: 'Merino Knit Weekend Hoodie',
          productType: 'NON_PERISHABLE', category: 'Winter Collection', unit: 'pcs',
          attributeNote: 'Size L · Charcoal (New Arrival)', price: 2499, stock: 40, todaysSales: 0, extraParam: 12,
          history: []
        },
        {
          id: 'TH-EARBD', sku: 'EARBD-X', outletCode: 'TH-HUB', name: 'Nordic Studio ANC Headphones',
          productType: 'NON_PERISHABLE', category: 'Audio & Acoustics', unit: 'pcs',
          attributeNote: 'Brand: NordicAudio · ANC-X2', price: 3499, stock: 18, todaysSales: 0, extraParam: 24,
          history: [8, 9, 10, 11, 10, 12, 13, 14, 15, 16, 14, 17, 16, 19]
        },
        {
          id: 'TH-WATCH', sku: 'WATCH-E', outletCode: 'TH-HUB', name: 'Minimalist E-Ink Smartwatch',
          productType: 'NON_PERISHABLE', category: 'Wearables', unit: 'pcs',
          attributeNote: 'Brand: Chronos · InkS4', price: 4999, stock: 110, todaysSales: 0, extraParam: 24,
          history: [4, 5, 4, 5, 6, 5, 6, 7, 6, 7, 6, 7, 8, 7]
        },
        {
          id: 'TH-KEYB', sku: 'KEYB-M', outletCode: 'TH-HUB', name: 'Brass Mechanical Keyboard',
          productType: 'NON_PERISHABLE', category: 'Workstation', unit: 'pcs',
          attributeNote: 'Brand: KeyCraft · Tactile 75%', price: 2899, stock: 32, todaysSales: 0, extraParam: 12,
          history: [5, 6, 5, 6, 7, 6, 7, 6, 8, 7, 8, 7, 9, 8]
        },
        {
          id: 'TH-DOCK', sku: 'DOCK-C', outletCode: 'TH-HUB', name: 'Braided USB-C Audio DAC',
          productType: 'NON_PERISHABLE', category: 'Accessories', unit: 'pcs',
          attributeNote: 'Brand: CoreLink · DAC-Mini', price: 899, stock: 64, todaysSales: 0, extraParam: 12,
          history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0]
        }
      ],
      transactions: [
        { id: 1001, productId: 'FMN-MILK1L', outletCode: 'FM-NORTH', sku: 'MILK1L', name: 'Farm Fresh A2 Milk 1L', actionType: 'SALE', quantity: 6, amount: 450, note: 'Morning counter batch', timestamp: 'Day 1 · 09:15' },
        { id: 1002, productId: 'UWM-LINEN', outletCode: 'UW-MAIN', sku: 'LINEN-M', name: 'Washed Linen Overshirt', actionType: 'SALE', quantity: 2, amount: 3998, note: 'Walk-in styling order', timestamp: 'Day 1 · 11:40' },
        { id: 1003, productId: 'TH-EARBD', outletCode: 'TH-HUB', sku: 'EARBD-X', name: 'Nordic Studio ANC Headphones', actionType: 'RESTOCK', quantity: 10, amount: 0, note: 'Supplier batch #42', timestamp: 'Day 1 · 13:05' }
      ],
      undoStack: [],
      transfers: [],
      txCounter: 1004
    };
  }

  function createEmptyCustomStore() {
    return {
      currentDay: 1,
      demandMultiplier: 1.0,
      businesses: [],
      outlets: [],
      products: [],
      transactions: [],
      undoStack: [],
      transfers: [],
      txCounter: 2001
    };
  }

  // =========================================================================
  // 2. APPLICATION STATE & PERSISTENCE
  // =========================================================================

  function loadStore(key, fallbackFactory) {
    try {
      const raw = localStorage.getItem(key);
      if (raw) {
        const parsed = JSON.parse(raw);
        if (parsed && Array.isArray(parsed.businesses) && Array.isArray(parsed.outlets) && Array.isArray(parsed.products)) {
          return {
            currentDay: parsed.currentDay || 1,
            demandMultiplier: parsed.demandMultiplier || 1.0,
            businesses: parsed.businesses,
            outlets: parsed.outlets,
            products: parsed.products.map(p => ({ ...p, history: Array.isArray(p.history) ? p.history : [] })),
            transactions: Array.isArray(parsed.transactions) ? parsed.transactions : [],
            undoStack: Array.isArray(parsed.undoStack) ? parsed.undoStack : [],
            transfers: Array.isArray(parsed.transfers) ? parsed.transfers : [],
            txCounter: parsed.txCounter || 3001
          };
        }
      }
    } catch (e) {
      console.warn('Storage load fallback for', key, e);
    }
    return fallbackFactory();
  }

  function loadPrefs() {
    try {
      const raw = localStorage.getItem(STORAGE_KEYS.prefs);
      if (raw) return JSON.parse(raw);
    } catch (e) {}
    return {
      datasetMode: 'demo',
      soundEnabled: false,
      compactDensity: false,
      defaultMultiplier: 1.0
    };
  }

  const stores = {
    demo: loadStore(STORAGE_KEYS.demo, createDemoSeed),
    custom: loadStore(STORAGE_KEYS.custom, createEmptyCustomStore)
  };

  const prefs = loadPrefs();

  const appState = {
    surface: 'landing', // 'landing' | 'workspace'
    activeView: 'overview',
    businessesTab: 'businesses', // 'businesses' | 'outlets'
    inventoryTab: 'inventory', // 'inventory' | 'sales'
    replenishmentTab: 'reorder', // 'reorder' | 'transfers'
    datasetMode: prefs.datasetMode === 'custom' ? 'custom' : 'demo',
    selectedBusinessId: 'ALL',
    selectedOutletCode: 'ALL',
    inventorySearch: '',
    inventoryCategory: 'ALL',
    inventoryType: 'ALL',
    inventoryUrgency: 'ALL',
    inventorySort: 'urgency',
    predictorProductId: null,
    reorderFilter: 'ALL',
    selectedTransferIndex: 0,
    reportTab: 'matrix',
    onboarding: {
      step: 1,
      businessName: '',
      ownerName: 'Business Owner',
      businessId: '',
      businessType: 'Grocery',
      includeStarterSkus: true,
      outlets: [{ code: '', name: '', location: '' }]
    }
  };

  function activeStore() {
    return stores[appState.datasetMode];
  }

  function persistActiveStore() {
    try {
      localStorage.setItem(STORAGE_KEYS[appState.datasetMode], JSON.stringify(activeStore()));
    } catch (e) {
      console.warn('Could not persist store', e);
    }
  }

  function persistPrefs() {
    try {
      localStorage.setItem(STORAGE_KEYS.prefs, JSON.stringify({
        datasetMode: appState.datasetMode,
        soundEnabled: prefs.soundEnabled,
        compactDensity: prefs.compactDensity,
        defaultMultiplier: prefs.defaultMultiplier
      }));
    } catch (e) {}
  }

  // =========================================================================
  // 3. FORECASTING ENGINE & TRANSFER CALCULATIONS (JAVA PARITY)
  // =========================================================================

  function calculateAverageDailySales(product, multiplierOverride) {
    if (!product || !Array.isArray(product.history) || product.history.length === 0) return 0;
    const total = product.history.reduce((sum, n) => sum + Number(n || 0), 0);
    const baseAvg = total / product.history.length;
    const mult = multiplierOverride != null ? multiplierOverride : activeStore().demandMultiplier;
    return baseAvg * mult;
  }

  function estimateDaysUntilStockout(product, multiplierOverride) {
    if (!product || product.stock <= 0) return 0;
    const ads = calculateAverageDailySales(product, multiplierOverride);
    if (ads <= 0.0001) return 999;
    return Math.max(0, Math.floor(product.stock / ads));
  }

  function getLeadTimeDays(product) {
    return product.productType === 'PERISHABLE' ? 2 : 5;
  }

  function getSafetyStock(product, multiplierOverride) {
    const ads = calculateAverageDailySales(product, multiplierOverride);
    const factor = product.productType === 'PERISHABLE' ? 1.5 : 3.0;
    return Math.ceil(ads * factor);
  }

  function calculateReorderPoint(product, multiplierOverride) {
    const ads = calculateAverageDailySales(product, multiplierOverride);
    return (ads * getLeadTimeDays(product)) + getSafetyStock(product, multiplierOverride);
  }

  function determineUrgency(daysLeft) {
    if (daysLeft <= 2) return 'CRITICAL';
    if (daysLeft <= 5) return 'WARNING';
    return 'SAFE';
  }

  function urgencyRank(urgency) {
    if (urgency === 'CRITICAL') return 1;
    if (urgency === 'WARNING') return 2;
    return 3;
  }

  function evaluateReorder(product, multiplierOverride) {
    const store = activeStore();
    const mult = multiplierOverride != null ? multiplierOverride : store.demandMultiplier;
    const hist = product.history || [];
    const recordedDays = hist.length;
    const totalHist = hist.reduce((a, b) => a + Number(b || 0), 0);
    const ads = calculateAverageDailySales(product, mult);
    const daysLeft = estimateDaysUntilStockout(product, mult);
    const urgency = determineUrgency(daysLeft);
    const leadTime = getLeadTimeDays(product);
    const safetyStock = getSafetyStock(product, mult);
    const rop = (ads * leadTime) + safetyStock;

    let suggestedQty = 0;
    let rationale = '';
    if (recordedDays === 0) {
      rationale = 'No sales history recorded yet; awaiting daily records.';
    } else if (ads <= 0.0001) {
      rationale = 'Zero historical demand recorded; no reorder suggested.';
    } else if (product.stock < rop) {
      suggestedQty = Math.max(0, Math.ceil(rop - product.stock));
      rationale = `Stock (${product.stock}) is below ROP (${rop.toFixed(1)}). Order ${suggestedQty} ${product.unit} to restore safety buffer.`;
    } else {
      rationale = `Stock (${product.stock}) meets ROP (${rop.toFixed(1)}). Healthy buffer.`;
    }

    const outlet = store.outlets.find(o => o.outletCode === product.outletCode);
    const biz = outlet ? store.businesses.find(b => b.businessId === outlet.businessId) : null;

    return {
      product,
      businessName: biz ? biz.name : '',
      businessId: biz ? biz.businessId : '',
      outletCode: product.outletCode,
      outletName: outlet ? outlet.name : product.outletCode,
      currentStock: product.stock,
      recordedDays,
      totalHist,
      multiplier: mult,
      ads,
      daysLeft,
      urgency,
      leadTime,
      safetyStock,
      rop,
      suggestedQty,
      rationale
    };
  }

  function getScopedOutlets(bizId = appState.selectedBusinessId) {
    const store = activeStore();
    if (!bizId || bizId === 'ALL') return store.outlets;
    return store.outlets.filter(o => o.businessId === bizId);
  }

  function getScopedProducts(bizId = appState.selectedBusinessId, outCode = appState.selectedOutletCode) {
    const store = activeStore();
    const allowedOutlets = new Set(getScopedOutlets(bizId).map(o => o.outletCode));
    return store.products.filter(p => {
      if (!allowedOutlets.has(p.outletCode)) return false;
      if (outCode && outCode !== 'ALL' && p.outletCode !== outCode) return false;
      return true;
    });
  }

  function getOutletHealth(outletCode) {
    const prods = activeStore().products.filter(p => p.outletCode === outletCode);
    if (prods.length === 0) return 'SAFE';
    let hasWarn = false;
    for (const p of prods) {
      const d = estimateDaysUntilStockout(p);
      if (d <= 2) return 'CRITICAL';
      if (d <= 5) hasWarn = true;
    }
    return hasWarn ? 'WARNING' : 'SAFE';
  }

  function getBusinessHealth(businessId) {
    const outs = activeStore().outlets.filter(o => o.businessId === businessId);
    let hasWarn = false;
    for (const o of outs) {
      const h = getOutletHealth(o.outletCode);
      if (h === 'CRITICAL') return 'CRITICAL';
      if (h === 'WARNING') hasWarn = true;
    }
    return hasWarn ? 'WARNING' : 'SAFE';
  }

  function generateUrgencyQueue(bizId = appState.selectedBusinessId, outCode = appState.selectedOutletCode) {
    return getScopedProducts(bizId, outCode)
      .map(p => evaluateReorder(p))
      .sort((a, b) => {
        const ra = urgencyRank(a.urgency);
        const rb = urgencyRank(b.urgency);
        if (ra !== rb) return ra - rb;
        if (a.daysLeft !== b.daysLeft) return a.daysLeft - b.daysLeft;
        return b.suggestedQty - a.suggestedQty;
      });
  }

  function generateTransferRecommendations(bizFilter = appState.selectedBusinessId, outFilter = appState.selectedOutletCode) {
    const store = activeStore();
    const recs = [];

    for (const biz of store.businesses) {
      if (bizFilter && bizFilter !== 'ALL' && biz.businessId !== bizFilter) continue;
      const bizOutlets = store.outlets.filter(o => o.businessId === biz.businessId);
      if (bizOutlets.length < 2) continue;

      for (const destOutlet of bizOutlets) {
        const destProds = store.products.filter(p => p.outletCode === destOutlet.outletCode);
        for (const destProd of destProds) {
          const destAds = calculateAverageDailySales(destProd);
          if (destAds <= 0.0001) continue;
          const destRop = calculateReorderPoint(destProd);
          const destDaysBefore = estimateDaysUntilStockout(destProd);
          if (destProd.stock >= destRop && destDaysBefore > 5) continue;
          const destNeeded = Math.max(1, Math.ceil(destRop) - destProd.stock);

          for (const srcOutlet of bizOutlets) {
            if (srcOutlet.outletCode === destOutlet.outletCode) continue;
            if (outFilter && outFilter !== 'ALL' && srcOutlet.outletCode !== outFilter && destOutlet.outletCode !== outFilter) continue;

            const srcProd = store.products.find(
              p => p.outletCode === srcOutlet.outletCode && p.sku.toUpperCase() === destProd.sku.toUpperCase()
            );
            if (!srcProd || srcProd.unit.toLowerCase() !== destProd.unit.toLowerCase()) continue;

            const srcRop = calculateReorderPoint(srcProd);
            const srcSafeFloor = Math.max(5, Math.ceil(srcRop));
            const srcExcess = srcProd.stock - srcSafeFloor;
            if (srcExcess <= 0) continue;

            const recommendedQty = Math.min(srcExcess, destNeeded);
            if (recommendedQty <= 0) continue;

            const srcAds = calculateAverageDailySales(srcProd);
            const srcDaysBefore = estimateDaysUntilStockout(srcProd);
            const srcDaysAfter = srcAds <= 0.0001 ? 999 : Math.floor((srcProd.stock - recommendedQty) / srcAds);
            const destDaysAfter = Math.floor((destProd.stock + recommendedQty) / destAds);

            recs.push({
              business: biz,
              sourceOutlet: srcOutlet,
              destOutlet,
              sourceProduct: srcProd,
              destProduct: destProd,
              recommendedQty,
              srcSafeFloor,
              srcExcess,
              destNeeded,
              srcDaysBefore,
              srcDaysAfter,
              destDaysBefore,
              destDaysAfter,
              reason: `${destOutlet.name} is ${determineUrgency(destDaysBefore)} (${destDaysBefore}d left, ${destProd.stock} ${destProd.unit}); ${srcOutlet.name} holds +${srcExcess} excess above its ROP (${srcSafeFloor}).`
            });
          }
        }
      }
    }

    return recs.sort((a, b) => a.destDaysBefore - b.destDaysBefore || b.recommendedQty - a.recommendedQty);
  }

  // =========================================================================
  // 4. MUTATION ACTIONS (SALES, UNDO, RESTOCK, NEXT DAY, TRANSFERS, CRUD)
  // =========================================================================

  function recordSale(productId, quantity, note = 'Counter sale') {
    const store = activeStore();
    const qty = parseInt(quantity, 10);
    if (!Number.isFinite(qty) || qty <= 0) {
      showToast('Quantity must be a positive whole number.', 'error');
      return false;
    }
    const prod = store.products.find(p => p.id === productId);
    if (!prod) {
      showToast('Product not found.', 'error');
      return false;
    }
    if (prod.stock < qty) {
      showToast(`Insufficient stock at ${prod.outletCode}. Only ${prod.stock} ${prod.unit} available.`, 'error');
      return false;
    }

    prod.stock -= qty;
    prod.todaysSales = (prod.todaysSales || 0) + qty;
    const txId = store.txCounter++;
    const tx = {
      id: txId,
      productId: prod.id,
      outletCode: prod.outletCode,
      sku: prod.sku,
      name: prod.name,
      actionType: 'SALE',
      quantity: qty,
      amount: qty * prod.price,
      note: note.trim() || `Sale #${txId}`,
      timestamp: `Day ${store.currentDay}`
    };
    store.transactions.unshift(tx);
    store.undoStack.push({ txId, productId: prod.id, quantity: qty });
    if (store.undoStack.length > 20) store.undoStack.shift();

    persistActiveStore();
    playChime(587);
    showToast(`Sold ${qty} ${prod.unit} of ${prod.name}. Stock left: ${prod.stock}.`, 'success');
    refreshWorkspace();
    return true;
  }

  function undoLastSale() {
    const store = activeStore();
    if (!store.undoStack.length) {
      showToast('Undo stack is empty — no recent sales to revert.', 'warning');
      return false;
    }
    const last = store.undoStack.pop();
    const prod = store.products.find(p => p.id === last.productId);
    if (!prod) {
      showToast('Product from last sale no longer exists.', 'error');
      return false;
    }
    prod.stock += last.quantity;
    prod.todaysSales = Math.max(0, (prod.todaysSales || 0) - last.quantity);
    store.transactions.unshift({
      id: store.txCounter++,
      productId: prod.id,
      outletCode: prod.outletCode,
      sku: prod.sku,
      name: prod.name,
      actionType: 'UNDO',
      quantity: last.quantity,
      amount: 0,
      note: `Reverted Sale #${last.txId}`,
      timestamp: `Day ${store.currentDay}`
    });

    persistActiveStore();
    playChime(440);
    showToast(`Undid sale of ${last.quantity} ${prod.unit} for ${prod.name}.`, 'info');
    refreshWorkspace();
    return true;
  }

  function restockProduct(productId, quantity, note = 'Supplier replenishment') {
    const store = activeStore();
    const qty = parseInt(quantity, 10);
    if (!Number.isFinite(qty) || qty <= 0) {
      showToast('Restock quantity must be greater than zero.', 'error');
      return false;
    }
    const prod = store.products.find(p => p.id === productId);
    if (!prod) return false;
    prod.stock += qty;
    store.transactions.unshift({
      id: store.txCounter++,
      productId: prod.id,
      outletCode: prod.outletCode,
      sku: prod.sku,
      name: prod.name,
      actionType: 'RESTOCK',
      quantity: qty,
      amount: 0,
      note: note.trim() || `Restock +${qty}`,
      timestamp: `Day ${store.currentDay}`
    });
    persistActiveStore();
    playChime(659);
    showToast(`Restocked +${qty} ${prod.unit} to ${prod.name} (${prod.outletCode}).`, 'success');
    refreshWorkspace();
    return true;
  }

  function advanceNextDay() {
    const store = activeStore();
    let totalSold = 0;
    for (const p of store.products) {
      const sold = p.todaysSales || 0;
      totalSold += sold;
      p.history.push(sold);
      while (p.history.length > 14) p.history.shift();
      p.todaysSales = 0;
    }
    store.currentDay += 1;
    persistActiveStore();
    playChime(523);
    showToast(`Day closed (${totalSold} units rolled into 14-day history). Now on Day ${store.currentDay}.`, 'info');
    refreshWorkspace();
  }

  function executeStockTransfer(srcProdId, dstProdId, quantity, note = 'Smart rebalance') {
    const store = activeStore();
    const qty = parseInt(quantity, 10);
    if (!Number.isFinite(qty) || qty <= 0) {
      showToast('Transfer quantity must be positive.', 'error');
      return false;
    }
    const src = store.products.find(p => p.id === srcProdId);
    const dst = store.products.find(p => p.id === dstProdId);
    if (!src || !dst) {
      showToast('Source or destination SKU not found.', 'error');
      return false;
    }
    if (src.outletCode === dst.outletCode) {
      showToast('Source and destination outlets must be different.', 'error');
      return false;
    }
    const srcOutlet = store.outlets.find(o => o.outletCode === src.outletCode);
    const dstOutlet = store.outlets.find(o => o.outletCode === dst.outletCode);
    if (!srcOutlet || !dstOutlet || srcOutlet.businessId !== dstOutlet.businessId) {
      showToast('Transfers are only permitted between outlets of the same business.', 'error');
      return false;
    }
    if (src.sku.toUpperCase() !== dst.sku.toUpperCase() || src.unit.toLowerCase() !== dst.unit.toLowerCase()) {
      showToast('SKU and unit must match across both outlets.', 'error');
      return false;
    }
    const srcFloor = Math.ceil(calculateReorderPoint(src));
    if (src.stock - qty < srcFloor) {
      showToast(`Transfer rejected: ${srcOutlet.name} must retain at least ${srcFloor} ${src.unit} (ROP safety floor).`, 'error');
      return false;
    }

    const srcBefore = src.stock;
    const dstBefore = dst.stock;
    src.stock -= qty;
    dst.stock += qty;

    store.transfers.unshift({
      id: store.txCounter++,
      businessId: srcOutlet.businessId,
      sourceOutletCode: srcOutlet.outletCode,
      destOutletCode: dstOutlet.outletCode,
      sku: src.sku,
      productName: src.name,
      unit: src.unit,
      quantity: qty,
      srcBefore,
      srcAfter: src.stock,
      dstBefore,
      dstAfter: dst.stock,
      note: note.trim() || 'Smart stock rebalance',
      timestamp: `Day ${store.currentDay}`
    });

    persistActiveStore();
    playChime(784);
    showToast(`Transferred ${qty} ${src.unit} of ${src.name}: ${srcOutlet.outletCode} → ${dstOutlet.outletCode}.`, 'success');
    refreshWorkspace();
    return true;
  }

  // =========================================================================
  // 5. VISUAL HELPERS, AUDIO, TOASTS, ILLUSTRATIONS & CHARTS
  // =========================================================================

  function esc(str) {
    return String(str ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function formatINR(val) {
    return '₹' + Number(val || 0).toLocaleString('en-IN', { minimumFractionDigits: 0, maximumFractionDigits: 0 });
  }

  function formatCalendarDate(daysFromToday) {
    if (daysFromToday >= 999) return 'No Active Demand';
    const d = new Date();
    d.setDate(d.getDate() + daysFromToday);
    return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
  }

  function statusPillHtml(urgency) {
    const u = (urgency || 'SAFE').toUpperCase();
    const cls = u === 'CRITICAL' ? 'critical' : (u === 'WARNING' ? 'warning' : 'safe');
    const ico = u === 'CRITICAL' ? 'ico-alert' : (u === 'WARNING' ? 'ico-warn' : 'ico-check');
    return `<span class="status-pill ${cls}"><svg class="ico ico-sm" aria-hidden="true"><use href="#${ico}"/></svg>${u}</span>`;
  }

  function getBusinessTheme(type) {
    const t = (type || 'Custom').toLowerCase();
    if (t.includes('groc')) return { key: 'grocery', primary: '#C26B4D', soft: '#F9EAE4', accent: '#D9A74A', deep: '#964930' };
    if (t.includes('cloth') || t.includes('fash') || t.includes('apparel')) return { key: 'clothing', primary: '#8E7FA8', soft: '#EFEBF6', accent: '#C9AA75', deep: '#645580' };
    if (t.includes('elec') || t.includes('tech')) return { key: 'electronics', primary: '#6F9AB8', soft: '#E9F1F6', accent: '#29483D', deep: '#466D8A' };
    if (t.includes('pharm')) return { key: 'pharmacy', primary: '#5D7965', soft: '#E6F0E8', accent: '#6F9AB8', deep: '#225C43' };
    if (t.includes('bak')) return { key: 'bakery', primary: '#D9A74A', soft: '#FAF1DB', accent: '#C26B4D', deep: '#9D7120' };
    if (t.includes('cosm')) return { key: 'cosmetics', primary: '#B97D8E', soft: '#F7E8EC', accent: '#8E7FA8', deep: '#884F60' };
    if (t.includes('stat')) return { key: 'stationery', primary: '#466D8A', soft: '#E9F1F6', accent: '#D9A74A', deep: '#2C4B63' };
    if (t.includes('furn')) return { key: 'furniture', primary: '#9A7B45', soft: '#EFE6D4', accent: '#C26B4D', deep: '#6E552B' };
    return { key: 'custom', primary: '#C9AA75', soft: '#EFE6D4', accent: '#6F9AB8', deep: '#29483D' };
  }

  function businessIllustrationSvg(type) {
    const t = (type || 'Custom').toLowerCase();
    if (t.includes('groc')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <polygon points="8,24 34,9 60,24 34,39" fill="#FAF1DB" stroke="#C26B4D" stroke-width="1.5"/>
        <polygon points="14,22 34,11 54,22 34,33" fill="#C26B4D"/>
        <rect x="20" y="25" width="9" height="12" rx="1.5" fill="#6F9AB8"/>
        <rect x="31" y="26" width="11" height="11" rx="1.5" fill="#D9A74A"/>
        <rect x="44" y="28" width="7" height="9" rx="1.5" fill="#5D7965"/>
      </svg>`;
    }
    if (t.includes('cloth') || t.includes('fash') || t.includes('apparel')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <rect x="10" y="13" width="48" height="30" rx="7" fill="#FAF9F5" stroke="#8E7FA8" stroke-width="1.5"/>
        <path d="M10 18H58" stroke="#645580" stroke-width="4.5"/>
        <line x1="20" y1="26" x2="48" y2="26" stroke="#C9AA75" stroke-width="2"/>
        <rect x="22" y="26" width="6" height="12" rx="1.5" fill="#8E7FA8"/>
        <rect x="31" y="26" width="6" height="13" rx="1.5" fill="#C26B4D"/>
        <rect x="40" y="26" width="6" height="11" rx="1.5" fill="#6F9AB8"/>
      </svg>`;
    }
    if (t.includes('elec') || t.includes('tech')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <polygon points="12,18 34,8 56,18 56,39 34,47 12,39" fill="#FAF9F5" stroke="#6F9AB8" stroke-width="1.5"/>
        <polygon points="12,18 34,8 56,18 34,27" fill="#466D8A"/>
        <circle cx="26" cy="33" r="4.5" fill="#D9A74A"/>
        <rect x="36" y="28" width="12" height="9" rx="1.5" fill="#6F9AB8"/>
        <rect x="39" y="31" width="6" height="3" rx="0.8" fill="#FAF9F5"/>
      </svg>`;
    }
    if (t.includes('pharm')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <rect x="12" y="11" width="44" height="32" rx="8" fill="#FAF9F5" stroke="#5D7965" stroke-width="1.5"/>
        <rect x="31" y="17" width="6" height="20" rx="1.5" fill="#5D7965"/>
        <rect x="24" y="24" width="20" height="6" rx="1.5" fill="#6F9AB8"/>
        <circle cx="48" cy="18" r="3" fill="#D9A74A"/>
      </svg>`;
    }
    if (t.includes('bak')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <path d="M12 24C12 15 22 11 34 11C46 11 56 15 56 24V41H12V24Z" fill="#FAF9F5" stroke="#D9A74A" stroke-width="1.5"/>
        <path d="M12 24H56" stroke="#C26B4D" stroke-width="3.5"/>
        <ellipse cx="27" cy="34" rx="7" ry="4" fill="#D9A74A"/>
        <ellipse cx="42" cy="34" rx="7" ry="4" fill="#C26B4D"/>
      </svg>`;
    }
    if (t.includes('cosm')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <rect x="12" y="12" width="44" height="30" rx="8" fill="#FAF9F5" stroke="#B97D8E" stroke-width="1.5"/>
        <rect x="21" y="20" width="9" height="17" rx="2.5" fill="#B97D8E"/>
        <rect x="23" y="16" width="5" height="4" rx="1" fill="#C9AA75"/>
        <rect x="35" y="23" width="12" height="14" rx="3" fill="#8E7FA8"/>
        <rect x="38" y="19" width="6" height="4" rx="1" fill="#D9A74A"/>
      </svg>`;
    }
    if (t.includes('stat')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <rect x="11" y="12" width="46" height="30" rx="7" fill="#FAF9F5" stroke="#6F9AB8" stroke-width="1.5"/>
        <rect x="19" y="18" width="13" height="18" rx="2" fill="#6F9AB8"/>
        <rect x="34" y="18" width="13" height="18" rx="2" fill="#D9A74A"/>
        <rect x="49" y="16" width="4" height="20" rx="1" fill="#C26B4D"/>
      </svg>`;
    }
    if (t.includes('furn')) {
      return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
        <rect x="11" y="12" width="46" height="30" rx="7" fill="#FAF9F5" stroke="#9A7B45" stroke-width="1.5"/>
        <rect x="19" y="22" width="30" height="8" rx="2.5" fill="#C9AA75"/>
        <rect x="17" y="18" width="6" height="16" rx="2" fill="#9A7B45"/>
        <rect x="45" y="18" width="6" height="16" rx="2" fill="#9A7B45"/>
        <line x1="21" y1="30" x2="21" y2="37" stroke="#29483D" stroke-width="2.2"/>
        <line x1="47" y1="30" x2="47" y2="37" stroke="#29483D" stroke-width="2.2"/>
      </svg>`;
    }
    return `<svg width="68" height="54" viewBox="0 0 68 54" fill="none" aria-hidden="true">
      <rect x="10" y="13" width="48" height="30" rx="7" fill="#FAF9F5" stroke="#C9AA75" stroke-width="1.5"/>
      <rect x="18" y="21" width="9" height="15" rx="2" fill="#6F9AB8"/>
      <rect x="30" y="17" width="9" height="19" rx="2" fill="#C26B4D"/>
      <rect x="42" y="23" width="9" height="13" rx="2" fill="#D9A74A"/>
    </svg>`;
  }

  function productThumbSvg(product) {
    const cat = (product.category || '').toLowerCase();
    const isPerish = product.productType === 'PERISHABLE';
    if (cat.includes('dairy') || cat.includes('milk')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#466D8A" stroke-width="1.9"><path d="M8 3h8l1 4v13a1 1 0 01-1 1H8a1 1 0 01-1-1V7l1-4z" fill="#E9F1F6"/><line x1="7" y1="9" x2="17" y2="9"/></svg>`;
    }
    if (cat.includes('bakery') || cat.includes('bread')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#9D7120" stroke-width="1.9"><path d="M4 13a8 8 0 0116 0v5a2 2 0 01-2 2H6a2 2 0 01-2-2v-5z" fill="#FAF1DB"/><line x1="9" y1="10" x2="11" y2="14"/><line x1="14" y1="10" x2="16" y2="14"/></svg>`;
    }
    if (cat.includes('audio') || cat.includes('workstation') || cat.includes('wear') || cat.includes('access')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#466D8A" stroke-width="1.9"><rect x="4" y="5" width="16" height="12" rx="2" fill="#E9F1F6"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/></svg>`;
    }
    if (cat.includes('outer') || cat.includes('core') || cat.includes('winter')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#645580" stroke-width="1.9"><path d="M8 4l4 3 4-3 4 3-2 4h-2v9H8v-9H6L4 7l4-3z" fill="#EFEBF6"/></svg>`;
    }
    if (isPerish) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#964930" stroke-width="1.9"><circle cx="12" cy="13" r="7" fill="#F9EAE4"/><path d="M12 6V3"/><path d="M12 6c2-2 5-2 5-2"/></svg>`;
    }
    return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="#29483D" stroke-width="1.9"><path d="M21 16V8l-9-5-9 5v8l9 5 9-5z" fill="#ECF1EA"/><line x1="12" y1="21" x2="12" y2="12"/></svg>`;
  }

  let audioCtx = null;
  function playChime(freq) {
    if (!prefs.soundEnabled) return;
    try {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (!AC) return;
      if (!audioCtx) audioCtx = new AC();
      if (audioCtx.state === 'suspended') audioCtx.resume();
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.type = 'sine';
      osc.frequency.value = freq;
      gain.gain.setValueAtTime(0.035, audioCtx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.0001, audioCtx.currentTime + 0.25);
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start();
      osc.stop(audioCtx.currentTime + 0.26);
    } catch (e) {}
  }

  function showToast(message, tone = 'info') {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    while (stack.children.length >= 4) stack.firstElementChild.remove();
    const el = document.createElement('div');
    el.className = `toast ${tone === 'error' ? 'is-error' : (tone === 'warning' ? 'is-warning' : '')}`;
    const ico = tone === 'error' ? 'ico-alert' : (tone === 'warning' ? 'ico-warn' : 'ico-check');
    el.innerHTML = `<svg class="ico ico-sm" aria-hidden="true"><use href="#${ico}"/></svg><span>${esc(message)}</span>`;
    stack.appendChild(el);
    setTimeout(() => {
      el.style.opacity = '0';
      setTimeout(() => el.remove(), 220);
    }, 3600);
  }

  // =========================================================================
  // 6. NAVIGATION, MODALS & GLOBAL SELECTOR SYNC
  // =========================================================================

  function enterWorkspace(viewName = 'overview', scopeBiz = null, scopeOutlet = null) {
    appState.surface = 'workspace';
    if (scopeBiz) {
      appState.selectedBusinessId = scopeBiz;
      appState.selectedOutletCode = scopeOutlet || 'ALL';
    }
    if (viewName) appState.activeView = normalizeViewAndTab(viewName);

    document.getElementById('landingView').classList.add('is-hidden');
    document.getElementById('workspaceShell').classList.remove('is-hidden');
    switchView(appState.activeView);
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  function returnToLanding() {
    appState.surface = 'landing';
    document.getElementById('workspaceShell').classList.add('is-hidden');
    document.getElementById('landingView').classList.remove('is-hidden');
    updateLandingHeroMetrics();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  function normalizeViewAndTab(viewName) {
    if (viewName === 'outlets') {
      appState.businessesTab = 'outlets';
      return 'businesses';
    }
    if (viewName === 'sales') {
      appState.inventoryTab = 'sales';
      return 'inventory';
    }
    if (viewName === 'reorder') {
      appState.replenishmentTab = 'reorder';
      return 'replenishment';
    }
    if (viewName === 'transfers') {
      appState.replenishmentTab = 'transfers';
      return 'replenishment';
    }
    return viewName || 'overview';
  }

  function switchView(viewName) {
    const resolved = normalizeViewAndTab(viewName);
    const viewChanged = appState.activeView !== resolved;
    appState.activeView = resolved;
    document.querySelectorAll('.ws-nav-btn').forEach(btn => {
      const isMatch = btn.dataset.view === resolved;
      btn.classList.toggle('active', isMatch);
      if (isMatch) btn.setAttribute('aria-current', 'page');
      else btn.removeAttribute('aria-current');
    });
    document.querySelectorAll('.ws-view').forEach(sec => {
      sec.classList.toggle('active', sec.id === `view-${resolved}`);
    });
    closeMobileSidebar();
    renderActiveView();
    if (viewChanged && appState.surface === 'workspace') {
      window.scrollTo({ top: 0, behavior: 'instant' });
    }
  }

  function closeMobileSidebar() {
    document.getElementById('wsSidebar').classList.remove('open');
    document.getElementById('sidebarScrim').classList.remove('open');
  }

  function openModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.add('open');
  }

  function closeModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.remove('open');
  }

  function openConfirmDialog(title, message, onConfirm) {
    document.getElementById('confirmTitle').textContent = title;
    document.getElementById('confirmMessage').textContent = message;
    const btn = document.getElementById('confirmOkBtn');
    const clone = btn.cloneNode(true);
    btn.parentNode.replaceChild(clone, btn);
    clone.addEventListener('click', () => {
      closeModal('confirmModal');
      onConfirm();
    });
    openModal('confirmModal');
  }

  function syncGlobalTopbar() {
    const store = activeStore();
    document.getElementById('btnModeDemo').classList.toggle('active', appState.datasetMode === 'demo');
    document.getElementById('btnModeCustom').classList.toggle('active', appState.datasetMode === 'custom');
    document.getElementById('wsDayBadge').textContent = `Day ${store.currentDay}`;

    // Validate selectedBusinessId & selectedOutletCode
    if (appState.selectedBusinessId !== 'ALL' && !store.businesses.some(b => b.businessId === appState.selectedBusinessId)) {
      appState.selectedBusinessId = 'ALL';
    }
    const bizSelect = document.getElementById('globalBusinessSelect');
    bizSelect.innerHTML = `<option value="ALL">All Businesses (${store.businesses.length})</option>` +
      store.businesses.map(b => `<option value="${esc(b.businessId)}">${esc(b.name)}</option>`).join('');
    bizSelect.value = appState.selectedBusinessId;

    const scopedOuts = getScopedOutlets();
    if (appState.selectedOutletCode !== 'ALL' && !scopedOuts.some(o => o.outletCode === appState.selectedOutletCode)) {
      appState.selectedOutletCode = 'ALL';
    }
    const outSelect = document.getElementById('globalOutletSelect');
    outSelect.innerHTML = `<option value="ALL">All Outlets (${scopedOuts.length})</option>` +
      scopedOuts.map(o => `<option value="${esc(o.outletCode)}">${esc(o.name)} (${esc(o.outletCode)})</option>`).join('');
    outSelect.value = appState.selectedOutletCode;

    // Sidebar replenishment badge (urgent reorders + transfer suggestions)
    const queue = generateUrgencyQueue();
    const urgentCount = queue.filter(q => q.urgency === 'CRITICAL' || q.urgency === 'WARNING').length;
    const transfers = generateTransferRecommendations();
    const badgeRepl = document.getElementById('badgeReplenishment');
    if (badgeRepl) {
      badgeRepl.textContent = urgentCount > 0 ? urgentCount : transfers.length;
      badgeRepl.classList.toggle('urgent', urgentCount > 0);
    }
  }

  function refreshWorkspace() {
    syncGlobalTopbar();
    switchView(appState.activeView);
  }

  // =========================================================================
  // 7. VIEW 1: OVERVIEW (CREATIVE BENTO LAYOUT & SVG TRENDS)
  // =========================================================================

  function renderOverview() {
    const container = document.getElementById('view-overview');
    const store = activeStore();
    const prods = getScopedProducts();
    const outs = getScopedOutlets();

    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const queue = generateUrgencyQueue();
    const criticalItems = queue.filter(q => q.urgency === 'CRITICAL');
    const warningItems = queue.filter(q => q.urgency === 'WARNING');
    const totalUnits = prods.reduce((s, p) => s + p.stock, 0);
    const total14dUnits = prods.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0), 0);
    const totalTodaysSales = prods.reduce((s, p) => s + (p.todaysSales || 0), 0);
    const totalInventoryVal = prods.reduce((s, p) => s + (p.stock * p.price), 0);

    const bannerCls = criticalItems.length > 0 ? 'is-critical' : (warningItems.length > 0 ? 'is-warning' : '');
    const bannerMsg = criticalItems.length > 0
      ? `${criticalItems.length} SKU(s) are CRITICAL (≤ 2 days of stock left) and ${warningItems.length} are in WARNING range.`
      : (warningItems.length > 0
        ? `${warningItems.length} SKU(s) are approaching Reorder Point within 3–5 days.`
        : 'All scoped outlets hold healthy stock buffers above Reorder Point.');

    const topUrgentRows = queue.slice(0, 6).map(item => `
      <tr>
        <td>
          <div class="prod-cell" style="min-width:135px;">
            <div class="prod-thumb">${productThumbSvg(item.product)}</div>
            <div>
              <div class="prod-title">${esc(item.product.name)}</div>
              <div class="prod-meta">${esc(item.outletCode)} · ${esc(item.product.sku)}</div>
            </div>
          </div>
        </td>
        <td class="tabular nowrap"><strong>${item.currentStock}</strong> ${esc(item.product.unit)}</td>
        <td class="tabular nowrap">${item.ads.toFixed(1)}/d</td>
        <td class="tabular nowrap">${item.daysLeft >= 999 ? '∞' : item.daysLeft + 'd'}</td>
        <td>${statusPillHtml(item.urgency)}</td>
        <td class="nowrap">
          ${item.suggestedQty > 0
            ? `<button type="button" class="btn btn-primary btn-sm" data-quick-restock="${esc(item.product.id)}" data-suggest="${item.suggestedQty}">+${item.suggestedQty}</button>`
            : `<button type="button" class="btn btn-ghost btn-sm" data-inspect-predict="${esc(item.product.id)}">Forecast</button>`}
        </td>
      </tr>
    `).join('');

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Portfolio Summary</span>
          <h2 id="hOverview">Inventory Overview</h2>
          <p>Live stock health, 14-day demand trends, and upcoming stockout risks for your selected scope.</p>
        </div>
        <div class="view-head-actions">
          <button type="button" class="btn btn-secondary btn-sm" data-jump-view="sales">Record Sale</button>
          <button type="button" class="btn btn-primary btn-sm" data-jump-view="predictor">Open Demand Predictor</button>
        </div>
      </div>

      <div class="bento-grid">
        <div class="scope-alert-banner ${bannerCls}">
          <div class="scope-alert-left">
            <svg class="ico" aria-hidden="true"><use href="#${criticalItems.length ? 'ico-alert' : 'ico-check'}"/></svg>
            <span>${esc(bannerMsg)}</span>
          </div>
          <button type="button" class="btn btn-secondary btn-sm" data-jump-view="reorder">View Stock Replenishment</button>
        </div>

        <div class="bento-kpi-row">
          <div class="kpi-tile forest">
            <div class="kpi-header-row">
              <span class="kpi-lbl">Scoped Stock On Hand</span>
              <span class="kpi-icon-pill gold"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-inventory"/></svg></span>
            </div>
            <span class="kpi-val tabular">${totalUnits.toLocaleString()}</span>
            <span class="kpi-note">${prods.length} active SKUs across ${outs.length} outlet(s) · ${formatINR(totalInventoryVal)}</span>
          </div>
          <div class="kpi-tile accent-terracotta">
            <div class="kpi-header-row">
              <span class="kpi-lbl">Critical Stockouts (&le;2d)</span>
              <span class="kpi-icon-pill terracotta"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-alert"/></svg></span>
            </div>
            <span class="kpi-val tabular" style="color:var(--terracotta-deep);">${criticalItems.length}</span>
            <span class="kpi-note">${warningItems.length} warning SKUs (3–5 days)</span>
          </div>
          <div class="kpi-tile accent-blue">
            <div class="kpi-header-row">
              <span class="kpi-lbl">14-Day Units Sold</span>
              <span class="kpi-icon-pill blue"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-predictor"/></svg></span>
            </div>
            <span class="kpi-val tabular" style="color:var(--pastel-blue-deep);">${total14dUnits.toLocaleString()}</span>
            <span class="kpi-note">Active surge multiplier: ${store.demandMultiplier.toFixed(2)}x</span>
          </div>
          <div class="kpi-tile accent-yellow">
            <div class="kpi-header-row">
              <span class="kpi-lbl">Today's Recorded Sales</span>
              <span class="kpi-icon-pill yellow"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-sales"/></svg></span>
            </div>
            <span class="kpi-val tabular" style="color:var(--warm-yellow-deep);">${totalTodaysSales}</span>
            <span class="kpi-note">Day ${store.currentDay} · Rolls into history on Next Day</span>
          </div>
        </div>

        <div class="bento-card span-7">
          <div class="panel-head">
            <div>
              <h3>Upcoming Stockouts &amp; Urgency Queue</h3>
              <p class="panel-sub">Ranked by urgency: Critical &rarr; Warning &rarr; Safe</p>
            </div>
            <button type="button" class="btn btn-ghost btn-sm" data-jump-view="reorder">Full Queue &rarr;</button>
          </div>
          ${prods.length === 0
            ? `<div class="empty-state"><h4>No products in this scope</h4><p>Add a product in Inventory &amp; Sales to start forecasting.</p></div>`
            : `<div class="table-wrap"><table class="data-table compact">
                <thead><tr><th>Product &amp; Outlet</th><th>Stock</th><th>ADS</th><th>Left</th><th>Status</th><th>Action</th></tr></thead>
                <tbody>${topUrgentRows}</tbody>
              </table></div>`}
        </div>

        <div class="bento-card span-5">
          <div class="panel-head">
            <div>
              <h3>14-Day Sales Trend</h3>
              <p class="panel-sub">Combined daily units sold across selected outlets</p>
            </div>
            <span class="status-pill neutral">Daily Total</span>
          </div>
          <div id="overviewTrendSvgWrap">${buildAggregateTrendSvg(prods)}</div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div>
              <h3>Stockout Horizon by SKU</h3>
              <p class="panel-sub">Estimated days remaining before shelf exhaustion</p>
            </div>
            <span class="status-pill neutral">Days Left</span>
          </div>
          <div>${buildHorizonSvg(queue.slice(0, 8))}</div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div>
              <h3>Outlet Stock vs. 14d Velocity</h3>
              <p class="panel-sub">On-hand units compared against 14-day sales volume</p>
            </div>
            <button type="button" class="btn btn-ghost btn-sm" data-jump-view="transfers">Smart Transfers &rarr;</button>
          </div>
          <div>${buildOutletComparisonSvg(outs)}</div>
        </div>
      </div>
    `;
  }

  function buildAggregateTrendSvg(prods) {
    if (!prods.length) return `<div class="empty-state"><p>No sales history to plot.</p></div>`;
    const daily = new Array(14).fill(0);
    for (const p of prods) {
      const h = p.history || [];
      const offset = 14 - h.length;
      for (let i = 0; i < h.length; i++) {
        const idx = offset + i;
        if (idx >= 0 && idx < 14) daily[idx] += Number(h[i] || 0);
      }
    }
    const maxV = Math.max(10, ...daily);
    const w = 440, h = 210, padL = 36, padR = 14, padT = 18, padB = 28;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const pts = daily.map((v, i) => {
      const x = padL + (i / 13) * plotW;
      const y = padT + plotH - (v / maxV) * plotH;
      return [x, y, v];
    });
    const linePath = pts.map((p, i) => `${i === 0 ? 'M' : 'L'} ${p[0].toFixed(1)} ${p[1].toFixed(1)}`).join(' ');
    const areaPath = `${linePath} L ${pts[pts.length - 1][0].toFixed(1)} ${(padT + plotH).toFixed(1)} L ${pts[0][0].toFixed(1)} ${(padT + plotH).toFixed(1)} Z`;

    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="14-day aggregated sales trend chart">
        <defs>
          <linearGradient id="trendAreaFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#6F9AB8" stop-opacity="0.34"/>
            <stop offset="65%" stop-color="#8E7FA8" stop-opacity="0.12"/>
            <stop offset="100%" stop-color="#6F9AB8" stop-opacity="0.01"/>
          </linearGradient>
          <linearGradient id="trendStroke" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stop-color="#466D8A"/>
            <stop offset="60%" stop-color="#29483D"/>
            <stop offset="100%" stop-color="#C26B4D"/>
          </linearGradient>
        </defs>
        ${[0, 0.5, 1].map(r => {
          const y = padT + plotH * (1 - r);
          const val = Math.round(maxV * r);
          return `<line x1="${padL}" y1="${y}" x2="${w - padR}" y2="${y}" stroke="rgba(70,109,138,0.14)" stroke-dasharray="3 3"/>
                  <text x="${padL - 6}" y="${y + 4}" text-anchor="end" font-size="10" fill="#6C7D76">${val}</text>`;
        }).join('')}
        <path d="${areaPath}" fill="url(#trendAreaFill)"/>
        <path d="${linePath}" fill="none" stroke="url(#trendStroke)" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round"/>
        ${pts.map((p, i) => `
          <circle cx="${p[0].toFixed(1)}" cy="${p[1].toFixed(1)}" r="${i === 13 ? 4.8 : 3.5}" fill="${i === 13 ? '#C26B4D' : (i >= 10 ? '#D9A74A' : '#466D8A')}" stroke="#FAF9F5" stroke-width="1.5">
            <title>Day -${14 - i}: ${p[2]} units</title>
          </circle>
          ${i % 3 === 0 || i === 13 ? `<text x="${p[0].toFixed(1)}" y="${h - 8}" text-anchor="middle" font-size="10" fill="#6C7D76">D${i + 1}</text>` : ''}
        `).join('')}
      </svg>
    `;
  }

  function buildHorizonSvg(items) {
    if (!items.length) return `<div class="empty-state"><p>Add SKUs to view stockout horizons.</p></div>`;
    const w = 480, rowH = 28, padL = 148, padR = 44, padT = 22;
    const h = padT + items.length * rowH + 14;
    const plotW = w - padL - padR;
    const cap = 15;
    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="Days remaining until stockout bar chart">
        <rect x="${padL}" y="${padT}" width="${(2 / cap) * plotW}" height="${items.length * rowH}" fill="rgba(194,107,77,0.13)"/>
        <rect x="${padL + (2 / cap) * plotW}" y="${padT}" width="${(3 / cap) * plotW}" height="${items.length * rowH}" fill="rgba(217,167,74,0.14)"/>
        <text x="${padL + (1 / cap) * plotW}" y="14" text-anchor="middle" font-size="9.5" font-weight="700" fill="#964930">≤2d Crit</text>
        <text x="${padL + (3.5 / cap) * plotW}" y="14" text-anchor="middle" font-size="9.5" font-weight="700" fill="#9D7120">3-5d Warn</text>
        <text x="${padL + (10 / cap) * plotW}" y="14" text-anchor="middle" font-size="9.5" font-weight="700" fill="#466D8A">Safe Horizon (6–15d+)</text>
        ${items.map((it, idx) => {
          const y = padT + idx * rowH + 6;
          const d = Math.min(cap, it.daysLeft);
          const barW = Math.max(5, (d / cap) * plotW);
          const fill = it.urgency === 'CRITICAL' ? '#C26B4D' : (it.urgency === 'WARNING' ? '#D9A74A' : '#6F9AB8');
          const label = it.product.name.length > 20 ? it.product.name.slice(0, 19) + '…' : it.product.name;
          return `
            <text x="${padL - 8}" y="${y + 12}" text-anchor="end" font-size="11" font-weight="600" fill="#1A2420">${esc(label)}</text>
            <rect x="${padL}" y="${y}" width="${plotW}" height="15" rx="4" fill="rgba(70,109,138,0.08)"/>
            <rect x="${padL}" y="${y}" width="${barW}" height="15" rx="4" fill="${fill}">
              <title>${esc(it.product.name)}: ${it.daysLeft >= 999 ? '∞' : it.daysLeft + ' days left'}</title>
            </rect>
            <text x="${padL + plotW + 6}" y="${y + 12}" font-size="11" font-weight="700" fill="${fill}">${it.daysLeft >= 999 ? '∞' : it.daysLeft + 'd'}</text>
          `;
        }).join('')}
      </svg>
    `;
  }

  function buildOutletComparisonSvg(outs) {
    if (!outs.length) return `<div class="empty-state"><p>No outlets found in this scope.</p></div>`;
    const store = activeStore();
    const rows = outs.slice(0, 6).map(o => {
      const ps = store.products.filter(p => p.outletCode === o.outletCode);
      return {
        label: o.outletCode,
        stock: ps.reduce((s, p) => s + p.stock, 0),
        sales: ps.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0), 0)
      };
    });
    const maxV = Math.max(20, ...rows.flatMap(r => [r.stock, r.sales]));
    const w = 480, h = 220, padL = 42, padR = 14, padT = 24, padB = 34;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const groupW = plotW / rows.length;
    const barW = Math.min(24, groupW * 0.28);

    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="Outlet stock versus 14-day sales comparison">
        <g font-size="10" fill="#485952" font-weight="600">
          <rect x="${padL}" y="4" width="10" height="10" rx="2" fill="#6F9AB8"/><text x="${padL + 15}" y="13">On-Hand Stock</text>
          <rect x="${padL + 114}" y="4" width="10" height="10" rx="2" fill="#D9A74A"/><text x="${padL + 129}" y="13">14d Sales Volume</text>
        </g>
        ${[0, 0.5, 1].map(r => {
          const gy = padT + plotH * (1 - r);
          return `<line x1="${padL}" y1="${gy}" x2="${w - padR}" y2="${gy}" stroke="rgba(41,72,61,0.08)" stroke-dasharray="3 3"/>
                  <text x="${padL - 6}" y="${gy + 3}" text-anchor="end" font-size="9.5" fill="#6C7D76">${Math.round(maxV * r)}</text>`;
        }).join('')}
        ${rows.map((r, i) => {
          const cx = padL + i * groupW + groupW / 2;
          const h1 = (r.stock / maxV) * plotH;
          const h2 = (r.sales / maxV) * plotH;
          return `
            <rect x="${cx - barW - 2}" y="${padT + plotH - h1}" width="${barW}" height="${h1}" rx="3.5" fill="#6F9AB8">
              <title>${r.label} Stock: ${r.stock}</title>
            </rect>
            <rect x="${cx + 2}" y="${padT + plotH - h2}" width="${barW}" height="${h2}" rx="3.5" fill="#D9A74A">
              <title>${r.label} 14d Sales: ${r.sales}</title>
            </rect>
            <text x="${cx}" y="${h - 10}" text-anchor="middle" font-size="10.5" font-weight="600" fill="#485952">${esc(r.label)}</text>
          `;
        }).join('')}
      </svg>
    `;
  }

  // =========================================================================
  // 8. VIEW 2: MY BUSINESSES
  // =========================================================================

  // =========================================================================
  // 8. VIEW 2: BUSINESSES & OUTLETS (COMBINED WITH SUBTABS)
  // =========================================================================

  function renderBusinesses() {
    const container = document.getElementById('view-businesses');
    const store = activeStore();

    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const isOutletsTab = appState.businessesTab === 'outlets';
    const scopedOutletsCount = getScopedOutlets().length;

    let bodyHtml = '';
    if (!isOutletsTab) {
      const cards = store.businesses.map(biz => {
        const outs = store.outlets.filter(o => o.businessId === biz.businessId);
        const prods = store.products.filter(p => outs.some(o => o.outletCode === p.outletCode));
        const units = prods.reduce((s, p) => s + p.stock, 0);
        const health = getBusinessHealth(biz.businessId);

        const theme = getBusinessTheme(biz.businessType);

        return `
          <article class="biz-card biz-theme-${theme.key}">
            <div class="biz-card-art">
              <div>
                <span class="status-pill" style="margin-bottom:6px;background:${theme.soft};color:${theme.deep};border-color:rgba(0,0,0,0.08);">${esc(biz.businessType)}</span>
                <h3 style="font-size:18px;font-weight:800;color:var(--forest-deep);">${esc(biz.name)}</h3>
                <span style="font-size:12px;color:var(--ink-muted);">ID: ${esc(biz.businessId)} · Owner: ${esc(biz.ownerName)}</span>
              </div>
              ${businessIllustrationSvg(biz.businessType)}
            </div>
            <div class="biz-card-body">
              <div style="display:flex;align-items:center;justify-content:space-between;">
                <span style="font-size:12.5px;color:var(--ink-secondary);font-weight:600;">Stock Health</span>
                ${statusPillHtml(health)}
              </div>
              <div class="biz-stat-row">
                <div><div class="biz-stat-val tabular">${outs.length}</div><div class="biz-stat-lbl">Outlets</div></div>
                <div><div class="biz-stat-val tabular">${prods.length}</div><div class="biz-stat-lbl">Products</div></div>
                <div><div class="biz-stat-val tabular">${units.toLocaleString()}</div><div class="biz-stat-lbl">Units</div></div>
              </div>
              <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:auto;">
                <button type="button" class="btn btn-primary btn-sm" data-scope-biz="${esc(biz.businessId)}" data-target-view="outlets">Manage Outlets</button>
                <button type="button" class="btn btn-secondary btn-sm" data-add-outlet-for="${esc(biz.businessId)}">+ Outlet</button>
                <button type="button" class="btn btn-ghost btn-sm" data-scope-biz="${esc(biz.businessId)}" data-target-view="inventory">Inventory</button>
                <button type="button" class="btn btn-ghost btn-sm" data-del-biz="${esc(biz.businessId)}" style="margin-left:auto;color:var(--crit-text);">Remove</button>
              </div>
            </div>
          </article>
        `;
      }).join('');
      bodyHtml = `<div class="portfolio-grid">${cards}</div>`;
    } else {
      const businessesToShow = appState.selectedBusinessId === 'ALL'
        ? store.businesses
        : store.businesses.filter(b => b.businessId === appState.selectedBusinessId);

      const blocks = businessesToShow.map(biz => {
        const outs = store.outlets.filter(o => o.businessId === biz.businessId);
        const nodesHtml = outs.length === 0
          ? `<div class="empty-state"><p>No outlets created under ${esc(biz.name)} yet.</p><button type="button" class="btn btn-primary btn-sm" data-add-outlet-for="${esc(biz.businessId)}">+ Add First Outlet</button></div>`
          : `<div class="outlet-nodes-grid">${outs.map(o => {
              const ps = store.products.filter(p => p.outletCode === o.outletCode);
              const stock = ps.reduce((s, p) => s + p.stock, 0);
              const today = ps.reduce((s, p) => s + (p.todaysSales || 0), 0);
              const h = getOutletHealth(o.outletCode);
              const cls = h === 'CRITICAL' ? 'is-critical' : (h === 'WARNING' ? 'is-warning' : '');
              return `
                <div class="outlet-node-card ${cls}">
                  <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:8px;">
                    <div>
                      <span style="font-size:11px;font-weight:700;color:var(--ink-muted);letter-spacing:0.05em;">${esc(o.outletCode)}</span>
                      <h4 style="font-size:15px;font-weight:700;color:var(--forest-deep);">${esc(o.name)}</h4>
                      <span style="font-size:12px;color:var(--ink-secondary);">${esc(o.location)}</span>
                    </div>
                    ${statusPillHtml(h)}
                  </div>
                  <div style="display:flex;gap:14px;font-size:12px;color:var(--ink-secondary);">
                    <span><strong class="tabular">${ps.length}</strong> Products</span>
                    <span><strong class="tabular">${stock}</strong> units</span>
                    <span><strong class="tabular">${today}</strong> sold today</span>
                  </div>
                  <div style="display:flex;gap:6px;flex-wrap:wrap;">
                    <button type="button" class="btn btn-secondary btn-sm" data-scope-outlet="${esc(o.outletCode)}" data-scope-biz="${esc(biz.businessId)}" data-target-view="inventory">Open Inventory</button>
                    <button type="button" class="btn btn-ghost btn-sm" data-edit-outlet="${esc(o.outletCode)}">Edit</button>
                    <button type="button" class="btn btn-ghost btn-sm" data-del-outlet="${esc(o.outletCode)}" style="color:var(--crit-text);margin-left:auto;">Delete</button>
                  </div>
                </div>
              `;
            }).join('')}</div>`;

        const theme = getBusinessTheme(biz.businessType);
        return `
          <section class="hierarchy-biz-block" style="border-top:3px solid ${theme.primary};">
            <div class="hierarchy-biz-head">
              <div style="display:flex;align-items:center;gap:12px;">
                ${businessIllustrationSvg(biz.businessType)}
                <div>
                  <h3 style="font-size:18px;font-weight:800;color:var(--forest-deep);">${esc(biz.name)}</h3>
                  <span style="font-size:12.5px;color:${theme.deep};font-weight:600;">${esc(biz.businessType)} · ${outs.length} outlet(s)</span>
                </div>
              </div>
              <div style="display:flex;gap:8px;align-items:center;">
                ${statusPillHtml(getBusinessHealth(biz.businessId))}
                <button type="button" class="btn btn-primary btn-sm" data-add-outlet-for="${esc(biz.businessId)}">+ Add Outlet</button>
              </div>
            </div>
            ${nodesHtml}
          </section>
        `;
      }).join('');
      bodyHtml = `<div class="hierarchy-stack">${blocks}</div>`;
    }

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Organization</span>
          <h2 id="hBusinesses">Businesses &amp; Outlets</h2>
          <p>Manage your retail businesses and their branch locations. Active dataset: <strong>${appState.datasetMode === 'demo' ? 'Live Demo' : 'My Businesses'}</strong>.</p>
        </div>
        <div class="view-head-actions">
          ${isOutletsTab
            ? `<button type="button" class="btn btn-primary btn-sm" data-add-outlet-for="${appState.selectedBusinessId !== 'ALL' ? esc(appState.selectedBusinessId) : esc(store.businesses[0].businessId)}">
                <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-plus"/></svg>
                <span>Add Outlet</span>
               </button>`
            : `<button type="button" class="btn btn-primary btn-sm" data-open-onboarding="true">
                <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-plus"/></svg>
                <span>Add New Business</span>
               </button>`}
        </div>
      </div>

      <div class="page-tabs" role="tablist" aria-label="Businesses and Outlets sections">
        <button type="button" role="tab" aria-selected="${!isOutletsTab}" class="page-tab-btn ${!isOutletsTab ? 'active' : ''}" data-subtab-group="businesses" data-subtab="businesses">
          <span>My Businesses</span>
          <span class="tab-count-pill">${store.businesses.length}</span>
        </button>
        <button type="button" role="tab" aria-selected="${isOutletsTab}" class="page-tab-btn ${isOutletsTab ? 'active' : ''}" data-subtab-group="businesses" data-subtab="outlets">
          <span>Outlets</span>
          <span class="tab-count-pill">${scopedOutletsCount}</span>
        </button>
      </div>

      ${bodyHtml}
    `;
  }

  function renderOutlets() {
    appState.businessesTab = 'outlets';
    renderBusinesses();
  }

  // =========================================================================
  // 10. VIEW 4: INVENTORY (THUMBNAILS, SEARCH, FILTERS, FULL CRUD)
  // =========================================================================

  function getFilteredInventory(scoped) {
    const filtered = scoped.filter(p => {
      const q = appState.inventorySearch.trim().toLowerCase();
      if (q) {
        const hay = `${p.name} ${p.id} ${p.sku} ${p.category} ${p.outletCode}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      if (appState.inventoryCategory !== 'ALL' && p.category !== appState.inventoryCategory) return false;
      if (appState.inventoryType !== 'ALL' && p.productType !== appState.inventoryType) return false;
      if (appState.inventoryUrgency !== 'ALL') {
        const u = determineUrgency(estimateDaysUntilStockout(p));
        if (u !== appState.inventoryUrgency) return false;
      }
      return true;
    });

    filtered.sort((a, b) => {
      if (appState.inventorySort === 'stockAsc') return a.stock - b.stock;
      if (appState.inventorySort === 'nameAsc') return a.name.localeCompare(b.name);
      if (appState.inventorySort === 'adsDesc') return calculateAverageDailySales(b) - calculateAverageDailySales(a);
      const da = estimateDaysUntilStockout(a);
      const db = estimateDaysUntilStockout(b);
      return da - db;
    });
    return filtered;
  }

  function buildInventoryTableHtml(filtered) {
    if (filtered.length === 0) {
      return `<div class="empty-state"><h4>No matching products</h4><p>Adjust your search filters or add a new SKU to the selected outlet.</p></div>`;
    }
    const rowsHtml = filtered.map(p => {
      const ev = evaluateReorder(p);
      const pct = ev.rop > 0 ? Math.min(100, Math.round((p.stock / (ev.rop * 1.6)) * 100)) : 100;
      const barColor = ev.urgency === 'CRITICAL' ? 'var(--crit-text)' : (ev.urgency === 'WARNING' ? 'var(--warn-text)' : 'var(--forest)');
      return `
        <tr>
          <td>
            <div class="prod-cell">
              <div class="prod-thumb">${productThumbSvg(p)}</div>
              <div>
                <div class="prod-title">${esc(p.name)}</div>
                <div class="prod-meta">${esc(p.id)} · ${esc(p.sku)}</div>
              </div>
            </div>
          </td>
          <td class="nowrap"><span class="status-pill neutral">${esc(p.outletCode)}</span></td>
          <td class="nowrap">${p.productType === 'PERISHABLE' ? 'Perishable' : 'Non-Perish.'}</td>
          <td class="tabular nowrap">${formatINR(p.price)}</td>
          <td class="nowrap">
            <div class="tabular" style="font-weight:700;">${p.stock} ${esc(p.unit)}</div>
            <div style="width:72px;height:5px;background:rgba(41,72,61,0.1);border-radius:99px;overflow:hidden;margin-top:4px;">
              <div style="width:${pct}%;height:100%;background:${barColor};"></div>
            </div>
          </td>
          <td class="tabular nowrap">${ev.ads.toFixed(1)}/d</td>
          <td class="tabular nowrap">${ev.daysLeft >= 999 ? '∞' : ev.daysLeft + 'd'}</td>
          <td class="nowrap">${statusPillHtml(ev.urgency)}</td>
          <td class="nowrap">
            <div class="row-actions">
              <button type="button" class="btn btn-secondary btn-sm" data-quick-sale="${esc(p.id)}" title="Record Sale">Sell</button>
              <button type="button" class="btn btn-primary btn-sm" data-quick-restock="${esc(p.id)}" data-suggest="${Math.max(10, ev.suggestedQty)}" title="Restock">+Stock</button>
              <button type="button" class="btn btn-ghost btn-icon" data-edit-product="${esc(p.id)}" aria-label="Edit ${esc(p.name)}"><svg class="ico ico-sm"><use href="#ico-edit"/></svg></button>
              <button type="button" class="btn btn-ghost btn-icon" data-del-product="${esc(p.id)}" aria-label="Delete ${esc(p.name)}" style="color:var(--crit-text);"><svg class="ico ico-sm"><use href="#ico-trash"/></svg></button>
            </div>
          </td>
        </tr>
      `;
    }).join('');

    return `<div class="table-wrap">
      <table class="data-table compact">
        <thead>
          <tr><th>Product</th><th>Outlet</th><th>Type</th><th>Price</th><th>Stock vs ROP</th><th>ADS</th><th>Left</th><th>Status</th><th>Actions</th></tr>
        </thead>
        <tbody>${rowsHtml}</tbody>
      </table>
    </div>`;
  }

  function updateInventoryTableOnly() {
    const scoped = getScopedProducts();
    const filtered = getFilteredInventory(scoped);
    const wrap = document.getElementById('inventoryTableSection');
    const badge = document.getElementById('inventoryCountBadge');
    if (wrap) wrap.innerHTML = buildInventoryTableHtml(filtered);
    if (badge) badge.textContent = `${filtered.length} of ${scoped.length} SKUs`;
  }

  // =========================================================================
  // 9. VIEW 3: INVENTORY & SALES (TABBED CATALOG + SALES & TRANSACTIONS)
  // =========================================================================

  function renderInventory() {
    const container = document.getElementById('view-inventory');
    const store = activeStore();
    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const isSalesTab = appState.inventoryTab === 'sales';
    const scoped = getScopedProducts();
    const scopedIds = new Set(scoped.map(p => p.id));
    const txs = store.transactions.filter(t => scopedIds.has(t.productId) || appState.selectedBusinessId === 'ALL');

    let bodyHtml = '';
    let actionsHtml = '';

    if (!isSalesTab) {
      const categories = Array.from(new Set(scoped.map(p => p.category))).sort();
      const filtered = getFilteredInventory(scoped);
      actionsHtml = `
        <button type="button" class="btn btn-primary btn-sm" id="btnOpenAddProduct">
          <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-plus"/></svg>
          <span>Add Product</span>
        </button>
      `;
      bodyHtml = `
        <div class="panel-card">
          <div class="toolbar">
            <div class="toolbar-left">
              <div class="search-box">
                <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-search"/></svg>
                <input type="search" id="invSearchInput" class="input" placeholder="Search name, SKU, ID, outlet..." value="${esc(appState.inventorySearch)}" aria-label="Search inventory">
              </div>
              <select id="invCategoryFilter" class="select" style="width:auto;min-width:140px;" aria-label="Filter by category">
                <option value="ALL">All Categories</option>
                ${categories.map(c => `<option value="${esc(c)}" ${appState.inventoryCategory === c ? 'selected' : ''}>${esc(c)}</option>`).join('')}
              </select>
              <select id="invTypeFilter" class="select" style="width:auto;" aria-label="Filter by product type">
                <option value="ALL" ${appState.inventoryType === 'ALL' ? 'selected' : ''}>All Types</option>
                <option value="PERISHABLE" ${appState.inventoryType === 'PERISHABLE' ? 'selected' : ''}>Perishable</option>
                <option value="NON_PERISHABLE" ${appState.inventoryType === 'NON_PERISHABLE' ? 'selected' : ''}>Non-Perishable</option>
              </select>
              <select id="invUrgencyFilter" class="select" style="width:auto;" aria-label="Filter by urgency">
                <option value="ALL" ${appState.inventoryUrgency === 'ALL' ? 'selected' : ''}>All Urgency</option>
                <option value="CRITICAL" ${appState.inventoryUrgency === 'CRITICAL' ? 'selected' : ''}>Critical (&le;2d)</option>
                <option value="WARNING" ${appState.inventoryUrgency === 'WARNING' ? 'selected' : ''}>Warning (3–5d)</option>
                <option value="SAFE" ${appState.inventoryUrgency === 'SAFE' ? 'selected' : ''}>Safe (&gt;5d)</option>
              </select>
              <select id="invSortSelect" class="select" style="width:auto;" aria-label="Sort products">
                <option value="urgency" ${appState.inventorySort === 'urgency' ? 'selected' : ''}>Sort: Days Left</option>
                <option value="stockAsc" ${appState.inventorySort === 'stockAsc' ? 'selected' : ''}>Sort: Lowest Stock</option>
                <option value="adsDesc" ${appState.inventorySort === 'adsDesc' ? 'selected' : ''}>Sort: Fastest Selling</option>
                <option value="nameAsc" ${appState.inventorySort === 'nameAsc' ? 'selected' : ''}>Sort: Name A–Z</option>
              </select>
            </div>
            <span class="status-pill neutral tabular" id="inventoryCountBadge">${filtered.length} of ${scoped.length} Products</span>
          </div>

          <div id="inventoryTableSection">${buildInventoryTableHtml(filtered)}</div>
        </div>
      `;
    } else {
      const txRows = txs.slice(0, 40).map(t => {
        const badgeCls = t.actionType === 'SALE' ? 'safe' : (t.actionType === 'RESTOCK' ? 'neutral' : 'warning');
        return `
          <tr>
            <td class="tabular">#${t.id}</td>
            <td>${esc(t.timestamp)}</td>
            <td><span class="status-pill ${badgeCls}">${esc(t.actionType)}</span></td>
            <td><strong>${esc(t.name)}</strong><div class="prod-meta">${esc(t.outletCode)} · ${esc(t.sku)}</div></td>
            <td class="tabular">${t.quantity}</td>
            <td class="tabular">${t.amount ? formatINR(t.amount) : '—'}</td>
            <td>${esc(t.note)}</td>
          </tr>
        `;
      }).join('');

      actionsHtml = `
        <button type="button" class="btn btn-secondary btn-sm" id="btnSalesUndo" ${store.undoStack.length === 0 ? 'disabled' : ''}>
          <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-undo"/></svg>
          <span>Undo Last Sale (${store.undoStack.length})</span>
        </button>
        <button type="button" class="btn btn-primary btn-sm" id="btnSalesCloseDay">
          <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-sunrise"/></svg>
          <span>Close Day ${store.currentDay}</span>
        </button>
      `;
      bodyHtml = `
        <div class="bento-grid">
          <div class="bento-card span-5">
            <div class="panel-head">
              <div>
                <h3>Record Customer Sale</h3>
                <p class="panel-sub">Updates stock levels and today's sales count immediately</p>
              </div>
            </div>
            ${scoped.length === 0
              ? `<div class="empty-state"><p>No products available in this outlet scope.</p></div>`
              : `<form id="salesRecordForm" style="display:flex;flex-direction:column;gap:14px;">
                  <div class="field">
                    <label for="saleProdSelect">Product &amp; Outlet</label>
                    <select id="saleProdSelect" class="select">
                      ${scoped.map(p => `<option value="${esc(p.id)}">${esc(p.name)} — ${esc(p.outletCode)} (${p.stock} ${esc(p.unit)} left · ${formatINR(p.price)})</option>`).join('')}
                    </select>
                  </div>
                  <div class="field">
                    <label for="saleQtyInput">Units Sold</label>
                    <input type="number" id="saleQtyInput" class="input" min="1" value="1" required>
                  </div>
                  <div class="field">
                    <label for="saleNoteInput">Order Note</label>
                    <input type="text" id="saleNoteInput" class="input" placeholder="e.g., Walk-in billing #104">
                  </div>
                  <button type="submit" class="btn btn-primary">Record Sale &amp; Update Inventory</button>
                </form>`}
          </div>

          <div class="bento-card span-7">
            <div class="panel-head">
              <div>
                <h3>Transaction History</h3>
                <p class="panel-sub">Recent sales, restocks, and undone entries</p>
              </div>
              <span class="status-pill neutral tabular">${txs.length} entries</span>
            </div>
            ${txs.length === 0
              ? `<div class="empty-state"><p>No transactions recorded yet.</p></div>`
              : `<div class="table-wrap"><table class="data-table">
                  <thead><tr><th>ID</th><th>When</th><th>Type</th><th>Item</th><th>Qty</th><th>Revenue</th><th>Note</th></tr></thead>
                  <tbody>${txRows}</tbody>
                </table></div>`}
          </div>
        </div>
      `;
    }

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Stock &amp; Sales</span>
          <h2 id="hInventory">Inventory &amp; Sales</h2>
          <p>${isSalesTab
            ? `Record customer sales, revert recent mistakes with Undo (${store.undoStack.length}/20), or close the day.`
            : 'Search products across outlets, filter by urgency tier, update stock, or add new items.'}</p>
        </div>
        <div class="view-head-actions">${actionsHtml}</div>
      </div>

      <div class="page-tabs" role="tablist" aria-label="Inventory and Sales sections">
        <button type="button" role="tab" aria-selected="${!isSalesTab}" class="page-tab-btn ${!isSalesTab ? 'active' : ''}" data-subtab-group="inventory" data-subtab="inventory">
          <span>Inventory</span>
          <span class="tab-count-pill">${scoped.length}</span>
        </button>
        <button type="button" role="tab" aria-selected="${isSalesTab}" class="page-tab-btn ${isSalesTab ? 'active' : ''}" data-subtab-group="inventory" data-subtab="sales">
          <span>Sales &amp; Transactions</span>
          <span class="tab-count-pill">${txs.length}</span>
        </button>
      </div>

      ${bodyHtml}
    `;
  }

  function renderSales() {
    appState.inventoryTab = 'sales';
    renderInventory();
  }

  // =========================================================================
  // 12. VIEW 6: DEMAND PREDICTOR (FLAGSHIP INTERACTIVE FORECASTING STUDIO)
  // =========================================================================

  function renderPredictor() {
    const container = document.getElementById('view-predictor');
    const store = activeStore();
    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const scoped = getScopedProducts();
    if (scoped.length === 0) {
      container.innerHTML = `<div class="empty-state"><h4>No products in scope</h4><p>Select another business/outlet or add a product in Inventory.</p></div>`;
      return;
    }

    if (!appState.predictorProductId || !scoped.some(p => p.id === appState.predictorProductId)) {
      appState.predictorProductId = scoped[0].id;
    }

    const prod = scoped.find(p => p.id === appState.predictorProductId);
    const ev = evaluateReorder(prod);
    const baseAds = ev.recordedDays > 0 ? ev.totalHist / ev.recordedDays : 0;
    const scenarioOptions = [
      { mult: 0.75, label: 'Quiet Weekday', meta: '0.75x demand' },
      { mult: 1.0, label: 'Normal Baseline', meta: '1.00x demand' },
      { mult: 1.35, label: 'Weekend Rush', meta: '1.35x demand' },
      { mult: 1.75, label: 'Festival Surge', meta: '1.75x demand' }
    ];

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Flagship Demand Intelligence</span>
          <h2 id="hPredictor">Demand Predictor</h2>
          <p>Simulate demand changes, visualize projected stock depletion to exact stockout dates, and inspect every transparent formula step.</p>
        </div>
        <div class="view-head-actions">
          ${statusPillHtml(ev.urgency)}
        </div>
      </div>

      <div class="predictor-kpi-strip">
        <div class="predictor-kpi-pill tone-blue">
          <span class="kpi-lbl">On-Hand Inventory</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--pastel-blue-deep);">${prod.stock} ${esc(prod.unit)}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${esc(prod.outletCode)} · ${esc(prod.category)}</span>
        </div>
        <div class="predictor-kpi-pill tone-lavender">
          <span class="kpi-lbl">Active Daily Demand</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--lavender-deep);">${ev.ads.toFixed(2)} / day</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">Base ${baseAds.toFixed(2)} &times; ${store.demandMultiplier.toFixed(2)}x surge</span>
        </div>
        <div class="predictor-kpi-pill tone-yellow">
          <span class="kpi-lbl">Reorder Point (ROP)</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--warm-yellow-deep);">${ev.rop.toFixed(1)} ${esc(prod.unit)}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${ev.leadTime}d lead + ${ev.safetyStock} safety buffer</span>
        </div>
        <div class="predictor-kpi-pill ${ev.suggestedQty > 0 ? 'tone-terracotta' : 'tone-forest'}">
          <span class="kpi-lbl">Recommended Order</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:${ev.suggestedQty > 0 ? 'var(--terracotta-deep)' : 'var(--forest-deep)'};">${ev.suggestedQty > 0 ? '+' + ev.suggestedQty + ' ' + esc(prod.unit) : 'Sufficient'}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${ev.daysLeft >= 999 ? 'Zero historical demand' : ev.daysLeft + ' days until stockout'}</span>
        </div>
      </div>

      <div class="predictor-layout">
        <!-- Controls & Calculation Breakdown -->
        <div style="display:flex;flex-direction:column;gap:16px;">
          <div class="panel-card" style="display:flex;flex-direction:column;gap:14px;">
            <div class="field">
              <label for="predictorProdSelect">Inspect Product SKU</label>
              <select id="predictorProdSelect" class="select">
                ${scoped.map(p => `<option value="${esc(p.id)}" ${p.id === prod.id ? 'selected' : ''}>${esc(p.name)} (${esc(p.outletCode)})</option>`).join('')}
              </select>
            </div>

            <div class="slider-box" style="background:linear-gradient(155deg, var(--pastel-blue-soft) 0%, var(--lavender-soft) 100%);">
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                <label for="predictorMultSlider" style="font-size:12.5px;font-weight:700;color:var(--forest-deep);">Demand Scenario Multiplier</label>
                <strong class="tabular" id="predictorMultLabel" style="color:var(--pastel-blue-deep);font-size:14px;">${store.demandMultiplier.toFixed(2)}x</strong>
              </div>
              <input type="range" id="predictorMultSlider" class="range-slider" min="50" max="250" step="5" value="${Math.round(store.demandMultiplier * 100)}">
              <div class="scenario-preset-grid">
                ${scenarioOptions.map(sc => {
                  const active = Math.abs(store.demandMultiplier - sc.mult) < 0.01;
                  return `<button type="button" class="scenario-preset-btn ${active ? 'is-active' : ''}" data-set-mult="${sc.mult}">
                    <span class="scenario-preset-title">${sc.label}</span>
                    <span class="scenario-preset-meta">${sc.meta}</span>
                  </button>`;
                }).join('')}
              </div>
            </div>

            <div style="background:linear-gradient(145deg, var(--forest) 0%, #233E35 100%);color:var(--ivory-pure);border-radius:var(--radius-sm);padding:16px;border-left:4px solid ${ev.urgency === 'CRITICAL' ? '#C26B4D' : (ev.urgency === 'WARNING' ? '#D9A74A' : '#6F9AB8')};">
              <div style="font-size:11px;text-transform:uppercase;letter-spacing:0.08em;color:var(--gold);font-weight:700;">Estimated Stockout Date</div>
              <div style="font-family:var(--font-display);font-size:22px;font-weight:800;margin:4px 0;">${esc(formatCalendarDate(ev.daysLeft))}</div>
              <div style="font-size:12.5px;color:var(--mist);">${ev.daysLeft >= 999 ? 'Zero historical demand recorded' : `${ev.daysLeft} day(s) remaining at ${ev.ads.toFixed(2)} ${esc(prod.unit)}/day`}</div>
            </div>

            <div class="calc-steps-box">
              <strong style="font-size:12px;text-transform:uppercase;letter-spacing:0.06em;color:var(--forest);">How This Forecast Was Calculated</strong>
              <div class="calc-step-line"><span>1. Base Average (${ev.totalHist} units / ${ev.recordedDays || 0} days)</span><strong class="tabular">${baseAds.toFixed(2)}/d</strong></div>
              <div class="calc-step-line"><span>2. Scenario Demand (&times; ${store.demandMultiplier.toFixed(2)}x)</span><strong class="tabular" style="color:var(--lavender-deep);">${ev.ads.toFixed(2)}/d</strong></div>
              <div class="calc-step-line"><span>3. Supplier Lead Time (${prod.productType === 'PERISHABLE' ? 'Perishable' : 'Non-Perishable'})</span><strong class="tabular">${ev.leadTime} days</strong></div>
              <div class="calc-step-line"><span>4. Safety Stock Buffer</span><strong class="tabular" style="color:var(--pastel-blue-deep);">${ev.safetyStock} ${esc(prod.unit)}</strong></div>
              <div class="calc-step-line"><span>5. Reorder Point (ADS &times; Lead + Safety)</span><strong class="tabular" style="color:var(--warm-yellow-deep);">${ev.rop.toFixed(1)} ${esc(prod.unit)}</strong></div>
              <div class="calc-step-line"><span>6. Order Quantity (ceil(ROP &minus; Stock))</span><strong class="tabular" style="color:var(--terracotta-deep);">+${ev.suggestedQty} ${esc(prod.unit)}</strong></div>
            </div>

            ${ev.suggestedQty > 0
              ? `<button type="button" class="btn btn-primary" data-quick-restock="${esc(prod.id)}" data-suggest="${ev.suggestedQty}">Order Suggested +${ev.suggestedQty} ${esc(prod.unit)}</button>`
              : ''}
          </div>
        </div>

        <!-- Dual Interactive Forecast Charts -->
        <div style="display:flex;flex-direction:column;gap:18px;">
          <div class="panel-card">
            <div class="panel-head">
              <div>
                <h3>Projected Stock Depletion Trajectory</h3>
                <p class="panel-sub">Simulated shelf balance over the next 14 days with Safety Stock &amp; Reorder Point bands</p>
              </div>
              <span class="status-pill neutral tabular">Current: ${prod.stock} ${esc(prod.unit)}</span>
            </div>
            <div>${buildDepletionProjectionSvg(prod, ev)}</div>
            <div class="predictor-chart-legend">
              <span class="legend-item"><span class="legend-swatch" style="background:#466D8A;"></span>Projected Shelf Balance</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#D9A74A;"></span>Reorder Point (${ev.rop.toFixed(0)} ${esc(prod.unit)})</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#C26B4D;"></span>Safety Buffer (${ev.safetyStock} ${esc(prod.unit)})</span>
            </div>
          </div>

          <div class="panel-card">
            <div class="panel-head">
              <div>
                <h3>14-Day Historical Sales Velocity</h3>
                <p class="panel-sub">Daily sales compared against Active ADS (${ev.ads.toFixed(2)}/day) — peak and above-average days highlighted</p>
              </div>
              <span class="status-pill neutral tabular">${ev.recordedDays} Recorded Days</span>
            </div>
            <div>${buildProductHistorySvg(prod, ev)}</div>
            <div class="predictor-chart-legend">
              <span class="legend-item"><span class="legend-swatch" style="background:#8E7FA8;"></span>Standard Day</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#6F9AB8;"></span>Above Average</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#D9A74A;"></span>Peak Sales Day</span>
            </div>
          </div>
        </div>
      </div>
    `;
  }

  function buildDepletionProjectionSvg(prod, ev) {
    const days = 14;
    const pts = [];
    let bal = prod.stock;
    let firstZeroDay = null;
    for (let d = 0; d <= days; d++) {
      const clamped = Math.max(0, bal);
      pts.push({ d, bal: clamped });
      if (clamped <= 0.01 && firstZeroDay === null && d > 0) firstZeroDay = d;
      bal -= ev.ads;
    }
    const maxY = Math.max(20, prod.stock * 1.14, ev.rop * 1.28);
    const w = 680, h = 250, padL = 48, padR = 26, padT = 22, padB = 34;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const toX = d => padL + (d / days) * plotW;
    const toY = v => padT + plotH - (v / maxY) * plotH;

    const pathD = pts.map((p, i) => `${i === 0 ? 'M' : 'L'} ${toX(p.d).toFixed(1)} ${toY(p.bal).toFixed(1)}`).join(' ');
    const areaD = `${pathD} L ${toX(days).toFixed(1)} ${(padT + plotH).toFixed(1)} L ${toX(0).toFixed(1)} ${(padT + plotH).toFixed(1)} Z`;
    const ropY = toY(Math.min(maxY, ev.rop));
    const safetyY = toY(Math.min(maxY, ev.safetyStock));
    const bottomY = padT + plotH;

    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="Projected stock depletion chart">
        <defs>
          <linearGradient id="depleteFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stop-color="#6F9AB8" stop-opacity="0.34"/>
            <stop offset="65%" stop-color="#8E7FA8" stop-opacity="0.14"/>
            <stop offset="100%" stop-color="#6F9AB8" stop-opacity="0.02"/>
          </linearGradient>
        </defs>
        <!-- Shaded Urgency Threshold Bands -->
        <rect x="${padL}" y="${ropY.toFixed(1)}" width="${plotW}" height="${Math.max(0, safetyY - ropY).toFixed(1)}" fill="rgba(217, 167, 74, 0.11)"/>
        <rect x="${padL}" y="${safetyY.toFixed(1)}" width="${plotW}" height="${Math.max(0, bottomY - safetyY).toFixed(1)}" fill="rgba(194, 107, 77, 0.11)"/>

        ${[0, 0.25, 0.5, 0.75, 1].map(r => {
          const y = padT + plotH * (1 - r);
          return `<line x1="${padL}" y1="${y}" x2="${w - padR}" y2="${y}" stroke="rgba(41,72,61,0.09)"/>
                  <text x="${padL - 8}" y="${y + 4}" text-anchor="end" font-size="10.5" fill="#6C7D76">${Math.round(maxY * r)}</text>`;
        }).join('')}

        <!-- Benchmark Lines -->
        <line x1="${padL}" y1="${ropY.toFixed(1)}" x2="${w - padR}" y2="${ropY.toFixed(1)}" stroke="#D9A74A" stroke-width="2" stroke-dasharray="6 4"/>
        <line x1="${padL}" y1="${safetyY.toFixed(1)}" x2="${w - padR}" y2="${safetyY.toFixed(1)}" stroke="#C26B4D" stroke-width="1.6" stroke-dasharray="4 4"/>
        <rect x="${w - padR - 144}" y="${Math.max(4, ropY - 22)}" width="140" height="18" rx="6" fill="#FAF9F5" fill-opacity="0.94" stroke="#D9A74A" stroke-opacity="0.6"/>
        <text x="${w - padR - 8}" y="${Math.max(16, ropY - 9)}" text-anchor="end" font-size="10.5" font-weight="700" fill="#9D7120">ROP Target (${ev.rop.toFixed(0)})</text>

        ${firstZeroDay !== null ? `
          <line x1="${toX(firstZeroDay).toFixed(1)}" y1="${padT}" x2="${toX(firstZeroDay).toFixed(1)}" y2="${bottomY}" stroke="#C26B4D" stroke-width="1.4" stroke-dasharray="3 3"/>
          <rect x="${Math.min(w - padR - 92, toX(firstZeroDay) + 6).toFixed(1)}" y="${padT + 4}" width="88" height="18" rx="5" fill="#F9EAE4" stroke="#C26B4D" stroke-opacity="0.5"/>
          <text x="${Math.min(w - padR - 48, toX(firstZeroDay) + 50).toFixed(1)}" y="${padT + 16}" text-anchor="middle" font-size="10" font-weight="700" fill="#964930">Empty Day +${firstZeroDay}</text>
        ` : ''}

        <path d="${areaD}" fill="url(#depleteFill)"/>
        <path d="${pathD}" fill="none" stroke="#466D8A" stroke-width="3" stroke-linecap="round"/>
        ${pts.map(p => `
          <circle cx="${toX(p.d).toFixed(1)}" cy="${toY(p.bal).toFixed(1)}" r="${p.bal <= 0.01 ? 5 : 3.5}" fill="${p.bal <= 0.01 ? '#C26B4D' : (p.bal <= ev.rop ? '#D9A74A' : '#466D8A')}" stroke="#FAF9F5" stroke-width="1.5">
            <title>Day +${p.d}: ${p.bal.toFixed(1)} ${esc(prod.unit)} projected</title>
          </circle>
          ${p.d % 2 === 0 ? `<text x="${toX(p.d).toFixed(1)}" y="${h - 10}" text-anchor="middle" font-size="10.5" fill="#6C7D76">+${p.d}d</text>` : ''}
        `).join('')}
      </svg>
    `;
  }

  function buildProductHistorySvg(prod, ev) {
    const hist = prod.history || [];
    if (hist.length === 0) {
      return `<div class="empty-state"><h4>New Arrival — No Historical Sales Yet</h4><p>Record sales and click "Next Day" to build a 14-day sales curve.</p></div>`;
    }
    const peakVal = Math.max(...hist);
    const maxY = Math.max(10, peakVal * 1.15, ev.ads * 1.25);
    const w = 680, h = 228, padL = 44, padR = 20, padT = 32, padB = 30;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const step = plotW / hist.length;
    const barW = Math.min(28, step * 0.58);
    const adsY = padT + plotH - (ev.ads / maxY) * plotH;

    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="14-day historical sales bar chart">
        <g>
          <rect x="${w - padR - 172}" y="4" width="168" height="20" rx="6" fill="#FAF9F5" stroke="#D9A74A" stroke-opacity="0.7"/>
          <line x1="${w - padR - 162}" y1="14" x2="${w - padR - 144}" y2="14" stroke="#D9A74A" stroke-width="2.2" stroke-dasharray="4 2"/>
          <text x="${w - padR - 10}" y="18" text-anchor="end" font-size="10.5" font-weight="700" fill="#9D7120">Active ADS: ${ev.ads.toFixed(2)}/d</text>
        </g>
        ${[0, 0.5, 1].map(r => {
          const y = padT + plotH * (1 - r);
          return `<line x1="${padL}" y1="${y}" x2="${w - padR}" y2="${y}" stroke="rgba(41,72,61,0.09)"/>
                  <text x="${padL - 8}" y="${y + 4}" text-anchor="end" font-size="10.5" fill="#6C7D76">${Math.round(maxY * r)}</text>`;
        }).join('')}
        ${hist.map((val, i) => {
          const barH = (val / maxY) * plotH;
          const x = padL + i * step + (step - barW) / 2;
          const y = padT + plotH - barH;
          const isPeak = val === peakVal && val > 0;
          const fillColor = isPeak ? '#D9A74A' : (val >= ev.ads ? '#6F9AB8' : '#8E7FA8');
          return `
            <rect x="${x.toFixed(1)}" y="${y.toFixed(1)}" width="${barW.toFixed(1)}" height="${barH.toFixed(1)}" rx="4" fill="${fillColor}">
              <title>Day ${i + 1}: ${val} ${esc(prod.unit)} sold</title>
            </rect>
            ${isPeak ? `<text x="${(x + barW / 2).toFixed(1)}" y="${Math.max(24, y - 5).toFixed(1)}" text-anchor="middle" font-size="9.5" font-weight="700" fill="#9D7120">${val}</text>` : ''}
            <text x="${(x + barW / 2).toFixed(1)}" y="${h - 8}" text-anchor="middle" font-size="10" fill="#6C7D76">D${i + 1}</text>
          `;
        }).join('')}
        <line x1="${padL}" y1="${adsY.toFixed(1)}" x2="${w - padR}" y2="${adsY.toFixed(1)}" stroke="#D9A74A" stroke-width="2" stroke-dasharray="5 3"/>
      </svg>
    `;
  }

  // =========================================================================
  // 13. VIEW 7: REORDER CENTRE
  // =========================================================================

  // =========================================================================
  // 13. VIEW 5: STOCK REPLENISHMENT (REORDER QUEUE & SMART STOCK TRANSFERS)
  // =========================================================================

  function renderReplenishment() {
    const container = document.getElementById('view-replenishment');
    const store = activeStore();
    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const isTransfersTab = appState.replenishmentTab === 'transfers';
    const queue = generateUrgencyQueue();
    const urgentCount = queue.filter(q => q.urgency === 'CRITICAL' || q.urgency === 'WARNING').length;
    const urgentTotalUnits = queue.reduce((s, q) => s + q.suggestedQty, 0);
    const recs = generateTransferRecommendations();

    let actionsHtml = '';
    let bodyHtml = '';

    if (!isTransfersTab) {
      const filtered = queue.filter(q => {
        if (appState.reorderFilter === 'CRITICAL') return q.urgency === 'CRITICAL';
        if (appState.reorderFilter === 'NEEDS') return q.suggestedQty > 0;
        if (appState.reorderFilter === 'SAFE') return q.urgency === 'SAFE';
        return true;
      });

      const rows = filtered.map((q, idx) => `
        <tr>
          <td class="tabular"><strong>#${idx + 1}</strong></td>
          <td>
            <div class="prod-cell">
              <div class="prod-thumb">${productThumbSvg(q.product)}</div>
              <div>
                <div class="prod-title">${esc(q.product.name)}</div>
                <div class="prod-meta">${esc(q.businessName)} · ${esc(q.outletName)} (${esc(q.outletCode)})</div>
              </div>
            </div>
          </td>
          <td>${statusPillHtml(q.urgency)}</td>
          <td class="tabular">${q.currentStock} ${esc(q.product.unit)}</td>
          <td class="tabular">${q.rop.toFixed(1)}</td>
          <td class="tabular">${q.daysLeft >= 999 ? '∞' : q.daysLeft + 'd'}</td>
          <td style="max-width:290px;font-size:12px;color:var(--ink-secondary);">${esc(q.rationale)}</td>
          <td>
            ${q.suggestedQty > 0
              ? `<div class="row-actions">
                  <button type="button" class="btn btn-primary btn-sm" data-quick-restock="${esc(q.product.id)}" data-suggest="${q.suggestedQty}">Order +${q.suggestedQty}</button>
                 </div>`
              : `<span style="font-size:12px;color:var(--ink-muted);">Buffered</span>`}
          </td>
        </tr>
      `).join('');

      actionsHtml = urgentTotalUnits > 0
        ? `<button type="button" class="btn btn-primary btn-sm" id="btnRestockAllUrgent">Restock All Deficits (+${urgentTotalUnits} units)</button>`
        : '';

      bodyHtml = `
        <div class="panel-card">
          <div class="toolbar">
            <div class="toolbar-left">
              ${['ALL', 'NEEDS', 'CRITICAL', 'SAFE'].map(f => {
                const lbl = f === 'ALL' ? 'All Ranked' : (f === 'NEEDS' ? 'Needs Reorder' : (f === 'CRITICAL' ? 'Critical Only' : 'Safe Buffer'));
                return `<button type="button" class="btn btn-sm ${appState.reorderFilter === f ? 'btn-primary' : 'btn-secondary'}" data-reorder-filter="${f}">${lbl}</button>`;
              }).join('')}
            </div>
            <span class="status-pill neutral tabular">${filtered.length} Product(s)</span>
          </div>

          ${filtered.length === 0
            ? `<div class="empty-state"><h4>No items match this filter</h4><p>Try switching to All Ranked to view the complete queue.</p></div>`
            : `<div class="table-wrap"><table class="data-table">
                <thead><tr><th>Rank</th><th>Product &amp; Outlet</th><th>Urgency</th><th>Stock</th><th>ROP</th><th>Left</th><th>Reason</th><th>Restock</th></tr></thead>
                <tbody>${rows}</tbody>
              </table></div>`}
        </div>
      `;
    } else {
      if (appState.selectedTransferIndex >= recs.length) appState.selectedTransferIndex = 0;
      const featured = recs[appState.selectedTransferIndex] || null;
      const multiOutletBusinesses = store.businesses.filter(
        b => store.outlets.filter(o => o.businessId === b.businessId).length >= 2
      );

      bodyHtml = `
        <div class="bento-grid">
          <div class="bento-card span-12">
            <div class="panel-head">
              <div>
                <h3>Source-to-Destination Transfer Preview</h3>
                <p class="panel-sub">${featured ? esc(featured.reason) : 'No surplus-to-deficit matches active in current scope.'}</p>
              </div>
              ${recs.length > 0 ? `<span class="status-pill safe">${recs.length} Transfer Match(es)</span>` : ''}
            </div>
            ${featured ? buildFeaturedTransferSvg(featured) : `<div class="empty-state"><h4>All Multi-Outlet Items Balanced</h4><p>Use the manual transfer form below to move matching items between outlets.</p></div>`}
          </div>

          <div class="bento-card span-7">
            <div class="panel-head">
              <div>
                <h3>Recommended Stock Transfers</h3>
                <p class="panel-sub">Click a route to preview or transfer right away</p>
              </div>
            </div>
            <div style="display:flex;flex-direction:column;gap:12px;">
              ${recs.length === 0
                ? `<p style="font-size:13px;color:var(--ink-muted);">No urgent transfer recommendations right now.</p>`
                : recs.map((r, i) => `
                  <div class="transfer-rec-card" style="${i === appState.selectedTransferIndex ? 'border-color:var(--forest);' : ''}">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
                      <div>
                        <span class="status-pill neutral">${esc(r.business.name)}</span>
                        <strong style="margin-left:8px;font-size:14.5px;">${esc(r.destProduct.name)} (${esc(r.destProduct.sku)})</strong>
                      </div>
                      <strong class="tabular" style="color:var(--forest);font-size:14px;">Transfer +${r.recommendedQty} ${esc(r.destProduct.unit)}</strong>
                    </div>
                    <div class="transfer-route-viz">
                      <div class="route-endpoint">
                        <span style="font-size:11px;font-weight:700;color:var(--safe-text);">SOURCE (+${r.srcExcess} excess)</span>
                        <strong>${esc(r.sourceOutlet.name)}</strong>
                        <span class="tabular" style="font-size:12px;color:var(--ink-secondary);">${r.sourceProduct.stock} &rarr; ${r.sourceProduct.stock - r.recommendedQty} ${esc(r.sourceProduct.unit)} (${r.srcDaysBefore}d &rarr; ${r.srcDaysAfter}d)</span>
                      </div>
                      <div class="route-conduit">
                        <span style="font-size:11px;font-weight:700;color:var(--forest);">+${r.recommendedQty} ${esc(r.destProduct.unit)}</span>
                        <svg width="100" height="16" viewBox="0 0 100 16" aria-hidden="true">
                          <line x1="2" y1="8" x2="90" y2="8" stroke="#C9AA75" stroke-width="2.4" stroke-dasharray="5 4" class="eco-flow-line"/>
                          <polygon points="88,3 98,8 88,13" fill="#29483D"/>
                        </svg>
                      </div>
                      <div class="route-endpoint dest">
                        <span style="font-size:11px;font-weight:700;color:var(--crit-text);">DESTINATION (Needs ${r.destNeeded})</span>
                        <strong>${esc(r.destOutlet.name)}</strong>
                        <span class="tabular" style="font-size:12px;color:var(--ink-secondary);">${r.destProduct.stock} &rarr; ${r.destProduct.stock + r.recommendedQty} ${esc(r.destProduct.unit)} (${r.destDaysBefore}d &rarr; ${r.destDaysAfter}d)</span>
                      </div>
                    </div>
                    <div style="display:flex;gap:8px;justify-content:flex-end;">
                      <button type="button" class="btn btn-secondary btn-sm" data-preview-transfer="${i}">Visualize</button>
                      <button type="button" class="btn btn-primary btn-sm" data-exec-transfer-src="${esc(r.sourceProduct.id)}" data-exec-transfer-dst="${esc(r.destProduct.id)}" data-exec-transfer-qty="${r.recommendedQty}">Execute Transfer</button>
                    </div>
                  </div>
                `).join('')}
            </div>
          </div>

          <div class="bento-card span-5" style="display:flex;flex-direction:column;gap:18px;">
            <div>
              <div class="panel-head">
                <div>
                  <h3>Custom Inter-Outlet Transfer</h3>
                  <p class="panel-sub">Checks matching SKU, unit &amp; sender safety buffer</p>
                </div>
              </div>
              ${multiOutletBusinesses.length === 0
                ? `<p style="font-size:13px;color:var(--ink-muted);">Create at least 2 outlets under one business with shared items to enable transfers.</p>`
                : buildCustomTransferForm(multiOutletBusinesses)}
            </div>

            <div>
              <h4 style="font-size:14px;font-weight:700;margin-bottom:8px;">Transfer History (${store.transfers.length})</h4>
              ${store.transfers.length === 0
                ? `<p style="font-size:12.5px;color:var(--ink-muted);">No transfers executed in this session yet.</p>`
                : `<div style="display:flex;flex-direction:column;gap:8px;max-height:260px;overflow-y:auto;">
                    ${store.transfers.map(tr => `
                      <div style="padding:10px 12px;border:1px solid var(--border);border-radius:var(--radius-xs);background:var(--ivory);font-size:12px;">
                        <strong>${esc(tr.sourceOutletCode)} &rarr; ${esc(tr.destOutletCode)} · +${tr.quantity} ${esc(tr.unit)} ${esc(tr.productName)}</strong>
                        <div style="color:var(--ink-muted);margin-top:2px;">Source: ${tr.srcBefore}&rarr;${tr.srcAfter} · Dest: ${tr.dstBefore}&rarr;${tr.dstAfter} · ${esc(tr.timestamp)}</div>
                      </div>
                    `).join('')}
                  </div>`}
            </div>
          </div>
        </div>
      `;
    }

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Urgency Ranking &amp; Rebalancing</span>
          <h2 id="hReplenishment">Stock Replenishment</h2>
          <p>${isTransfersTab
            ? 'Move excess inventory between outlets of the same business before buying more from suppliers.'
            : 'Priority-ranked purchase suggestions sorting Critical (&le;2d), Warning (3–5d), and Safe items.'}</p>
        </div>
        <div class="view-head-actions">${actionsHtml}</div>
      </div>

      <div class="page-tabs" role="tablist" aria-label="Stock Replenishment sections">
        <button type="button" role="tab" aria-selected="${!isTransfersTab}" class="page-tab-btn ${!isTransfersTab ? 'active' : ''}" data-subtab-group="replenishment" data-subtab="reorder">
          <span>Reorder Queue</span>
          <span class="tab-count-pill ${urgentCount > 0 ? 'urgent' : ''}">${urgentCount}</span>
        </button>
        <button type="button" role="tab" aria-selected="${isTransfersTab}" class="page-tab-btn ${isTransfersTab ? 'active' : ''}" data-subtab-group="replenishment" data-subtab="transfers">
          <span>Smart Stock Transfers</span>
          <span class="tab-count-pill">${recs.length}</span>
        </button>
      </div>

      ${bodyHtml}
    `;
  }

  function renderReorder() {
    appState.replenishmentTab = 'reorder';
    renderReplenishment();
  }

  function renderTransfers() {
    appState.replenishmentTab = 'transfers';
    renderReplenishment();
  }

  function buildFeaturedTransferSvg(r) {
    const srcAfter = r.sourceProduct.stock - r.recommendedQty;
    const dstAfter = r.destProduct.stock + r.recommendedQty;
    return `
      <svg class="chart-svg" viewBox="0 0 820 170" role="img" aria-label="Animated transfer path from ${esc(r.sourceOutlet.name)} to ${esc(r.destOutlet.name)}">
        <rect width="820" height="170" rx="14" fill="#F5F3EC" stroke="rgba(41,72,61,0.14)"/>
        <!-- Source Node -->
        <rect x="24" y="24" width="236" height="122" rx="12" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <text x="40" y="48" font-size="10.5" font-weight="700" fill="#225C43">SOURCE OUTLET · SURPLUS</text>
        <text x="40" y="70" font-family="Manrope,sans-serif" font-size="16" font-weight="800" fill="#1D342C">${esc(r.sourceOutlet.name)}</text>
        <text x="40" y="92" font-size="12" fill="#485952">Before: ${r.sourceProduct.stock} ${esc(r.sourceProduct.unit)} (${r.srcDaysBefore}d)</text>
        <text x="40" y="112" font-size="12.5" font-weight="700" fill="#29483D">After: ${srcAfter} ${esc(r.sourceProduct.unit)} (${r.srcDaysAfter}d)</text>
        <text x="40" y="132" font-size="10.5" fill="#6C7D76">Retains ROP Floor: ${r.srcSafeFloor}</text>

        <!-- Conduit & Animated Package -->
        <path d="M 260 85 L 560 85" stroke="#DDE6DB" stroke-width="10" stroke-linecap="round"/>
        <path d="M 260 85 L 560 85" stroke="#C9AA75" stroke-width="3" stroke-dasharray="8 8" class="eco-flow-line"/>
        <rect x="-14" y="-10" width="28" height="20" rx="4" fill="#29483D" stroke="#C9AA75" stroke-width="1.6">
          <animateMotion dur="2.8s" repeatCount="indefinite" path="M 272 85 L 548 85"/>
        </rect>
        <rect x="330" y="34" width="160" height="32" rx="16" fill="#29483D"/>
        <text x="410" y="54" text-anchor="middle" font-family="Manrope,sans-serif" font-size="12" font-weight="800" fill="#FAF9F5">+${r.recommendedQty} ${esc(r.destProduct.unit)} · ${esc(r.destProduct.sku)}</text>

        <!-- Destination Node -->
        <rect x="560" y="24" width="236" height="122" rx="12" fill="#FAF9F5" stroke="#A8382B" stroke-width="1.5"/>
        <text x="576" y="48" font-size="10.5" font-weight="700" fill="#A8382B">DESTINATION · RESCUED</text>
        <text x="576" y="70" font-family="Manrope,sans-serif" font-size="16" font-weight="800" fill="#1D342C">${esc(r.destOutlet.name)}</text>
        <text x="576" y="92" font-size="12" fill="#485952">Before: ${r.destProduct.stock} ${esc(r.destProduct.unit)} (${r.destDaysBefore}d)</text>
        <text x="576" y="112" font-size="12.5" font-weight="700" fill="#225C43">After: ${dstAfter} ${esc(r.destProduct.unit)} (${r.destDaysAfter}d)</text>
        <text x="576" y="132" font-size="10.5" fill="#6C7D76">Total Stock Conserved: ${r.sourceProduct.stock + r.destProduct.stock}</text>
      </svg>
    `;
  }

  function buildCustomTransferForm(multiBusinesses) {
    const store = activeStore();
    const pairs = [];
    for (const biz of multiBusinesses) {
      const outs = store.outlets.filter(o => o.businessId === biz.businessId);
      const prods = store.products.filter(p => outs.some(o => o.outletCode === p.outletCode));
      const bySku = {};
      for (const p of prods) {
        bySku[p.sku] = bySku[p.sku] || [];
        bySku[p.sku].push(p);
      }
      for (const sku of Object.keys(bySku)) {
        if (bySku[sku].length >= 2) {
          for (const src of bySku[sku]) {
            for (const dst of bySku[sku]) {
              if (src.id !== dst.id) {
                pairs.push({ src, dst, biz });
              }
            }
          }
        }
      }
    }
    if (pairs.length === 0) {
      return `<p style="font-size:13px;color:var(--ink-muted);">No matching SKUs appear across two outlets of the same business yet.</p>`;
    }
    return `
      <form id="customTransferForm" style="display:flex;flex-direction:column;gap:12px;">
        <div class="field">
          <label for="customTransferPair">Source &rarr; Destination SKU Pair</label>
          <select id="customTransferPair" class="select">
            ${pairs.map(pr => `<option value="${esc(pr.src.id)}|${esc(pr.dst.id)}">${esc(pr.src.sku)}: ${esc(pr.src.outletCode)} (${pr.src.stock}) &rarr; ${esc(pr.dst.outletCode)} (${pr.dst.stock})</option>`).join('')}
          </select>
        </div>
        <div class="field">
          <label for="customTransferQty">Quantity</label>
          <input type="number" id="customTransferQty" class="input" min="1" value="10" required>
        </div>
        <div class="field">
          <label for="customTransferNote">Transfer Reason</label>
          <input type="text" id="customTransferNote" class="input" placeholder="Weekend rebalance">
        </div>
        <button type="submit" class="btn btn-primary">Execute Custom Transfer</button>
      </form>
    `;
  }

  // =========================================================================
  // 15. VIEW 9: REPORTS & ANALYTICS (WITH CSV EXPORT)
  // =========================================================================

  function buildBusinessRevenueBarSvg(outs, store) {
    if (!outs.length) return `<div class="empty-state"><p>No outlets to plot yet.</p></div>`;
    const rows = outs.map(o => {
      const biz = store.businesses.find(b => b.businessId === o.businessId);
      const theme = getBusinessTheme(biz ? biz.businessType : 'Custom');
      const ps = store.products.filter(p => p.outletCode === o.outletCode);
      const units = ps.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0), 0);
      const rev = ps.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0) * p.price, 0);
      return {
        label: o.name.length > 22 ? o.name.slice(0, 21) + '…' : o.name,
        code: o.outletCode,
        bizName: biz ? biz.businessType : 'Custom',
        color: theme.primary,
        units,
        rev
      };
    });
    const maxRev = Math.max(1000, ...rows.map(r => r.rev));
    const w = 720, rowH = 34, padL = 166, padR = 128, padT = 10;
    const h = padT + rows.length * rowH + 14;
    const plotW = w - padL - padR;

    return `
      <svg class="chart-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="14-day outlet sales revenue comparison chart">
        ${rows.map((r, idx) => {
          const y = padT + idx * rowH + 6;
          const barW = Math.max(6, (r.rev / maxRev) * plotW);
          return `
            <text x="${padL - 10}" y="${y + 14}" text-anchor="end" font-size="11.5" font-weight="600" fill="#1A2420">${esc(r.label)}</text>
            <rect x="${padL}" y="${y + 2}" width="${plotW}" height="16" rx="5" fill="rgba(41,72,61,0.06)"/>
            <rect x="${padL}" y="${y + 2}" width="${barW.toFixed(1)}" height="16" rx="5" fill="${r.color}">
              <title>${esc(r.label)} (${esc(r.bizName)}): ${formatINR(r.rev)} across ${r.units} units</title>
            </rect>
            <text x="${padL + plotW + 10}" y="${y + 14}" font-size="11" font-weight="700" fill="#485952">${formatINR(r.rev)} · ${r.units}u</text>
          `;
        }).join('')}
      </svg>
    `;
  }

  function renderReports() {
    const container = document.getElementById('view-reports');
    const store = activeStore();
    if (store.businesses.length === 0) {
      container.innerHTML = renderEmptyCustomState();
      return;
    }

    const outs = getScopedOutlets();
    const prods = getScopedProducts();

    const matrixRows = outs.map(o => {
      const biz = store.businesses.find(b => b.businessId === o.businessId);
      const ps = store.products.filter(p => p.outletCode === o.outletCode);
      const stock = ps.reduce((s, p) => s + p.stock, 0);
      const sold14 = ps.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0), 0);
      const rev14 = ps.reduce((s, p) => s + p.history.reduce((a, b) => a + b, 0) * p.price, 0);
      return `
        <tr>
          <td><strong>${esc(o.name)}</strong><div class="prod-meta">${esc(o.outletCode)} · ${esc(o.location)}</div></td>
          <td>${esc(biz ? biz.name : '')}</td>
          <td class="tabular">${ps.length}</td>
          <td class="tabular">${stock}</td>
          <td class="tabular">${sold14}</td>
          <td class="tabular">${formatINR(rev14)}</td>
          <td>${statusPillHtml(getOutletHealth(o.outletCode))}</td>
        </tr>
      `;
    }).join('');

    const topSellers = [...prods]
      .sort((a, b) => b.history.reduce((x, y) => x + y, 0) - a.history.reduce((x, y) => x + y, 0))
      .slice(0, 8);

    const deadSlow = prods.filter(p => calculateAverageDailySales(p) <= 0.2 || p.history.reduce((x, y) => x + y, 0) === 0);

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Business &amp; Outlet Summary</span>
          <h2 id="hReports">Reports &amp; Analytics</h2>
          <p>Outlet performance tables, top sellers, slow-moving items, and instant CSV exports.</p>
        </div>
        <div class="view-head-actions">
          <button type="button" class="btn btn-secondary btn-sm" id="btnExportInventoryCsv">
            <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-download"/></svg>
            <span>Export Inventory CSV</span>
          </button>
          <button type="button" class="btn btn-primary btn-sm" id="btnExportReorderCsv">
            <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-download"/></svg>
            <span>Export Reorder CSV</span>
          </button>
        </div>
      </div>

      <div class="bento-grid">
        <div class="bento-card span-12">
          <div class="panel-head">
            <div>
              <h3>14-Day Sales Revenue by Outlet</h3>
              <p class="panel-sub">Color-coded by business type across all outlets in the current view</p>
            </div>
            <span class="status-pill neutral">Visual Summary</span>
          </div>
          <div>${buildBusinessRevenueBarSvg(outs, store)}</div>
        </div>

        <div class="bento-card span-12">
          <div class="panel-head">
            <div>
              <h3>Outlet Performance Summary</h3>
              <p class="panel-sub">Total stock, 14-day sales volume, estimated revenue, and health per outlet</p>
            </div>
          </div>
          <div class="table-wrap">
            <table class="data-table">
              <thead><tr><th>Outlet</th><th>Business</th><th>SKUs</th><th>Stock Units</th><th>14d Sold</th><th>14d Est. Revenue</th><th>Health</th></tr></thead>
              <tbody>${matrixRows}</tbody>
            </table>
          </div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div><h3>Top Selling SKUs (14-Day Volume)</h3></div>
          </div>
          <div class="table-wrap">
            <table class="data-table">
              <thead><tr><th>Product</th><th>Outlet</th><th>14d Units</th><th>ADS</th></tr></thead>
              <tbody>
                ${topSellers.map(p => `
                  <tr>
                    <td><strong>${esc(p.name)}</strong></td>
                    <td class="nowrap"><span class="status-pill neutral">${esc(p.outletCode)}</span></td>
                    <td class="tabular nowrap">${p.history.reduce((a, b) => a + b, 0)}</td>
                    <td class="tabular nowrap">${calculateAverageDailySales(p).toFixed(1)}/d</td>
                  </tr>
                `).join('')}
              </tbody>
            </table>
          </div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div><h3>Dead Stock &amp; Zero-Demand Watchlist</h3><p class="panel-sub">Items with &le; 0.2 ADS or awaiting initial sales history</p></div>
          </div>
          ${deadSlow.length === 0
            ? `<div class="empty-state"><p>No dead stock detected in this scope.</p></div>`
            : `<div class="table-wrap">
                <table class="data-table">
                  <thead><tr><th>Product</th><th>Outlet</th><th>Stock Held</th><th>Tied Value</th></tr></thead>
                  <tbody>
                    ${deadSlow.map(p => `
                      <tr>
                        <td><strong>${esc(p.name)}</strong></td>
                        <td class="nowrap"><span class="status-pill neutral">${esc(p.outletCode)}</span></td>
                        <td class="tabular nowrap">${p.stock} ${esc(p.unit)}</td>
                        <td class="tabular nowrap">${formatINR(p.stock * p.price)}</td>
                      </tr>
                    `).join('')}
                  </tbody>
                </table>
              </div>`}
        </div>
      </div>
    `;
  }

  function downloadCsv(filename, headers, rows) {
    const escapeCell = v => `"${String(v ?? '').replace(/"/g, '""')}"`;
    const csv = [headers.map(escapeCell).join(','), ...rows.map(r => r.map(escapeCell).join(','))].join('\r\n');
    const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
    showToast(`Downloaded ${filename}`, 'success');
  }

  // =========================================================================
  // 16. VIEW 10: SETTINGS
  // =========================================================================

  function renderSettings() {
    const container = document.getElementById('view-settings');
    const store = activeStore();
    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Preferences &amp; Backup</span>
          <h2 id="hSettings">Settings</h2>
          <p>Manage saved datasets, spacing, sound notifications, and backups.</p>
        </div>
      </div>

      <div class="bento-grid">
        <div class="bento-card span-6" style="display:flex;flex-direction:column;gap:16px;">
          <h3>Dataset &amp; Interface Preferences</h3>
          <div class="field">
            <label>Active Dataset Store</label>
            <div style="display:flex;gap:8px;">
              <button type="button" class="btn btn-sm ${appState.datasetMode === 'demo' ? 'btn-primary' : 'btn-secondary'}" data-switch-dataset="demo">Live Demo Data</button>
              <button type="button" class="btn btn-sm ${appState.datasetMode === 'custom' ? 'btn-primary' : 'btn-secondary'}" data-switch-dataset="custom">My Businesses (${stores.custom.businesses.length})</button>
            </div>
            <span class="field-hint">Demo and user-created businesses are stored in separate browser keys.</span>
          </div>

          <label style="display:flex;align-items:center;gap:10px;cursor:pointer;">
            <input type="checkbox" id="chkSettingSound" ${prefs.soundEnabled ? 'checked' : ''}>
            <span>Enable subtle audio chimes on sales, restocks &amp; transfers</span>
          </label>

          <label style="display:flex;align-items:center;gap:10px;cursor:pointer;">
            <input type="checkbox" id="chkSettingCompact" ${prefs.compactDensity ? 'checked' : ''}>
            <span>Compact card &amp; table spacing</span>
          </label>

          <div style="display:flex;gap:10px;flex-wrap:wrap;padding-top:8px;border-top:1px solid var(--border);">
            <button type="button" class="btn btn-secondary btn-sm" id="btnExportJson">Export JSON Backup</button>
            <button type="button" class="btn btn-danger btn-sm" id="btnResetActiveDataset">
              ${appState.datasetMode === 'demo' ? 'Reset Live Demo to Factory Seed' : 'Clear My Businesses Store'}
            </button>
          </div>
        </div>

        <div class="bento-card span-6" style="display:flex;flex-direction:column;gap:12px;">
          <h3>Browser Demo &amp; Java Desktop App</h3>
          <p style="font-size:13.5px;color:var(--ink-secondary);line-height:1.6;">
            This browser version runs locally using your browser's saved storage so you can test multi-business onboarding, forecasting, and stock transfers without setup.
          </p>
          <div style="background:var(--ivory);border:1px solid var(--border);border-radius:var(--radius-sm);padding:14px;font-size:12.5px;display:flex;flex-direction:column;gap:6px;">
            <strong>Local Java Desktop &amp; MySQL App</strong>
            <span><code>run.bat</code> &rarr; Launches the desktop interface</span>
            <span><code>run.bat --console</code> &rarr; Launches the terminal menu</span>
            <span><code>java -cp bin com.mall.util.SelfCheck</code> &rarr; Runs 14 verification checks</span>
            <span><code>schema.sql</code> &rarr; Optional MySQL database schema</span>
          </div>
          <div style="font-size:12px;color:var(--ink-muted);">
            Current Store Snapshot: ${store.businesses.length} business(es), ${store.outlets.length} outlet(s), ${store.products.length} SKU(s), Day ${store.currentDay}.
          </div>
        </div>
      </div>
    `;
  }

  function renderEmptyCustomState() {
    return `
      <div class="empty-state" style="margin-top:24px;">
        ${businessIllustrationSvg('Custom')}
        <h4>Your Custom Business Workspace is Empty</h4>
        <p>You are currently viewing <strong>My Businesses</strong> mode, which stays completely separate from the Live Demo. Set up your first business and outlets or switch back to Live Demo anytime.</p>
        <div style="display:flex;gap:10px;flex-wrap:wrap;justify-content:center;margin-top:6px;">
          <button type="button" class="btn btn-primary" data-open-onboarding="true">Set Up My Business</button>
          <button type="button" class="btn btn-secondary" data-switch-dataset="demo">Switch to Live Demo</button>
        </div>
      </div>
    `;
  }

  // =========================================================================
  // 17. MULTI-STEP BUSINESS ONBOARDING WIZARD
  // =========================================================================

  function openOnboardingWizard() {
    appState.onboarding = {
      step: 1,
      businessName: '',
      ownerName: 'Business Owner',
      businessId: '',
      businessType: 'Grocery',
      includeStarterSkus: true,
      outlets: [{ code: 'OUT-1', name: 'Main Flagship', location: 'City Center' }]
    };
    renderOnboardingStep();
    openModal('onboardingModal');
  }

  function renderOnboardingStep() {
    const ob = appState.onboarding;
    const body = document.getElementById('onboardingBody');
    const footer = document.getElementById('onboardingFooter');

    const stepLabels = ['1. Details', '2. Type', '3. Outlets', '4. Launch'];
    const stepperHtml = `
      <div class="wizard-steps">
        ${stepLabels.map((lbl, idx) => {
          const n = idx + 1;
          const cls = n === ob.step ? 'active' : (n < ob.step ? 'done' : '');
          return `<div class="wizard-step-pill ${cls}">${lbl}</div>`;
        }).join('')}
      </div>
    `;

    let contentHtml = '';
    if (ob.step === 1) {
      contentHtml = `
        <div class="field">
          <label for="obBizName">Business Name *</label>
          <input type="text" id="obBizName" class="input" placeholder="e.g., GreenLeaf Organics" value="${esc(ob.businessName)}" required>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
          <div class="field">
            <label for="obOwnerName">Owner / Operations Lead</label>
            <input type="text" id="obOwnerName" class="input" value="${esc(ob.ownerName)}">
          </div>
          <div class="field">
            <label for="obBizId">Business Code (auto-generated if blank)</label>
            <input type="text" id="obBizId" class="input" placeholder="e.g., BIZ-GREEN" value="${esc(ob.businessId)}">
          </div>
        </div>
      `;
    } else if (ob.step === 2) {
      contentHtml = `
        <p style="font-size:13px;color:var(--ink-secondary);">Choose the retail domain that best matches this business:</p>
        <div class="biz-type-grid">
          ${BUSINESS_TYPES.map(bt => {
            const theme = getBusinessTheme(bt.id);
            const selected = ob.businessType === bt.id;
            return `
            <button type="button" class="biz-type-card ${selected ? 'selected' : ''}" data-ob-type="${bt.id}" style="border-top:3px solid ${theme.primary};${selected ? `background:${theme.soft};border-color:${theme.primary};` : ''}">
              ${businessIllustrationSvg(bt.id)}
              <strong>${esc(bt.label)}</strong>
              <span>${esc(bt.desc)}</span>
            </button>
          `;
          }).join('')}
        </div>
      `;
    } else if (ob.step === 3) {
      contentHtml = `
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;">
          <p style="font-size:13px;color:var(--ink-secondary);">Create one or multiple outlets for <strong>${esc(ob.businessName || 'your business')}</strong>:</p>
          <button type="button" class="btn btn-secondary btn-sm" id="btnObAddOutlet">+ Add Outlet</button>
        </div>
        <div style="display:flex;flex-direction:column;gap:10px;" id="obOutletsList">
          ${ob.outlets.map((o, i) => `
            <div class="outlet-draft-row">
              <input type="text" class="input ob-out-code" data-idx="${i}" placeholder="Code (OUT-1)" value="${esc(o.code)}">
              <input type="text" class="input ob-out-name" data-idx="${i}" placeholder="Outlet Name" value="${esc(o.name)}">
              <input type="text" class="input ob-out-loc" data-idx="${i}" placeholder="Location / Sector" value="${esc(o.location)}">
              <button type="button" class="btn btn-ghost btn-icon" data-ob-rem-outlet="${i}" ${ob.outlets.length <= 1 ? 'disabled' : ''} aria-label="Remove outlet">
                <svg class="ico ico-sm"><use href="#ico-trash"/></svg>
              </button>
            </div>
          `).join('')}
        </div>
        <label style="display:flex;align-items:center;gap:8px;font-size:13px;cursor:pointer;margin-top:6px;">
          <input type="checkbox" id="chkObStarter" ${ob.includeStarterSkus ? 'checked' : ''}>
          <span>Seed starter ${esc(ob.businessType)} SKUs with 14-day sample history across outlets</span>
        </label>
      `;
    } else {
      contentHtml = `
        <div style="background:var(--ivory);border:1px solid var(--border);border-radius:var(--radius-md);padding:18px;display:flex;align-items:center;gap:16px;">
          ${businessIllustrationSvg(ob.businessType)}
          <div>
            <span class="status-pill safe">Ready to Launch</span>
            <h4 style="font-size:18px;margin-top:4px;">${esc(ob.businessName)}</h4>
            <p style="font-size:13px;color:var(--ink-secondary);">${esc(ob.businessType)} · ${ob.outlets.length} outlet(s) · Stored in <strong>My Businesses</strong> (Live Demo remains untouched)</p>
          </div>
        </div>
        <div style="font-size:13px;color:var(--ink-secondary);">
          <strong>Outlets to create:</strong> ${ob.outlets.map(o => `${esc(o.name)} (${esc(o.code)})`).join(', ')}
        </div>
      `;
    }

    body.innerHTML = stepperHtml + contentHtml;

    footer.innerHTML = `
      <div>
        ${ob.step > 1 ? `<button type="button" class="btn btn-secondary" id="btnObPrev">Back</button>` : `<span class="field-hint">No login required</span>`}
      </div>
      <div style="display:flex;gap:8px;">
        <button type="button" class="btn btn-ghost" data-close-modal="onboardingModal">Cancel</button>
        ${ob.step < 4
          ? `<button type="button" class="btn btn-primary" id="btnObNext">Continue</button>`
          : `<button type="button" class="btn btn-primary" id="btnObFinish">Create Business &amp; Open Workspace</button>`}
      </div>
    `;
  }

  function syncOnboardingInputs() {
    const ob = appState.onboarding;
    if (ob.step === 1) {
      const n = document.getElementById('obBizName');
      const ow = document.getElementById('obOwnerName');
      const id = document.getElementById('obBizId');
      if (n) ob.businessName = n.value.trim();
      if (ow) ob.ownerName = ow.value.trim() || 'Business Owner';
      if (id) ob.businessId = id.value.trim().toUpperCase();
    } else if (ob.step === 3) {
      document.querySelectorAll('.ob-out-code').forEach(el => { ob.outlets[el.dataset.idx].code = el.value.trim().toUpperCase(); });
      document.querySelectorAll('.ob-out-name').forEach(el => { ob.outlets[el.dataset.idx].name = el.value.trim(); });
      document.querySelectorAll('.ob-out-loc').forEach(el => { ob.outlets[el.dataset.idx].location = el.value.trim(); });
      const chk = document.getElementById('chkObStarter');
      if (chk) ob.includeStarterSkus = chk.checked;
    }
  }

  function finishOnboarding() {
    const ob = appState.onboarding;
    const store = stores.custom;
    const rawId = ob.businessId || ('BIZ-' + ob.businessName.replace(/[^A-Za-z0-9]/g, '').slice(0, 6).toUpperCase() + Math.floor(10 + Math.random() * 89));
    const bizId = store.businesses.some(b => b.businessId === rawId) ? rawId + '-' + Math.floor(Math.random() * 99) : rawId;

    store.businesses.push({
      businessId: bizId,
      name: ob.businessName,
      businessType: ob.businessType,
      ownerName: ob.ownerName || 'Business Owner'
    });

    const createdCodes = [];
    ob.outlets.forEach((o, idx) => {
      let code = (o.code || `${bizId.slice(0, 3)}-${idx + 1}`).toUpperCase();
      while (store.outlets.some(ex => ex.outletCode === code)) {
        code = `${code}-${Math.floor(10 + Math.random() * 89)}`;
      }
      store.outlets.push({
        outletCode: code,
        businessId: bizId,
        name: o.name || `${ob.businessName} Branch ${idx + 1}`,
        location: o.location || 'Main District'
      });
      createdCodes.push(code);
    });

    if (ob.includeStarterSkus && createdCodes.length > 0) {
      seedStarterSkusForBusiness(store, ob.businessType, createdCodes);
    }

    appState.datasetMode = 'custom';
    appState.selectedBusinessId = bizId;
    appState.selectedOutletCode = 'ALL';
    persistPrefs();
    persistActiveStore();
    closeModal('onboardingModal');
    showToast(`${ob.businessName} created with ${createdCodes.length} outlet(s)!`, 'success');
    enterWorkspace('overview', bizId, 'ALL');
  }

  function seedStarterSkusForBusiness(store, type, outletCodes) {
    const templates = {
      Grocery: [
        { sku: 'MILK-1L', name: 'Organic Farm Milk 1L', cat: 'Dairy', unit: 'pack', pt: 'PERISHABLE', price: 80, hist: [12, 14, 13, 15, 16, 15, 17, 16, 18, 17, 19, 18, 20, 21] },
        { sku: 'GRAIN-5K', name: 'Wholegrain Basmati 5kg', cat: 'Staples', unit: 'bag', pt: 'NON_PERISHABLE', price: 520, hist: [4, 5, 4, 5, 6, 5, 6, 5, 6, 7, 6, 6, 7, 6] }
      ],
      Clothing: [
        { sku: 'TEE-ORG', name: 'Combed Cotton Crew Tee', cat: 'Essentials', unit: 'pcs', pt: 'NON_PERISHABLE', price: 799, hist: [6, 7, 8, 7, 9, 8, 10, 9, 10, 11, 10, 12, 11, 12] },
        { sku: 'SHIRT-LN', name: 'Tailored Linen Shirt', cat: 'Outerwear', unit: 'pcs', pt: 'NON_PERISHABLE', price: 1899, hist: [4, 5, 4, 6, 5, 6, 7, 6, 7, 8, 7, 8, 9, 8] }
      ],
      Electronics: [
        { sku: 'AUDIO-X1', name: 'Wireless Studio Earbuds', cat: 'Audio', unit: 'pcs', pt: 'NON_PERISHABLE', price: 2999, hist: [6, 7, 8, 7, 9, 10, 9, 11, 10, 12, 11, 13, 12, 14] },
        { sku: 'HUB-USB', name: 'Aluminum USB-C Dock', cat: 'Accessories', unit: 'pcs', pt: 'NON_PERISHABLE', price: 1499, hist: [3, 4, 3, 4, 5, 4, 5, 4, 5, 6, 5, 5, 6, 5] }
      ],
      Pharmacy: [
        { sku: 'VITD-60', name: 'Vitamin D3 + K2 Softgels', cat: 'Wellness', unit: 'box', pt: 'PERISHABLE', price: 540, hist: [8, 9, 8, 10, 9, 11, 10, 11, 12, 10, 12, 13, 12, 13] },
        { sku: 'THERM-IR', name: 'Digital Infrared Thermometer', cat: 'Devices', unit: 'pcs', pt: 'NON_PERISHABLE', price: 1250, hist: [2, 3, 2, 3, 4, 3, 3, 4, 3, 4, 5, 4, 4, 5] }
      ],
      Bakery: [
        { sku: 'LOAF-SD', name: 'Country Walnut Sourdough', cat: 'Bread', unit: 'loaf', pt: 'PERISHABLE', price: 185, hist: [14, 16, 15, 17, 18, 17, 19, 18, 20, 19, 21, 20, 22, 21] },
        { sku: 'COFF-RST', name: 'Estate Roast Beans 250g', cat: 'Coffee', unit: 'pack', pt: 'NON_PERISHABLE', price: 420, hist: [4, 5, 5, 6, 5, 6, 7, 6, 7, 8, 7, 8, 8, 9] }
      ],
      Cosmetics: [
        { sku: 'SERUM-C', name: 'Botanical Vitamin C Serum', cat: 'Skincare', unit: 'bottle', pt: 'PERISHABLE', price: 890, hist: [6, 7, 7, 8, 9, 8, 10, 9, 11, 10, 11, 12, 11, 12] },
        { sku: 'BALM-SH', name: 'Mineral Satin Lip Tint', cat: 'Essentials', unit: 'pcs', pt: 'NON_PERISHABLE', price: 540, hist: [5, 6, 5, 7, 6, 7, 8, 7, 8, 9, 8, 9, 9, 10] }
      ],
      Stationery: [
        { sku: 'NOTE-A5', name: 'Dotted Brass-Bound Journal', cat: 'Notebooks', unit: 'pcs', pt: 'NON_PERISHABLE', price: 460, hist: [7, 8, 9, 8, 10, 9, 11, 10, 12, 11, 12, 13, 12, 13] },
        { sku: 'PEN-FIN', name: 'Architectural Fineliner Set', cat: 'Writing', unit: 'set', pt: 'NON_PERISHABLE', price: 320, hist: [5, 6, 5, 6, 7, 6, 8, 7, 8, 9, 8, 9, 10, 9] }
      ],
      Furniture: [
        { sku: 'CHAIR-LN', name: 'Oak & Linen Study Chair', cat: 'Seating', unit: 'pcs', pt: 'NON_PERISHABLE', price: 7800, hist: [1, 2, 1, 2, 2, 1, 2, 3, 2, 2, 3, 2, 3, 2] },
        { sku: 'LAMP-BS', name: 'Brushed Brass Desk Lamp', cat: 'Lighting', unit: 'pcs', pt: 'NON_PERISHABLE', price: 2450, hist: [3, 2, 3, 4, 3, 4, 3, 5, 4, 4, 5, 4, 5, 5] }
      ]
    };
    const list = templates[type] || templates.Clothing;
    outletCodes.forEach((code, oIdx) => {
      list.forEach((tpl, pIdx) => {
        const stock = oIdx === 0 && pIdx === 0 ? 18 : 95; // Deliberately make first outlet urgent so user sees live alerts + transfers
        store.products.push({
          id: `${code}-${tpl.sku}`,
          sku: tpl.sku,
          outletCode: code,
          name: tpl.name,
          productType: tpl.pt,
          category: tpl.cat,
          unit: tpl.unit,
          attributeNote: 'Starter Template',
          price: tpl.price,
          stock,
          todaysSales: 0,
          extraParam: tpl.pt === 'PERISHABLE' ? 4 : 12,
          history: [...tpl.hist]
        });
      });
    });
  }

  // =========================================================================
  // 18. CRUD MODALS (OUTLET, PRODUCT, QUICK RESTOCK/SALE)
  // =========================================================================

  function openOutletModal(bizId, editOutletCode = null) {
    const store = activeStore();
    const editing = editOutletCode ? store.outlets.find(o => o.outletCode === editOutletCode) : null;
    document.getElementById('outletModalTitle').textContent = editing ? 'Edit Outlet' : 'Add New Outlet';
    const targetBiz = editing ? editing.businessId : (bizId || store.businesses[0]?.businessId || '');

    document.getElementById('outletModalBody').innerHTML = `
      <input type="hidden" id="omEditCode" value="${esc(editing ? editing.outletCode : '')}">
      <div class="field">
        <label for="omBizSelect">Parent Business</label>
        <select id="omBizSelect" class="select" ${editing ? 'disabled' : ''}>
          ${store.businesses.map(b => `<option value="${esc(b.businessId)}" ${b.businessId === targetBiz ? 'selected' : ''}>${esc(b.name)}</option>`).join('')}
        </select>
      </div>
      <div class="field">
        <label for="omCode">Outlet Code *</label>
        <input type="text" id="omCode" class="input" placeholder="e.g., FM-WEST" value="${esc(editing ? editing.outletCode : '')}" ${editing ? 'disabled' : ''} required>
      </div>
      <div class="field">
        <label for="omName">Outlet Name *</label>
        <input type="text" id="omName" class="input" placeholder="e.g., FreshMart Westside" value="${esc(editing ? editing.name : '')}" required>
      </div>
      <div class="field">
        <label for="omLocation">Location / Address</label>
        <input type="text" id="omLocation" class="input" placeholder="e.g., Sector 21 Market" value="${esc(editing ? editing.location : '')}">
      </div>
    `;
    openModal('outletModal');
  }

  function openProductModal(editId = null) {
    const store = activeStore();
    const editing = editId ? store.products.find(p => p.id === editId) : null;
    const scopedOuts = getScopedOutlets();
    const defaultOut = editing ? editing.outletCode : (appState.selectedOutletCode !== 'ALL' ? appState.selectedOutletCode : (scopedOuts[0]?.outletCode || store.outlets[0]?.outletCode || ''));

    document.getElementById('productModalTitle').textContent = editing ? `Edit ${editing.name}` : 'Add Product SKU';
    document.getElementById('productModalBody').innerHTML = `
      <input type="hidden" id="pmEditId" value="${esc(editing ? editing.id : '')}">
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
        <div class="field">
          <label for="pmOutlet">Outlet *</label>
          <select id="pmOutlet" class="select" ${editing ? 'disabled' : ''}>
            ${store.outlets.map(o => `<option value="${esc(o.outletCode)}" ${o.outletCode === defaultOut ? 'selected' : ''}>${esc(o.name)} (${esc(o.outletCode)})</option>`).join('')}
          </select>
        </div>
        <div class="field">
          <label for="pmSku">Shared SKU Code *</label>
          <input type="text" id="pmSku" class="input" placeholder="e.g., MILK1L" value="${esc(editing ? editing.sku : '')}" required>
        </div>
      </div>
      <div class="field">
        <label for="pmName">Product Name *</label>
        <input type="text" id="pmName" class="input" placeholder="e.g., Farm Fresh A2 Milk" value="${esc(editing ? editing.name : '')}" required>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:12px;">
        <div class="field">
          <label for="pmType">Product Type</label>
          <select id="pmType" class="select">
            <option value="PERISHABLE" ${editing?.productType === 'PERISHABLE' ? 'selected' : ''}>Perishable (2d lead)</option>
            <option value="NON_PERISHABLE" ${!editing || editing.productType === 'NON_PERISHABLE' ? 'selected' : ''}>Non-Perishable (5d lead)</option>
          </select>
        </div>
        <div class="field">
          <label for="pmCategory">Category *</label>
          <input type="text" id="pmCategory" class="input" placeholder="Dairy / Apparel" value="${esc(editing ? editing.category : 'General')}" required>
        </div>
        <div class="field">
          <label for="pmUnit">Unit</label>
          <input type="text" id="pmUnit" class="input" placeholder="pcs / pack / kg" value="${esc(editing ? editing.unit : 'pcs')}" required>
        </div>
      </div>
      <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;">
        <div class="field">
          <label for="pmPrice">Price (INR) *</label>
          <input type="number" id="pmPrice" class="input" min="1" step="0.01" value="${editing ? editing.price : 299}" required>
        </div>
        <div class="field">
          <label for="pmStock">Current Stock *</label>
          <input type="number" id="pmStock" class="input" min="0" value="${editing ? editing.stock : 40}" required>
        </div>
      </div>
      <div class="field">
        <label for="pmNote">Attribute Note (Size / Expiry / Brand)</label>
        <input type="text" id="pmNote" class="input" value="${esc(editing ? editing.attributeNote : '')}">
      </div>
      ${!editing ? `
        <div class="field">
          <label for="pmSeedAvg">Initial Daily Demand Estimate (for 14-day seed, 0 for New Arrival)</label>
          <input type="number" id="pmSeedAvg" class="input" min="0" value="6">
        </div>
      ` : ''}
    `;
    openModal('productModal');
  }

  function openStockActionModal(mode, productId, suggestedQty = 10) {
    const prod = activeStore().products.find(p => p.id === productId);
    if (!prod) return;
    document.getElementById('stockActionTitle').textContent = mode === 'sale' ? `Sell: ${prod.name}` : `Restock: ${prod.name}`;
    document.getElementById('stockActionSubmitBtn').textContent = mode === 'sale' ? 'Confirm Sale' : 'Confirm Restock';
    document.getElementById('stockActionBody').innerHTML = `
      <input type="hidden" id="saMode" value="${mode}">
      <input type="hidden" id="saProdId" value="${esc(prod.id)}">
      <div style="font-size:13px;color:var(--ink-secondary);">
        Outlet: <strong>${esc(prod.outletCode)}</strong> · Current Stock: <strong class="tabular">${prod.stock} ${esc(prod.unit)}</strong>
      </div>
      <div class="field">
        <label for="saQty">Quantity (${esc(prod.unit)})</label>
        <input type="number" id="saQty" class="input" min="1" ${mode === 'sale' ? `max="${Math.max(1, prod.stock)}"` : ''} value="${mode === 'sale' ? 1 : Math.max(1, suggestedQty)}" required>
      </div>
      <div class="field">
        <label for="saNote">Note</label>
        <input type="text" id="saNote" class="input" value="${mode === 'sale' ? 'Quick counter sale' : 'Reorder replenishment'}">
      </div>
    `;
    openModal('stockActionModal');
  }

  // =========================================================================
  // 19. LANDING ECOSYSTEM PARALLAX, REVEAL & EVENT WIRING
  // =========================================================================

  function updateLandingHeroMetrics() {
    const demo = stores.demo;
    document.getElementById('heroBizCount').textContent = `${demo.businesses.length} Businesses`;
    document.getElementById('heroOutletCount').textContent = `${demo.outlets.length} Outlets`;
    document.getElementById('heroSkuCount').textContent = `${demo.products.length} SKUs`;
  }

  function setupLandingInteractions() {
    const stage = document.getElementById('ecosystemStage');
    const parallax = document.getElementById('ecosystemParallax');
    const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    if (stage && parallax && !reduced) {
      stage.addEventListener('mousemove', e => {
        const rect = stage.getBoundingClientRect();
        const nx = (e.clientX - rect.left) / rect.width - 0.5;
        const ny = (e.clientY - rect.top) / rect.height - 0.5;
        parallax.style.transform = `rotateY(${(nx * 4.5).toFixed(2)}deg) rotateX(${(-ny * 3.5).toFixed(2)}deg)`;
      });
      stage.addEventListener('mouseleave', () => {
        parallax.style.transform = 'rotateY(0deg) rotateX(0deg)';
      });
    }

    // Pavilion click / keyboard inspect -> jump straight to that business in Live Demo
    document.querySelectorAll('[data-eco-biz]').forEach(node => {
      const bizId = node.getAttribute('data-eco-biz');
      const activate = () => {
        appState.datasetMode = 'demo';
        persistPrefs();
        enterWorkspace('overview', bizId, 'ALL');
        showToast('Opened Live Demo scoped to selected business.', 'info');
      };
      node.addEventListener('click', activate);
      node.addEventListener('keydown', e => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          activate();
        }
      });
    });

    document.querySelectorAll('[data-eco-jump]').forEach(btn => {
      btn.addEventListener('click', () => {
        appState.datasetMode = 'demo';
        persistPrefs();
        enterWorkspace('overview', btn.dataset.ecoJump, 'ALL');
      });
    });

    // Scroll reveal observer
    const reveals = document.querySelectorAll('.reveal');
    if ('IntersectionObserver' in window) {
      const io = new IntersectionObserver(entries => {
        entries.forEach(ent => {
          if (ent.isIntersecting) {
            ent.target.classList.add('is-visible');
            io.unobserve(ent.target);
          }
        });
      }, { threshold: 0.12 });
      reveals.forEach(el => io.observe(el));
    } else {
      reveals.forEach(el => el.classList.add('is-visible'));
    }
  }

  function renderActiveView() {
    switch (appState.activeView) {
      case 'overview': renderOverview(); break;
      case 'businesses': renderBusinesses(); break;
      case 'inventory': renderInventory(); break;
      case 'predictor': renderPredictor(); break;
      case 'replenishment': renderReplenishment(); break;
      case 'reports': renderReports(); break;
      case 'settings': renderSettings(); break;
      default: renderOverview();
    }
  }

  function bindGlobalEvents() {
    // Landing CTAs
    ['btnNavExploreDemo', 'btnHeroExploreDemo'].forEach(id => {
      document.getElementById(id)?.addEventListener('click', () => {
        appState.datasetMode = 'demo';
        persistPrefs();
        enterWorkspace('overview', 'ALL', 'ALL');
      });
    });
    ['btnNavSetupBusiness', 'btnHeroSetupBusiness', 'btnGlobalAddBusiness'].forEach(id => {
      document.getElementById(id)?.addEventListener('click', openOnboardingWizard);
    });
    ['wsBrandHomeBtn', 'btnBackToLanding'].forEach(id => {
      document.getElementById(id)?.addEventListener('click', returnToLanding);
    });

    // Mobile sidebar
    document.getElementById('btnMobileMenu').addEventListener('click', () => {
      document.getElementById('wsSidebar').classList.add('open');
      document.getElementById('sidebarScrim').classList.add('open');
    });
    document.getElementById('sidebarScrim').addEventListener('click', closeMobileSidebar);

    // Sidebar 10 view switches
    document.querySelectorAll('.ws-nav-btn').forEach(btn => {
      btn.addEventListener('click', () => switchView(btn.dataset.view));
    });

    // Dataset Switcher
    document.getElementById('btnModeDemo').addEventListener('click', () => {
      appState.datasetMode = 'demo';
      appState.selectedBusinessId = 'ALL';
      appState.selectedOutletCode = 'ALL';
      persistPrefs();
      refreshWorkspace();
      showToast('Switched to Live Demo dataset.', 'info');
    });
    document.getElementById('btnModeCustom').addEventListener('click', () => {
      appState.datasetMode = 'custom';
      appState.selectedBusinessId = 'ALL';
      appState.selectedOutletCode = 'ALL';
      persistPrefs();
      refreshWorkspace();
      showToast('Switched to My Businesses workspace.', 'info');
    });

    // Global Business & Outlet Selectors
    document.getElementById('globalBusinessSelect').addEventListener('change', e => {
      appState.selectedBusinessId = e.target.value;
      appState.selectedOutletCode = 'ALL';
      refreshWorkspace();
    });
    document.getElementById('globalOutletSelect').addEventListener('change', e => {
      appState.selectedOutletCode = e.target.value;
      refreshWorkspace();
    });

    document.getElementById('btnGlobalNextDay').addEventListener('click', advanceNextDay);

    // Close modals
    document.addEventListener('click', e => {
      const closeBtn = e.target.closest('[data-close-modal]');
      if (closeBtn) {
        closeModal(closeBtn.dataset.closeModal);
        return;
      }
      if (e.target.classList.contains('modal-backdrop')) {
        e.target.classList.remove('open');
      }
    });

    // Delegated Workspace Clicks
    document.getElementById('mainWorkspace').addEventListener('click', e => {
      const t = e.target.closest('button');
      if (!t) return;

      if (t.dataset.jumpView) return switchView(t.dataset.jumpView);
      if (t.dataset.subtabGroup) {
        const grp = t.dataset.subtabGroup;
        const tab = t.dataset.subtab;
        if (grp === 'businesses') appState.businessesTab = tab;
        if (grp === 'inventory') appState.inventoryTab = tab;
        if (grp === 'replenishment') appState.replenishmentTab = tab;
        return renderActiveView();
      }
      if (t.dataset.openOnboarding) return openOnboardingWizard();
      if (t.dataset.switchDataset) {
        appState.datasetMode = t.dataset.switchDataset;
        appState.selectedBusinessId = 'ALL';
        appState.selectedOutletCode = 'ALL';
        persistPrefs();
        return refreshWorkspace();
      }
      if (t.dataset.scopeBiz) {
        appState.selectedBusinessId = t.dataset.scopeBiz;
        appState.selectedOutletCode = t.dataset.scopeOutlet || 'ALL';
        syncGlobalTopbar();
        return switchView(t.dataset.targetView || 'overview');
      }
      if (t.dataset.addOutletFor) return openOutletModal(t.dataset.addOutletFor);
      if (t.dataset.editOutlet) return openOutletModal(null, t.dataset.editOutlet);
      if (t.dataset.delOutlet) {
        const code = t.dataset.delOutlet;
        return openConfirmDialog('Delete Outlet', `Remove outlet ${code} and all its SKUs?`, () => {
          const store = activeStore();
          store.outlets = store.outlets.filter(o => o.outletCode !== code);
          store.products = store.products.filter(p => p.outletCode !== code);
          persistActiveStore();
          showToast(`Deleted outlet ${code}.`, 'info');
          refreshWorkspace();
        });
      }
      if (t.dataset.delBiz) {
        const bizId = t.dataset.delBiz;
        return openConfirmDialog('Remove Business', `Remove business ${bizId}, its outlets, and its products from this workspace?`, () => {
          const store = activeStore();
          const outCodes = new Set(store.outlets.filter(o => o.businessId === bizId).map(o => o.outletCode));
          store.businesses = store.businesses.filter(b => b.businessId !== bizId);
          store.outlets = store.outlets.filter(o => o.businessId !== bizId);
          store.products = store.products.filter(p => !outCodes.has(p.outletCode));
          persistActiveStore();
          showToast(`Removed business ${bizId}.`, 'info');
          refreshWorkspace();
        });
      }
      if (t.id === 'btnOpenAddProduct') return openProductModal(null);
      if (t.dataset.editProduct) return openProductModal(t.dataset.editProduct);
      if (t.dataset.delProduct) {
        const pid = t.dataset.delProduct;
        return openConfirmDialog('Delete Product', `Delete SKU ${pid}?`, () => {
          const store = activeStore();
          store.products = store.products.filter(p => p.id !== pid);
          persistActiveStore();
          showToast(`Deleted SKU ${pid}.`, 'info');
          refreshWorkspace();
        });
      }
      if (t.dataset.quickSale) return openStockActionModal('sale', t.dataset.quickSale, 1);
      if (t.dataset.quickRestock) return openStockActionModal('restock', t.dataset.quickRestock, parseInt(t.dataset.suggest || '10', 10));
      if (t.dataset.inspectPredict) {
        appState.predictorProductId = t.dataset.inspectPredict;
        return switchView('predictor');
      }
      if (t.id === 'btnSalesUndo') return undoLastSale();
      if (t.id === 'btnSalesCloseDay') return advanceNextDay();
      if (t.dataset.setMult) {
        activeStore().demandMultiplier = parseFloat(t.dataset.setMult);
        persistActiveStore();
        return refreshWorkspace();
      }
      if (t.dataset.reorderFilter) {
        appState.reorderFilter = t.dataset.reorderFilter;
        return renderReorder();
      }
      if (t.id === 'btnRestockAllUrgent') {
        const queue = generateUrgencyQueue().filter(q => q.suggestedQty > 0);
        queue.forEach(q => {
          q.product.stock += q.suggestedQty;
          activeStore().transactions.unshift({
            id: activeStore().txCounter++,
            productId: q.product.id,
            outletCode: q.outletCode,
            sku: q.product.sku,
            name: q.product.name,
            actionType: 'RESTOCK',
            quantity: q.suggestedQty,
            amount: 0,
            note: 'Batch Urgent Reorder',
            timestamp: `Day ${activeStore().currentDay}`
          });
        });
        persistActiveStore();
        playChime(659);
        showToast(`Restocked ${queue.length} urgent SKU(s).`, 'success');
        return refreshWorkspace();
      }
      if (t.dataset.previewTransfer !== undefined) {
        appState.selectedTransferIndex = parseInt(t.dataset.previewTransfer, 10);
        return renderTransfers();
      }
      if (t.dataset.execTransferSrc) {
        return executeStockTransfer(
          t.dataset.execTransferSrc,
          t.dataset.execTransferDst,
          parseInt(t.dataset.execTransferQty, 10),
          'Smart recommendation transfer'
        );
      }
      if (t.id === 'btnExportInventoryCsv') {
        const prods = getScopedProducts();
        return downloadCsv('stockhome_inventory.csv',
          ['ID', 'SKU', 'Outlet', 'Name', 'Type', 'Category', 'Price', 'Stock', 'Unit', 'ADS', 'DaysLeft', 'Urgency'],
          prods.map(p => {
            const ev = evaluateReorder(p);
            return [p.id, p.sku, p.outletCode, p.name, p.productType, p.category, p.price, p.stock, p.unit, ev.ads.toFixed(2), ev.daysLeft, ev.urgency];
          })
        );
      }
      if (t.id === 'btnExportReorderCsv') {
        const q = generateUrgencyQueue();
        return downloadCsv('stockhome_reorder_queue.csv',
          ['Rank', 'Outlet', 'SKU', 'Name', 'Urgency', 'Stock', 'ADS', 'DaysLeft', 'ROP', 'SuggestedOrder', 'Rationale'],
          q.map((item, idx) => [idx + 1, item.outletCode, item.product.sku, item.product.name, item.urgency, item.currentStock, item.ads.toFixed(2), item.daysLeft, item.rop.toFixed(1), item.suggestedQty, item.rationale])
        );
      }
      if (t.id === 'btnExportJson') {
        const blob = new Blob([JSON.stringify(activeStore(), null, 2)], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `stockhome_${appState.datasetMode}_backup.json`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
        return showToast('Exported JSON workspace backup.', 'success');
      }
      if (t.id === 'btnResetActiveDataset') {
        const isDemo = appState.datasetMode === 'demo';
        return openConfirmDialog(
          isDemo ? 'Reset Live Demo' : 'Clear My Businesses',
          isDemo ? 'Restore FreshMart, UrbanWear & TechHub back to Day 1 defaults?' : 'Delete all custom businesses, outlets, and SKUs in My Businesses?',
          () => {
            stores[appState.datasetMode] = isDemo ? createDemoSeed() : createEmptyCustomStore();
            appState.selectedBusinessId = 'ALL';
            appState.selectedOutletCode = 'ALL';
            persistActiveStore();
            showToast(isDemo ? 'Live Demo restored.' : 'Custom workspace cleared.', 'info');
            refreshWorkspace();
          }
        );
      }
    });

    // Delegated Input / Change / Submit inside Workspace
    const ws = document.getElementById('mainWorkspace');
    ws.addEventListener('input', e => {
      if (e.target.id === 'invSearchInput') {
        appState.inventorySearch = e.target.value;
        updateInventoryTableOnly();
      }
      if (e.target.id === 'predictorMultSlider') {
        const m = parseInt(e.target.value, 10) / 100;
        activeStore().demandMultiplier = m;
        persistActiveStore();
        renderPredictor();
        syncGlobalTopbar();
      }
    });

    ws.addEventListener('change', e => {
      if (e.target.id === 'invCategoryFilter') { appState.inventoryCategory = e.target.value; renderInventory(); }
      if (e.target.id === 'invTypeFilter') { appState.inventoryType = e.target.value; renderInventory(); }
      if (e.target.id === 'invUrgencyFilter') { appState.inventoryUrgency = e.target.value; renderInventory(); }
      if (e.target.id === 'invSortSelect') { appState.inventorySort = e.target.value; renderInventory(); }
      if (e.target.id === 'predictorProdSelect') { appState.predictorProductId = e.target.value; renderPredictor(); }
      if (e.target.id === 'chkSettingSound') {
        prefs.soundEnabled = e.target.checked;
        persistPrefs();
      }
      if (e.target.id === 'chkSettingCompact') {
        prefs.compactDensity = e.target.checked;
        document.body.classList.toggle('density-compact', prefs.compactDensity);
        persistPrefs();
      }
    });

    ws.addEventListener('submit', e => {
      if (e.target.id === 'salesRecordForm') {
        e.preventDefault();
        recordSale(
          document.getElementById('saleProdSelect').value,
          document.getElementById('saleQtyInput').value,
          document.getElementById('saleNoteInput').value
        );
      }
      if (e.target.id === 'customTransferForm') {
        e.preventDefault();
        const [src, dst] = document.getElementById('customTransferPair').value.split('|');
        executeStockTransfer(
          src,
          dst,
          document.getElementById('customTransferQty').value,
          document.getElementById('customTransferNote').value
        );
      }
    });

    // Onboarding Modal Events
    const obModal = document.getElementById('onboardingModal');
    obModal.addEventListener('click', e => {
      const typeCard = e.target.closest('[data-ob-type]');
      if (typeCard) {
        appState.onboarding.businessType = typeCard.dataset.obType;
        renderOnboardingStep();
        return;
      }
      if (e.target.closest('#btnObAddOutlet')) {
        syncOnboardingInputs();
        const nextNum = appState.onboarding.outlets.length + 1;
        appState.onboarding.outlets.push({ code: `OUT-${nextNum}`, name: `Branch ${nextNum}`, location: 'District Square' });
        renderOnboardingStep();
        return;
      }
      const remBtn = e.target.closest('[data-ob-rem-outlet]');
      if (remBtn && appState.onboarding.outlets.length > 1) {
        syncOnboardingInputs();
        appState.onboarding.outlets.splice(parseInt(remBtn.dataset.obRemOutlet, 10), 1);
        renderOnboardingStep();
        return;
      }
      if (e.target.closest('#btnObPrev')) {
        syncOnboardingInputs();
        appState.onboarding.step = Math.max(1, appState.onboarding.step - 1);
        renderOnboardingStep();
        return;
      }
      if (e.target.closest('#btnObNext')) {
        syncOnboardingInputs();
        if (appState.onboarding.step === 1 && !appState.onboarding.businessName) {
          showToast('Please enter a business name to continue.', 'error');
          document.getElementById('obBizName')?.focus();
          return;
        }
        if (appState.onboarding.step === 3 && appState.onboarding.outlets.some(o => !o.name)) {
          showToast('Please provide a name for each outlet.', 'error');
          return;
        }
        appState.onboarding.step = Math.min(4, appState.onboarding.step + 1);
        renderOnboardingStep();
        return;
      }
      if (e.target.closest('#btnObFinish')) {
        finishOnboarding();
      }
    });

    // Outlet Form Submit
    document.getElementById('outletForm').addEventListener('submit', e => {
      e.preventDefault();
      const store = activeStore();
      const editCode = document.getElementById('omEditCode').value;
      const name = document.getElementById('omName').value.trim();
      const loc = document.getElementById('omLocation').value.trim() || 'Main Branch';

      if (editCode) {
        const existing = store.outlets.find(o => o.outletCode === editCode);
        if (existing) {
          existing.name = name;
          existing.location = loc;
          showToast(`Updated outlet ${editCode}.`, 'success');
        }
      } else {
        const bizId = document.getElementById('omBizSelect').value;
        const code = document.getElementById('omCode').value.trim().toUpperCase();
        if (!code || store.outlets.some(o => o.outletCode === code)) {
          showToast('Outlet code must be unique and non-empty.', 'error');
          return;
        }
        store.outlets.push({ outletCode: code, businessId: bizId, name, location: loc });
        showToast(`Created outlet ${name} (${code}).`, 'success');
      }
      persistActiveStore();
      closeModal('outletModal');
      refreshWorkspace();
    });

    // Product Form Submit
    document.getElementById('productForm').addEventListener('submit', e => {
      e.preventDefault();
      const store = activeStore();
      const editId = document.getElementById('pmEditId').value;
      const outletCode = document.getElementById('pmOutlet').value;
      const sku = document.getElementById('pmSku').value.trim().toUpperCase();
      const name = document.getElementById('pmName').value.trim();
      const productType = document.getElementById('pmType').value;
      const category = document.getElementById('pmCategory').value.trim();
      const unit = document.getElementById('pmUnit').value.trim() || 'pcs';
      const price = parseFloat(document.getElementById('pmPrice').value);
      const stock = parseInt(document.getElementById('pmStock').value, 10);
      const attributeNote = document.getElementById('pmNote').value.trim();

      if (editId) {
        const p = store.products.find(x => x.id === editId);
        if (p) {
          Object.assign(p, { sku, name, productType, category, unit, price, stock, attributeNote });
          showToast(`Updated ${name}.`, 'success');
        }
      } else {
        let id = `${outletCode}-${sku}`;
        if (store.products.some(x => x.id === id)) {
          id = `${id}-${Math.floor(10 + Math.random() * 89)}`;
        }
        const seedAvg = Math.max(0, parseInt(document.getElementById('pmSeedAvg')?.value || '0', 10));
        const history = seedAvg > 0 ? Array.from({ length: 14 }, (_, i) => Math.max(0, seedAvg + ((i % 3) - 1))) : [];
        store.products.push({
          id, sku, outletCode, name, productType, category, unit, attributeNote,
          price, stock, todaysSales: 0, extraParam: productType === 'PERISHABLE' ? 5 : 12, history
        });
        showToast(`Added ${name} (${id}) to ${outletCode}.`, 'success');
      }
      persistActiveStore();
      closeModal('productModal');
      refreshWorkspace();
    });

    // Quick Stock Action Form
    document.getElementById('stockActionForm').addEventListener('submit', e => {
      e.preventDefault();
      const mode = document.getElementById('saMode').value;
      const pid = document.getElementById('saProdId').value;
      const qty = document.getElementById('saQty').value;
      const note = document.getElementById('saNote').value;
      const ok = mode === 'sale' ? recordSale(pid, qty, note) : restockProduct(pid, qty, note);
      if (ok) closeModal('stockActionModal');
    });

    // Escape closes open modals
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape') {
        document.querySelectorAll('.modal-backdrop.open').forEach(m => m.classList.remove('open'));
        closeMobileSidebar();
      }
    });
  }

  // =========================================================================
  // 20. INITIALIZATION
  // =========================================================================

  function init() {
    if (prefs.compactDensity) document.body.classList.add('density-compact');
    updateLandingHeroMetrics();
    setupLandingInteractions();
    bindGlobalEvents();
    syncGlobalTopbar();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
