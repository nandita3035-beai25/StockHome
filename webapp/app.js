/**
 * StockHome — Smart Inventory Demand Predictor (Web Frontend)
 * Pure Vanilla JavaScript (ES6+), Inline SVG Visuals, Accessible Modals & Charts.
 * Mirrors Java 8 business logic (14-day Linear WMA, ROP, Urgency Tiers, Undo Stack, closeDay).
 */

(function () {
  'use strict';

  // =========================================================================
  // 1. DATA MODEL & SEEDED CATALOG (DO NOT ALTER FORMULAS OR STATE SHAPE)
  // =========================================================================

  const BOUTIQUES = {
    FOOD: { code: 'FOOD', name: 'The Botanical Cafe', category: 'Artisan Food & Bakery', color: '#C9655C', node: 'shopNodeFood' },
    ELEC: { code: 'ELEC', name: 'Studio Nordics Tech', category: 'Acoustics & Workspace', color: '#3F658D', node: 'shopNodeElec' },
    FASH: { code: 'FASH', name: 'Maison Atelier', category: 'Linen & Apparel', color: '#845B78', node: 'shopNodeFash' },
    GROC: { code: 'GROC', name: 'The Rustic Harvest', category: 'Organic Essentials', color: '#3F7252', node: 'shopNodeGroc' }
  };

  const INITIAL_PRODUCTS = [
    { id: 'F101', name: 'Artisan Brioche Burger', price: 299.00, stock: 35, zone: 'FOOD', isPerishable: true, shelfLife: 2, history: [25, 28, 30, 27, 32, 35, 40, 38, 42, 45, 48, 50, 52, 55] },
    { id: 'F102', name: 'Truffle Mushroom Tart', price: 499.00, stock: 80, zone: 'FOOD', isPerishable: true, shelfLife: 3, history: [10, 12, 11, 14, 12, 15, 13, 16, 14, 15, 17, 18, 19, 20] },
    { id: 'F103', name: 'Sparkling Jasmine Tea', price: 180.00, stock: 240, zone: 'FOOD', isPerishable: true, shelfLife: 4, history: [15, 16, 15, 18, 17, 20, 19, 22, 21, 20, 24, 25, 23, 26] },
    { id: 'F104', name: 'Cardamom Fig Mousse', price: 220.00, stock: 50, zone: 'FOOD', isPerishable: true, shelfLife: 5, history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },

    { id: 'E201', name: 'Walnut ANC Headphones', price: 3499.00, stock: 20, zone: 'ELEC', isPerishable: false, warranty: 24, history: [8, 9, 10, 12, 11, 14, 15, 16, 18, 20, 22, 25, 24, 28] },
    { id: 'E202', name: 'Minimalist E-Ink Watch', price: 4999.00, stock: 110, zone: 'ELEC', isPerishable: false, warranty: 24, history: [4, 5, 4, 6, 5, 7, 6, 8, 7, 8, 9, 8, 10, 10] },
    { id: 'E203', name: 'Brass Mechanical Keyboard', price: 2899.00, stock: 35, zone: 'ELEC', isPerishable: false, warranty: 12, history: [3, 4, 5, 4, 6, 5, 7, 6, 8, 7, 8, 9, 8, 10] },
    { id: 'E204', name: 'Braided Audio Adapter', price: 399.00, stock: 75, zone: 'ELEC', isPerishable: false, warranty: 6, history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },

    { id: 'S301', name: 'Washed Linen Overshirt', price: 1999.00, stock: 15, zone: 'FASH', isPerishable: false, warranty: 6, history: [5, 6, 7, 8, 7, 9, 8, 10, 11, 12, 11, 13, 14, 15] },
    { id: 'S302', name: 'Organic Raw Cotton Tee', price: 699.00, stock: 190, zone: 'FASH', isPerishable: false, warranty: 3, history: [10, 12, 14, 15, 13, 16, 18, 17, 19, 20, 22, 21, 23, 25] },
    { id: 'S303', name: 'Merino Wool Knit Hoodie', price: 2499.00, stock: 25, zone: 'FASH', isPerishable: false, warranty: 6, history: [2, 3, 2, 4, 3, 5, 4, 5, 6, 5, 6, 7, 6, 8] },
    { id: 'S304', name: 'Pleated Corduroy Trousers', price: 1499.00, stock: 55, zone: 'FASH', isPerishable: false, warranty: 3, history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0] },

    { id: 'G401', name: 'Grass-Fed A2 Farm Milk', price: 75.00, stock: 45, zone: 'GROC', isPerishable: true, shelfLife: 5, history: [30, 32, 35, 38, 40, 42, 45, 48, 50, 52, 55, 58, 60, 65] },
    { id: 'G402', name: 'Ancient Grain Sourdough', price: 140.00, stock: 95, zone: 'GROC', isPerishable: true, shelfLife: 3, history: [12, 14, 15, 16, 18, 17, 20, 19, 22, 24, 23, 25, 27, 30] },
    { id: 'G403', name: 'Coarse Mineral Sea Salt', price: 95.00, stock: 160, zone: 'GROC', isPerishable: false, warranty: 36, history: [3, 4, 3, 5, 4, 5, 4, 6, 5, 6, 5, 7, 6, 7] },
    { id: 'G404', name: 'Roasted Botanical Seeds', price: 120.00, stock: 65, zone: 'GROC', isPerishable: true, shelfLife: 60, history: [0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0] }
  ];

  const STORAGE_KEY = 'stockhome_inventory_state_v2';
  const TOUR_STORAGE_KEY = 'stockhome_tour_offered_v1';
  const THEME_STORAGE_KEY = 'stockhome_theme_pref_v1';

  const prefersReducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  function detectInitialThemeDark() {
    try {
      const explicit = localStorage.getItem(THEME_STORAGE_KEY);
      if (explicit === 'dark') return true;
      if (explicit === 'light') return false;
      if (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) {
        return true;
      }
    } catch (e) {}
    return false;
  }

  function createFreshState() {
    return {
      products: INITIAL_PRODUCTS.map(p => ({
        ...p,
        history: [...p.history],
        todaysSales: 0
      })),
      currentDay: 1,
      undoStack: [],
      demandMultiplier: 1.0,
      soundEnabled: true,
      twilightMode: detectInitialThemeDark(),
      activeTab: 'tab-overview',
      activeReportSub: 'tab-top-sellers',
      simulation: {
        active: false,
        intervalId: null,
        intervalMs: 1200,
        ticks: 0,
        purchases: 0,
        stockouts: 0
      }
    };
  }

  function loadPersistedState() {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (parsed && Array.isArray(parsed.products) && parsed.products.length > 0) {
          const fresh = createFreshState();
          const savedTheme = localStorage.getItem(THEME_STORAGE_KEY);
          return {
            ...fresh,
            products: parsed.products.map(p => ({
              ...p,
              history: Array.isArray(p.history) ? p.history : [],
              todaysSales: typeof p.todaysSales === 'number' ? p.todaysSales : 0
            })),
            currentDay: typeof parsed.currentDay === 'number' && parsed.currentDay >= 1 ? parsed.currentDay : 1,
            undoStack: Array.isArray(parsed.undoStack) ? parsed.undoStack.slice(-20) : [],
            demandMultiplier: typeof parsed.demandMultiplier === 'number' ? parsed.demandMultiplier : 1.0,
            soundEnabled: parsed.soundEnabled !== undefined ? Boolean(parsed.soundEnabled) : true,
            twilightMode: savedTheme ? (savedTheme === 'dark') : (parsed.twilightMode !== undefined ? Boolean(parsed.twilightMode) : fresh.twilightMode),
            activeTab: parsed.activeTab || 'tab-overview',
            activeReportSub: parsed.activeReportSub || 'tab-top-sellers'
          };
        }
      }
    } catch (e) {
      console.warn('Unable to load from localStorage; using fresh state', e);
    }
    return createFreshState();
  }

  const state = loadPersistedState();

  // UI view state (sorting & selected product trend — ephemeral UI concerns)
  const uiState = {
    catalogSortKey: 'daysLeft',
    catalogSortDir: 'asc',
    trendProductId: 'F101',
    hasAnimatedKpis: false,
    removedUndoItem: null,
    activeModalOpener: null
  };

  function saveStateToStorage() {
    try {
      const payload = {
        products: state.products,
        currentDay: state.currentDay,
        undoStack: state.undoStack.slice(-20),
        demandMultiplier: state.demandMultiplier,
        soundEnabled: state.soundEnabled,
        twilightMode: state.twilightMode,
        activeTab: state.activeTab,
        activeReportSub: state.activeReportSub
      };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch (e) {
      console.warn('Unable to save to localStorage', e);
    }
  }

  function resetStateToFactory() {
    if (state.simulation.active) stopSimulation();
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch (e) {}
    const fresh = createFreshState();
    state.products = fresh.products;
    state.currentDay = fresh.currentDay;
    state.undoStack = [];
    state.demandMultiplier = 1.0;
    uiState.hasAnimatedKpis = false;
    const slider = document.getElementById('sliderDemandMultiplier');
    if (slider) {
      slider.value = 100;
      document.getElementById('multiplierSliderText').textContent = '1.00x Dynamic Surge';
    }
    saveStateToStorage();
    playSound('bell');
    logActivity('Reset inventory and sales history to Factory Demo defaults.', 'restock');
    showToast('Inventory reset to factory demo values.', 'info');
    updateAllViews();
  }

  // =========================================================================
  // 2. MATHEMATICAL FORECASTING LOGIC (MIRRORS JAVA BACKEND)
  // =========================================================================

  function calculateWeightedAvg(product) {
    const history = product.history;
    if (!history || history.length === 0) return 0;
    const slice = history.slice(-14);
    const n = slice.length;
    let weightedSum = 0;
    let totalWeight = 0;
    for (let i = 0; i < n; i++) {
      const weight = i + 1;
      weightedSum += weight * slice[i];
      totalWeight += weight;
    }
    const baseWma = totalWeight > 0 ? (weightedSum / totalWeight) : 0;
    return baseWma * state.demandMultiplier;
  }

  function getLeadTimeDays(product) {
    return product.isPerishable ? 2 : 5;
  }

  function getSafetyStock(product) {
    const daily = calculateWeightedAvg(product);
    const multiplier = product.isPerishable ? 1.5 : 3.0;
    return Math.ceil(daily * multiplier);
  }

  function estimateDaysUntilStockout(product) {
    const daily = calculateWeightedAvg(product);
    if (daily <= 0.001) return 999;
    return Math.max(0, Math.floor(product.stock / daily));
  }

  function getUrgencyLevel(product) {
    const days = estimateDaysUntilStockout(product);
    if (days <= 2) return 'CRITICAL';
    if (days <= 5) return 'WARNING';
    return 'SAFE';
  }

  function evaluateReorder(product) {
    const daily = calculateWeightedAvg(product);
    const daysLeft = estimateDaysUntilStockout(product);
    const urgency = getUrgencyLevel(product);
    const leadTime = getLeadTimeDays(product);
    const safetyStock = getSafetyStock(product);
    const rop = (daily * leadTime) + safetyStock;
    const reviewCycleDays = 7;
    const targetStock = ((leadTime + reviewCycleDays) * daily) + safetyStock;

    let suggestedQty = 0;
    let rationale = '';

    if (product.stock <= rop) {
      suggestedQty = Math.max(10, Math.ceil(targetStock - product.stock));
      rationale = `Stock below ROP (${Math.round(rop)} units). Reorder ${suggestedQty} units for ${leadTime}d lead time + buffer.`;
    } else {
      suggestedQty = 0;
      rationale = 'Inventory level is healthy and above Reorder Point.';
    }

    return {
      product,
      currentStock: product.stock,
      dailyRate: daily,
      daysLeft,
      urgency,
      leadTime,
      safetyStock,
      suggestedQty,
      rationale
    };
  }

  function getZoneHealth(zoneCode) {
    const prods = state.products.filter(p => p.zone === zoneCode);
    if (prods.length === 0) return 'SAFE';
    let hasWarning = false;
    for (const p of prods) {
      const days = estimateDaysUntilStockout(p);
      if (days <= 2) return 'CRITICAL';
      if (days <= 5) hasWarning = true;
    }
    return hasWarning ? 'WARNING' : 'SAFE';
  }

  function getOverallMallHealth() {
    for (const code of Object.keys(BOUTIQUES)) {
      if (getZoneHealth(code) === 'CRITICAL') return 'CRITICAL';
    }
    for (const code of Object.keys(BOUTIQUES)) {
      if (getZoneHealth(code) === 'WARNING') return 'WARNING';
    }
    return 'SAFE';
  }

  function getTotalUnitsSold(product) {
    return product.history.reduce((a, b) => a + b, 0);
  }

  // =========================================================================
  // 3. UI HELPERS: SVG ICONS, BADGES, AUDIO, TOASTS & CONFIRM DIALOG
  // =========================================================================

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function svgIcon(id, cls = 'icon') {
    return `<svg class="${cls}" aria-hidden="true"><use href="#${id}"/></svg>`;
  }

  function renderStatusBadge(urgency) {
    const lower = urgency.toLowerCase();
    const iconId = urgency === 'CRITICAL' ? 'ico-alert' : (urgency === 'WARNING' ? 'ico-warn' : 'ico-check');
    return `<span class="status-pill ${lower}">${svgIcon(iconId)}<span>${urgency}</span></span>`;
  }

  let audioCtx = null;
  function initAudio() {
    if (!audioCtx) {
      const AudioContext = window.AudioContext || window.webkitAudioContext;
      if (AudioContext) audioCtx = new AudioContext();
    }
    if (audioCtx && audioCtx.state === 'suspended') {
      audioCtx.resume();
    }
  }

  function playSoftChime(freq = 587.33, duration = 0.35, gainLevel = 0.05) {
    if (!state.soundEnabled) return;
    try {
      initAudio();
      if (!audioCtx) return;
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(freq, audioCtx.currentTime);
      gain.gain.setValueAtTime(gainLevel, audioCtx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.0001, audioCtx.currentTime + duration);
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start();
      osc.stop(audioCtx.currentTime + duration);
    } catch (e) {}
  }

  function playSound(type) {
    if (!state.soundEnabled) return;
    if (type === 'chime') {
      playSoftChime(659.25, 0.35, 0.045);
      setTimeout(() => playSoftChime(880.0, 0.4, 0.035), 90);
    } else if (type === 'bell') {
      playSoftChime(523.25, 0.5, 0.06);
    } else if (type === 'pop') {
      playSoftChime(440.0, 0.14, 0.03);
    }
  }

  function showToast(message, type = 'info', actionOpt = null) {
    const stack = document.getElementById('toastStack');
    if (!stack) return;
    while (stack.children.length >= 4) {
      stack.firstElementChild.remove();
    }

    const iconMap = {
      success: 'ico-check',
      warning: 'ico-warn',
      error: 'ico-alert',
      info: 'ico-info'
    };

    const toast = document.createElement('div');
    toast.className = `toast-msg ${type}`;
    toast.setAttribute('role', type === 'error' ? 'alert' : 'status');

    const safeMsg = escapeHtml(message);
    toast.innerHTML = `
      <span class="toast-icon">${svgIcon(iconMap[type] || 'ico-info')}</span>
      <div class="toast-body">${safeMsg}</div>
      <div class="toast-actions">
        ${actionOpt ? `<button type="button" class="btn btn--secondary btn--sm toast-action-btn">${escapeHtml(actionOpt.label)}</button>` : ''}
        <button type="button" class="modal-btn-close toast-close-btn" aria-label="Dismiss notification">&times;</button>
      </div>
      <div class="toast-progress" aria-hidden="true"></div>
    `;

    const dismiss = () => {
      if (!toast.parentNode) return;
      toast.style.opacity = '0';
      toast.style.transition = 'opacity 0.2s ease';
      setTimeout(() => toast.remove(), 200);
    };

    if (actionOpt && typeof actionOpt.onClick === 'function') {
      toast.querySelector('.toast-action-btn').onclick = () => {
        actionOpt.onClick();
        dismiss();
      };
    }
    toast.querySelector('.toast-close-btn').onclick = dismiss;
    stack.appendChild(toast);

    setTimeout(dismiss, 3600);
  }

  function logActivity(text, type = 'system') {
    const auditEl = document.getElementById('tickerAuditPill');
    if (auditEl) auditEl.textContent = text;

    const feed = document.getElementById('simEventFeed');
    if (feed) {
      const entry = document.createElement('div');
      entry.className = `feed-entry ${type}`;
      const time = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' });
      entry.textContent = `[${time}] ${text}`;
      feed.prepend(entry);
      while (feed.children.length > 25) feed.lastElementChild.remove();
    }
  }

  // Accessible Confirmation Modal
  let confirmCallback = null;
  function openConfirmDialog({ title, message, confirmLabel = 'Confirm', onConfirm }) {
    const titleEl = document.getElementById('confirmTitle');
    const msgEl = document.getElementById('confirmMessage');
    const proceedBtn = document.getElementById('btnConfirmProceed');
    if (!titleEl || !msgEl || !proceedBtn) return;

    titleEl.textContent = title;
    msgEl.textContent = message;
    proceedBtn.textContent = confirmLabel;
    confirmCallback = onConfirm;
    openModal('modalConfirm');
  }

  // =========================================================================
  // 4. 2D SVG PROMENADE ENGINE (KEYBOARD ACCESSIBLE & REDUCED MOTION SAFE)
  // =========================================================================

  class StrollingVisitor {
    constructor(id) {
      this.id = id;
      this.x = 440 + Math.random() * 220;
      this.y = 120 + Math.random() * 340;
      this.targetX = this.x;
      this.targetY = this.y;
      this.speed = 0.45 + Math.random() * 0.4;
      this.coatColor = ['#2F567E', '#3F7252', '#C49A6C', '#845B78', '#6B635A'][Math.floor(Math.random() * 5)];
      this.element = this.createSvgElement();
    }

    createSvgElement() {
      const g = document.createElementNS('http://www.w3.org/2000/svg', 'g');
      const shadow = document.createElementNS('http://www.w3.org/2000/svg', 'ellipse');
      shadow.setAttribute('cx', '0');
      shadow.setAttribute('cy', '14');
      shadow.setAttribute('rx', '7');
      shadow.setAttribute('ry', '3');
      shadow.setAttribute('fill', '#2D2823');
      shadow.setAttribute('opacity', '0.14');

      const body = document.createElementNS('http://www.w3.org/2000/svg', 'rect');
      body.setAttribute('x', '-5');
      body.setAttribute('y', '-2');
      body.setAttribute('width', '10');
      body.setAttribute('height', '13');
      body.setAttribute('rx', '3');
      body.setAttribute('fill', this.coatColor);

      const head = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
      head.setAttribute('cx', '0');
      head.setAttribute('cy', '-7');
      head.setAttribute('r', '5');
      head.setAttribute('fill', '#E8D4C0');

      g.appendChild(shadow);
      g.appendChild(body);
      g.appendChild(head);
      g.setAttribute('transform', `translate(${this.x.toFixed(1)}, ${this.y.toFixed(1)})`);
      return g;
    }

    update() {
      const dx = this.targetX - this.x;
      const dy = this.targetY - this.y;
      const dist = Math.hypot(dx, dy);
      if (dist < 4) {
        this.targetX = 400 + Math.random() * 300;
        this.targetY = 80 + Math.random() * 420;
      } else {
        this.x += (dx / dist) * this.speed;
        this.y += (dy / dist) * this.speed;
      }
      this.element.setAttribute('transform', `translate(${this.x.toFixed(1)}, ${this.y.toFixed(1)})`);
    }
  }

  const visitors = [];
  const visitorsLayer = document.getElementById('visitorsLayer');

  function showPromenadeTooltip(zoneCode, nodeEl) {
    const tooltip = document.getElementById('promenadeTooltip');
    const container = document.getElementById('promenadeContainer');
    const b = BOUTIQUES[zoneCode];
    if (!tooltip || !container || !b) return;

    const prods = state.products.filter(p => p.zone === zoneCode);
    const totalUnits = prods.reduce((sum, p) => sum + p.stock, 0);
    const health = getZoneHealth(zoneCode);

    tooltip.innerHTML = `
      <div style="font-weight:700; margin-bottom:2px;">${escapeHtml(b.name)}</div>
      <div>${prods.length} SKUs &bull; ${totalUnits} units &bull; <strong>${health}</strong></div>
      <div style="opacity:0.8; margin-top:2px;">Click or press Enter to inspect</div>
    `;

    const cRect = container.getBoundingClientRect();
    const nRect = nodeEl.getBoundingClientRect();
    const left = Math.max(8, Math.min(nRect.left - cRect.left + 12, cRect.width - 210));
    const top = Math.max(8, Math.min(nRect.top - cRect.top - 10, cRect.height - 80));
    tooltip.style.left = `${left}px`;
    tooltip.style.top = `${top}px`;
    tooltip.classList.add('visible');
  }

  function hidePromenadeTooltip() {
    const tooltip = document.getElementById('promenadeTooltip');
    if (tooltip) tooltip.classList.remove('visible');
  }

  function initPromenadeArtwork() {
    if (visitorsLayer) {
      for (let i = 0; i < 6; i++) {
        const v = new StrollingVisitor(i);
        visitors.push(v);
        visitorsLayer.appendChild(v.element);
      }
    }

    if (!prefersReducedMotion) {
      function animatePromenade() {
        visitors.forEach(v => v.update());
        requestAnimationFrame(animatePromenade);
      }
      requestAnimationFrame(animatePromenade);
    }

    document.querySelectorAll('.shop-node').forEach(node => {
      const zone = node.getAttribute('data-zone');
      node.addEventListener('click', () => {
        playSound('pop');
        openBoutiqueInspectionModal(zone, node);
      });
      node.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          playSound('pop');
          openBoutiqueInspectionModal(zone, node);
        }
      });
      node.addEventListener('mouseenter', () => showPromenadeTooltip(zone, node));
      node.addEventListener('focus', () => showPromenadeTooltip(zone, node));
      node.addEventListener('mouseleave', hidePromenadeTooltip);
      node.addEventListener('blur', hidePromenadeTooltip);
    });
  }

  let isVanInTransit = false;
  function dispatchCourierVan(targetZone) {
    const van = document.getElementById('courierVan');
    if (!van || isVanInTransit) return;
    if (prefersReducedMotion) return;
    isVanInTransit = true;
    playSound('bell');

    van.style.display = 'block';
    let progress = 0;
    const startX = -90;
    const endX = targetZone === 'FOOD' || targetZone === 'FASH' ? 270 : 810;
    const targetY = targetZone === 'FOOD' || targetZone === 'ELEC' ? 140 : 420;

    const interval = setInterval(() => {
      progress += 0.025;
      const currentX = startX + (endX - startX) * progress;
      van.setAttribute('transform', `translate(${currentX.toFixed(1)}, ${targetY})`);
      if (progress >= 1) {
        clearInterval(interval);
        setTimeout(() => {
          van.style.display = 'none';
          isVanInTransit = false;
        }, 900);
      }
    }, 25);
  }

  // =========================================================================
  // 5. INVENTORY MUTATION OPERATIONS
  // =========================================================================

  function recordSale(productId, quantity) {
    const product = state.products.find(p => p.id === productId);
    if (!product) return false;
    if (!Number.isInteger(quantity) || quantity <= 0) {
      showToast('Quantity must be at least 1.', 'warning');
      return false;
    }
    if (product.stock < quantity) {
      showToast(`Stockout: Only ${product.stock} units available for '${product.name}'.`, 'error');
      return false;
    }

    product.stock -= quantity;
    product.todaysSales = (product.todaysSales || 0) + quantity;
    const totalAmount = quantity * product.price;

    state.undoStack.push({
      id: product.id,
      name: product.name,
      quantity,
      amount: totalAmount,
      timestamp: Date.now()
    });
    if (state.undoStack.length > 20) {
      state.undoStack.shift();
    }

    playSound('chime');
    logActivity(`Checkout: ${quantity}x '${product.name}' (₹${totalAmount.toFixed(2)}). Stock left: ${product.stock}`, 'sale');
    showToast(`Sold ${quantity}x ${product.name} (₹${totalAmount.toFixed(2)})`, 'success', {
      label: 'Undo',
      onClick: undoLastSale
    });

    saveStateToStorage();
    updateAllViews();
    return true;
  }

  function restockProduct(productId, quantity) {
    const product = state.products.find(p => p.id === productId);
    if (!product || !Number.isInteger(quantity) || quantity <= 0) return false;

    product.stock += quantity;
    dispatchCourierVan(product.zone);
    logActivity(`Restocked +${quantity} units to '${product.name}'. In stock: ${product.stock}`, 'restock');
    showToast(`Replenished +${quantity} units of ${product.name}.`, 'success');

    saveStateToStorage();
    updateAllViews();
    return true;
  }

  function undoLastSale() {
    if (state.undoStack.length === 0) {
      showToast('No recent sales transactions to undo.', 'warning');
      return;
    }

    const tx = state.undoStack[state.undoStack.length - 1];
    const product = state.products.find(p => p.id === tx.id);
    if (!product) {
      state.undoStack.pop();
      showToast('Product associated with that sale no longer exists.', 'warning');
      return;
    }

    state.undoStack.pop();
    product.stock += tx.quantity;
    product.todaysSales = Math.max(0, (product.todaysSales || 0) - tx.quantity);

    playSound('pop');
    logActivity(`Reverted Sale: Restored ${tx.quantity} units of '${tx.name}'`);
    showToast(`Reverted: +${tx.quantity} ${tx.name} returned to shelf.`, 'info');
    saveStateToStorage();
    updateAllViews();
  }

  function addProduct(newProduct) {
    if (newProduct.todaysSales === undefined) newProduct.todaysSales = 0;
    if (!Array.isArray(newProduct.history)) newProduct.history = new Array(14).fill(0);
    state.products.push(newProduct);
    uiState.trendProductId = newProduct.id;
    playSound('bell');
    logActivity(`Registered SKU [${newProduct.id}] ${newProduct.name} in ${newProduct.zone}`);
    showToast(`Registered [${newProduct.id}] ${newProduct.name}`, 'success');
    saveStateToStorage();
    updateAllViews();
  }

  function removeProduct(productId) {
    const idx = state.products.findIndex(p => p.id === productId);
    if (idx !== -1) {
      const removed = state.products.splice(idx, 1)[0];
      uiState.removedUndoItem = { product: removed, index: idx };
      playSound('pop');
      logActivity(`Removed SKU: [${removed.id}] ${removed.name}`);
      saveStateToStorage();
      updateAllViews();
      showToast(`Removed SKU ${removed.name}`, 'warning', {
        label: 'Undo',
        onClick: () => {
          if (uiState.removedUndoItem) {
            const { product, index } = uiState.removedUndoItem;
            state.products.splice(Math.min(index, state.products.length), 0, product);
            uiState.removedUndoItem = null;
            saveStateToStorage();
            updateAllViews();
            showToast(`Restored ${product.name}`, 'success');
          }
        }
      });
    }
  }

  function nextDay() {
    const closedDay = state.currentDay || 1;
    state.products.forEach(p => {
      const today = p.todaysSales || 0;
      if (!Array.isArray(p.history)) p.history = [];
      p.history.push(today);
      while (p.history.length > 14) {
        p.history.shift();
      }
      p.todaysSales = 0;
    });

    state.currentDay = closedDay + 1;
    saveStateToStorage();
    playSound('bell');
    logActivity(`Day ${closedDay} closed -> Day ${state.currentDay}. 14-day history updated.`);
    showToast(`Advanced to Day ${state.currentDay}. Daily sales archived into 14-day history.`, 'info');
    updateAllViews();
  }

  // =========================================================================
  // 6. TRAFFIC SIMULATION ENGINE
  // =========================================================================

  function toggleSimulation() {
    if (state.simulation.active) stopSimulation();
    else startSimulation();
  }

  function startSimulation() {
    state.simulation.active = true;
    const btn = document.getElementById('btnToggleSim');
    if (btn) {
      btn.textContent = 'Pause Simulation';
      btn.classList.add('active');
    }
    const dot = document.getElementById('simLiveDot');
    if (dot) dot.style.display = 'inline-block';
    logActivity('Footfall simulation started.');

    state.simulation.intervalId = setInterval(() => {
      simulationStep();
    }, state.simulation.intervalMs);
  }

  function stopSimulation() {
    state.simulation.active = false;
    clearInterval(state.simulation.intervalId);
    state.simulation.intervalId = null;

    const btn = document.getElementById('btnToggleSim');
    if (btn) {
      btn.textContent = 'Start Simulation';
      btn.classList.remove('active');
    }
    const dot = document.getElementById('simLiveDot');
    if (dot) dot.style.display = 'none';
    logActivity('Simulation paused.');
  }

  function simulationStep() {
    if (state.products.length === 0) return;
    state.simulation.ticks++;
    const ticksEl = document.getElementById('simValTicks');
    if (ticksEl) ticksEl.textContent = state.simulation.ticks;

    const p = state.products[Math.floor(Math.random() * state.products.length)];
    const qty = 1 + Math.floor(Math.random() * 2);

    if (p.stock >= qty) {
      p.stock -= qty;
      p.todaysSales = (p.todaysSales || 0) + qty;
      state.simulation.purchases++;
      const purchEl = document.getElementById('simValPurchases');
      if (purchEl) purchEl.textContent = state.simulation.purchases;
      logActivity(`Checkout: Customer bought ${qty}x '${p.name}' (₹${(qty * p.price).toFixed(2)})`, 'sale');
    } else {
      state.simulation.stockouts++;
      const stockoutEl = document.getElementById('simValStockouts');
      if (stockoutEl) stockoutEl.textContent = state.simulation.stockouts;
      logActivity(`Turnaway: Stockout on '${p.name}' (Req ${qty}, Left ${p.stock})`, 'stockout');
    }

    saveStateToStorage();
    updateAllViews();
  }

  // =========================================================================
  // 7. ACCESSIBLE RENDERERS & INLINE SVG DATA VISUALIZATIONS
  // =========================================================================

  function updateAllViews() {
    renderKPIs();
    renderDashboardAlertStrip();
    renderDashboardUrgentTop5();
    renderStockoutHorizonGauges();
    renderZoneComparisonChart();
    renderProductTrendSelector();
    renderProductTrendChart();
    renderSalesTrendCurve();
    renderTopSellersBars();
    renderProductCards();
    renderReordersTable();
    renderAnalyticsTable();
    renderSimulationMeters();
    updateHeaderPills();
    updatePromenadeSeals();
  }

  function updateHeaderPills() {
    const overall = getOverallMallHealth();
    const badge = document.getElementById('headerHealthBadge');
    const badgeText = document.getElementById('headerHealthText');

    if (badge && badgeText) {
      const iconId = overall === 'CRITICAL' ? 'ico-alert' : (overall === 'WARNING' ? 'ico-warn' : 'ico-check');
      badge.className = `pill-badge ${overall.toLowerCase()}`;
      const useEl = badge.querySelector('use');
      if (useEl) useEl.setAttribute('href', `#${iconId}`);
      badgeText.textContent = overall === 'CRITICAL' ? 'Critical Attention' :
                              overall === 'WARNING' ? 'Replenishment Warning' : 'Boutiques Optimal';
    }

    const dayBadge = document.getElementById('headerDayBadge');
    if (dayBadge) dayBadge.textContent = `Day ${state.currentDay || 1}`;
    const simDayLabel = document.getElementById('simDayLabel');
    if (simDayLabel) simDayLabel.textContent = `Day ${state.currentDay || 1}`;

    const criticals = state.products.filter(p => estimateDaysUntilStockout(p) <= 2);
    const ticker = document.getElementById('liveTickerText');
    if (ticker) {
      if (criticals.length > 0) {
        ticker.textContent = 'Critical Stock: ' + criticals.map(p => `[${p.id}] ${p.name} (${p.stock} left, ${estimateDaysUntilStockout(p)}d)`).join(' · ');
      } else {
        ticker.textContent = 'All 4 boutiques are operating with healthy safety stock buffers.';
      }
    }

    const reorderCount = state.products.filter(p => evaluateReorder(p).suggestedQty > 0).length;
    const chip = document.getElementById('chipReorderCount');
    if (chip) chip.textContent = reorderCount;
  }

  function renderDashboardAlertStrip() {
    const strip = document.getElementById('dashboardAlertStrip');
    const textEl = document.getElementById('dashboardAlertText');
    if (!strip || !textEl) return;

    const critCount = state.products.filter(p => estimateDaysUntilStockout(p) <= 2).length;
    const warnCount = state.products.filter(p => {
      const d = estimateDaysUntilStockout(p);
      return d > 2 && d <= 5;
    }).length;

    const useEl = strip.querySelector('use');
    if (critCount > 0) {
      strip.className = 'alert-strip';
      if (useEl) useEl.setAttribute('href', '#ico-alert');
      textEl.textContent = `${critCount} product${critCount === 1 ? '' : 's'} at CRITICAL stockout risk (<=2 days) and ${warnCount} in warning buffer.`;
    } else if (warnCount > 0) {
      strip.className = 'alert-strip warning';
      if (useEl) useEl.setAttribute('href', '#ico-warn');
      textEl.textContent = `No critical shortages. ${warnCount} product${warnCount === 1 ? '' : 's'} currently in 3-5 day warning buffer.`;
    } else {
      strip.className = 'alert-strip healthy';
      if (useEl) useEl.setAttribute('href', '#ico-check');
      textEl.textContent = 'All boutiques are optimal with >5 days of stock coverage across active SKUs.';
    }
  }

  function updatePromenadeSeals() {
    for (const [code, b] of Object.entries(BOUTIQUES)) {
      const g = document.getElementById(b.node);
      if (!g) continue;
      const health = getZoneHealth(code);
      const prods = state.products.filter(p => p.zone === code);
      const totalUnits = prods.reduce((sum, p) => sum + p.stock, 0);

      g.classList.toggle('is-critical', health === 'CRITICAL');

      const sealBg = g.querySelector('.seal-bg');
      const sealDot = g.querySelector('.seal-dot');
      const sealText = g.querySelector('.seal-text');
      const stockBadge = g.querySelector('.stock-badge');
      const glowRect = g.querySelector('.shop-glow-rect');

      if (stockBadge) {
        stockBadge.textContent = `${prods.length} SKUs · ${totalUnits} Units`;
      }

      if (health === 'CRITICAL') {
        if (sealBg) { sealBg.setAttribute('fill', '#FCECEB'); sealBg.setAttribute('stroke', '#A62B24'); }
        if (sealDot) sealDot.setAttribute('fill', '#A62B24');
        if (sealText) { sealText.textContent = 'CRITICAL STOCK'; sealText.setAttribute('fill', '#7A1D18'); }
        if (glowRect) { glowRect.setAttribute('fill', '#A62B24'); glowRect.setAttribute('opacity', '0.18'); }
      } else if (health === 'WARNING') {
        if (sealBg) { sealBg.setAttribute('fill', '#FDF2E2'); sealBg.setAttribute('stroke', '#8A4B08'); }
        if (sealDot) sealDot.setAttribute('fill', '#8A4B08');
        if (sealText) { sealText.textContent = 'LOW BUFFER'; sealText.setAttribute('fill', '#693705'); }
        if (glowRect) { glowRect.setAttribute('fill', '#D48B38'); glowRect.setAttribute('opacity', '0.12'); }
      } else {
        if (sealBg) { sealBg.setAttribute('fill', '#E7F4EC'); sealBg.setAttribute('stroke', '#1F6342'); }
        if (sealDot) sealDot.setAttribute('fill', '#1F6342');
        if (sealText) { sealText.textContent = 'SAFE BUFFER'; sealText.setAttribute('fill', '#164A31'); }
        if (glowRect) { glowRect.setAttribute('fill', '#1F6342'); glowRect.setAttribute('opacity', '0.08'); }
      }
    }
  }

  function animateNumber(el, target, formatter = (v) => v.toString()) {
    if (!el) return;
    if (prefersReducedMotion || uiState.hasAnimatedKpis) {
      el.textContent = formatter(target);
      return;
    }
    const startVal = 0;
    const duration = 380;
    const startTime = performance.now();
    function step(now) {
      const progress = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - progress, 3);
      const val = Math.round(startVal + (target - startVal) * eased);
      el.textContent = formatter(val);
      if (progress < 1) requestAnimationFrame(step);
    }
    requestAnimationFrame(step);
  }

  function renderKPIs() {
    const totalSkus = state.products.length;
    const crit = state.products.filter(p => estimateDaysUntilStockout(p) <= 2).length;
    const warn = state.products.filter(p => {
      const d = estimateDaysUntilStockout(p);
      return d > 2 && d <= 5;
    }).length;

    let totalSold = 0;
    let totalRevenue = 0;
    state.products.forEach(p => {
      const s = getTotalUnitsSold(p);
      totalSold += s;
      totalRevenue += s * p.price;
    });

    animateNumber(document.getElementById('metricTotalSkus'), totalSkus);
    animateNumber(document.getElementById('metricCriticalCount'), crit);
    animateNumber(document.getElementById('metricWarningCount'), warn);
    animateNumber(document.getElementById('metricUnitsSold'), totalSold, v => v.toLocaleString());
    uiState.hasAnimatedKpis = true;

    const revEl = document.getElementById('metricRevenueText');
    if (revEl) {
      revEl.textContent = `₹${totalRevenue.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 })} historical revenue`;
    }
  }

  function renderDashboardUrgentTop5() {
    const container = document.getElementById('dashboardUrgentContainer');
    if (!container) return;

    const ranked = state.products.map(p => evaluateReorder(p));
    ranked.sort((a, b) => {
      const order = { CRITICAL: 1, WARNING: 2, SAFE: 3 };
      if (order[a.urgency] !== order[b.urgency]) return order[a.urgency] - order[b.urgency];
      return a.daysLeft - b.daysLeft;
    });

    const top5 = ranked.slice(0, 5);
    if (top5.length === 0) {
      container.innerHTML = `<div class="empty-state"><h4>No products in catalog</h4><p>Add a SKU in Boutique Shelves to begin tracking demand.</p></div>`;
      return;
    }

    container.innerHTML = `
      <table class="soothing-table responsive-cards">
        <thead>
          <tr>
            <th>Rank</th>
            <th>Status</th>
            <th>SKU</th>
            <th>Product Name</th>
            <th>Stock</th>
            <th>Days Left</th>
            <th>Quick Action</th>
          </tr>
        </thead>
        <tbody>
          ${top5.map((item, i) => `
            <tr>
              <td data-label="Rank"><strong>#${i + 1}</strong></td>
              <td data-label="Status">${renderStatusBadge(item.urgency)}</td>
              <td data-label="SKU"><span class="sku-pill">${escapeHtml(item.product.id)}</span></td>
              <td data-label="Product"><strong>${escapeHtml(item.product.name)}</strong></td>
              <td data-label="Stock">${item.currentStock} units</td>
              <td data-label="Days Left">${item.daysLeft >= 999 ? 'No Sales' : `${item.daysLeft} d`}</td>
              <td data-label="Quick Action">
                <div class="table-actions-cell">
                  <button type="button" class="btn btn--secondary btn--sm dash-sell-btn" data-id="${escapeHtml(item.product.id)}">Sell 1</button>
                  <button type="button" class="btn btn--primary btn--sm dash-restock-btn" data-id="${escapeHtml(item.product.id)}" data-qty="${Math.max(25, item.suggestedQty)}">+${Math.max(25, item.suggestedQty)}</button>
                </div>
              </td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    `;

    container.querySelectorAll('.dash-sell-btn').forEach(b => {
      b.onclick = () => recordSale(b.dataset.id, 1);
    });
    container.querySelectorAll('.dash-restock-btn').forEach(b => {
      b.onclick = () => restockProduct(b.dataset.id, parseInt(b.dataset.qty, 10));
    });
  }

  // Attach hover + keyboard focus tooltip behavior to SVG chart elements
  function wireChartTooltips(container) {
    const tip = container.querySelector('.chart-tooltip');
    if (!tip) return;
    container.querySelectorAll('[data-tip]').forEach(el => {
      const show = () => {
        tip.textContent = el.getAttribute('data-tip');
        tip.classList.add('visible');
        const cRect = container.getBoundingClientRect();
        const eRect = el.getBoundingClientRect();
        const x = Math.max(8, Math.min(eRect.left - cRect.left + eRect.width / 2 - 60, cRect.width - 210));
        const y = Math.max(4, eRect.top - cRect.top - 34);
        tip.style.left = `${x}px`;
        tip.style.top = `${y}px`;
      };
      const hide = () => tip.classList.remove('visible');
      el.addEventListener('mouseenter', show);
      el.addEventListener('focus', show);
      el.addEventListener('mouseleave', hide);
      el.addEventListener('blur', hide);
    });
  }

  // Chart 1: Days-Left Bars with Colored Threshold Zones (Accessible SVG)
  function renderStockoutHorizonGauges() {
    const wrap = document.getElementById('stockoutHorizonWrapper');
    if (!wrap) return;
    const sorted = [...state.products].sort((a, b) => estimateDaysUntilStockout(a) - estimateDaysUntilStockout(b)).slice(0, 5);
    if (sorted.length === 0) {
      wrap.innerHTML = `<div class="empty-state"><p>No products available.</p></div>`;
      return;
    }

    const w = 520, h = 230;
    const padL = 148, padR = 46, padT = 18, padB = 38;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const maxScale = 15;
    const x2 = padL + (2 / maxScale) * plotW;
    const x5 = padL + (5 / maxScale) * plotW;
    const rowH = plotH / sorted.length;

    const barsSvg = sorted.map((p, idx) => {
      const days = estimateDaysUntilStockout(p);
      const capped = Math.min(maxScale, days);
      const y = padT + idx * rowH + 6;
      const barH = Math.max(14, rowH - 14);
      const barW = Math.max(8, (capped / maxScale) * plotW);
      const col = days <= 2 ? 'var(--status-crit)' : (days <= 5 ? 'var(--status-warn)' : 'var(--status-safe)');
      const label = p.name.length > 18 ? p.name.slice(0, 16) + '..' : p.name;
      const daysTxt = days >= 999 ? 'Safe' : `${days}d`;
      const tipText = `${p.name} [${p.id}]: ${days >= 999 ? 'No recent sales' : days + ' days left'} (${p.stock} units on hand)`;

      return `
        <g class="chart-bar-hit" tabindex="0" role="img" aria-label="${escapeHtml(tipText)}" data-tip="${escapeHtml(tipText)}">
          <text x="${padL - 8}" y="${y + barH / 2 + 4}" text-anchor="end" fill="var(--text-primary)" font-size="11" font-weight="600">${escapeHtml(label)}</text>
          <rect x="${padL}" y="${y}" width="${barW.toFixed(1)}" height="${barH.toFixed(1)}" rx="4" fill="${col}"/>
          <text x="${(padL + barW + 6).toFixed(1)}" y="${y + barH / 2 + 4}" fill="var(--text-secondary)" font-size="11" font-weight="700">${daysTxt}</text>
        </g>
      `;
    }).join('');

    const srRows = sorted.map(p => {
      const d = estimateDaysUntilStockout(p);
      return `<tr><td>${escapeHtml(p.name)}</td><td>${p.stock}</td><td>${d >= 999 ? 'No consumption' : d + ' days'}</td></tr>`;
    }).join('');

    wrap.innerHTML = `
      <div class="chart-tooltip" role="status" aria-live="polite"></div>
      <svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="Days left until stockout chart with Critical, Warning, and Safe zones">
        <rect x="${padL}" y="${padT}" width="${(x2 - padL).toFixed(1)}" height="${plotH}" fill="var(--status-crit-bg)" opacity="0.85"/>
        <rect x="${x2.toFixed(1)}" y="${padT}" width="${(x5 - x2).toFixed(1)}" height="${plotH}" fill="var(--status-warn-bg)" opacity="0.85"/>
        <rect x="${x5.toFixed(1)}" y="${padT}" width="${(padL + plotW - x5).toFixed(1)}" height="${plotH}" fill="var(--status-safe-bg)" opacity="0.85"/>
        <line x1="${padL}" y1="${padT}" x2="${padL}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <line x1="${padL}" y1="${padT + plotH}" x2="${padL + plotW}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        ${[0, 2, 5, 10, 15].map(t => {
          const tx = padL + (t / maxScale) * plotW;
          return `<line x1="${tx.toFixed(1)}" y1="${padT}" x2="${tx.toFixed(1)}" y2="${padT + plotH + 4}" stroke="var(--border-medium)" stroke-dasharray="3 3"/>
                  <text x="${tx.toFixed(1)}" y="${padT + plotH + 17}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10">${t}d</text>`;
        }).join('')}
        <text x="${padL + plotW / 2}" y="${h - 4}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">Days Until Stockout (Days)</text>
        ${barsSvg}
      </svg>
      <div class="chart-legend" aria-hidden="true">
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--status-crit)"></span>Critical (&le;2d)</span>
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--status-warn)"></span>Warning (3-5d)</span>
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--status-safe)"></span>Safe (&gt;5d)</span>
      </div>
      <table class="sr-only"><caption>Days left summary</caption><thead><tr><th>Product</th><th>Stock</th><th>Days Left</th></tr></thead><tbody>${srRows}</tbody></table>
    `;
    wireChartTooltips(wrap);
  }

  // Chart 2: Zone Comparison Grouped Bars (Accessible SVG)
  function renderZoneComparisonChart() {
    const wrap = document.getElementById('zoneComparisonContainer');
    if (!wrap) return;

    const zones = Object.keys(BOUTIQUES).map(code => {
      const prods = state.products.filter(p => p.zone === code);
      const stock = prods.reduce((s, p) => s + p.stock, 0);
      const sales = prods.reduce((s, p) => s + getTotalUnitsSold(p), 0);
      return { code, name: BOUTIQUES[code].name.split(' ').slice(0, 2).join(' '), stock, sales, health: getZoneHealth(code) };
    });

    const maxVal = Math.max(20, ...zones.map(z => Math.max(z.stock, z.sales)));
    const w = 520, h = 230;
    const padL = 48, padR = 16, padT = 18, padB = 42;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;
    const groupW = plotW / zones.length;
    const barW = Math.min(28, groupW / 3 - 4);

    const groupsSvg = zones.map((z, i) => {
      const cx = padL + i * groupW + groupW / 2;
      const sh = Math.max(4, (z.stock / maxVal) * plotH);
      const lh = Math.max(4, (z.sales / maxVal) * plotH);
      const tipText = `${BOUTIQUES[z.code].name}: ${z.stock} stock units vs ${z.sales} 14d sales (${z.health})`;
      return `
        <g class="chart-bar-hit" tabindex="0" role="img" aria-label="${escapeHtml(tipText)}" data-tip="${escapeHtml(tipText)}">
          <rect x="${(cx - barW - 3).toFixed(1)}" y="${(padT + plotH - sh).toFixed(1)}" width="${barW}" height="${sh.toFixed(1)}" rx="4" fill="var(--brand-primary)"/>
          <rect x="${(cx + 3).toFixed(1)}" y="${(padT + plotH - lh).toFixed(1)}" width="${barW}" height="${lh.toFixed(1)}" rx="4" fill="var(--brand-accent)"/>
          <text x="${cx.toFixed(1)}" y="${padT + plotH + 16}" text-anchor="middle" fill="var(--text-primary)" font-size="11" font-weight="600">${escapeHtml(z.name)}</text>
        </g>
      `;
    }).join('');

    const gridSvg = [0, 0.25, 0.5, 0.75, 1].map(ratio => {
      const y = padT + plotH - ratio * plotH;
      const val = Math.round(maxVal * ratio);
      return `<line x1="${padL}" y1="${y.toFixed(1)}" x2="${padL + plotW}" y2="${y.toFixed(1)}" stroke="var(--border-light)"/>
              <text x="${padL - 8}" y="${(y + 4).toFixed(1)}" text-anchor="end" fill="var(--text-tertiary)" font-size="10">${val}</text>`;
    }).join('');

    wrap.innerHTML = `
      <div class="chart-tooltip" role="status" aria-live="polite"></div>
      <svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="Grouped bar chart comparing current stock and 14-day sales across 4 mall zones">
        ${gridSvg}
        <line x1="${padL}" y1="${padT}" x2="${padL}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <line x1="${padL}" y1="${padT + plotH}" x2="${padL + plotW}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <text x="12" y="${padT + plotH / 2}" transform="rotate(-90 12 ${padT + plotH / 2})" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">Units</text>
        <text x="${padL + plotW / 2}" y="${h - 4}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">Retail Boutiques</text>
        ${groupsSvg}
      </svg>
      <div class="chart-legend" aria-hidden="true">
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--brand-primary)"></span>Current Stock (Units)</span>
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--brand-accent)"></span>14-Day Sales (Units)</span>
      </div>
      <table class="sr-only">
        <caption>Zone Stock vs Sales</caption>
        <thead><tr><th>Zone</th><th>Stock</th><th>14d Sales</th><th>Health</th></tr></thead>
        <tbody>${zones.map(z => `<tr><td>${escapeHtml(BOUTIQUES[z.code].name)}</td><td>${z.stock}</td><td>${z.sales}</td><td>${z.health}</td></tr>`).join('')}</tbody>
      </table>
    `;
    wireChartTooltips(wrap);
  }

  function renderProductTrendSelector() {
    const sel = document.getElementById('selectTrendProduct');
    if (!sel) return;
    if (!state.products.some(p => p.id === uiState.trendProductId) && state.products.length > 0) {
      uiState.trendProductId = state.products[0].id;
    }
    sel.innerHTML = state.products.map(p => `<option value="${escapeHtml(p.id)}" ${p.id === uiState.trendProductId ? 'selected' : ''}>[${escapeHtml(p.id)}] ${escapeHtml(p.name)}</option>`).join('');
  }

  // Chart 3: Sales Trend per Product (Accessible Line SVG)
  function renderProductTrendChart() {
    const wrap = document.getElementById('productTrendChartContainer');
    if (!wrap) return;
    const p = state.products.find(x => x.id === uiState.trendProductId) || state.products[0];
    if (!p) {
      wrap.innerHTML = `<div class="empty-state"><p>No products available.</p></div>`;
      return;
    }

    const hist = p.history.slice(-14);
    const wma = calculateWeightedAvg(p);
    const maxVal = Math.max(5, Math.ceil(wma), ...hist);
    const w = 980, h = 230;
    const padL = 52, padR = 24, padT = 18, padB = 40;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;

    const pts = hist.map((val, i) => {
      const x = hist.length <= 1 ? padL + plotW / 2 : padL + (i / (hist.length - 1)) * plotW;
      const y = padT + plotH - (val / maxVal) * plotH;
      return { x, y, val, day: i + 1 };
    });

    const linePath = pts.map((pt, i) => `${i === 0 ? 'M' : 'L'} ${pt.x.toFixed(1)} ${pt.y.toFixed(1)}`).join(' ');
    const areaPath = pts.length > 1
      ? `${linePath} L ${pts[pts.length - 1].x.toFixed(1)} ${(padT + plotH).toFixed(1)} L ${pts[0].x.toFixed(1)} ${(padT + plotH).toFixed(1)} Z`
      : '';
    const wmaY = padT + plotH - (Math.min(maxVal, wma) / maxVal) * plotH;

    const gridSvg = [0, 0.25, 0.5, 0.75, 1].map(r => {
      const y = padT + plotH - r * plotH;
      return `<line x1="${padL}" y1="${y.toFixed(1)}" x2="${padL + plotW}" y2="${y.toFixed(1)}" stroke="var(--border-light)"/>
              <text x="${padL - 8}" y="${(y + 4).toFixed(1)}" text-anchor="end" fill="var(--text-tertiary)" font-size="10">${Math.round(maxVal * r)}</text>`;
    }).join('');

    wrap.innerHTML = `
      <div class="chart-tooltip" role="status" aria-live="polite"></div>
      <svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="14-day sales trend line chart for ${escapeHtml(p.name)}">
        ${gridSvg}
        <line x1="${padL}" y1="${padT}" x2="${padL}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <line x1="${padL}" y1="${padT + plotH}" x2="${padL + plotW}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        ${areaPath ? `<path d="${areaPath}" fill="var(--brand-primary)" opacity="0.12"/>` : ''}
        <line x1="${padL}" y1="${wmaY.toFixed(1)}" x2="${padL + plotW}" y2="${wmaY.toFixed(1)}" stroke="var(--status-warn)" stroke-width="2" stroke-dasharray="6 4"/>
        <path d="${linePath}" fill="none" stroke="var(--brand-primary)" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"/>
        ${pts.map(pt => `
          <g class="chart-point" tabindex="0" role="img" aria-label="Day ${pt.day}: ${pt.val} units sold" data-tip="${escapeHtml(p.name)} — Day ${pt.day}: ${pt.val} units sold (Weight ${pt.day}x)">
            <circle cx="${pt.x.toFixed(1)}" cy="${pt.y.toFixed(1)}" r="5" fill="var(--bg-surface)" stroke="var(--brand-primary)" stroke-width="2.4"/>
            <text x="${pt.x.toFixed(1)}" y="${padT + plotH + 16}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10">D${pt.day}</text>
          </g>
        `).join('')}
        <text x="14" y="${padT + plotH / 2}" transform="rotate(-90 14 ${padT + plotH / 2})" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">Units Sold</text>
        <text x="${padL + plotW / 2}" y="${h - 4}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">14-Day History Window (D1 Oldest to D${pts.length} Most Recent)</text>
      </svg>
      <div class="chart-legend" aria-hidden="true">
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--brand-primary)"></span>Daily Sales (${escapeHtml(p.name)})</span>
        <span class="legend-swatch"><span class="swatch-box" style="background:var(--status-warn)"></span>Active Weighted Avg: ${wma.toFixed(2)} units/day</span>
      </div>
      <table class="sr-only">
        <caption>14-day sales for ${escapeHtml(p.name)}</caption>
        <thead><tr><th>Day</th><th>Units Sold</th></tr></thead>
        <tbody>${pts.map(pt => `<tr><td>Day ${pt.day}</td><td>${pt.val}</td></tr>`).join('')}</tbody>
      </table>
    `;
    wireChartTooltips(wrap);
  }

  // Mall-Wide 14-Day Trend SVG
  function renderSalesTrendCurve() {
    const wrap = document.getElementById('salesTrendCurveContainer');
    if (!wrap) return;

    const dailyTotals = new Array(14).fill(0);
    state.products.forEach(p => {
      for (let d = 0; d < 14 && d < p.history.length; d++) {
        dailyTotals[d] += p.history[d];
      }
    });

    const max = Math.max(10, ...dailyTotals);
    const w = 520, h = 230;
    const padL = 48, padR = 20, padT = 18, padB = 38;
    const plotW = w - padL - padR;
    const plotH = h - padT - padB;

    const pts = dailyTotals.map((val, i) => ({
      x: padL + (i / 13) * plotW,
      y: padT + plotH - (val / max) * plotH,
      val,
      day: i + 1
    }));

    const linePath = pts.map((pt, i) => `${i === 0 ? 'M' : 'L'} ${pt.x.toFixed(1)} ${pt.y.toFixed(1)}`).join(' ');
    const areaPath = `${linePath} L ${pts[pts.length - 1].x.toFixed(1)} ${(padT + plotH).toFixed(1)} L ${pts[0].x.toFixed(1)} ${(padT + plotH).toFixed(1)} Z`;

    const gridSvg = [0, 0.5, 1].map(r => {
      const y = padT + plotH - r * plotH;
      return `<line x1="${padL}" y1="${y.toFixed(1)}" x2="${padL + plotW}" y2="${y.toFixed(1)}" stroke="var(--border-light)"/>
              <text x="${padL - 8}" y="${(y + 4).toFixed(1)}" text-anchor="end" fill="var(--text-tertiary)" font-size="10">${Math.round(max * r)}</text>`;
    }).join('');

    wrap.innerHTML = `
      <div class="chart-tooltip" role="status" aria-live="polite"></div>
      <svg class="svg-chart" viewBox="0 0 ${w} ${h}" role="img" aria-label="14-day mall-wide aggregated daily sales line chart">
        ${gridSvg}
        <line x1="${padL}" y1="${padT}" x2="${padL}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <line x1="${padL}" y1="${padT + plotH}" x2="${padL + plotW}" y2="${padT + plotH}" stroke="var(--border-strong)"/>
        <path d="${areaPath}" fill="var(--brand-accent)" opacity="0.14"/>
        <path d="${linePath}" fill="none" stroke="var(--brand-accent)" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
        ${pts.map(pt => `
          <g class="chart-point" tabindex="0" role="img" aria-label="Day ${pt.day}: ${pt.val} total units" data-tip="Mall Total Day ${pt.day}: ${pt.val} units">
            <circle cx="${pt.x.toFixed(1)}" cy="${pt.y.toFixed(1)}" r="4.2" fill="var(--bg-surface)" stroke="var(--brand-accent)" stroke-width="2.2"/>
            <text x="${pt.x.toFixed(1)}" y="${padT + plotH + 15}" text-anchor="middle" fill="var(--text-tertiary)" font-size="9.5">D${pt.day}</text>
          </g>
        `).join('')}
        <text x="${padL + plotW / 2}" y="${h - 4}" text-anchor="middle" fill="var(--text-tertiary)" font-size="10" font-weight="600">Days (Total Units / Day)</text>
      </svg>
      <table class="sr-only">
        <caption>Mall-wide 14-day aggregated sales</caption>
        <thead><tr><th>Day</th><th>Total Units</th></tr></thead>
        <tbody>${pts.map(pt => `<tr><td>Day ${pt.day}</td><td>${pt.val}</td></tr>`).join('')}</tbody>
      </table>
    `;
    wireChartTooltips(wrap);
  }

  function renderTopSellersBars() {
    const wrap = document.getElementById('topSellersBarsWrapper');
    if (!wrap) return;
    const sorted = [...state.products].sort((a, b) => getTotalUnitsSold(b) - getTotalUnitsSold(a)).slice(0, 5);
    if (sorted.length === 0) {
      wrap.innerHTML = `<div class="empty-state"><p>No sales history yet.</p></div>`;
      return;
    }
    const maxVal = Math.max(1, getTotalUnitsSold(sorted[0]));

    wrap.innerHTML = sorted.map((p, idx) => {
      const units = getTotalUnitsSold(p);
      const pct = Math.round((units / maxVal) * 100);
      return `
        <div style="margin-bottom: 12px;">
          <div style="display:flex; justify-content:space-between; font-size:12px; margin-bottom:4px;">
            <span><strong>#${idx + 1} ${escapeHtml(p.name)}</strong> <span style="color:var(--text-tertiary);">(${escapeHtml(BOUTIQUES[p.zone].name)})</span></span>
            <span class="tabular"><strong>${units}</strong> units</span>
          </div>
          <div class="bar-track">
            <div class="bar-fill" style="width:${pct}%; background: var(--brand-primary);"></div>
          </div>
        </div>
      `;
    }).join('');
  }

  // Sortable Catalog Table (transforms to responsive cards on <=768px)
  function renderProductCards() {
    const grid = document.getElementById('productGridContainer');
    if (!grid) return;

    const query = (document.getElementById('catalogSearch')?.value || '').trim().toLowerCase();
    const zoneFilter = document.getElementById('selectZoneFilter')?.value || 'ALL';
    const healthFilter = document.getElementById('selectHealthFilter')?.value || 'ALL';

    const filtered = state.products.filter(p => {
      if (zoneFilter !== 'ALL' && p.zone !== zoneFilter) return false;
      const urgency = getUrgencyLevel(p);
      if (healthFilter !== 'ALL' && urgency !== healthFilter) return false;
      if (query && !p.name.toLowerCase().includes(query) && !p.id.toLowerCase().includes(query)) return false;
      return true;
    });

    if (filtered.length === 0) {
      grid.innerHTML = `
        <div class="empty-state">
          ${svgIcon('ico-search', 'icon icon-lg')}
          <h4>No matching products</h4>
          <p>Try clearing your search keyword or switching your zone/health filter.</p>
          <button type="button" class="btn btn--secondary btn--sm" id="btnClearCatalogFilters">Clear Filters</button>
        </div>
      `;
      const clr = document.getElementById('btnClearCatalogFilters');
      if (clr) {
        clr.onclick = () => {
          document.getElementById('catalogSearch').value = '';
          document.getElementById('selectZoneFilter').value = 'ALL';
          document.getElementById('selectHealthFilter').value = 'ALL';
          syncHealthChips('ALL');
          renderProductCards();
        };
      }
      return;
    }

    const dir = uiState.catalogSortDir === 'asc' ? 1 : -1;
    filtered.sort((a, b) => {
      const key = uiState.catalogSortKey;
      if (key === 'id') return a.id.localeCompare(b.id) * dir;
      if (key === 'name') return a.name.localeCompare(b.name) * dir;
      if (key === 'stock') return (a.stock - b.stock) * dir;
      if (key === 'price') return (a.price - b.price) * dir;
      if (key === 'ads') return (calculateWeightedAvg(a) - calculateWeightedAvg(b)) * dir;
      return (estimateDaysUntilStockout(a) - estimateDaysUntilStockout(b)) * dir;
    });

    function sortTh(key, label) {
      const active = uiState.catalogSortKey === key;
      const ariaSort = active ? (uiState.catalogSortDir === 'asc' ? 'ascending' : 'descending') : 'none';
      const arrow = active ? (uiState.catalogSortDir === 'asc' ? '▲' : '▼') : '↕';
      return `<th aria-sort="${ariaSort}"><button type="button" class="sort-btn" data-sort="${key}">${label} <span aria-hidden="true">${arrow}</span></button></th>`;
    }

    grid.innerHTML = `
      <table class="soothing-table responsive-cards">
        <thead>
          <tr>
            ${sortTh('id', 'SKU')}
            ${sortTh('name', 'Product')}
            <th>Boutique</th>
            ${sortTh('price', 'Price')}
            ${sortTh('stock', 'Stock / Today')}
            ${sortTh('ads', 'ADS')}
            ${sortTh('daysLeft', 'Days Left')}
            <th>Status</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          ${filtered.map(p => {
            const urgency = getUrgencyLevel(p);
            const days = estimateDaysUntilStockout(p);
            const daysTxt = days >= 999 ? 'No Sales' : `${days} d`;
            const pct = Math.min(100, Math.round((p.stock / 100) * 100));
            const barCol = urgency === 'CRITICAL' ? 'var(--status-crit)' : (urgency === 'WARNING' ? 'var(--status-warn)' : 'var(--status-safe)');
            return `
              <tr>
                <td data-label="SKU"><span class="sku-pill">${escapeHtml(p.id)}</span></td>
                <td data-label="Product"><strong>${escapeHtml(p.name)}</strong></td>
                <td data-label="Boutique">${escapeHtml(BOUTIQUES[p.zone].name)}</td>
                <td data-label="Price" class="price-text">₹${p.price.toFixed(2)}</td>
                <td data-label="Stock">
                  <div style="min-width:110px;">
                    <div style="font-size:12px; margin-bottom:4px;"><strong>${p.stock}</strong> units <span style="color:var(--text-tertiary);">(Today: ${p.todaysSales || 0})</span></div>
                    <div class="bar-track"><div class="bar-fill" style="width:${pct}%; background:${barCol};"></div></div>
                  </div>
                </td>
                <td data-label="ADS">${calculateWeightedAvg(p).toFixed(1)}/d</td>
                <td data-label="Days Left">${daysTxt}</td>
                <td data-label="Status">${renderStatusBadge(urgency)}</td>
                <td data-label="Actions">
                  <div class="table-actions-cell">
                    <button type="button" class="btn btn--secondary btn--sm btn-act-buy" data-id="${escapeHtml(p.id)}" aria-label="Sell 1 ${escapeHtml(p.name)}">Sell 1</button>
                    <button type="button" class="btn btn--primary btn--sm btn-act-restock" data-id="${escapeHtml(p.id)}" aria-label="Restock 25 ${escapeHtml(p.name)}">+25</button>
                    <button type="button" class="btn btn--danger btn--sm btn-act-delete" data-id="${escapeHtml(p.id)}" aria-label="Remove ${escapeHtml(p.name)}">${svgIcon('ico-trash')}</button>
                  </div>
                </td>
              </tr>
            `;
          }).join('')}
        </tbody>
      </table>
    `;

    grid.querySelectorAll('.sort-btn').forEach(btn => {
      btn.onclick = () => {
        const key = btn.dataset.sort;
        if (uiState.catalogSortKey === key) {
          uiState.catalogSortDir = uiState.catalogSortDir === 'asc' ? 'desc' : 'asc';
        } else {
          uiState.catalogSortKey = key;
          uiState.catalogSortDir = 'asc';
        }
        renderProductCards();
      };
    });

    grid.querySelectorAll('.btn-act-buy').forEach(b => {
      b.onclick = () => recordSale(b.dataset.id, 1);
    });
    grid.querySelectorAll('.btn-act-restock').forEach(b => {
      b.onclick = () => restockProduct(b.dataset.id, 25);
    });
    grid.querySelectorAll('.btn-act-delete').forEach(b => {
      b.onclick = () => {
        const prod = state.products.find(x => x.id === b.dataset.id);
        openConfirmDialog({
          title: 'Remove Product SKU',
          message: `Remove [${b.dataset.id}] ${prod ? prod.name : ''} from catalog? You can restore it via the toast Undo button.`,
          confirmLabel: 'Remove SKU',
          onConfirm: () => removeProduct(b.dataset.id)
        });
      };
    });
  }

  function renderReordersTable() {
    const tbody = document.getElementById('tbodyReorders');
    if (!tbody) return;

    const list = state.products.map(p => evaluateReorder(p));
    list.sort((a, b) => {
      const order = { CRITICAL: 1, WARNING: 2, SAFE: 3 };
      if (order[a.urgency] !== order[b.urgency]) return order[a.urgency] - order[b.urgency];
      return a.daysLeft - b.daysLeft;
    });

    if (list.length === 0) {
      tbody.innerHTML = `<tr><td colspan="10"><div class="empty-state"><h4>All boutiques are healthy</h4></div></td></tr>`;
      return;
    }

    tbody.innerHTML = list.map((item, i) => {
      const daysText = item.daysLeft >= 999 ? 'N/A' : `${item.daysLeft} d`;
      const needOrder = item.suggestedQty > 0;
      return `
        <tr>
          <td data-label="Priority"><strong>#${i + 1}</strong></td>
          <td data-label="Status">${renderStatusBadge(item.urgency)}</td>
          <td data-label="SKU"><span class="sku-pill">${escapeHtml(item.product.id)}</span></td>
          <td data-label="Product"><strong>${escapeHtml(item.product.name)}</strong></td>
          <td data-label="Stock">${item.currentStock} units</td>
          <td data-label="Days Left">${daysText}</td>
          <td data-label="Suggested">${item.suggestedQty > 0 ? `<strong>${item.suggestedQty} units</strong>` : 'None'}</td>
          <td data-label="Lead Time">${item.leadTime} days</td>
          <td data-label="Rationale" style="font-size:12px; color:var(--text-secondary);">${escapeHtml(item.rationale)}</td>
          <td data-label="Action">
            ${needOrder
              ? `<button type="button" class="btn btn--accent btn--sm btn-table-order" data-id="${escapeHtml(item.product.id)}" data-qty="${item.suggestedQty}">${svgIcon('ico-truck')}<span>Restock</span></button>`
              : `<span style="color:var(--status-safe); font-weight:700;">Healthy</span>`}
          </td>
        </tr>
      `;
    }).join('');

    tbody.querySelectorAll('.btn-table-order').forEach(b => {
      b.onclick = () => restockProduct(b.dataset.id, parseInt(b.dataset.qty, 10));
    });
  }

  function renderAnalyticsTable() {
    const area = document.getElementById('analyticsTableArea');
    if (!area) return;

    if (state.activeReportSub === 'tab-top-sellers') {
      const sorted = [...state.products].sort((a, b) => getTotalUnitsSold(b) - getTotalUnitsSold(a));
      area.innerHTML = `
        <table class="soothing-table responsive-cards">
          <thead><tr><th>Rank</th><th>SKU</th><th>Product</th><th>Boutique</th><th>Units Sold</th><th>Price</th><th>Gross Revenue</th></tr></thead>
          <tbody>
            ${sorted.map((p, i) => {
              const u = getTotalUnitsSold(p);
              return `<tr>
                <td data-label="Rank">#${i + 1}</td>
                <td data-label="SKU"><span class="sku-pill">${escapeHtml(p.id)}</span></td>
                <td data-label="Product"><strong>${escapeHtml(p.name)}</strong></td>
                <td data-label="Boutique">${escapeHtml(BOUTIQUES[p.zone].name)}</td>
                <td data-label="Units Sold"><strong>${u}</strong></td>
                <td data-label="Price">₹${p.price.toFixed(2)}</td>
                <td data-label="Revenue" style="color:var(--status-safe); font-weight:700;">₹${(u * p.price).toFixed(2)}</td>
              </tr>`;
            }).join('')}
          </tbody>
        </table>
      `;
    } else if (state.activeReportSub === 'tab-slow-movers') {
      const sorted = [...state.products].sort((a, b) => calculateWeightedAvg(a) - calculateWeightedAvg(b));
      area.innerHTML = `
        <table class="soothing-table responsive-cards">
          <thead><tr><th>Rank</th><th>SKU</th><th>Product</th><th>Boutique</th><th>Stock</th><th>ADS (Units/Day)</th><th>Days Left</th></tr></thead>
          <tbody>
            ${sorted.map((p, i) => `<tr>
              <td data-label="Rank">#${i + 1}</td>
              <td data-label="SKU"><span class="sku-pill">${escapeHtml(p.id)}</span></td>
              <td data-label="Product"><strong>${escapeHtml(p.name)}</strong></td>
              <td data-label="Boutique">${escapeHtml(BOUTIQUES[p.zone].name)}</td>
              <td data-label="Stock">${p.stock} units</td>
              <td data-label="ADS"><strong>${calculateWeightedAvg(p).toFixed(2)}</strong></td>
              <td data-label="Days Left">${estimateDaysUntilStockout(p) >= 999 ? 'No consumption' : estimateDaysUntilStockout(p) + ' days'}</td>
            </tr>`).join('')}
          </tbody>
        </table>
      `;
    } else if (state.activeReportSub === 'tab-dead-stock') {
      const dead = state.products.filter(p => getTotalUnitsSold(p) === 0 || calculateWeightedAvg(p) <= 0.2);
      const totalTied = dead.reduce((sum, p) => sum + (p.stock * p.price), 0);
      area.innerHTML = `
        <div class="alert-strip" style="margin:12px;">
          <div class="alert-strip-content">${svgIcon('ico-warn')}<span>Working Capital Tied in Stagnant Stock: <strong>₹${totalTied.toFixed(2)}</strong></span></div>
        </div>
        <table class="soothing-table responsive-cards">
          <thead><tr><th>SKU</th><th>Product</th><th>Boutique</th><th>Unit Price</th><th>Unsold Units</th><th>Locked Capital</th></tr></thead>
          <tbody>
            ${dead.length === 0 ? `<tr><td colspan="6"><div class="empty-state"><h4>No dead stock detected</h4></div></td></tr>` : dead.map(p => `<tr>
              <td data-label="SKU"><span class="sku-pill">${escapeHtml(p.id)}</span></td>
              <td data-label="Product"><strong>${escapeHtml(p.name)}</strong></td>
              <td data-label="Boutique">${escapeHtml(BOUTIQUES[p.zone].name)}</td>
              <td data-label="Price">₹${p.price.toFixed(2)}</td>
              <td data-label="Unsold"><strong>${p.stock} units</strong></td>
              <td data-label="Capital" style="color:var(--status-crit); font-weight:700;">₹${(p.stock * p.price).toFixed(2)}</td>
            </tr>`).join('')}
          </tbody>
        </table>
      `;
    } else if (state.activeReportSub === 'tab-matrix') {
      const zoneCodes = ['FOOD', 'ELEC', 'FASH', 'GROC'];
      const dailySums = new Array(14).fill(0);
      const rows = zoneCodes.map(code => {
        const prods = state.products.filter(p => p.zone === code);
        const sums = new Array(14).fill(0);
        let zoneTotal = 0;
        prods.forEach(p => {
          for (let d = 0; d < 14 && d < p.history.length; d++) {
            sums[d] += p.history[d];
            dailySums[d] += p.history[d];
            zoneTotal += p.history[d];
          }
        });
        return { name: BOUTIQUES[code].name, sums, zoneTotal };
      });
      const grandTotal = dailySums.reduce((a, b) => a + b, 0);

      area.innerHTML = `
        <table class="soothing-table">
          <thead>
            <tr>
              <th>Sector</th>
              ${Array.from({ length: 14 }, (_, i) => `<th>D${i + 1}</th>`).join('')}
              <th>Total</th>
            </tr>
          </thead>
          <tbody>
            ${rows.map(r => `
              <tr>
                <td><strong>${escapeHtml(r.name)}</strong></td>
                ${r.sums.map(v => `<td>${v}</td>`).join('')}
                <td><strong>${r.zoneTotal}</strong></td>
              </tr>
            `).join('')}
            <tr style="background:var(--bg-surface-subtle); font-weight:700;">
              <td>MALL TOTAL</td>
              ${dailySums.map(v => `<td>${v}</td>`).join('')}
              <td style="color:var(--status-safe);">${grandTotal}</td>
            </tr>
          </tbody>
        </table>
      `;
    }
  }

  function renderSimulationMeters() {
    const container = document.getElementById('simShelfMetersContainer');
    if (!container) return;
    const items = ['F101', 'E201', 'S301', 'G401'].map(id => state.products.find(p => p.id === id)).filter(Boolean);

    container.innerHTML = items.map(p => {
      const pct = Math.min(100, Math.round((p.stock / 70) * 100));
      const col = pct <= 25 ? 'var(--status-crit)' : (pct <= 50 ? 'var(--status-warn)' : 'var(--status-safe)');
      return `
        <div>
          <div style="display:flex; justify-content:space-between; font-size:13px; font-weight:600; margin-bottom:4px;">
            <span>${escapeHtml(p.name)}</span>
            <span class="tabular" style="color:${col};">${p.stock} units</span>
          </div>
          <div class="bar-track"><div class="bar-fill" style="width:${pct}%; background:${col};"></div></div>
        </div>
      `;
    }).join('');
  }

  // =========================================================================
  // 8. ACCESSIBLE MODALS, FOCUS TRAP & INLINE FORM VALIDATION
  // =========================================================================

  function getFocusable(el) {
    return Array.from(el.querySelectorAll('a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'));
  }

  function openModal(modalId, openerEl = document.activeElement) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    uiState.activeModalOpener = openerEl;
    modal.classList.add('open');
    const focusables = getFocusable(modal);
    if (focusables.length > 0) {
      setTimeout(() => focusables[0].focus(), 10);
    }
  }

  function closeModal(modalId) {
    const modal = document.getElementById(modalId);
    if (!modal) return;
    modal.classList.remove('open');
    if (uiState.activeModalOpener && typeof uiState.activeModalOpener.focus === 'function') {
      uiState.activeModalOpener.focus();
    }
    uiState.activeModalOpener = null;
  }

  function closeAllModals() {
    document.querySelectorAll('.modal-scrim.open').forEach(m => closeModal(m.id));
  }

  // Trap Tab inside open modal
  document.addEventListener('keydown', (e) => {
    const openModalEl = document.querySelector('.modal-scrim.open');
    if (!openModalEl) return;
    if (e.key === 'Tab') {
      const items = getFocusable(openModalEl);
      if (items.length === 0) return;
      const first = items[0];
      const last = items[items.length - 1];
      if (e.shiftKey && document.activeElement === first) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    }
  });

  function setFieldError(inputEl, errEl, msg) {
    if (!inputEl || !errEl) return true;
    if (msg) {
      inputEl.classList.add('input-invalid');
      inputEl.setAttribute('aria-invalid', 'true');
      errEl.textContent = msg;
      return false;
    } else {
      inputEl.classList.remove('input-invalid');
      inputEl.removeAttribute('aria-invalid');
      errEl.textContent = '';
      return true;
    }
  }

  function validateSaleForm() {
    const sel = document.getElementById('inputSaleProduct');
    const qtyEl = document.getElementById('inputSaleQty');
    const errEl = document.getElementById('errSaleQty');
    const btn = document.getElementById('btnConfirmSale');
    const preview = document.getElementById('salePreviewCallout');
    if (!sel || !qtyEl || !btn) return false;

    const product = state.products.find(p => p.id === sel.value);
    const qty = Number(qtyEl.value);
    let err = '';

    if (!product) {
      err = 'Select a valid product.';
    } else if (!qtyEl.value || !Number.isInteger(qty) || qty < 1) {
      err = 'Enter a whole number quantity of at least 1.';
    } else if (qty > product.stock) {
      err = `Only ${product.stock} units available in stock.`;
    }

    const ok = setFieldError(qtyEl, errEl, err);
    btn.disabled = !ok;
    if (preview && product) {
      preview.textContent = ok
        ? `Total: ₹${(qty * product.price).toFixed(2)} (${product.stock - qty} units left after checkout)`
        : `Available stock for ${product.name}: ${product.stock} units`;
    }
    return ok;
  }

  function validateRestockForm() {
    const qtyEl = document.getElementById('inputRestockQty');
    const errEl = document.getElementById('errRestockQty');
    const btn = document.getElementById('btnConfirmRestock');
    if (!qtyEl || !btn) return false;

    const qty = Number(qtyEl.value);
    let err = '';
    if (!qtyEl.value || !Number.isInteger(qty) || qty < 1) {
      err = 'Restock quantity must be a whole number >= 1.';
    } else if (qty > 2000) {
      err = 'Maximum 2,000 units per dispatch.';
    }
    const ok = setFieldError(qtyEl, errEl, err);
    btn.disabled = !ok;
    return ok;
  }

  function validateAddSkuForm() {
    const idEl = document.getElementById('inputNewId');
    const nameEl = document.getElementById('inputNewName');
    const priceEl = document.getElementById('inputNewPrice');
    const stockEl = document.getElementById('inputNewStock');
    const paramEl = document.getElementById('inputNewParam');
    const btn = document.getElementById('btnConfirmAddSku');
    if (!idEl || !btn) return false;

    const rawId = idEl.value.trim().toUpperCase();
    let idErr = '';
    if (!rawId) idErr = 'SKU ID is required (e.g. F105).';
    else if (!/^[A-Z0-9_-]{2,12}$/.test(rawId)) idErr = 'Use 2-12 uppercase letters or digits.';
    else if (state.products.some(p => p.id === rawId)) idErr = `SKU '${rawId}' already exists.`;

    const nameVal = nameEl.value.trim();
    const nameErr = nameVal.length < 2 ? 'Enter a product name (min 2 characters).' : '';

    const priceVal = Number(priceEl.value);
    const priceErr = (!priceEl.value || isNaN(priceVal) || priceVal <= 0) ? 'Price must be > ₹0.' : '';

    const stockVal = Number(stockEl.value);
    const stockErr = (stockEl.value === '' || !Number.isInteger(stockVal) || stockVal < 0) ? 'Initial stock must be >= 0.' : '';

    const paramVal = Number(paramEl.value);
    const paramErr = (!paramEl.value || !Number.isInteger(paramVal) || paramVal < 1) ? 'Value must be >= 1.' : '';

    const ok =
      setFieldError(idEl, document.getElementById('errNewId'), idErr) &
      setFieldError(nameEl, document.getElementById('errNewName'), nameErr) &
      setFieldError(priceEl, document.getElementById('errNewPrice'), priceErr) &
      setFieldError(stockEl, document.getElementById('errNewStock'), stockErr) &
      setFieldError(paramEl, document.getElementById('errNewParam'), paramErr);

    btn.disabled = !Boolean(ok);
    return Boolean(ok);
  }

  function openSaleModal(openerEl) {
    const sel = document.getElementById('inputSaleProduct');
    if (!sel) return;
    sel.innerHTML = state.products.map(p => `<option value="${escapeHtml(p.id)}">[${escapeHtml(p.id)}] ${escapeHtml(p.name)} — ₹${p.price.toFixed(2)} (Stock: ${p.stock})</option>`).join('');
    document.getElementById('inputSaleQty').value = '1';
    validateSaleForm();
    openModal('modalSale', openerEl);
  }

  function openRestockModal(openerEl) {
    const sel = document.getElementById('inputRestockProduct');
    if (!sel) return;
    sel.innerHTML = state.products.map(p => `<option value="${escapeHtml(p.id)}">[${escapeHtml(p.id)}] ${escapeHtml(p.name)} (Stock: ${p.stock})</option>`).join('');
    document.getElementById('inputRestockQty').value = '25';
    validateRestockForm();
    openModal('modalRestock', openerEl);
  }

  function openBoutiqueInspectionModal(zoneCode, openerEl) {
    const b = BOUTIQUES[zoneCode];
    const prods = state.products.filter(p => p.zone === zoneCode);
    const health = getZoneHealth(zoneCode);

    document.getElementById('inspectShopTitle').textContent = `${b.name} (${b.category})`;
    document.getElementById('inspectStatsBanner').innerHTML = `
      <div style="display:flex; gap:16px; align-items:center; flex-wrap:wrap;">
        <span>SKUs: <strong>${prods.length}</strong></span>
        <span>Units on Hand: <strong>${prods.reduce((sum, p) => sum + p.stock, 0)}</strong></span>
        ${renderStatusBadge(health)}
      </div>
    `;

    document.getElementById('inspectTableWrap').innerHTML = `
      <table class="soothing-table responsive-cards">
        <thead><tr><th>Item</th><th>Stock</th><th>Price</th><th>Days Left</th><th>Action</th></tr></thead>
        <tbody>
          ${prods.map(p => `
            <tr>
              <td data-label="Item"><strong>${escapeHtml(p.name)}</strong></td>
              <td data-label="Stock">${p.stock}</td>
              <td data-label="Price">₹${p.price.toFixed(2)}</td>
              <td data-label="Days Left">${estimateDaysUntilStockout(p) >= 999 ? 'No Sales' : estimateDaysUntilStockout(p) + ' d'}</td>
              <td data-label="Action"><button type="button" class="btn btn--secondary btn--sm btn-modal-buy" data-id="${escapeHtml(p.id)}">Sell 1</button></td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    `;

    document.querySelectorAll('#inspectTableWrap .btn-modal-buy').forEach(btn => {
      btn.onclick = () => {
        recordSale(btn.dataset.id, 1);
        openBoutiqueInspectionModal(zoneCode, openerEl);
      };
    });

    document.getElementById('btnGoToBoutiqueCatalog').onclick = () => {
      closeModal('modalInspect');
      switchToTab('tab-catalog');
      document.getElementById('selectZoneFilter').value = zoneCode;
      renderProductCards();
    };

    openModal('modalInspect', openerEl);
  }

  // =========================================================================
  // 9. GUIDED SPOTLIGHT TOUR (6 STEPS, BACK/NEXT/SKIP, ESC, FIRST-VISIT)
  // =========================================================================

  const TOUR_STEPS = [
    {
      tab: 'tab-overview',
      target: '#tab-overview .kpi-grid',
      title: '1. Live Inventory KPIs',
      body: 'StockHome opens directly on your Executive Dashboard, summarizing active SKUs, Critical shortages (<=2d), Warning buffers (3-5d), and historical sales volume.'
    },
    {
      tab: 'tab-overview',
      target: '#dashboardUrgentContainer',
      title: '2. Top 5 Urgent Priorities',
      body: 'A Min-Heap priority ranking floats items nearest to stockout to the top with instant Sell 1 and Restock quick actions.'
    },
    {
      tab: 'tab-overview',
      target: '#productTrendChartContainer',
      title: '3. Accessible SVG Forecasting Charts',
      body: 'Inspect each product’s 14-day sales curve alongside the Linear Weighted Moving Average (1x to 14x weights), colored stockout zones, and boutique comparisons.'
    },
    {
      tab: 'tab-catalog',
      target: '#tab-catalog .filter-strip',
      title: '4. Boutique Shelves & Inline Validation',
      body: 'Search live (or press /), sort columns, filter by health tier chips, and open keyboard-accessible Sale, Restock, or Add SKU dialogs with inline error checks.'
    },
    {
      tab: 'tab-painted-mall',
      target: '#promenadeContainer',
      title: '5. Interactive 2D Promenade Map',
      body: 'Hover, focus, or click any boutique storefront (or press Enter) to inspect shelf stock. Only CRITICAL boutiques pulse red.'
    },
    {
      tab: 'tab-reorder',
      target: '#btnNextDay',
      title: '6. Next Day Roll & Shortcuts',
      body: 'Press Next Day (N) to archive todaysSales into the 14-day history queue, or press ? anytime to view all keyboard shortcuts and formulas.'
    }
  ];

  let tourIndex = -1;

  function startTour() {
    try { localStorage.setItem(TOUR_STORAGE_KEY, '1'); } catch (e) {}
    tourIndex = 0;
    renderTourStep();
  }

  function endTour() {
    tourIndex = -1;
    document.getElementById('tourSpotlight')?.classList.remove('active');
    const card = document.getElementById('tourCard');
    if (card) {
      card.classList.remove('active');
      card.setAttribute('aria-hidden', 'true');
    }
  }

  function renderTourStep() {
    if (tourIndex < 0 || tourIndex >= TOUR_STEPS.length) {
      endTour();
      return;
    }
    const step = TOUR_STEPS[tourIndex];
    switchToTab(step.tab, false);

    setTimeout(() => {
      const targetEl = document.querySelector(step.target);
      const spotlight = document.getElementById('tourSpotlight');
      const card = document.getElementById('tourCard');
      if (!card || !spotlight) return;

      document.getElementById('tourStepLabel').textContent = `Step ${tourIndex + 1} of ${TOUR_STEPS.length}`;
      document.getElementById('tourTitle').textContent = step.title;
      document.getElementById('tourBody').textContent = step.body;
      document.getElementById('btnTourBack').disabled = tourIndex === 0;
      document.getElementById('btnTourNext').textContent = tourIndex === TOUR_STEPS.length - 1 ? 'Finish' : 'Next';

      if (targetEl) {
        targetEl.scrollIntoView({ behavior: prefersReducedMotion ? 'auto' : 'smooth', block: 'center' });
        const rect = targetEl.getBoundingClientRect();
        spotlight.style.left = `${Math.max(4, rect.left - 6)}px`;
        spotlight.style.top = `${Math.max(4, rect.top - 6)}px`;
        spotlight.style.width = `${Math.min(window.innerWidth - 8, rect.width + 12)}px`;
        spotlight.style.height = `${Math.max(40, rect.height + 12)}px`;
        spotlight.classList.add('active');

        const cardTop = rect.bottom + 14 + 210 < window.innerHeight
          ? rect.bottom + 14
          : Math.max(12, rect.top - 220);
        const cardLeft = Math.max(12, Math.min(rect.left, window.innerWidth - 376));
        card.style.top = `${cardTop}px`;
        card.style.left = `${cardLeft}px`;
      }

      card.classList.add('active');
      card.setAttribute('aria-hidden', 'false');
      document.getElementById('btnTourNext').focus();
    }, 80);
  }

  // =========================================================================
  // 10. EVENT WIRE-UP, THEME, POPOVERS & KEYBOARD SHORTCUTS
  // =========================================================================

  function switchToTab(tabId, persist = true) {
    if (!tabId) return;
    document.querySelectorAll('.nav-item').forEach(t => {
      t.classList.remove('active');
      t.removeAttribute('aria-current');
    });
    document.querySelectorAll('.tab-screen').forEach(s => s.classList.remove('active'));

    const navBtn = document.querySelector(`.nav-item[data-tab="${tabId}"]`);
    if (navBtn) {
      navBtn.classList.add('active');
      navBtn.setAttribute('aria-current', 'page');
    }

    const target = document.getElementById(tabId);
    if (target) target.classList.add('active');

    state.activeTab = tabId;
    if (persist) saveStateToStorage();
    updateAllViews();
  }

  function applyTheme(isDark) {
    state.twilightMode = isDark;
    document.body.classList.toggle('theme-twilight', isDark);
    const themeBtn = document.getElementById('themeModeBtn');
    if (themeBtn) {
      themeBtn.setAttribute('aria-pressed', String(isDark));
      themeBtn.title = isDark ? 'Switch to Light Mode (Shortcut: T)' : 'Switch to Dark Mode (Shortcut: T)';
      const use = themeBtn.querySelector('use');
      if (use) use.setAttribute('href', isDark ? '#ico-sun' : '#ico-moon');
    }
    try { localStorage.setItem(THEME_STORAGE_KEY, isDark ? 'dark' : 'light'); } catch (e) {}
    saveStateToStorage();
  }

  function syncHealthChips(val) {
    document.querySelectorAll('.filter-chip').forEach(c => {
      c.classList.toggle('active', c.dataset.healthChip === val);
    });
  }

  // Nav tabs
  document.querySelectorAll('.nav-item').forEach(tab => {
    tab.onclick = () => {
      playSound('pop');
      switchToTab(tab.dataset.tab);
    };
  });

  // Quick dashboard links
  document.getElementById('btnDashQuickSale')?.addEventListener('click', e => openSaleModal(e.currentTarget));
  document.getElementById('btnDashQuickRestock')?.addEventListener('click', e => openRestockModal(e.currentTarget));
  document.getElementById('btnOpenFullReorders')?.addEventListener('click', () => switchToTab('tab-reorder'));
  document.getElementById('btnAlertJumpReorder')?.addEventListener('click', () => switchToTab('tab-reorder'));

  // Trend chart product select
  document.getElementById('selectTrendProduct')?.addEventListener('change', (e) => {
    uiState.trendProductId = e.target.value;
    renderProductTrendChart();
  });

  // Analytics sub-tabs
  document.querySelectorAll('.subnav-btn').forEach(btn => {
    btn.onclick = () => {
      playSound('pop');
      document.querySelectorAll('.subnav-btn').forEach(b => {
        b.classList.remove('active');
        b.setAttribute('aria-selected', 'false');
      });
      btn.classList.add('active');
      btn.setAttribute('aria-selected', 'true');
      state.activeReportSub = btn.dataset.sub;
      saveStateToStorage();
      renderAnalyticsTable();
    };
  });

  // Demand Multiplier Slider
  const slider = document.getElementById('sliderDemandMultiplier');
  if (slider) {
    slider.value = Math.round(state.demandMultiplier * 100);
    document.getElementById('multiplierSliderText').textContent = `${state.demandMultiplier.toFixed(2)}x Dynamic Surge`;
    slider.oninput = (e) => {
      const val = e.target.value / 100;
      state.demandMultiplier = val;
      document.getElementById('multiplierSliderText').textContent = `${val.toFixed(2)}x Demand Surge`;
      saveStateToStorage();
      updateAllViews();
    };
  }

  // Search, Filters & Filter Chips
  document.getElementById('catalogSearch')?.addEventListener('input', renderProductCards);
  document.getElementById('selectZoneFilter')?.addEventListener('change', renderProductCards);
  document.getElementById('selectHealthFilter')?.addEventListener('change', (e) => {
    syncHealthChips(e.target.value);
    renderProductCards();
  });
  document.querySelectorAll('.filter-chip').forEach(chip => {
    chip.onclick = () => {
      const val = chip.dataset.healthChip;
      const sel = document.getElementById('selectHealthFilter');
      if (sel) sel.value = val;
      syncHealthChips(val);
      renderProductCards();
    };
  });

  // Header controls
  document.getElementById('soundToggleBtn')?.addEventListener('click', (e) => {
    state.soundEnabled = !state.soundEnabled;
    const btn = e.currentTarget;
    btn.setAttribute('aria-pressed', String(state.soundEnabled));
    const use = btn.querySelector('use');
    if (use) use.setAttribute('href', state.soundEnabled ? '#ico-bell' : '#ico-bell-off');
    saveStateToStorage();
    showToast(state.soundEnabled ? 'Audio chimes enabled.' : 'Audio chimes muted.', 'info');
  });

  document.getElementById('themeModeBtn')?.addEventListener('click', () => {
    applyTheme(!state.twilightMode);
    showToast(state.twilightMode ? 'Switched to Dark Theme' : 'Switched to Light Theme', 'info');
  });

  document.getElementById('btnNextDay')?.addEventListener('click', nextDay);
  document.getElementById('btnSimNextDay')?.addEventListener('click', nextDay);

  document.getElementById('btnResetData')?.addEventListener('click', (e) => {
    openConfirmDialog({
      title: 'Reset Inventory to Factory Demo',
      message: 'This will restore initial seeded stock levels, Day 1, and clear your transaction undo stack. Continue?',
      confirmLabel: 'Reset Data',
      onConfirm: resetStateToFactory
    });
  });

  // Promenade & Simulation controls
  document.getElementById('btnStrollVisitor')?.addEventListener('click', () => {
    playSound('pop');
    if (visitorsLayer) {
      const v = new StrollingVisitor(visitors.length);
      visitors.push(v);
      visitorsLayer.appendChild(v.element);
      showToast('A visitor entered the promenade.', 'info');
    }
  });
  document.getElementById('btnRestockCourier')?.addEventListener('click', () => dispatchCourierVan('FOOD'));
  document.getElementById('btnToggleSim')?.addEventListener('click', toggleSimulation);

  document.querySelectorAll('.speed-pill').forEach(pill => {
    pill.onclick = () => {
      document.querySelectorAll('.speed-pill').forEach(p => p.classList.remove('active'));
      pill.classList.add('active');
      state.simulation.intervalMs = parseInt(pill.dataset.interval, 10);
      if (state.simulation.active) {
        clearInterval(state.simulation.intervalId);
        state.simulation.intervalId = setInterval(simulationStep, state.simulation.intervalMs);
      }
    };
  });

  // Drawer handlers
  const drawer = document.getElementById('featuresDrawer');
  const drawerOverlay = document.getElementById('drawerOverlay');
  function openFeaturesDrawer() {
    playSound('pop');
    drawer?.removeAttribute('inert');
    drawer?.classList.add('open');
    drawer?.setAttribute('aria-hidden', 'false');
    drawerOverlay?.classList.add('open');
    drawerOverlay?.setAttribute('aria-hidden', 'false');
    document.getElementById('btnCloseDrawer')?.focus();
  }
  function closeFeaturesDrawer() {
    drawer?.classList.remove('open');
    drawer?.setAttribute('aria-hidden', 'true');
    drawer?.setAttribute('inert', '');
    drawerOverlay?.classList.remove('open');
    drawerOverlay?.setAttribute('aria-hidden', 'true');
  }
  document.getElementById('btnHamburger')?.addEventListener('click', openFeaturesDrawer);
  document.getElementById('btnCloseDrawer')?.addEventListener('click', closeFeaturesDrawer);
  drawerOverlay?.addEventListener('click', closeFeaturesDrawer);
  document.querySelectorAll('.drawer-jump-btn').forEach(btn => {
    btn.onclick = () => {
      switchToTab(btn.dataset.jump);
      closeFeaturesDrawer();
    };
  });

  // Modal Close & Confirm wiring
  document.querySelectorAll('[data-modal]').forEach(btn => {
    btn.onclick = () => closeModal(btn.dataset.modal);
  });
  document.querySelectorAll('.modal-scrim').forEach(scrim => {
    scrim.addEventListener('click', (e) => {
      if (e.target === scrim) closeModal(scrim.id);
    });
  });
  document.getElementById('btnConfirmProceed')?.addEventListener('click', () => {
    const fn = confirmCallback;
    confirmCallback = null;
    closeModal('modalConfirm');
    if (typeof fn === 'function') fn();
  });

  // Sale Form
  document.getElementById('btnOpenSaleModal')?.addEventListener('click', e => openSaleModal(e.currentTarget));
  document.getElementById('inputSaleProduct')?.addEventListener('change', validateSaleForm);
  document.getElementById('inputSaleQty')?.addEventListener('input', validateSaleForm);
  document.getElementById('formSale')?.addEventListener('submit', (e) => {
    e.preventDefault();
    if (!validateSaleForm()) return;
    const pid = document.getElementById('inputSaleProduct').value;
    const qty = parseInt(document.getElementById('inputSaleQty').value, 10);
    if (recordSale(pid, qty)) closeModal('modalSale');
  });

  // Restock Form
  document.getElementById('btnOpenRestockModal')?.addEventListener('click', e => openRestockModal(e.currentTarget));
  document.getElementById('inputRestockQty')?.addEventListener('input', validateRestockForm);
  document.getElementById('formRestock')?.addEventListener('submit', (e) => {
    e.preventDefault();
    if (!validateRestockForm()) return;
    const pid = document.getElementById('inputRestockProduct').value;
    const qty = parseInt(document.getElementById('inputRestockQty').value, 10);
    if (restockProduct(pid, qty)) closeModal('modalRestock');
  });

  // Undo & Batch Order
  document.getElementById('btnUndoTransaction')?.addEventListener('click', undoLastSale);
  document.getElementById('btnBatchOrderCritical')?.addEventListener('click', () => {
    const criticals = state.products.filter(p => estimateDaysUntilStockout(p) <= 2);
    if (criticals.length === 0) {
      showToast('All boutiques currently have healthy stock buffers.', 'info');
      return;
    }
    criticals.forEach(p => {
      const sug = evaluateReorder(p);
      if (sug.suggestedQty > 0) restockProduct(p.id, sug.suggestedQty);
    });
    showToast(`Replenished all ${criticals.length} critical SKUs.`, 'success');
  });

  // Add SKU Form
  document.getElementById('btnOpenAddSkuModal')?.addEventListener('click', e => {
    document.getElementById('inputNewId').value = '';
    document.getElementById('inputNewName').value = '';
    document.getElementById('inputNewPrice').value = '180.00';
    document.getElementById('inputNewStock').value = '45';
    document.getElementById('inputNewParam').value = '4';
    validateAddSkuForm();
    openModal('modalAddSku', e.currentTarget);
  });
  ['inputNewId', 'inputNewName', 'inputNewPrice', 'inputNewStock', 'inputNewParam'].forEach(id => {
    document.getElementById(id)?.addEventListener('input', validateAddSkuForm);
  });
  document.querySelectorAll('input[name="newSkuType"]').forEach(r => {
    r.onchange = (e) => {
      document.getElementById('lblNewSkuParam').textContent = e.target.value === 'perishable' ? 'Shelf Life in Days' : 'Warranty Period (Months)';
    };
  });
  document.getElementById('formAddSku')?.addEventListener('submit', (e) => {
    e.preventDefault();
    if (!validateAddSkuForm()) return;
    const zone = document.getElementById('inputNewZone').value;
    const id = document.getElementById('inputNewId').value.trim().toUpperCase();
    const name = document.getElementById('inputNewName').value.trim();
    const price = parseFloat(document.getElementById('inputNewPrice').value);
    const stock = parseInt(document.getElementById('inputNewStock').value, 10);
    const type = document.querySelector('input[name="newSkuType"]:checked').value;
    const extra = parseInt(document.getElementById('inputNewParam').value, 10);

    addProduct({
      id,
      name,
      price,
      stock,
      zone,
      isPerishable: type === 'perishable',
      shelfLife: type === 'perishable' ? extra : undefined,
      warranty: type === 'nonperishable' ? extra : undefined,
      history: [10, 12, 14, 15, 12, 16, 18, 17, 20, 22, 21, 24, 25, 26]
    });
    closeModal('modalAddSku');
  });

  // Info popovers
  function closeAllPopovers() {
    document.querySelectorAll('.info-popover.open').forEach(p => p.classList.remove('open'));
    document.querySelectorAll('.info-trigger[aria-expanded="true"]').forEach(b => b.setAttribute('aria-expanded', 'false'));
  }
  document.querySelectorAll('.info-trigger').forEach(btn => {
    btn.onclick = (e) => {
      e.stopPropagation();
      const pop = document.getElementById(btn.dataset.popover);
      const isOpen = pop?.classList.contains('open');
      closeAllPopovers();
      if (pop && !isOpen) {
        pop.classList.add('open');
        btn.setAttribute('aria-expanded', 'true');
      }
    };
  });
  document.addEventListener('click', (e) => {
    if (!e.target.closest('.info-popover-wrap')) closeAllPopovers();
  });

  // Help / Shortcuts & Guided Tour buttons
  document.getElementById('btnOpenHelp')?.addEventListener('click', e => openModal('modalHelp', e.currentTarget));
  document.getElementById('btnFooterAbout')?.addEventListener('click', e => openModal('modalHelp', e.currentTarget));
  document.getElementById('btnReplayTour')?.addEventListener('click', startTour);
  document.getElementById('btnHelpStartTour')?.addEventListener('click', () => {
    closeModal('modalHelp');
    startTour();
  });
  document.getElementById('btnTourSkip')?.addEventListener('click', endTour);
  document.getElementById('btnTourBack')?.addEventListener('click', () => { tourIndex--; renderTourStep(); });
  document.getElementById('btnTourNext')?.addEventListener('click', () => { tourIndex++; renderTourStep(); });

  // Global Keyboard Shortcuts
  const TAB_ORDER = ['tab-overview', 'tab-painted-mall', 'tab-catalog', 'tab-reorder', 'tab-analytics', 'tab-simulation'];
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      closeAllModals();
      closeFeaturesDrawer();
      closeAllPopovers();
      endTour();
      return;
    }

    const modalOpen = document.querySelector('.modal-scrim.open');
    if (modalOpen) return;

    // Alt + 1..6 switches tabs
    if (e.altKey && e.key >= '1' && e.key <= '6') {
      e.preventDefault();
      switchToTab(TAB_ORDER[parseInt(e.key, 10) - 1]);
      return;
    }

    const tag = (document.activeElement && document.activeElement.tagName) || '';
    if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;

    if (e.key === '?') {
      e.preventDefault();
      openModal('modalHelp', document.activeElement);
    } else if (e.key === '/') {
      e.preventDefault();
      switchToTab('tab-catalog');
      setTimeout(() => document.getElementById('catalogSearch')?.focus(), 40);
    } else if (e.key === 's' || e.key === 'S') {
      e.preventDefault();
      openSaleModal(document.activeElement);
    } else if (e.key === 'r' || e.key === 'R') {
      e.preventDefault();
      openRestockModal(document.activeElement);
    } else if (e.key === 'n' || e.key === 'N') {
      e.preventDefault();
      nextDay();
    } else if (e.key === 't' || e.key === 'T') {
      e.preventDefault();
      applyTheme(!state.twilightMode);
    }
  });

  // =========================================================================
  // 11. BOOTSTRAP
  // =========================================================================

  applyTheme(state.twilightMode);
  initPromenadeArtwork();
  switchToTab(state.activeTab, false);

  // Brief skeleton reveal on first render
  const overviewScreen = document.getElementById('tab-overview');
  if (overviewScreen) {
    setTimeout(() => overviewScreen.classList.remove('is-skeleton'), prefersReducedMotion ? 0 : 180);
  }

  // Auto-offer guided tour once on first visit
  try {
    if (!localStorage.getItem(TOUR_STORAGE_KEY)) {
      localStorage.setItem(TOUR_STORAGE_KEY, 'offered');
      setTimeout(() => {
        showToast('New to StockHome? Take a quick 6-step tour of the forecasting dashboard.', 'info', {
          label: 'Start Tour',
          onClick: startTour
        });
      }, 900);
    }
  } catch (e) {}

})();
