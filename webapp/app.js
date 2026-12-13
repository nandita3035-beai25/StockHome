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
    { id: 'Grocery', label: 'Grocery & Fresh', desc: 'Dairy, produce, bakery & pantry staples', defaultUnit: 'pack' },
    { id: 'Clothing', label: 'Clothing & Apparel', desc: 'Garments, seasonal knitwear & accessories', defaultUnit: 'pcs' },
    { id: 'Electronics', label: 'Electronics & Tech', desc: 'Audio, wearables, keyboards & devices', defaultUnit: 'pcs' },
    { id: 'Pharmacy', label: 'Pharmacy & Wellness', desc: 'OTC packs, supplements & medical care', defaultUnit: 'box' },
    { id: 'Bakery', label: 'Artisan Bakery', desc: 'Daily loaves, pastries & specialty coffee', defaultUnit: 'loaf' },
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

  function businessIllustrationSvg(type) {
    const t = (type || 'Custom').toLowerCase();
    if (t.includes('groc')) {
      return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
        <polygon points="8,24 32,10 56,24 32,38" fill="#DDE6DB" stroke="#29483D" stroke-width="1.5"/>
        <polygon points="14,22 32,12 50,22 32,32" fill="#29483D"/>
        <rect x="20" y="25" width="9" height="12" rx="1.5" fill="#829D89"/>
        <rect x="33" y="27" width="11" height="10" rx="1.5" fill="#C9AA75"/>
      </svg>`;
    }
    if (t.includes('cloth') || t.includes('fash') || t.includes('apparel')) {
      return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
        <rect x="10" y="14" width="44" height="28" rx="6" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <path d="M10 18H54" stroke="#29483D" stroke-width="4"/>
        <line x1="20" y1="26" x2="44" y2="26" stroke="#829D89" stroke-width="2"/>
        <rect x="22" y="26" width="5" height="11" rx="1" fill="#29483D"/>
        <rect x="30" y="26" width="5" height="12" rx="1" fill="#C9AA75"/>
        <rect x="38" y="26" width="5" height="10" rx="1" fill="#829D89"/>
      </svg>`;
    }
    if (t.includes('elec') || t.includes('tech')) {
      return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
        <polygon points="12,18 32,8 52,18 52,38 32,46 12,38" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <polygon points="12,18 32,8 52,18 32,26" fill="#29483D"/>
        <circle cx="25" cy="32" r="4" fill="#C9AA75"/>
        <rect x="35" y="28" width="10" height="8" rx="1.5" fill="#829D89"/>
      </svg>`;
    }
    if (t.includes('pharm')) {
      return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
        <rect x="12" y="12" width="40" height="30" rx="7" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <rect x="29" y="18" width="6" height="18" rx="1.5" fill="#29483D"/>
        <rect x="23" y="24" width="18" height="6" rx="1.5" fill="#C9AA75"/>
      </svg>`;
    }
    if (t.includes('bak')) {
      return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
        <path d="M12 24C12 16 20 12 32 12C44 12 52 16 52 24V40H12V24Z" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <path d="M12 24H52" stroke="#C9AA75" stroke-width="3"/>
        <rect x="22" y="29" width="20" height="11" rx="2" fill="#829D89"/>
      </svg>`;
    }
    return `<svg width="64" height="52" viewBox="0 0 64 52" fill="none" aria-hidden="true">
      <rect x="10" y="14" width="44" height="28" rx="6" fill="#DDE6DB" stroke="#29483D" stroke-width="1.5"/>
      <rect x="18" y="22" width="8" height="14" rx="1.5" fill="#29483D"/>
      <rect x="28" y="18" width="8" height="18" rx="1.5" fill="#C9AA75"/>
      <rect x="38" y="24" width="8" height="12" rx="1.5" fill="#829D89"/>
    </svg>`;
  }

  function productThumbSvg(product) {
    const cat = (product.category || '').toLowerCase();
    const isPerish = product.productType === 'PERISHABLE';
    if (cat.includes('dairy') || cat.includes('milk')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M8 3h8l1 4v13a1 1 0 01-1 1H8a1 1 0 01-1-1V7l1-4z"/><line x1="7" y1="9" x2="17" y2="9"/></svg>`;
    }
    if (cat.includes('bakery') || cat.includes('bread')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M4 13a8 8 0 0116 0v5a2 2 0 01-2 2H6a2 2 0 01-2-2v-5z"/><line x1="9" y1="10" x2="11" y2="14"/><line x1="14" y1="10" x2="16" y2="14"/></svg>`;
    }
    if (cat.includes('audio') || cat.includes('workstation') || cat.includes('wear') || cat.includes('access')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="4" y="5" width="16" height="12" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/></svg>`;
    }
    if (cat.includes('outer') || cat.includes('core') || cat.includes('winter')) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M8 4l4 3 4-3 4 3-2 4h-2v9H8v-9H6L4 7l4-3z"/></svg>`;
    }
    if (isPerish) {
      return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="13" r="7"/><path d="M12 6V3"/><path d="M12 6c2-2 5-2 5-2"/></svg>`;
    }
    return `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M21 16V8l-9-5-9 5v8l9 5 9-5z"/><line x1="12" y1="21" x2="12" y2="12"/></svg>`;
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
          ${BUSINESS_TYPES.map(bt => `
            <button type="button" class="biz-type-card ${ob.businessType === bt.id ? 'selected' : ''}" data-ob-type="${bt.id}">
              ${businessIllustrationSvg(bt.id)}
              <strong>${esc(bt.label)}</strong>
              <span>${esc(bt.desc)}</span>
            </button>
          `).join('')}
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

  function init() { updateLandingHeroMetrics(); setupLandingInteractions(); }
  document.addEventListener('DOMContentLoaded', init);
})();
