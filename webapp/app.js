/**
 * StockHome — website for the Java + MySQL multi-business inventory system.
 *
 * This file only DRAWS the screens and SENDS the user's actions to the Java server (REST API):
 *   GET  /api/state?dataset=demo&businessId=ALL&outletCode=ALL  -> all data + every calculated value
 *   POST /api/sale, /api/undo, /api/restock, /api/transfer, ...  -> change data (saved in MySQL)
 *
 * All forecasting and business maths happens in Java (DemandPredictor, InventoryManager):
 * average daily sales, days left, reorder level, restock quantity, urgency ranking,
 * smart transfers, KPI totals, chart totals and reports. The browser only displays them.
 * Only display preferences (sound, spacing, last dataset) are kept in the browser's localStorage.
 */

(function () {
  'use strict';

  // =========================================================================
  // 1. CONSTANTS
  // =========================================================================

  const PREFS_KEY = 'stockhome_workspace_prefs_v4';
  const COVER_DAYS = 7; // label only: the value used in the maths is DemandPredictor.COVER_DAYS in Java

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

  // Shown until the first answer arrives from the server (and if the server is unreachable)
  const EMPTY_STATE = {
    dataset: '',
    currentDay: 1,
    demandMultiplier: 1.0,
    undoCount: 0,
    datasetSizes: {
      demo: { businesses: 0, outlets: 0, products: 0 },
      custom: { businesses: 0, outlets: 0, products: 0 }
    },
    businesses: [],
    outlets: [],
    products: [],
    transactions: [],
    transfers: [],
    summary: {
      businessId: 'ALL',
      outletCode: 'ALL',
      kpi: { productCount: 0, outletCount: 0, totalUnits: 0, inventoryValue: 0, units14: 0, todaysSales: 0, criticalCount: 0, warningCount: 0, restockTotal: 0 },
      urgencyQueue: [],
      dailyTotals: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
      outletCodes: [],
      topSellers: [],
      slowMovers: [],
      categories: [],
      transferRecommendations: [],
      transferPairs: []
    }
  };

  // =========================================================================
  // 2. APPLICATION STATE (what is on screen) & DISPLAY PREFERENCES
  // =========================================================================

  function loadPrefs() {
    try {
      const raw = localStorage.getItem(PREFS_KEY);
      if (raw) return JSON.parse(raw);
    } catch (e) {}
    return { datasetMode: 'demo', soundEnabled: false, compactDensity: false, parisAmbiance: 'matin' };
  }

  const prefs = loadPrefs();

  // The latest data received from the Java server, one entry per dataset
  const stores = { demo: null, custom: null };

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
    return stores[appState.datasetMode] || EMPTY_STATE;
  }

  function persistPrefs() {
    try {
      localStorage.setItem(PREFS_KEY, JSON.stringify({
        datasetMode: appState.datasetMode,
        soundEnabled: prefs.soundEnabled,
        compactDensity: prefs.compactDensity,
        parisAmbiance: prefs.parisAmbiance || 'matin'
      }));
    } catch (e) {}
  }

  // =========================================================================
  // 3. TALKING TO THE JAVA SERVER (REST API) + STATIC STUDIO FALLBACK
  // =========================================================================

  const STATIC_KEYS = {
    demo: 'stockhome_static_demo_v4',
    custom: 'stockhome_static_custom_v4'
  };

  function createStaticDemoSeed() {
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
        { id: 'FMN-MILK1L', sku: 'MILK1L', outletCode: 'FM-NORTH', name: 'Farm Fresh A2 Milk 1L', productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack', attributeNote: 'Expiry: +3 Days', price: 75, stock: 22, todaysSales: 0, extraParam: 3, history: [18,20,19,22,21,24,23,25,22,24,25,26,24,27] },
        { id: 'FMC-MILK1L', sku: 'MILK1L', outletCode: 'FM-CENT', name: 'Farm Fresh A2 Milk 1L', productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack', attributeNote: 'Expiry: +4 Days', price: 75, stock: 185, todaysSales: 0, extraParam: 4, history: [10,11,10,12,11,12,13,12,11,12,13,12,12,13] },
        { id: 'FMS-MILK1L', sku: 'MILK1L', outletCode: 'FM-SOUTH', name: 'Farm Fresh A2 Milk 1L', productType: 'PERISHABLE', category: 'Dairy & Chilled', unit: 'pack', attributeNote: 'Expiry: +3 Days', price: 75, stock: 56, todaysSales: 0, extraParam: 3, history: [14,15,16,15,14,16,17,16,15,16,17,18,16,17] },
        { id: 'FMN-BREAD', sku: 'BREAD-S', outletCode: 'FM-NORTH', name: 'Ancient Grain Sourdough', productType: 'PERISHABLE', category: 'Artisan Bakery', unit: 'loaf', attributeNote: 'Expiry: +2 Days', price: 140, stock: 42, todaysSales: 0, extraParam: 2, history: [8,9,10,9,11,10,12,11,10,12,13,12,11,12] },
        { id: 'FMC-BREAD', sku: 'BREAD-S', outletCode: 'FM-CENT', name: 'Ancient Grain Sourdough', productType: 'PERISHABLE', category: 'Artisan Bakery', unit: 'loaf', attributeNote: 'Expiry: +2 Days', price: 140, stock: 12, todaysSales: 0, extraParam: 2, history: [8,9,10,9,11,10,12,11,10,12,13,12,11,12] },
        { id: 'FMN-RICE5K', sku: 'RICE5K', outletCode: 'FM-NORTH', name: 'Royal Basmati Rice 5kg', productType: 'NON_PERISHABLE', category: 'Pantry Staples', unit: 'bag', attributeNote: 'Packaged Harvest 2026', price: 540, stock: 155, todaysSales: 0, extraParam: 18, history: [5,6,5,6,7,6,5,6,7,6,7,6,8,7] },
        { id: 'FMS-RICE5K', sku: 'RICE5K', outletCode: 'FM-SOUTH', name: 'Royal Basmati Rice 5kg', productType: 'NON_PERISHABLE', category: 'Pantry Staples', unit: 'bag', attributeNote: 'Packaged Harvest 2026', price: 540, stock: 18, todaysSales: 0, extraParam: 18, history: [5,6,5,6,7,6,5,6,7,6,7,6,8,7] },
        { id: 'FMC-TRUF', sku: 'TRUF-G', outletCode: 'FM-CENT', name: 'Artisan Pistachio Fudge', productType: 'PERISHABLE', category: 'Confectionery', unit: 'box', attributeNote: 'Expiry: +14 Days', price: 260, stock: 48, todaysSales: 0, extraParam: 14, history: [0,0,0,0,0,0,0,0,0,0,0,0,0,0] },
        { id: 'UWM-LINEN', sku: 'LINEN-M', outletCode: 'UW-MAIN', name: 'Washed Linen Overshirt', productType: 'NON_PERISHABLE', category: "Men's Outerwear", unit: 'pcs', attributeNote: 'Size M · Forest Sage', price: 1999, stock: 14, todaysSales: 0, extraParam: 12, history: [7,8,9,8,10,9,11,10,11,12,10,12,13,12] },
        { id: 'UWE-LINEN', sku: 'LINEN-M', outletCode: 'UW-EAST', name: 'Washed Linen Overshirt', productType: 'NON_PERISHABLE', category: "Men's Outerwear", unit: 'pcs', attributeNote: 'Size M · Forest Sage', price: 1999, stock: 135, todaysSales: 0, extraParam: 12, history: [4,5,4,5,6,5,5,6,5,6,5,6,6,5] },
        { id: 'UWM-TEE', sku: 'COTN-L', outletCode: 'UW-MAIN', name: 'Organic Raw Cotton Tee', productType: 'NON_PERISHABLE', category: 'Core Essentials', unit: 'pcs', attributeNote: 'Size L · Warm Ivory', price: 699, stock: 140, todaysSales: 0, extraParam: 6, history: [9,10,11,10,12,11,12,13,12,11,13,12,14,15] },
        { id: 'UWE-KNIT', sku: 'WOOL-HD', outletCode: 'UW-EAST', name: 'Merino Knit Weekend Hoodie', productType: 'NON_PERISHABLE', category: 'Winter Collection', unit: 'pcs', attributeNote: 'Size L · Charcoal', price: 2499, stock: 40, todaysSales: 0, extraParam: 12, history: [] },
        { id: 'TH-EARBD', sku: 'EARBD-X', outletCode: 'TH-HUB', name: 'Nordic Studio ANC Headphones', productType: 'NON_PERISHABLE', category: 'Audio & Acoustics', unit: 'pcs', attributeNote: 'Brand: NordicAudio', price: 3499, stock: 18, todaysSales: 0, extraParam: 24, history: [8,9,10,11,10,12,13,14,15,16,14,17,16,19] },
        { id: 'TH-WATCH', sku: 'WATCH-E', outletCode: 'TH-HUB', name: 'Minimalist E-Ink Smartwatch', productType: 'NON_PERISHABLE', category: 'Wearables', unit: 'pcs', attributeNote: 'Brand: Chronos', price: 4999, stock: 110, todaysSales: 0, extraParam: 24, history: [4,5,4,5,6,5,6,7,6,7,6,7,8,7] },
        { id: 'TH-KEYB', sku: 'KEYB-M', outletCode: 'TH-HUB', name: 'Brass Mechanical Keyboard', productType: 'NON_PERISHABLE', category: 'Workstation', unit: 'pcs', attributeNote: 'Brand: KeyCraft', price: 2899, stock: 32, todaysSales: 0, extraParam: 12, history: [5,6,5,6,7,6,7,6,8,7,8,7,9,8] },
        { id: 'TH-DOCK', sku: 'DOCK-C', outletCode: 'TH-HUB', name: 'Braided USB-C Audio DAC', productType: 'NON_PERISHABLE', category: 'Accessories', unit: 'pcs', attributeNote: 'Brand: CoreLink', price: 899, stock: 64, todaysSales: 0, extraParam: 12, history: [0,0,0,0,0,0,0,0,0,0,0,0,0,0] }
      ],
      transactions: [
        { id: 1001, productId: 'FMN-MILK1L', outletCode: 'FM-NORTH', sku: 'MILK1L', name: 'Farm Fresh A2 Milk 1L', actionType: 'SALE', quantity: 6, amount: 450, note: 'Morning counter batch', undone: false, timestamp: 'Day 1' },
        { id: 1002, productId: 'UWM-LINEN', outletCode: 'UW-MAIN', sku: 'LINEN-M', name: 'Washed Linen Overshirt', actionType: 'SALE', quantity: 2, amount: 3998, note: 'Walk-in styling order', undone: false, timestamp: 'Day 1' },
        { id: 1003, productId: 'TH-EARBD', outletCode: 'TH-HUB', sku: 'EARBD-X', name: 'Nordic Studio ANC Headphones', actionType: 'RESTOCK', quantity: 10, amount: 0, note: 'Supplier batch #42', undone: false, timestamp: 'Day 1' }
      ],
      undoStack: [],
      transfers: [],
      txCounter: 1004
    };
  }

  function createStaticEmptyCustom() {
    return { currentDay: 1, demandMultiplier: 1.0, businesses: [], outlets: [], products: [], transactions: [], undoStack: [], transfers: [], txCounter: 2001 };
  }

  function loadRawStatic(dataset) {
    try {
      const raw = localStorage.getItem(STATIC_KEYS[dataset]);
      if (raw) return JSON.parse(raw);
    } catch (e) {}
    return dataset === 'custom' ? createStaticEmptyCustom() : createStaticDemoSeed();
  }

  function saveRawStatic(dataset, raw) {
    try { localStorage.setItem(STATIC_KEYS[dataset], JSON.stringify(raw)); } catch (e) {}
  }

  function computeStaticForecast(p, mult) {
    const hist = Array.isArray(p.history) ? p.history : [];
    const totalHist = hist.reduce((s, n) => s + Number(n || 0), 0);
    const baseAds = hist.length ? totalHist / hist.length : 0;
    const ads = baseAds * (mult || 1.0);
    const daysLeft = p.stock <= 0 ? 0 : (ads <= 0.0001 ? 999 : Math.max(0, Math.floor(p.stock / ads)));
    const urgency = daysLeft <= 2 ? 'CRITICAL' : (daysLeft <= 5 ? 'WARNING' : 'SAFE');
    const leadTime = p.productType === 'PERISHABLE' ? 2 : 5;
    const safetyStock = Math.ceil(ads * (p.productType === 'PERISHABLE' ? 1.5 : 3.0));
    const rop = ads * leadTime + safetyStock;
    const targetStock = rop + ads * COVER_DAYS;
    const suggestedQty = Math.max(0, Math.ceil(rop - p.stock));
    const projection = [];
    let firstZeroDay = -1;
    for (let d = 0; d <= 14; d++) {
      const rem = Math.max(0, Number((p.stock - ads * d).toFixed(2)));
      projection.push(rem);
      if (d > 0 && firstZeroDay === -1 && rem <= 0.01) firstZeroDay = d;
    }
    return {
      baseAds, ads, recordedDays: hist.length, totalHist, daysLeft, urgency, leadTime,
      safetyStock, rop, targetStock, suggestedQty,
      rationale: `${p.productType === 'PERISHABLE' ? '2d perishable' : '5d standard'} lead + ${safetyStock} safety buffer`,
      projection, firstZeroDay
    };
  }

  function buildStaticState(dataset, bizId = 'ALL', outletCode = 'ALL') {
    const raw = loadRawStatic(dataset);
    const otherName = dataset === 'demo' ? 'custom' : 'demo';
    const otherRaw = loadRawStatic(otherName);

    const products = raw.products.map(p => {
      const forecast = computeStaticForecast(p, raw.demandMultiplier);
      const sold14 = forecast.totalHist;
      return {
        ...p,
        stockValue: p.stock * p.price,
        sold14,
        revenue14: sold14 * p.price,
        forecast
      };
    });

    const outlets = raw.outlets.map(o => {
      const ops = products.filter(p => p.outletCode === o.outletCode);
      const minD = ops.length ? Math.min(...ops.map(p => p.forecast.daysLeft)) : 999;
      return {
        ...o,
        productCount: ops.length,
        stock: ops.reduce((s, p) => s + p.stock, 0),
        todaysSales: ops.reduce((s, p) => s + p.todaysSales, 0),
        sold14: ops.reduce((s, p) => s + p.sold14, 0),
        revenue14: ops.reduce((s, p) => s + p.revenue14, 0),
        health: minD <= 2 ? 'CRITICAL' : (minD <= 5 ? 'WARNING' : 'SAFE')
      };
    });

    const businesses = raw.businesses.map(b => {
      const bo = outlets.filter(o => o.businessId === b.businessId);
      const bp = products.filter(p => bo.some(o => o.outletCode === p.outletCode));
      const minD = bp.length ? Math.min(...bp.map(p => p.forecast.daysLeft)) : 999;
      return {
        ...b,
        outletCount: bo.length,
        productCount: bp.length,
        totalUnits: bp.reduce((s, p) => s + p.stock, 0),
        health: minD <= 2 ? 'CRITICAL' : (minD <= 5 ? 'WARNING' : 'SAFE')
      };
    });

    const scopedOutlets = bizId === 'ALL' ? outlets : outlets.filter(o => o.businessId === bizId);
    const outletSet = new Set((outletCode === 'ALL' ? scopedOutlets : scopedOutlets.filter(o => o.outletCode === outletCode)).map(o => o.outletCode));
    const scoped = products.filter(p => outletSet.has(p.outletCode));

    const queue = [...scoped].sort((a, b) => a.forecast.daysLeft - b.forecast.daysLeft || b.forecast.ads - a.forecast.ads).map(p => p.id);
    const dailyTotals = Array.from({ length: 14 }, (_, idx) => scoped.reduce((s, p) => s + (p.history[idx] || 0), 0));

    const transferRecommendations = [];
    const transferPairs = [];
    raw.businesses.forEach(b => {
      const codes = new Set(outlets.filter(o => o.businessId === b.businessId).map(o => o.outletCode));
      const bps = products.filter(p => codes.has(p.outletCode));
      const bySku = {};
      bps.forEach(p => { (bySku[p.sku] = bySku[p.sku] || []).push(p); });
      Object.values(bySku).forEach(list => {
        if (list.length < 2) return;
        list.forEach(src => list.forEach(dst => {
          if (src.id !== dst.id && src.stock > Math.ceil(src.forecast.rop) && dst.forecast.daysLeft <= 5) {
            transferPairs.push({ sourceProductId: src.id, destProductId: dst.id });
            const srcSafeFloor = Math.ceil(src.forecast.rop);
            const srcExcess = Math.max(0, src.stock - srcSafeFloor);
            const destNeeded = Math.max(0, Math.ceil(dst.forecast.rop - dst.stock));
            const qty = Math.min(srcExcess, destNeeded);
            if (qty > 0 && (bizId === 'ALL' || b.businessId === bizId)) {
              transferRecommendations.push({
                businessId: b.businessId, sourceOutletCode: src.outletCode, destOutletCode: dst.outletCode,
                sourceProductId: src.id, destProductId: dst.id, recommendedQty: qty,
                srcExcess, srcSafeFloor, destNeeded,
                srcStockBefore: src.stock, srcStockAfter: src.stock - qty,
                destStockBefore: dst.stock, destStockAfter: dst.stock + qty,
                totalStock: src.stock + dst.stock,
                srcDaysBefore: src.forecast.daysLeft,
                srcDaysAfter: src.forecast.ads > 0 ? Math.floor((src.stock - qty) / src.forecast.ads) : 999,
                destDaysBefore: dst.forecast.daysLeft,
                destDaysAfter: dst.forecast.ads > 0 ? Math.floor((dst.stock + qty) / dst.forecast.ads) : 999,
                reason: `${src.outletCode} holds ${srcExcess} units above ROP`
              });
            }
          }
        }));
      });
    });

    return {
      dataset,
      currentDay: raw.currentDay,
      demandMultiplier: raw.demandMultiplier,
      undoCount: (raw.undoStack || []).length,
      datasetSizes: {
        demo: dataset === 'demo'
          ? { businesses: raw.businesses.length, outlets: raw.outlets.length, products: raw.products.length }
          : { businesses: otherRaw.businesses.length, outlets: otherRaw.outlets.length, products: otherRaw.products.length },
        custom: dataset === 'custom'
          ? { businesses: raw.businesses.length, outlets: raw.outlets.length, products: raw.products.length }
          : { businesses: otherRaw.businesses.length, outlets: otherRaw.outlets.length, products: otherRaw.products.length }
      },
      businesses,
      outlets,
      products,
      transactions: raw.transactions || [],
      transfers: raw.transfers || [],
      summary: {
        businessId: bizId,
        outletCode,
        kpi: {
          productCount: scoped.length,
          outletCount: scopedOutlets.length,
          totalUnits: scoped.reduce((s, p) => s + p.stock, 0),
          inventoryValue: scoped.reduce((s, p) => s + p.stockValue, 0),
          units14: scoped.reduce((s, p) => s + p.sold14, 0),
          todaysSales: scoped.reduce((s, p) => s + p.todaysSales, 0),
          criticalCount: scoped.filter(p => p.forecast.urgency === 'CRITICAL').length,
          warningCount: scoped.filter(p => p.forecast.urgency === 'WARNING').length,
          restockTotal: scoped.reduce((s, p) => s + p.forecast.suggestedQty, 0)
        },
        urgencyQueue: queue,
        dailyTotals,
        outletCodes: scopedOutlets.map(o => o.outletCode),
        topSellers: [...scoped].sort((a, b) => b.sold14 - a.sold14).slice(0, 8).map(p => p.id),
        slowMovers: scoped.filter(p => p.sold14 === 0).map(p => p.id),
        categories: [...new Set(scoped.map(p => p.category))],
        transferRecommendations,
        transferPairs
      }
    };
  }

  function runStaticAction(path, fields) {
    const ds = appState.datasetMode;
    const raw = loadRawStatic(ds);
    let message = 'Updated.';
    if (path === '/api/sale') {
      const p = raw.products.find(x => x.id === fields.productId);
      const q = parseInt(fields.quantity, 10);
      if (!p || !(q > 0) || q > p.stock) return { error: 'Invalid quantity or insufficient stock.' };
      p.stock -= q;
      p.todaysSales += q;
      raw.undoStack.push({ productId: p.id, quantity: q });
      raw.transactions.unshift({ id: raw.txCounter++, productId: p.id, outletCode: p.outletCode, sku: p.sku, name: p.name, actionType: 'SALE', quantity: q, amount: q * p.price, note: fields.note || 'Sale', undone: false, timestamp: `Day ${raw.currentDay}` });
      message = `Recorded sale of ${q} ${p.unit} (${p.name}).`;
    } else if (path === '/api/undo') {
      const last = raw.undoStack.pop();
      if (!last) return { error: 'Nothing to undo.' };
      const p = raw.products.find(x => x.id === last.productId);
      if (p) { p.stock += last.quantity; p.todaysSales = Math.max(0, p.todaysSales - last.quantity); }
      message = `Undid last sale of ${last.quantity} units.`;
    } else if (path === '/api/restock') {
      const p = raw.products.find(x => x.id === fields.productId);
      const q = parseInt(fields.quantity, 10);
      if (!p || !(q > 0)) return { error: 'Invalid restock quantity.' };
      p.stock += q;
      raw.transactions.unshift({ id: raw.txCounter++, productId: p.id, outletCode: p.outletCode, sku: p.sku, name: p.name, actionType: 'RESTOCK', quantity: q, amount: 0, note: fields.note || 'Restock', undone: false, timestamp: `Day ${raw.currentDay}` });
      message = `Restocked +${q} ${p.unit} for ${p.name}.`;
    } else if (path === '/api/restock-all') {
      let count = 0;
      const st = buildStaticState(ds, appState.selectedBusinessId, appState.selectedOutletCode);
      st.products.forEach(sp => {
        if (sp.forecast.suggestedQty > 0) {
          const p = raw.products.find(x => x.id === sp.id);
          if (p) { p.stock += sp.forecast.suggestedQty; count++; }
        }
      });
      message = `Restocked ${count} urgent products.`;
    } else if (path === '/api/next-day') {
      raw.currentDay += 1;
      raw.products.forEach(p => {
        p.history = [...(p.history || []).slice(-13), p.todaysSales];
        p.todaysSales = 0;
      });
      raw.undoStack = [];
      message = `Advanced to Day ${raw.currentDay}.`;
    } else if (path === '/api/transfer') {
      const src = raw.products.find(x => x.id === fields.sourceProductId);
      const dst = raw.products.find(x => x.id === fields.destProductId);
      const q = parseInt(fields.quantity, 10);
      if (!src || !dst || !(q > 0) || q > src.stock) return { error: 'Invalid transfer parameters.' };
      src.stock -= q;
      dst.stock += q;
      raw.transfers.unshift({ id: raw.txCounter++, businessId: appState.selectedBusinessId, sourceOutletCode: src.outletCode, destOutletCode: dst.outletCode, sku: src.sku, productName: src.name, quantity: q, note: fields.note || 'Transfer', timestamp: `Day ${raw.currentDay}` });
      message = `Transferred ${q} units from ${src.outletCode} to ${dst.outletCode}.`;
    } else if (path === '/api/multiplier') {
      raw.demandMultiplier = parseFloat(fields.value) || 1.0;
      message = `Demand multiplier set to ${raw.demandMultiplier.toFixed(2)}x.`;
    } else if (path === '/api/onboarding') {
      const bizId = fields.businessId || `BIZ-${Date.now().toString().slice(-4)}`;
      raw.businesses.push({ businessId: bizId, name: fields.businessName, businessType: fields.businessType || 'Custom', ownerName: fields.ownerName || 'Owner' });
      const n = parseInt(fields.outletCount || '1', 10);
      for (let i = 0; i < n; i++) {
        raw.outlets.push({ outletCode: fields[`outletCode${i}`] || `OUT-${i + 1}`, businessId: bizId, name: fields[`outletName${i}`] || `Outlet ${i + 1}`, location: fields[`outletLocation${i}`] || 'Main District' });
      }
      saveRawStatic(ds, raw);
      return { message: `Created ${fields.businessName}.`, state: buildStaticState(ds, bizId, 'ALL'), createdBusinessId: bizId };
    } else if (path === '/api/business/delete') {
      const oCodes = new Set(raw.outlets.filter(o => o.businessId === fields.businessId).map(o => o.outletCode));
      raw.businesses = raw.businesses.filter(b => b.businessId !== fields.businessId);
      raw.outlets = raw.outlets.filter(o => o.businessId !== fields.businessId);
      raw.products = raw.products.filter(p => !oCodes.has(p.outletCode));
      message = 'Deleted business.';
    } else if (path === '/api/outlet') {
      if (fields.editCode) {
        const o = raw.outlets.find(x => x.outletCode === fields.editCode);
        if (o) { o.name = fields.name; o.location = fields.location; }
      } else {
        raw.outlets.push({ outletCode: fields.outletCode, businessId: fields.businessId, name: fields.name, location: fields.location });
      }
      message = `Saved outlet ${fields.name}.`;
    } else if (path === '/api/outlet/delete') {
      raw.outlets = raw.outlets.filter(o => o.outletCode !== fields.outletCode);
      raw.products = raw.products.filter(p => p.outletCode !== fields.outletCode);
      message = 'Deleted outlet.';
    } else if (path === '/api/product') {
      if (fields.editId) {
        const p = raw.products.find(x => x.id === fields.editId);
        if (p) Object.assign(p, { sku: fields.sku, name: fields.name, productType: fields.productType, category: fields.category, unit: fields.unit, price: parseFloat(fields.price), stock: parseInt(fields.stock, 10), attributeNote: fields.attributeNote });
      } else {
        const seedAvg = Math.max(0, parseInt(fields.seedAvg || '0', 10));
        raw.products.push({
          id: `${fields.outletCode}-${fields.sku}`, sku: fields.sku, outletCode: fields.outletCode, name: fields.name,
          productType: fields.productType, category: fields.category, unit: fields.unit || 'pcs', attributeNote: fields.attributeNote || '',
          price: parseFloat(fields.price), stock: parseInt(fields.stock, 10), todaysSales: 0, extraParam: 5,
          history: seedAvg > 0 ? Array.from({ length: 14 }, () => seedAvg) : []
        });
      }
      message = `Saved ${fields.name}.`;
    } else if (path === '/api/product/delete') {
      raw.products = raw.products.filter(p => p.id !== fields.productId);
      message = 'Deleted product.';
    } else if (path === '/api/reset') {
      const fresh = ds === 'demo' ? createStaticDemoSeed() : createStaticEmptyCustom();
      saveRawStatic(ds, fresh);
      return { message: 'Reset workspace.', state: buildStaticState(ds, 'ALL', 'ALL') };
    }
    saveRawStatic(ds, raw);
    return { message, state: buildStaticState(ds, appState.selectedBusinessId, appState.selectedOutletCode) };
  }

  /** Loads a dataset (for the current business/outlet scope) from GET /api/state, with static fallback. */
  async function loadState(dataset = appState.datasetMode) {
    const isActive = dataset === appState.datasetMode;
    const query = new URLSearchParams({
      dataset,
      businessId: isActive ? appState.selectedBusinessId : 'ALL',
      outletCode: isActive ? appState.selectedOutletCode : 'ALL'
    });
    try {
      const res = await fetch('/api/state?' + query.toString(), { cache: 'no-store' });
      const ct = res.headers.get('content-type') || '';
      if (!ct.includes('application/json')) throw new Error('Static host mode');
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || `Server answered ${res.status}`);
      stores[dataset] = data;
      hideServerError();
      return data;
    } catch (e) {
      const fallback = buildStaticState(dataset, isActive ? appState.selectedBusinessId : 'ALL', isActive ? appState.selectedOutletCode : 'ALL');
      stores[dataset] = fallback;
      hideServerError();
      return fallback;
    }
  }

  /**
   * If the selected business/outlet no longer exists (deleted, or another dataset),
   * falls back to "ALL". Returns true when the scope changed, so the data must be reloaded.
   */
  function fixScope() {
    const store = activeStore();
    let changed = false;
    if (appState.selectedBusinessId !== 'ALL' && !store.businesses.some(b => b.businessId === appState.selectedBusinessId)) {
      appState.selectedBusinessId = 'ALL';
      appState.selectedOutletCode = 'ALL';
      changed = true;
    }
    if (appState.selectedOutletCode !== 'ALL' && !getScopedOutlets().some(o => o.outletCode === appState.selectedOutletCode)) {
      appState.selectedOutletCode = 'ALL';
      changed = true;
    }
    return changed;
  }

  /** Reloads the active dataset for the current scope, then redraws the screen. */
  async function reloadAndRender() {
    await loadState();
    if (fixScope()) await loadState();
    refreshWorkspace();
  }

  /**
   * Sends an action to the server as a form POST, with seamless static fallback.
   */
  async function apiPost(path, fields = {}, options = {}) {
    const body = new URLSearchParams({
      dataset: appState.datasetMode,
      businessId: appState.selectedBusinessId,
      outletCode: appState.selectedOutletCode
    });
    Object.keys(fields).forEach(key => {
      if (fields[key] !== undefined && fields[key] !== null) body.set(key, String(fields[key]));
    });
    try {
      const res = await fetch(path, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString()
      });
      const ct = res.headers.get('content-type') || '';
      if (!ct.includes('application/json')) throw new Error('Static host mode');
      const data = await res.json();
      if (!res.ok) {
        showToast(data.error || `Request failed (${res.status}).`, 'error');
        return null;
      }
      stores[data.state.dataset] = data.state;
      hideServerError();
      if (fixScope()) await loadState();
      if (options.chime) playChime(options.chime);
      if (!options.silent) showToast(data.message, options.tone || 'success');
      if (!options.noRender) refreshWorkspace();
      return data;
    } catch (e) {
      const data = runStaticAction(path, fields);
      if (data.error) {
        showToast(data.error, 'error');
        return null;
      }
      stores[data.state.dataset] = data.state;
      hideServerError();
      if (fixScope()) await loadState();
      if (options.chime) playChime(options.chime);
      if (!options.silent) showToast(data.message, options.tone || 'success');
      if (!options.noRender) refreshWorkspace();
      return data;
    }
  }

  function showServerError(err) {
    let bar = document.getElementById('serverErrorBar');
    if (!bar) {
      bar = document.createElement('div');
      bar.id = 'serverErrorBar';
      bar.setAttribute('role', 'alert');
      bar.style.cssText = 'position:fixed;left:16px;right:16px;bottom:16px;z-index:9999;padding:14px 18px;'
        + 'border-radius:12px;background:#F9EAE4;color:#7A2E1F;border:1px solid #C26B4D;'
        + 'font:600 14px/1.5 Inter,system-ui,sans-serif;box-shadow:0 8px 24px rgba(0,0,0,0.12);';
      document.body.appendChild(bar);
    }
    bar.textContent = 'Cannot reach the StockHome Java server. Start it with run.bat, then open '
      + 'http://localhost:8085 (' + (err && err.message ? err.message : 'no connection') + ').';
  }

  function hideServerError() {
    const bar = document.getElementById('serverErrorBar');
    if (bar) bar.remove();
  }

  // =========================================================================
  // 4. READING VALUES CALCULATED BY THE SERVER
  // =========================================================================

  function findProduct(id) {
    return activeStore().products.find(p => p.id === id) || null;
  }

  function findOutlet(code) {
    return activeStore().outlets.find(o => o.outletCode === code) || null;
  }

  function findBusiness(id) {
    return activeStore().businesses.find(b => b.businessId === id) || null;
  }

  // Display filters for the business/outlet picked in the top bar
  function getScopedOutlets(bizId = appState.selectedBusinessId) {
    const store = activeStore();
    if (!bizId || bizId === 'ALL') return store.outlets;
    return store.outlets.filter(o => o.businessId === bizId);
  }

  function getScopedProducts(bizId = appState.selectedBusinessId, outCode = appState.selectedOutletCode) {
    const allowedOutlets = new Set(getScopedOutlets(bizId).map(o => o.outletCode));
    return activeStore().products.filter(p => {
      if (!allowedOutlets.has(p.outletCode)) return false;
      if (outCode && outCode !== 'ALL' && p.outletCode !== outCode) return false;
      return true;
    });
  }

  function getOutletHealth(outletCode) {
    const o = findOutlet(outletCode);
    return o ? o.health : 'SAFE';
  }

  function getBusinessHealth(businessId) {
    const b = findBusiness(businessId);
    return b ? b.health : 'SAFE';
  }

  /** The Java forecast for one product, with its business and outlet names attached. */
  function evaluateReorder(product) {
    const f = product.forecast;
    const outlet = findOutlet(product.outletCode);
    const biz = outlet ? findBusiness(outlet.businessId) : null;
    return {
      product,
      businessName: biz ? biz.name : '',
      businessId: biz ? biz.businessId : '',
      outletCode: product.outletCode,
      outletName: outlet ? outlet.name : product.outletCode,
      currentStock: product.stock,
      recordedDays: f.recordedDays,
      totalHist: f.totalHist,
      multiplier: activeStore().demandMultiplier,
      baseAds: f.baseAds,
      ads: f.ads,
      daysLeft: f.daysLeft,
      urgency: f.urgency,
      leadTime: f.leadTime,
      safetyStock: f.safetyStock,
      rop: f.rop,
      targetStock: f.targetStock,
      suggestedQty: f.suggestedQty,
      rationale: f.rationale,
      projection: f.projection,
      firstZeroDay: f.firstZeroDay
    };
  }

  /** Products in PriorityQueue order (most urgent first), as ranked by Java for the current scope. */
  function generateUrgencyQueue() {
    return activeStore().summary.urgencyQueue
      .map(findProduct)
      .filter(Boolean)
      .map(evaluateReorder);
  }

  /** Smart transfer suggestions found by Java for the current scope. */
  function generateTransferRecommendations() {
    return activeStore().summary.transferRecommendations
      .map(r => Object.assign({}, r, {
        business: findBusiness(r.businessId),
        sourceOutlet: findOutlet(r.sourceOutletCode),
        destOutlet: findOutlet(r.destOutletCode),
        sourceProduct: findProduct(r.sourceProductId),
        destProduct: findProduct(r.destProductId)
      }))
      .filter(r => r.business && r.sourceOutlet && r.destOutlet && r.sourceProduct && r.destProduct);
  }

  // =========================================================================
  // 5. ACTIONS (each one is a call to the Java REST API)
  // =========================================================================

  async function recordSale(productId, quantity, note = 'Counter sale') {
    return !!(await apiPost('/api/sale', { productId, quantity, note }, { chime: 587 }));
  }

  async function undoLastSale() {
    return !!(await apiPost('/api/undo', {}, { chime: 440, tone: 'info' }));
  }

  async function restockProduct(productId, quantity, note = 'Supplier restock') {
    return !!(await apiPost('/api/restock', { productId, quantity, note }, { chime: 659 }));
  }

  async function restockAllUrgent() {
    return !!(await apiPost('/api/restock-all', {}, { chime: 659 }));
  }

  async function advanceNextDay() {
    return !!(await apiPost('/api/next-day', {}, { chime: 523, tone: 'info' }));
  }

  async function executeStockTransfer(sourceProductId, destProductId, quantity, note = 'Smart rebalance') {
    return !!(await apiPost('/api/transfer', { sourceProductId, destProductId, quantity, note }, { chime: 784 }));
  }

  async function setDemandMultiplier(value) {
    return !!(await apiPost('/api/multiplier', { value }, { tone: 'info' }));
  }

  async function deleteBusiness(businessId) {
    return !!(await apiPost('/api/business/delete', { businessId }, { tone: 'info' }));
  }

  async function deleteOutlet(outletCode) {
    return !!(await apiPost('/api/outlet/delete', { outletCode }, { tone: 'info' }));
  }

  async function deleteProduct(productId) {
    return !!(await apiPost('/api/product/delete', { productId }, { tone: 'info' }));
  }

  async function resetActiveDataset() {
    appState.selectedBusinessId = 'ALL';
    appState.selectedOutletCode = 'ALL';
    return !!(await apiPost('/api/reset', {}, { tone: 'info' }));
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

  async function enterWorkspace(viewName = 'overview', scopeBiz = null, scopeOutlet = null) {
    appState.surface = 'workspace';
    if (scopeBiz) {
      appState.selectedBusinessId = scopeBiz;
      appState.selectedOutletCode = scopeOutlet || 'ALL';
    }
    if (viewName) appState.activeView = normalizeViewAndTab(viewName);

    document.getElementById('landingView').classList.add('is-hidden');
    document.getElementById('workspaceShell').classList.remove('is-hidden');
    await loadState();             // fresh data for this dataset and scope
    if (fixScope()) await loadState();
    syncGlobalTopbar();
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

    const bizSelect = document.getElementById('globalBusinessSelect');
    bizSelect.innerHTML = `<option value="ALL">All Businesses (${store.businesses.length})</option>` +
      store.businesses.map(b => `<option value="${esc(b.businessId)}">${esc(b.name)}</option>`).join('');
    bizSelect.value = appState.selectedBusinessId;

    const scopedOuts = getScopedOutlets();
    const outSelect = document.getElementById('globalOutletSelect');
    outSelect.innerHTML = `<option value="ALL">All Outlets (${scopedOuts.length})</option>` +
      scopedOuts.map(o => `<option value="${esc(o.outletCode)}">${esc(o.name)} (${esc(o.outletCode)})</option>`).join('');
    outSelect.value = appState.selectedOutletCode;

    // Sidebar replenishment badge (urgent reorders, else transfer suggestions), counted by Java
    const kpi = store.summary.kpi;
    const urgentCount = kpi.criticalCount + kpi.warningCount;
    const badgeRepl = document.getElementById('badgeReplenishment');
    if (badgeRepl) {
      badgeRepl.textContent = urgentCount > 0 ? urgentCount : store.summary.transferRecommendations.length;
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

    // Every total below was calculated by the Java server for this scope
    const queue = generateUrgencyQueue();
    const kpi = store.summary.kpi;
    const criticalCount = kpi.criticalCount;
    const warningCount = kpi.warningCount;
    const totalUnits = kpi.totalUnits;
    const total14dUnits = kpi.units14;
    const totalTodaysSales = kpi.todaysSales;
    const totalInventoryVal = kpi.inventoryValue;

    const bannerCls = criticalCount > 0 ? 'is-critical' : (warningCount > 0 ? 'is-warning' : '');
    const bannerMsg = criticalCount > 0
      ? `${criticalCount} product(s) are CRITICAL (≤ 2 days left) and ${warningCount} are in WARNING range.`
      : (warningCount > 0
        ? `${warningCount} product(s) are approaching Reorder Level within 3–5 days.`
        : 'All scoped outlets hold healthy stock above Reorder Level.');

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
            <svg class="ico" aria-hidden="true"><use href="#${criticalCount ? 'ico-alert' : 'ico-check'}"/></svg>
            <span>${esc(bannerMsg)}</span>
          </div>
          <button type="button" class="btn btn-secondary btn-sm" data-jump-view="reorder">View Restock &amp; Transfers</button>
        </div>

        <div class="bento-kpi-row">
          <div class="kpi-tile forest">
            <div class="kpi-header-row">
              <span class="kpi-lbl">Stock On Hand</span>
              <span class="kpi-icon-pill gold"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-inventory"/></svg></span>
            </div>
            <span class="kpi-val tabular">${totalUnits.toLocaleString()}</span>
            <span class="kpi-note">${prods.length} active products across ${outs.length} outlet(s) · ${formatINR(totalInventoryVal)}</span>
          </div>
          <div class="kpi-tile accent-terracotta">
            <div class="kpi-header-row">
              <span class="kpi-lbl">Critical Alerts (&le;2d)</span>
              <span class="kpi-icon-pill terracotta"><svg class="ico ico-sm" aria-hidden="true"><use href="#ico-alert"/></svg></span>
            </div>
            <span class="kpi-val tabular" style="color:var(--terracotta-deep);">${criticalCount}</span>
            <span class="kpi-note">${warningCount} warning products (3–5 days)</span>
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
                <thead><tr><th>Product &amp; Outlet</th><th>Stock</th><th>Avg/Day</th><th>Left</th><th>Status</th><th>Action</th></tr></thead>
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
          <div id="overviewTrendSvgWrap">${buildAggregateTrendSvg(store.summary.dailyTotals, prods.length > 0)}</div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div>
              <h3>Days Left by Product</h3>
              <p class="panel-sub">Estimated days remaining before stock runs out</p>
            </div>
            <span class="status-pill neutral">Days Left</span>
          </div>
          <div>${buildHorizonSvg(queue.slice(0, 8))}</div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div>
              <h3>Outlet Stock vs. 14-Day Sales</h3>
              <p class="panel-sub">On-hand units compared against 14-day sales volume</p>
            </div>
            <button type="button" class="btn btn-ghost btn-sm" data-jump-view="transfers">Smart Transfers &rarr;</button>
          </div>
          <div>${buildOutletComparisonSvg(outs)}</div>
        </div>
      </div>
    `;
  }

  // daily = 14 daily sales totals for the scope, added up by Java (index 13 = yesterday)
  function buildAggregateTrendSvg(daily, hasProducts) {
    if (!hasProducts) return `<div class="empty-state"><p>No sales history to plot.</p></div>`;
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
    const rows = outs.slice(0, 6).map(o => ({ label: o.outletCode, stock: o.stock, sales: o.sold14 }));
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
        const health = biz.health;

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
                <div><div class="biz-stat-val tabular">${biz.outletCount}</div><div class="biz-stat-lbl">Outlets</div></div>
                <div><div class="biz-stat-val tabular">${biz.productCount}</div><div class="biz-stat-lbl">Products</div></div>
                <div><div class="biz-stat-val tabular">${biz.totalUnits.toLocaleString()}</div><div class="biz-stat-lbl">Units</div></div>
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
              const h = o.health;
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
                    <span><strong class="tabular">${o.productCount}</strong> Products</span>
                    <span><strong class="tabular">${o.stock}</strong> units</span>
                    <span><strong class="tabular">${o.todaysSales}</strong> sold today</span>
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
                ${statusPillHtml(biz.health)}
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
      if (appState.inventoryUrgency !== 'ALL' && p.forecast.urgency !== appState.inventoryUrgency) return false;
      return true;
    });

    filtered.sort((a, b) => {
      if (appState.inventorySort === 'stockAsc') return a.stock - b.stock;
      if (appState.inventorySort === 'nameAsc') return a.name.localeCompare(b.name);
      if (appState.inventorySort === 'adsDesc') return b.forecast.ads - a.forecast.ads;
      return a.forecast.daysLeft - b.forecast.daysLeft;
    });
    return filtered;
  }

  function buildInventoryTableHtml(filtered) {
    if (filtered.length === 0) {
      return `<div class="empty-state"><h4>No matching products</h4><p>Adjust your search filters or add a new product to this outlet.</p></div>`;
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
          <tr><th>Product</th><th>Outlet</th><th>Type</th><th>Price</th><th>Stock vs Reorder</th><th>Avg/Day</th><th>Left</th><th>Status</th><th>Actions</th></tr>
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
    if (badge) badge.textContent = `${filtered.length} of ${scoped.length} Products`;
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
      const categories = store.summary.categories;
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
                <input type="search" id="invSearchInput" class="input" placeholder="Search name, Product ID, outlet..." value="${esc(appState.inventorySearch)}" aria-label="Search inventory">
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
        <button type="button" class="btn btn-secondary btn-sm" id="btnSalesUndo" ${store.undoCount === 0 ? 'disabled' : ''}>
          <svg class="ico ico-sm" aria-hidden="true"><use href="#ico-undo"/></svg>
          <span>Undo Last Sale (${store.undoCount})</span>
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
            ? `Record customer sales, revert recent mistakes with Undo (${store.undoCount}/20), or close the day.`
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
    const baseAds = ev.baseAds;
    const scenarioOptions = [
      { mult: 0.75, label: 'Quiet Weekday', meta: '0.75x demand' },
      { mult: 1.0, label: 'Normal Baseline', meta: '1.00x demand' },
      { mult: 1.35, label: 'Weekend Rush', meta: '1.35x demand' },
      { mult: 1.75, label: 'Festival Surge', meta: '1.75x demand' }
    ];

    container.innerHTML = `
      <div class="view-head">
        <div class="view-head-copy">
          <span class="eyebrow">Demand Forecast</span>
          <h2 id="hPredictor">Demand Predictor</h2>
          <p>Test demand changes, see projected stock levels over 14 days, and view each step of the calculation.</p>
        </div>
        <div class="view-head-actions">
          ${statusPillHtml(ev.urgency)}
        </div>
      </div>

      <div class="predictor-kpi-strip">
        <div class="predictor-kpi-pill tone-blue">
          <span class="kpi-lbl">Current Stock</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--pastel-blue-deep);">${prod.stock} ${esc(prod.unit)}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${esc(prod.outletCode)} · ${esc(prod.category)}</span>
        </div>
        <div class="predictor-kpi-pill tone-lavender">
          <span class="kpi-lbl">Average Daily Sales</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--lavender-deep);">${ev.ads.toFixed(2)} / day</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">Base ${baseAds.toFixed(2)} &times; ${store.demandMultiplier.toFixed(2)}x rush</span>
        </div>
        <div class="predictor-kpi-pill tone-yellow">
          <span class="kpi-lbl">Reorder Level</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:var(--warm-yellow-deep);">${ev.rop.toFixed(1)} ${esc(prod.unit)}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${ev.leadTime}d delivery + ${ev.safetyStock} safety stock</span>
        </div>
        <div class="predictor-kpi-pill ${ev.suggestedQty > 0 ? 'tone-terracotta' : 'tone-forest'}">
          <span class="kpi-lbl">Suggested Restock</span>
          <strong class="tabular" style="font-size:21px;font-family:var(--font-display);color:${ev.suggestedQty > 0 ? 'var(--terracotta-deep)' : 'var(--forest-deep)'};">${ev.suggestedQty > 0 ? '+' + ev.suggestedQty + ' ' + esc(prod.unit) : 'Sufficient'}</strong>
          <span style="font-size:11.5px;color:var(--ink-muted);">${ev.daysLeft >= 999 ? 'Zero sales history' : ev.daysLeft + ' days until stockout'}</span>
        </div>
      </div>

      <div class="predictor-layout">
        <!-- Controls & Calculation Breakdown -->
        <div style="display:flex;flex-direction:column;gap:16px;">
          <div class="panel-card" style="display:flex;flex-direction:column;gap:14px;">
            <div class="field">
              <label for="predictorProdSelect">Select Product</label>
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
              <div class="calc-step-line"><span>2. Average Daily Sales (&times; ${store.demandMultiplier.toFixed(2)}x)</span><strong class="tabular" style="color:var(--lavender-deep);">${ev.ads.toFixed(2)}/d</strong></div>
              <div class="calc-step-line"><span>3. Delivery Time (${prod.productType === 'PERISHABLE' ? 'Perishable' : 'Non-Perishable'})</span><strong class="tabular">${ev.leadTime} days</strong></div>
              <div class="calc-step-line"><span>4. Safety Stock</span><strong class="tabular" style="color:var(--pastel-blue-deep);">${ev.safetyStock} ${esc(prod.unit)}</strong></div>
              <div class="calc-step-line"><span>5. Reorder Level (Avg Sales &times; Delivery + Safety)</span><strong class="tabular" style="color:var(--warm-yellow-deep);">${ev.rop.toFixed(1)} ${esc(prod.unit)}</strong></div>
              <div class="calc-step-line"><span>6. Target Stock (Reorder Level + ${COVER_DAYS} days of sales)</span><strong class="tabular">${ev.targetStock.toFixed(1)} ${esc(prod.unit)}</strong></div>
              <div class="calc-step-line"><span>7. Restock Quantity (ceil(Target &minus; Stock), if below Reorder Level or &le; 5 days left)</span><strong class="tabular" style="color:var(--terracotta-deep);">+${ev.suggestedQty} ${esc(prod.unit)}</strong></div>
            </div>

            ${ev.suggestedQty > 0
              ? `<button type="button" class="btn btn-primary" data-quick-restock="${esc(prod.id)}" data-suggest="${ev.suggestedQty}">Restock +${ev.suggestedQty} ${esc(prod.unit)}</button>`
              : ''}
          </div>
        </div>

        <!-- Dual Interactive Forecast Charts -->
        <div style="display:flex;flex-direction:column;gap:18px;">
          <div class="panel-card">
            <div class="panel-head">
              <div>
                <h3>14-Day Stock Level Forecast</h3>
                <p class="panel-sub">Expected stock over the next 14 days with Safety Stock &amp; Reorder Level</p>
              </div>
              <span class="status-pill neutral tabular">Current: ${prod.stock} ${esc(prod.unit)}</span>
            </div>
            <div>${buildDepletionProjectionSvg(prod, ev)}</div>
            <div class="predictor-chart-legend">
              <span class="legend-item"><span class="legend-swatch" style="background:#466D8A;"></span>Projected Stock</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#D9A74A;"></span>Reorder Level (${ev.rop.toFixed(0)} ${esc(prod.unit)})</span>
              <span class="legend-item"><span class="legend-swatch" style="background:#C26B4D;"></span>Safety Stock (${ev.safetyStock} ${esc(prod.unit)})</span>
            </div>
          </div>

          <div class="panel-card">
            <div class="panel-head">
              <div>
                <h3>14-Day Daily Sales History</h3>
                <p class="panel-sub">Recorded daily sales compared to Average Daily Sales (${ev.ads.toFixed(2)}/day)</p>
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
    // Projected stock for days 0..14, calculated by Java (DemandPredictor.projectStock)
    const days = 14;
    const pts = ev.projection.map((bal, d) => ({ d, bal }));
    const firstZeroDay = ev.firstZeroDay > 0 ? ev.firstZeroDay : null;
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
        <text x="${w - padR - 8}" y="${Math.max(16, ropY - 9)}" text-anchor="end" font-size="10.5" font-weight="700" fill="#9D7120">Reorder Level (${ev.rop.toFixed(0)})</text>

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
          <text x="${w - padR - 10}" y="18" text-anchor="end" font-size="10.5" font-weight="700" fill="#9D7120">Avg Daily Sales: ${ev.ads.toFixed(2)}/d</text>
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
    const urgentCount = store.summary.kpi.criticalCount + store.summary.kpi.warningCount;
    const urgentTotalUnits = store.summary.kpi.restockTotal;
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
                <thead><tr><th>Rank</th><th>Product &amp; Outlet</th><th>Urgency</th><th>Stock</th><th>Reorder Level</th><th>Left</th><th>Reason</th><th>Restock</th></tr></thead>
                <tbody>${rows}</tbody>
              </table></div>`}
        </div>
      `;
    } else {
      if (appState.selectedTransferIndex >= recs.length) appState.selectedTransferIndex = 0;
      const featured = recs[appState.selectedTransferIndex] || null;
      const multiOutletBusinesses = store.businesses.filter(b => b.outletCount >= 2);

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
                        <span class="tabular" style="font-size:12px;color:var(--ink-secondary);">${r.srcStockBefore} &rarr; ${r.srcStockAfter} ${esc(r.sourceProduct.unit)} (${r.srcDaysBefore}d &rarr; ${r.srcDaysAfter}d)</span>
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
                        <span class="tabular" style="font-size:12px;color:var(--ink-secondary);">${r.destStockBefore} &rarr; ${r.destStockAfter} ${esc(r.destProduct.unit)} (${r.destDaysBefore}d &rarr; ${r.destDaysAfter}d)</span>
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
                  <p class="panel-sub">Checks matching Product ID, unit &amp; extra stock</p>
                </div>
              </div>
              ${multiOutletBusinesses.length === 0
                ? `<p style="font-size:13px;color:var(--ink-muted);">Create at least 2 outlets under one business with shared items to enable transfers.</p>`
                : buildCustomTransferForm()}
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
          <span class="eyebrow">Priority Queue &amp; Transfers</span>
          <h2 id="hReplenishment">Restock &amp; Transfers</h2>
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
    const srcAfter = r.srcStockAfter;
    const dstAfter = r.destStockAfter;
    return `
      <svg class="chart-svg" viewBox="0 0 820 170" role="img" aria-label="Animated transfer path from ${esc(r.sourceOutlet.name)} to ${esc(r.destOutlet.name)}">
        <rect width="820" height="170" rx="14" fill="#F5F3EC" stroke="rgba(41,72,61,0.14)"/>
        <!-- Source Node -->
        <rect x="24" y="24" width="236" height="122" rx="12" fill="#FAF9F5" stroke="#29483D" stroke-width="1.5"/>
        <text x="40" y="48" font-size="10.5" font-weight="700" fill="#225C43">FROM OUTLET · EXTRA STOCK</text>
        <text x="40" y="70" font-family="Manrope,sans-serif" font-size="16" font-weight="800" fill="#1D342C">${esc(r.sourceOutlet.name)}</text>
        <text x="40" y="92" font-size="12" fill="#485952">Before: ${r.srcStockBefore} ${esc(r.sourceProduct.unit)} (${r.srcDaysBefore}d)</text>
        <text x="40" y="112" font-size="12.5" font-weight="700" fill="#29483D">After: ${srcAfter} ${esc(r.sourceProduct.unit)} (${r.srcDaysAfter}d)</text>
        <text x="40" y="132" font-size="10.5" fill="#6C7D76">Keeps Reorder Level: ${r.srcSafeFloor}</text>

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
        <text x="576" y="48" font-size="10.5" font-weight="700" fill="#A8382B">TO OUTLET · LOW STOCK</text>
        <text x="576" y="70" font-family="Manrope,sans-serif" font-size="16" font-weight="800" fill="#1D342C">${esc(r.destOutlet.name)}</text>
        <text x="576" y="92" font-size="12" fill="#485952">Before: ${r.destStockBefore} ${esc(r.destProduct.unit)} (${r.destDaysBefore}d)</text>
        <text x="576" y="112" font-size="12.5" font-weight="700" fill="#225C43">After: ${dstAfter} ${esc(r.destProduct.unit)} (${r.destDaysAfter}d)</text>
        <text x="576" y="132" font-size="10.5" fill="#6C7D76">Total Stock Conserved: ${r.totalStock}</text>
      </svg>
    `;
  }

  function buildCustomTransferForm() {
    // Pairs found by Java: the same Product ID stocked at two outlets of one business
    const pairs = activeStore().summary.transferPairs
      .map(pr => ({ src: findProduct(pr.sourceProductId), dst: findProduct(pr.destProductId) }))
      .filter(pr => pr.src && pr.dst);
    if (pairs.length === 0) {
      return `<p style="font-size:13px;color:var(--ink-muted);">No matching Product IDs appear across two outlets of the same business yet.</p>`;
    }
    return `
      <form id="customTransferForm" style="display:flex;flex-direction:column;gap:12px;">
        <div class="field">
          <label for="customTransferPair">From &rarr; To Product Pair</label>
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
      const units = o.sold14;      // 14-day units, added up by Java
      const rev = o.revenue14;     // 14-day revenue, added up by Java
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
      const stock = o.stock;
      const sold14 = o.sold14;
      const rev14 = o.revenue14;
      return `
        <tr>
          <td><strong>${esc(o.name)}</strong><div class="prod-meta">${esc(o.outletCode)} · ${esc(o.location)}</div></td>
          <td>${esc(biz ? biz.name : '')}</td>
          <td class="tabular">${o.productCount}</td>
          <td class="tabular">${stock}</td>
          <td class="tabular">${sold14}</td>
          <td class="tabular">${formatINR(rev14)}</td>
          <td>${statusPillHtml(o.health)}</td>
        </tr>
      `;
    }).join('');

    // Report lists ranked by Java (Stream API in InventoryManager)
    const topSellers = store.summary.topSellers.map(findProduct).filter(Boolean);
    const deadSlow = store.summary.slowMovers.map(findProduct).filter(Boolean);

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
              <thead><tr><th>Outlet</th><th>Business</th><th>Products</th><th>Stock Units</th><th>14d Sold</th><th>14d Est. Revenue</th><th>Health</th></tr></thead>
              <tbody>${matrixRows}</tbody>
            </table>
          </div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div><h3>Top Selling Products (14-Day Volume)</h3></div>
          </div>
          <div class="table-wrap">
            <table class="data-table">
              <thead><tr><th>Product</th><th>Outlet</th><th>14d Units</th><th>Avg/Day</th></tr></thead>
              <tbody>
                ${topSellers.map(p => `
                  <tr>
                    <td><strong>${esc(p.name)}</strong></td>
                    <td class="nowrap"><span class="status-pill neutral">${esc(p.outletCode)}</span></td>
                    <td class="tabular nowrap">${p.sold14}</td>
                    <td class="tabular nowrap">${p.forecast.ads.toFixed(1)}/d</td>
                  </tr>
                `).join('')}
              </tbody>
            </table>
          </div>
        </div>

        <div class="bento-card span-6">
          <div class="panel-head">
            <div><h3>Slow &amp; Zero-Sales Products</h3><p class="panel-sub">Items with &le; 0.2 daily avg sales or no recorded sales yet</p></div>
          </div>
          ${deadSlow.length === 0
            ? `<div class="empty-state"><p>No slow-moving products in this scope.</p></div>`
            : `<div class="table-wrap">
                <table class="data-table">
                  <thead><tr><th>Product</th><th>Outlet</th><th>Stock Held</th><th>Stock Value</th></tr></thead>
                  <tbody>
                    ${deadSlow.map(p => `
                      <tr>
                        <td><strong>${esc(p.name)}</strong></td>
                        <td class="nowrap"><span class="status-pill neutral">${esc(p.outletCode)}</span></td>
                        <td class="tabular nowrap">${p.stock} ${esc(p.unit)}</td>
                        <td class="tabular nowrap">${formatINR(p.stockValue)}</td>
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
              <button type="button" class="btn btn-sm ${appState.datasetMode === 'custom' ? 'btn-primary' : 'btn-secondary'}" data-switch-dataset="custom">My Businesses (${store.datasetSizes.custom.businesses})</button>
            </div>
            <span class="field-hint">Both datasets are stored in MySQL by the Java server, side by side.</span>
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
          <h3>Java Server &amp; MySQL Database</h3>
          <p style="font-size:13.5px;color:var(--ink-secondary);line-height:1.6;">
            This website talks to the StockHome Java server through a REST API. Every sale, restock, transfer and edit is calculated in Java and saved in MySQL through JDBC.
          </p>
          <div style="background:var(--ivory);border:1px solid var(--border);border-radius:var(--radius-sm);padding:14px;font-size:12.5px;display:flex;flex-direction:column;gap:6px;">
            <strong>Running the project</strong>
            <span><code>run.bat</code> &rarr; Compiles and starts the server at http://localhost:8085</span>
            <span><code>run.bat --check</code> &rarr; Runs the 14 SelfCheck verification tests</span>
            <span><code>db.properties</code> &rarr; Your local MySQL username and password</span>
            <span><code>schema.sql</code> &rarr; Tables, created automatically on first start</span>
          </div>
          <div style="font-size:12px;color:var(--ink-muted);">
            Current Saved Data: ${store.businesses.length} business(es), ${store.outlets.length} outlet(s), ${store.products.length} product(s), Day ${store.currentDay}.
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

  /**
   * Sends the wizard to POST /api/onboarding. Java creates the business, its outlets and
   * (optionally) starter products in "My Businesses", saves them in MySQL, and returns the new ID.
   */
  async function finishOnboarding() {
    const ob = appState.onboarding;
    const fields = {
      dataset: 'custom',
      businessName: ob.businessName,
      businessType: ob.businessType,
      ownerName: ob.ownerName || 'Business Owner',
      businessId: ob.businessId || '',
      includeStarterSkus: ob.includeStarterSkus ? 'true' : 'false',
      outletCount: ob.outlets.length
    };
    ob.outlets.forEach((o, idx) => {
      fields['outletCode' + idx] = o.code || '';
      fields['outletName' + idx] = o.name || '';
      fields['outletLocation' + idx] = o.location || '';
    });

    appState.datasetMode = 'custom';
    appState.selectedBusinessId = 'ALL';
    appState.selectedOutletCode = 'ALL';
    persistPrefs();
    const data = await apiPost('/api/onboarding', fields, { noRender: true });
    if (!data) return;
    closeModal('onboardingModal');
    enterWorkspace('overview', data.createdId, 'ALL');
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

    document.getElementById('productModalTitle').textContent = editing ? `Edit ${editing.name}` : 'Add Product';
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
          <label for="pmSku">Shared Product ID *</label>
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
            <option value="PERISHABLE" ${editing?.productType === 'PERISHABLE' ? 'selected' : ''}>Perishable (2d delivery)</option>
            <option value="NON_PERISHABLE" ${!editing || editing.productType === 'NON_PERISHABLE' ? 'selected' : ''}>Non-Perishable (5d delivery)</option>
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
        <input type="text" id="saNote" class="input" value="${mode === 'sale' ? 'Quick counter sale' : 'Manual restock'}">
      </div>
    `;
    openModal('stockActionModal');
  }

  // =========================================================================
  // 19. LANDING ECOSYSTEM PARALLAX, REVEAL & EVENT WIRING
  // =========================================================================

  function updateLandingHeroMetrics() {
    const demo = activeStore().datasetSizes.demo;   // dataset sizes reported by the server
    document.getElementById('heroBizCount').textContent = `${demo.businesses} Businesses`;
    document.getElementById('heroOutletCount').textContent = `${demo.outlets} Outlets`;
    document.getElementById('heroSkuCount').textContent = `${demo.products} Products`;
  }

  function applyParisAmbiance() {
    const isSoiree = prefs.parisAmbiance === 'soiree';
    document.body.classList.toggle('ambiance-soiree', isSoiree);
    const label = isSoiree ? 'Matin' : 'Soirée';
    const lLbl = document.getElementById('landingAmbianceLabel');
    const wLbl = document.getElementById('wsAmbianceLabel');
    if (lLbl) lLbl.textContent = label;
    if (wLbl) wLbl.textContent = label;
  }

  function toggleParisAmbiance() {
    prefs.parisAmbiance = prefs.parisAmbiance === 'soiree' ? 'matin' : 'soiree';
    persistPrefs();
    applyParisAmbiance();
    showToast(prefs.parisAmbiance === 'soiree' ? 'Soirée Parisienne — Twilight lantern ambiance active.' : 'Matin de Paris — Sage morning ambiance active.', 'info');
  }

  function initParisMotesCanvas() {
    const canvas = document.getElementById('parisMotesCanvas');
    if (!canvas) return;
    const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reduced) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let width = 0;
    let height = 0;
    const motes = Array.from({ length: 34 }, () => ({
      x: Math.random(),
      y: Math.random(),
      r: 1.1 + Math.random() * 2.2,
      vx: (Math.random() - 0.5) * 0.00022,
      vy: -0.00018 - Math.random() * 0.00032,
      alpha: 0.25 + Math.random() * 0.55,
      phase: Math.random() * Math.PI * 2
    }));

    function resize() {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    }
    resize();
    window.addEventListener('resize', resize, { passive: true });

    function tick(t) {
      if (appState.surface === 'landing') {
        ctx.clearRect(0, 0, width, height);
        const isSoiree = prefs.parisAmbiance === 'soiree';
        motes.forEach(m => {
          m.x += m.vx;
          m.y += m.vy;
          if (m.y < -0.02) { m.y = 1.02; m.x = Math.random(); }
          if (m.x < -0.02) m.x = 1.02;
          if (m.x > 1.02) m.x = -0.02;
          const pulse = 0.65 + 0.35 * Math.sin(t * 0.0018 + m.phase);
          ctx.beginPath();
          ctx.arc(m.x * width, m.y * height, m.r, 0, Math.PI * 2);
          ctx.fillStyle = isSoiree
            ? `rgba(255, 226, 148, ${(m.alpha * pulse).toFixed(3)})`
            : `rgba(201, 170, 117, ${(m.alpha * 0.68 * pulse).toFixed(3)})`;
          ctx.fill();
        });
      }
      requestAnimationFrame(tick);
    }
    requestAnimationFrame(tick);
  }

  function setupLandingInteractions() {
    const stage = document.getElementById('ecosystemStage');
    const parallax = document.getElementById('ecosystemParallax');
    const focusLabel = document.getElementById('ecoActiveFocusLabel');
    const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    if (stage && parallax && !reduced) {
      stage.addEventListener('mousemove', e => {
        const rect = stage.getBoundingClientRect();
        const nx = (e.clientX - rect.left) / rect.width - 0.5;
        const ny = (e.clientY - rect.top) / rect.height - 0.5;
        parallax.style.transform = `rotateY(${(nx * 4.5).toFixed(2)}deg) rotateX(${(-ny * 3.5).toFixed(2)}deg)`;
        const wrapRect = parallax.getBoundingClientRect();
        parallax.style.setProperty('--spot-x', `${(e.clientX - wrapRect.left).toFixed(1)}px`);
        parallax.style.setProperty('--spot-y', `${(e.clientY - wrapRect.top).toFixed(1)}px`);
      });
      stage.addEventListener('mouseleave', () => {
        parallax.style.transform = 'rotateY(0deg) rotateX(0deg)';
      });
    }

    // Pavilion hover + click inspect -> jump straight to that business in Live Demo
    document.querySelectorAll('[data-eco-biz]').forEach(node => {
      const bizId = node.getAttribute('data-eco-biz');
      const inspectHover = () => {
        if (!focusLabel) return;
        const label = node.getAttribute('aria-label') || 'Selected Boutique';
        focusLabel.textContent = label;
      };
      const activate = () => {
        appState.datasetMode = 'demo';
        persistPrefs();
        enterWorkspace('overview', bizId, 'ALL');
        showToast('Opened Live Demo scoped to selected Parisian pavilion.', 'info');
      };
      node.addEventListener('mouseenter', inspectHover);
      node.addEventListener('focus', inspectHover);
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
    ['btnLandingAmbiance', 'btnWsAmbiance'].forEach(id => {
      document.getElementById(id)?.addEventListener('click', toggleParisAmbiance);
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
    document.getElementById('btnModeDemo').addEventListener('click', async () => {
      appState.datasetMode = 'demo';
      appState.selectedBusinessId = 'ALL';
      appState.selectedOutletCode = 'ALL';
      persistPrefs();
      await reloadAndRender();
      showToast('Switched to Live Demo dataset.', 'info');
    });
    document.getElementById('btnModeCustom').addEventListener('click', async () => {
      appState.datasetMode = 'custom';
      appState.selectedBusinessId = 'ALL';
      appState.selectedOutletCode = 'ALL';
      persistPrefs();
      await reloadAndRender();
      showToast('Switched to My Businesses workspace.', 'info');
    });

    // Global Business & Outlet Selectors
    document.getElementById('globalBusinessSelect').addEventListener('change', e => {
      appState.selectedBusinessId = e.target.value;
      appState.selectedOutletCode = 'ALL';
      reloadAndRender();
    });
    document.getElementById('globalOutletSelect').addEventListener('change', e => {
      appState.selectedOutletCode = e.target.value;
      reloadAndRender();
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
        return reloadAndRender();
      }
      if (t.dataset.scopeBiz) {
        appState.selectedBusinessId = t.dataset.scopeBiz;
        appState.selectedOutletCode = t.dataset.scopeOutlet || 'ALL';
        appState.activeView = normalizeViewAndTab(t.dataset.targetView || 'overview');
        return reloadAndRender();
      }
      if (t.dataset.addOutletFor) return openOutletModal(t.dataset.addOutletFor);
      if (t.dataset.editOutlet) return openOutletModal(null, t.dataset.editOutlet);
      if (t.dataset.delOutlet) {
        const code = t.dataset.delOutlet;
        return openConfirmDialog('Delete Outlet', `Remove outlet ${code} and all its products?`, () => deleteOutlet(code));
      }
      if (t.dataset.delBiz) {
        const bizId = t.dataset.delBiz;
        return openConfirmDialog('Remove Business', `Remove business ${bizId}, its outlets, and its products from this workspace?`, () => deleteBusiness(bizId));
      }
      if (t.id === 'btnOpenAddProduct') return openProductModal(null);
      if (t.dataset.editProduct) return openProductModal(t.dataset.editProduct);
      if (t.dataset.delProduct) {
        const pid = t.dataset.delProduct;
        return openConfirmDialog('Delete Product', `Delete product ${pid}?`, () => deleteProduct(pid));
      }
      if (t.dataset.quickSale) return openStockActionModal('sale', t.dataset.quickSale, 1);
      if (t.dataset.quickRestock) return openStockActionModal('restock', t.dataset.quickRestock, parseInt(t.dataset.suggest || '10', 10));
      if (t.dataset.inspectPredict) {
        appState.predictorProductId = t.dataset.inspectPredict;
        return switchView('predictor');
      }
      if (t.id === 'btnSalesUndo') return undoLastSale();
      if (t.id === 'btnSalesCloseDay') return advanceNextDay();
      if (t.dataset.setMult) return setDemandMultiplier(parseFloat(t.dataset.setMult));
      if (t.dataset.reorderFilter) {
        appState.reorderFilter = t.dataset.reorderFilter;
        return renderReorder();
      }
      if (t.id === 'btnRestockAllUrgent') return restockAllUrgent();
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
          ['ID', 'ProductCode', 'Outlet', 'Name', 'Type', 'Category', 'Price', 'Stock', 'Unit', 'AvgDailySales', 'DaysLeft', 'Urgency'],
          prods.map(p => {
            const ev = evaluateReorder(p);
            return [p.id, p.sku, p.outletCode, p.name, p.productType, p.category, p.price, p.stock, p.unit, ev.ads.toFixed(2), ev.daysLeft, ev.urgency];
          })
        );
      }
      if (t.id === 'btnExportReorderCsv') {
        const q = generateUrgencyQueue();
        return downloadCsv('stockhome_restock_queue.csv',
          ['Rank', 'Outlet', 'ProductCode', 'Name', 'Urgency', 'Stock', 'AvgDailySales', 'DaysLeft', 'ReorderLevel', 'SuggestedRestock', 'Reason'],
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
          isDemo ? 'Restore FreshMart, UrbanWear & TechHub back to Day 1 defaults?' : 'Delete all custom businesses, outlets, and products in My Businesses?',
          () => resetActiveDataset()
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
        const label = document.getElementById('predictorMultLabel');
        if (label) label.textContent = (parseInt(e.target.value, 10) / 100).toFixed(2) + 'x';
      }
    });

    ws.addEventListener('change', e => {
      if (e.target.id === 'invCategoryFilter') { appState.inventoryCategory = e.target.value; renderInventory(); }
      if (e.target.id === 'invTypeFilter') { appState.inventoryType = e.target.value; renderInventory(); }
      if (e.target.id === 'invUrgencyFilter') { appState.inventoryUrgency = e.target.value; renderInventory(); }
      if (e.target.id === 'invSortSelect') { appState.inventorySort = e.target.value; renderInventory(); }
      if (e.target.id === 'predictorProdSelect') { appState.predictorProductId = e.target.value; renderPredictor(); }
      if (e.target.id === 'predictorMultSlider') setDemandMultiplier(parseInt(e.target.value, 10) / 100);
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

    // Outlet Form Submit -> POST /api/outlet (create, or edit when editCode is set)
    document.getElementById('outletForm').addEventListener('submit', async e => {
      e.preventDefault();
      const editCode = document.getElementById('omEditCode').value;
      const fields = {
        name: document.getElementById('omName').value.trim(),
        location: document.getElementById('omLocation').value.trim() || 'Main Branch'
      };
      if (editCode) {
        fields.editCode = editCode;
      } else {
        fields.businessId = document.getElementById('omBizSelect').value;
        fields.outletCode = document.getElementById('omCode').value.trim().toUpperCase();
      }
      if (await apiPost('/api/outlet', fields)) closeModal('outletModal');
    });

    // Product Form Submit -> POST /api/product (create, or edit when editId is set)
    document.getElementById('productForm').addEventListener('submit', async e => {
      e.preventDefault();
      const editId = document.getElementById('pmEditId').value;
      const fields = {
        outletCode: document.getElementById('pmOutlet').value,
        sku: document.getElementById('pmSku').value.trim().toUpperCase(),
        name: document.getElementById('pmName').value.trim(),
        productType: document.getElementById('pmType').value,
        category: document.getElementById('pmCategory').value.trim(),
        unit: document.getElementById('pmUnit').value.trim() || 'pcs',
        price: document.getElementById('pmPrice').value,
        stock: document.getElementById('pmStock').value,
        attributeNote: document.getElementById('pmNote').value.trim()
      };
      if (editId) {
        fields.editId = editId;
      } else {
        fields.seedAvg = document.getElementById('pmSeedAvg')?.value || '0';
      }
      if (await apiPost('/api/product', fields)) closeModal('productModal');
    });

    // Quick Stock Action Form -> sale or restock
    document.getElementById('stockActionForm').addEventListener('submit', async e => {
      e.preventDefault();
      const mode = document.getElementById('saMode').value;
      const pid = document.getElementById('saProdId').value;
      const qty = document.getElementById('saQty').value;
      const note = document.getElementById('saNote').value;
      const ok = mode === 'sale' ? await recordSale(pid, qty, note) : await restockProduct(pid, qty, note);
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

  async function init() {
    if (prefs.compactDensity) document.body.classList.add('density-compact');
    applyParisAmbiance();
    initParisMotesCanvas();
    setupLandingInteractions();
    bindGlobalEvents();
    await loadState();   // first data from the Java server (shows a message if it is not running)
    updateLandingHeroMetrics();
    syncGlobalTopbar();
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
