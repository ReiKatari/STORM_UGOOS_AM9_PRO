/* =========================================================================
   STORM PRISM (5.0.0) - Reusable Ecosystem Runtime for STORM UGOOS AM9 PRO 2.2.34
   Zero showcase demo auto-init. Laws 82-89 (DEF-034..DEF-043).
   13 STORM Themes | 13 Accents | 8 Approved Volumetric Animated Icon Packs.
   ========================================================================= */
(function (globalScope) {
  'use strict';


function fmt(n, d = 0) {
  return new Intl.NumberFormat("ru-RU", {
    minimumFractionDigits: d, maximumFractionDigits: d, useGrouping: true
  }).format(n).replace(/\u00a0|\u202f/g, " ");
}

/* =========================================================================
   13 BRAND-NEW STRUCTURALLY DIFFERENT STORM THEMES (STORM MIDNIGHT = DEFAULT!)
   ========================================================================= */
const THEMES = [
  { id: "t01", name: "STORM DAY",           mode: "light" },
  { id: "t02", name: "STORM NIGHT",         mode: "dark"  },
  { id: "t03", name: "STORM MIDNIGHT",      mode: "dark"  },
  { id: "t04", name: "STORM DREAM",         mode: "light" },
  { id: "t05", name: "STORM ELEMENTS",      mode: "light" },
  { id: "t06", name: "STORM GOTHIC",        mode: "dark"  },
  { id: "t07", name: "STORM ENERGY",        mode: "dark"  },
  { id: "t08", name: "STORM BLADE",         mode: "dark"  },
  { id: "t09", name: "STORM ELECTRO",       mode: "dark"  },
  { id: "t10", name: "STORM FANTASY",       mode: "dark"  },
  { id: "t11", name: "STORM CYBERPUNK 2077", mode: "dark"  },
  { id: "t12", name: "STORM WARHAMMER 40K",  mode: "dark"  },
  { id: "t13", name: "STORM CITY",          mode: "light" }
];

/* 13 INDEPENDENT WCAG-HARMONIZED COLOR ACCENTS */
const ACCENTS = [
  { name: "Электрик Синий", hex: "#2563eb", rgb: "37, 99, 235",  fg: "#ffffff" },
  { name: "Фиолет",         hex: "#7c3aed", rgb: "124, 58, 237", fg: "#ffffff" },
  { name: "Изумруд",        hex: "#059669", rgb: "5, 150, 105",  fg: "#ffffff" },
  { name: "Киан",           hex: "#0891b2", rgb: "8, 145, 178",  fg: "#ffffff" },
  { name: "Янтарь",         hex: "#b45309", rgb: "180, 83, 9",   fg: "#ffffff" },
  { name: "Коралл",         hex: "#ea580c", rgb: "234, 88, 12",  fg: "#ffffff" },
  { name: "Кармин",         hex: "#dc2626", rgb: "220, 38, 38",  fg: "#ffffff" },
  { name: "Роза",           hex: "#db2777", rgb: "219, 39, 119", fg: "#ffffff" },
  { name: "Индиго",         hex: "#4f46e5", rgb: "79, 70, 229",  fg: "#ffffff" },
  { name: "Бирюза",         hex: "#0f766e", rgb: "15, 118, 110", fg: "#ffffff" },
  { name: "Лайм",           hex: "#4d7c0f", rgb: "77, 124, 15",  fg: "#ffffff" },
  { name: "Охра",           hex: "#92400e", rgb: "146, 64, 14",  fg: "#ffffff" },
  { name: "Сталь",          hex: "#475569", rgb: "71, 85, 105",  fg: "#ffffff" }
];

/* 5 UNIVERSAL NAVIGATION STRUCTURES */
const STRUCTURES = [
  { id: "s1", name: "1. Сайдбар" },
  { id: "s2", name: "2. Хидер" },
  { id: "s3", name: "3. Док-футер" },
  { id: "s4", name: "4. Двойная (Рельс + Хидер)" },
  { id: "s5", name: "5. Плавающий остров" }
];

/* 8 APPROVED VOLUMETRIC ANIMATED ICON PACKS (STORM PRISM 5.0.0) - legacy packs removed */
const ICON_PACKS = [
  { id: "prism_crystal_3d",     name: "1. Кристальная призма 3D",       desc: "По умолчанию: полупрозрачные ювелирные грани, диагональное преломление света и каустические ребра" },
  { id: "isometric_diorama_3d", name: "2. Изометрическая 3D-диорама",   desc: "3-плоскостная изометрическая сцена на объемном подиуме с освещенными гранями и падающей тенью" },
  { id: "candy_lacquer_studio", name: "3. Глянцевый 3D-лак",            desc: "Экструдированный 3D-блок с нижним торцом, сочным лаковым объемом, бликом софтбокса и тенью" },
  { id: "stained_glass_facets", name: "4. Витражные грани",             desc: "Ограненная мозаика из цветных полигональных стекол в титановом переплете с подсветкой" },
  { id: "cyber_hologram_tube",  name: "5. Кибер-неон и плазма",         desc: "Дымчатое стекло, микродорожки, угловые HUD-скобы и светящийся неоновый контур" },
  { id: "tactile_clay_soft3d",  name: "6. Объемная 3D-керамика",        desc: "Пышные сатиновые 3D-формы со сферическим светом, теплым нижним рефлексом и AO-тенью" },
  { id: "horology_microgear",   name: "7. Часовая механика",            desc: "Гильошированный циферблат хронографа, розовое золото, метки шкалы, рубины и блик сапфира" },
  { id: "obsidian_plasma_core", name: "8. Обсидиан и плазменное ядро",  desc: "8-гранная стелс-броня с каналами энергии и пылающим плазменным ядром позади эмблемы" }
];

const ICON_CATALOG = [
  { key: "home",     label: "Главная" },
  { key: "folder",   label: "Файлы" },
  { key: "layers",   label: "Слои" },
  { key: "chart",    label: "Аналитика" },
  { key: "shield",   label: "Защита" },
  { key: "settings", label: "Настройки" },
  { key: "search",   label: "Поиск" },
  { key: "play",     label: "Запуск" },
  { key: "cloud",    label: "Обновления" },
  { key: "cpu",      label: "Процессор" },
  { key: "lock",     label: "Сейф 2FA" },
  { key: "palette",  label: "Оформление" }
];

const NAV_DEFS = [
  { key: "main",   ico: "home",     label: "Рабочее пространство" },
  { key: "proj",   ico: "folder",   label: "Проекты и файлы" },
  { key: "flow",   ico: "layers",   label: "Потоки и слои" },
  { key: "stats",  ico: "chart",    label: "Аналитика" },
  { key: "shield", ico: "shield",   label: "Безопасность" },
  { key: "cfg",    ico: "settings", label: "Конфигурация" }
];

/* =========================================================================
   8 APPROVED VOLUMETRIC ICON PACKS (STORM PRISM 5.0.0)
   Deprecated legacy icon packs
   removed from active catalog. Unknown/legacy IDs fall back to prism_crystal_3d.
   ========================================================================= */
function iconSvg(key, size = 18, onAccent = false, packOverride) {
  const rawPack = packOverride || (typeof state !== 'undefined' && state && state.iconPack) || 'prism_crystal_3d';
  return StormPrismIcons.render(key, size, rawPack);
}

const VIEW_MODES = [
  { id: "flagship",  name: "Флагман\u00a0Монолит",     desc: "Liquid Glass + 3D PBR + 2-слойный шейдер" },
  { id: "compact",   name: "Компакт\u00a0Pro",      desc: "Повышенная плотность рабочей станции" },
  { id: "minimal",   name: "Гиперминимал",     desc: "Максимум воздуха и чистая типографика" },
  { id: "cybergrid", name: "Киберсетка",       desc: "Инженерная сетка и четкие 3px контуры" }
];

const isWebBrowser = typeof window !== "undefined" && !window.__TAURI__ && !(window.chrome && window.chrome.webview) && !window.electronAPI && !window.__STORM_DESKTOP__;

const OPTIONAL_FEATURES = {
  bigPicture:      { optInOnly: true, defaultEnabled: false },
  ecoShader:       { optInOnly: true, defaultEnabled: false },
  webAudioSfx:     { optInOnly: true, defaultEnabled: false },
  decorative3dPbr: { optInOnly: true, defaultEnabled: false },
  win11Snap:       { optInOnly: true, defaultEnabled: !isWebBrowser, desktopOnly: true }
};

const SNAP_ZONES = {
  "2_left":     { left: "0%",   top: "0%",  width: "50%",  height: "100%", label: "Левая половина (50%)", comp: { left: "51%", top: "0%", width: "49%", height: "100%" } },
  "2_right":    { left: "50%",  top: "0%",  width: "50%",  height: "100%", label: "Правая половина (50%)", comp: { left: "0%", top: "0%", width: "49%", height: "100%" } },
  "asym_left":  { left: "0%",   top: "0%",  width: "66%",  height: "100%", label: "Основная 2/3 (66%)", comp: { left: "67%", top: "0%", width: "33%", height: "100%" } },
  "asym_right": { left: "66%",  top: "0%",  width: "34%",  height: "100%", label: "Боковая 1/3 (34%)", comp: { left: "0%", top: "0%", width: "65%", height: "100%" } },
  "3_left":     { left: "0%",   top: "0%",  width: "33.3%",height: "100%", label: "Левая треть (33%)", comp: { left: "34.3%", top: "0%", width: "65.7%", height: "100%" } },
  "3_mid":      { left: "33.3%",top: "0%",  width: "33.4%",height: "100%", label: "Центральная треть (33%)", comp: { left: "0%", top: "0%", width: "32.3%", height: "100%" } },
  "3_right":    { left: "66.7%",top: "0%",  width: "33.3%",height: "100%", label: "Правая треть (33%)", comp: { left: "0%", top: "0%", width: "65.7%", height: "100%" } },
  "q_tr":       { left: "50%",  top: "0%",  width: "50%",  height: "50%",  label: "Правый верх (25%)", comp: { left: "0%", top: "0%", width: "49%", height: "100%" } },
  "q_br":       { left: "50%",  top: "50%", width: "50%",  height: "50%",  label: "Правый низ (25%)", comp: { left: "0%", top: "0%", width: "49%", height: "100%" } },
  "q_tl":       { left: "0%",   top: "0%",  width: "50%",  height: "50%",  label: "Левый верх (25%)", comp: { left: "51%", top: "0%", width: "49%", height: "100%" } },
  "q_bl":       { left: "0%",   top: "50%", width: "50%",  height: "50%",  label: "Левый низ (25%)", comp: { left: "51%", top: "0%", width: "49%", height: "100%" } },
  "c50_left":   { left: "0%",   top: "0%",  width: "25%",  height: "100%", label: "Левая колонка (25%)", comp: { left: "26%", top: "0%", width: "74%", height: "100%" } },
  "c50_mid":    { left: "25%",  top: "0%",  width: "50%",  height: "100%", label: "Широкий центр (50%)", comp: { left: "76%", top: "0%", width: "24%", height: "100%" } },
  "c50_right":  { left: "75%",  top: "0%",  width: "25%",  height: "100%", label: "Правая колонка (25%)", comp: { left: "0%", top: "0%", width: "74%", height: "100%" } }
};

const HOTKEY_CATALOG = [
  { keys: "F11", action: "toggleFullscreen", label_ru: "Полный экран (открыть / вернуть обратно)" },
  { keys: "Esc", action: "escape", label_ru: "Закрыть верхний слой / выйти из полного экрана" },
  { keys: "Ctrl + K", action: "openCmd", label_ru: "Умный поиск и палитра команд" },
  { keys: "Ctrl + F", action: "focusSearch", label_ru: "Фокус на поиск в разделе" },
  { keys: "Ctrl + ,", action: "openSettings", label_ru: "Открыть настройки" },
  { keys: "Ctrl + B", action: "toggleSidebar", label_ru: "Свернуть / развернуть боковую панель" },
  { keys: "F1 / ?", action: "openHotkeys", label_ru: "Справка и карта горячих клавиш" },
  { keys: "F5 / Ctrl + R", action: "refresh", label_ru: "Обновить данные" },
  { keys: "Ctrl + S", action: "save", label_ru: "Сохранить изменения" },
  { keys: "Ctrl + Z / Y", action: "undoRedo", label_ru: "Отменить / повторить" },
  { keys: "Ctrl + + / - / 0", action: "uiScale", label_ru: "Масштаб интерфейса (+/- / 100%)" },
  { keys: "Ctrl + 1..6", action: "switchTab", label_ru: "Переключение основных вкладок" },
  { keys: "Alt + 1..5", action: "switchStruct", label_ru: "Переключение 5 структур навигации" }
];

const _fsSnapshot = { active: false, prevWinMode: "normal", prevSnapRect: null };

function isTypingTarget(target) {
  if (!target || typeof target !== "object") return false;
  const tag = String(target.tagName || "").toUpperCase();
  if (tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT") return true;
  if (target.isContentEditable) return true;
  return false;
}

function matchKeyOrCode(e, keyLower, code) {
  const k = String(e.key || "").toLowerCase();
  return k === keyLower || (code && e.code === code);
}

function isFullscreen() {
  if (typeof document === "undefined") return _fsSnapshot.active;
  return Boolean(document.fullscreenElement || document.documentElement.dataset.stormFullscreen === "1" || _fsSnapshot.active);
}

function setFullscreenDomState(active) {
  _fsSnapshot.active = Boolean(active);
  if (typeof document !== "undefined") {
    document.documentElement.dataset.stormFullscreen = _fsSnapshot.active ? "1" : "0";
    if (document.body) document.body.classList.toggle("storm-fullscreen", _fsSnapshot.active);
    try {
      document.dispatchEvent(new CustomEvent("storm:fullscreenchange", { detail: { fullscreen: _fsSnapshot.active } }));
    } catch (err) { if (typeof console !== "undefined" && console.debug) console.debug("[StormHyperion]", err); }
  }
  return _fsSnapshot.active;
}

function toggleFullscreen(forceState, hooks) {
  const targetState = typeof forceState === "boolean" ? forceState : !isFullscreen();
  const h = hooks || {};
  if (targetState && !_fsSnapshot.active && typeof h.captureState === "function") {
    const snap = h.captureState();
    _fsSnapshot.prevWinMode = snap && snap.winMode ? snap.winMode : "normal";
    _fsSnapshot.prevSnapRect = snap && snap.snapRect ? snap.snapRect : null;
  }
  // 1. Native desktop WebView2 / tao / wry IPC bridge when available (mutually exclusive with browser DOM Fullscreen API)
  let usedNativeIpc = false;
  if (typeof window !== "undefined") {
    try {
      if (window.ipc && typeof window.ipc.postMessage === "function") {
        window.ipc.postMessage(JSON.stringify({ cmd: "toggle_fullscreen", fullscreen: targetState }));
        usedNativeIpc = true;
      } else if (window.chrome && window.chrome.webview && typeof window.chrome.webview.postMessage === "function") {
        window.chrome.webview.postMessage({ cmd: "toggle_fullscreen", fullscreen: targetState });
        usedNativeIpc = true;
      }
    } catch (err) { if (typeof console !== "undefined" && console.debug) console.debug("[StormHyperion]", err); }
  }
  // 2. Browser Fullscreen API only when NOT bridged to native desktop IPC
  if (!usedNativeIpc && typeof document !== "undefined") {
    try {
      if (targetState && !document.fullscreenElement && document.documentElement && typeof document.documentElement.requestFullscreen === "function") {
        const p = document.documentElement.requestFullscreen();
        if (p && typeof p.catch === "function") p.catch((err) => { if (typeof console !== "undefined" && console.debug) console.debug("[StormHyperion:fs]", err); });
      } else if (!targetState && document.fullscreenElement && typeof document.exitFullscreen === "function") {
        const p = document.exitFullscreen();
        if (p && typeof p.catch === "function") p.catch((err) => { if (typeof console !== "undefined" && console.debug) console.debug("[StormHyperion:fs]", err); });
      }
    } catch (err) { if (typeof console !== "undefined" && console.debug) console.debug("[StormHyperion]", err); }
  }
  setFullscreenDomState(targetState);
  if (!targetState && typeof h.restoreState === "function") {
    h.restoreState({ winMode: _fsSnapshot.prevWinMode, snapRect: _fsSnapshot.prevSnapRect });
  } else if (targetState && typeof h.onEnter === "function") {
    h.onEnter();
  }
  return _fsSnapshot.active;
}

function exitFullscreen(hooks) {
  if (!isFullscreen()) return false;
  toggleFullscreen(false, hooks);
  return true;
}

function bindStormHotkeys(handlers) {
  if (typeof document === "undefined") return () => {};
  const h = handlers || {};
  const listener = (e) => {
    const ctrl = e.ctrlKey || e.metaKey;
    const typing = isTypingTarget(e.target);

    if (e.key === "F11" || e.code === "F11") {
      e.preventDefault();
      if (typeof h.onToggleFullscreen === "function") h.onToggleFullscreen();
      else toggleFullscreen(undefined, h.fullscreenHooks);
      return;
    }
    if (e.key === "Escape") {
      e.preventDefault();
      if (typeof h.onEscape === "function") h.onEscape();
      else exitFullscreen(h.fullscreenHooks);
      return;
    }
    if (e.key === "F1" || e.code === "F1") {
      e.preventDefault();
      if (typeof h.onHelp === "function") h.onHelp();
      return;
    }
    if ((e.key === "F5" || e.code === "F5") || (ctrl && !e.altKey && matchKeyOrCode(e, "r", "KeyR"))) {
      if (typeof h.onRefresh === "function") { e.preventDefault(); h.onRefresh(); }
      return;
    }
    if (ctrl && !e.altKey && matchKeyOrCode(e, "k", "KeyK")) {
      if (typeof h.onCommandPalette === "function") { e.preventDefault(); h.onCommandPalette(); }
      return;
    }
    if (ctrl && !e.altKey && matchKeyOrCode(e, "f", "KeyF")) {
      if (typeof h.onSearch === "function") { e.preventDefault(); h.onSearch(); }
      return;
    }
    if (ctrl && !e.altKey && (e.key === "," || e.code === "Comma")) {
      if (typeof h.onSettings === "function") { e.preventDefault(); h.onSettings(); }
      return;
    }
    if (ctrl && !e.altKey && matchKeyOrCode(e, "b", "KeyB")) {
      if (typeof h.onToggleSidebar === "function") { e.preventDefault(); h.onToggleSidebar(); }
      return;
    }
    if (ctrl && !e.altKey && matchKeyOrCode(e, "s", "KeyS")) {
      if (typeof h.onSave === "function") { e.preventDefault(); h.onSave(); }
      return;
    }
    if (ctrl && !e.altKey && (!typing || h.allowUndoInInputs === true) && !e.shiftKey && matchKeyOrCode(e, "z", "KeyZ")) {
      if (typeof h.onUndo === "function") { e.preventDefault(); h.onUndo(); }
      return;
    }
    if (ctrl && !e.altKey && (!typing || h.allowUndoInInputs === true) && (matchKeyOrCode(e, "y", "KeyY") || (e.shiftKey && matchKeyOrCode(e, "z", "KeyZ")))) {
      if (typeof h.onRedo === "function") { e.preventDefault(); h.onRedo(); }
      return;
    }
    if (ctrl && !e.altKey && (e.key === "+" || e.key === "=" || e.code === "Equal" || e.code === "NumpadAdd")) {
      if (typeof h.onScaleUp === "function") { e.preventDefault(); h.onScaleUp(); }
      return;
    }
    if (ctrl && !e.altKey && (e.key === "-" || e.code === "Minus" || e.code === "NumpadSubtract")) {
      if (typeof h.onScaleDown === "function") { e.preventDefault(); h.onScaleDown(); }
      return;
    }
    if (ctrl && !e.altKey && (e.key === "0" || e.code === "Digit0" || e.code === "Numpad0")) {
      if (typeof h.onScaleReset === "function") { e.preventDefault(); h.onScaleReset(); }
      return;
    }
    if (ctrl && !e.altKey && !e.shiftKey && e.code && /^Digit[1-9]$/.test(e.code)) {
      if (typeof h.onSwitchTab === "function") { e.preventDefault(); h.onSwitchTab(Number(e.code.slice(5)) - 1); }
      return;
    }
    if (e.altKey && !ctrl && e.code && /^Digit[1-5]$/.test(e.code)) {
      if (typeof h.onSwitchStructure === "function") { e.preventDefault(); h.onSwitchStructure("s" + e.code.slice(5)); }
      return;
    }
    if (e.altKey && !ctrl && e.key === "Enter") {
      if (typeof h.onAltEnterFullscreen === "function") { e.preventDefault(); h.onAltEnterFullscreen(); }
      return;
    }
    if (!typing && !ctrl && !e.altKey) {
      if (e.key === "?" && typeof h.onHelp === "function") { e.preventDefault(); h.onHelp(); return; }
      if (e.key === "/" && typeof h.onSearch === "function") { e.preventDefault(); h.onSearch(); return; }
    }
  };
  const fsHandler = () => {
    const active = Boolean(document.fullscreenElement);
    const wasActive = _fsSnapshot.active;
    setFullscreenDomState(active);
    if (!active && wasActive && h.fullscreenHooks && typeof h.fullscreenHooks.restoreState === "function") {
      h.fullscreenHooks.restoreState({ winMode: _fsSnapshot.prevWinMode, snapRect: _fsSnapshot.prevSnapRect });
    }
  };
  document.addEventListener("keydown", listener);
  document.addEventListener("fullscreenchange", fsHandler);
  return () => {
    document.removeEventListener("keydown", listener);
    document.removeEventListener("fullscreenchange", fsHandler);
  };
}


const HYP = { viewMode: "flagship", uiScale: 1.0, isWebBrowser: isWebBrowser, lowPower: false };
function renderOdometer(strVal, suffix) {
  return String(strVal == null ? "" : strVal) + (suffix ? String(suffix) : "");
}
function playUiTone() { return false; }
function startHypEngines() { return false; }
function stopHypEngines() { return false; }
const StudioTactile = {
  version: "5.0.0",
  preset: "STORM PRISM",
  bindStylizedRange: function (el) {
    if (!el || el.type !== "range") return;
    const min = el.min !== "" ? Number(el.min) : 0;
    const max = el.max !== "" ? Number(el.max) : 100;
    const val = el.value !== "" ? Number(el.value) : min;
    const pct = max > min ? Math.max(0, Math.min(100, ((val - min) / (max - min)) * 100)) : 0;
    el.style.setProperty("--range-pct", pct.toFixed(2) + "%");
    el.style.setProperty("--st-pct", pct.toFixed(2) + "%");
  }
};


/* =========================================================================
   STORM PRISM (5.0.0, Law 82 / G-UNIVERSAL-THEMED-CONTEXT-MENUS / DEF-034)
   Universal 13-theme right-click context menu engine: flat multicolor SVGs,
   zero OS emojis (DEF-025), viewport clamping, Arrow/Home/End/Enter/Esc nav.
   ========================================================================= */
const StormContextMenu = (function () {
  const ICONS = {
    copy: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-sky)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/></svg>',
    paste: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-emerald)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><rect x="8" y="2" width="8" height="4" rx="1"/></svg>',
    cut: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-amber)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="6" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><line x1="20" y1="4" x2="8.12" y2="15.88"/><line x1="14.47" y1="14.48" x2="20" y2="20"/><line x1="8.12" y1="8.12" x2="12" y2="12"/></svg>',
    selectAll: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-violet)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2"/><path d="M8 12h8M12 8v8"/></svg>',
    refresh: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-sky)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a9 9 0 1 1-2.64-6.36L21 8"/><path d="M21 3v5h-5"/></svg>',
    reset: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-orange)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 12a9 9 0 1 0 3-6.7L3 8"/><path d="M3 3v5h5"/></svg>',
    theme: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-violet)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="13.5" cy="6.5" r=".8" fill="var(--ico-violet)"/><circle cx="17.5" cy="10.5" r=".8" fill="var(--ico-sky)"/><circle cx="8.5" cy="7.5" r=".8" fill="var(--ico-amber)"/><circle cx="6.5" cy="12.5" r=".8" fill="var(--ico-emerald)"/><path d="M12 2a10 10 0 0 0 0 20c1.1 0 2-.9 2-2v-.5c0-.6.4-1 1-1h2a5 5 0 0 0 0-10H12"/></svg>',
    settings: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-sky)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.6.77 1 1.51 1H21a2 2 0 1 1 0 4h-.09c-.74 0-1.25.4-1.51 1z"/></svg>',
    hotkeys: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-indigo)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="4" width="20" height="16" rx="2"/><path d="M6 8h.01M10 8h.01M14 8h.01M18 8h.01M8 12h.01M12 12h.01M16 12h.01M7 16h10"/></svg>',
    fullscreen: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-cyan)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M8 3H5a2 2 0 0 0-2 2v3M21 8V5a2 2 0 0 0-2-2h-3M3 16v3a2 2 0 0 0 2 2h3M16 21h3a2 2 0 0 0 2-2v-3"/></svg>',
    layout: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-emerald)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="9" y1="3" x2="9" y2="21"/><line x1="9" y1="12" x2="21" y2="12"/></svg>',
    play: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-lime)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polygon points="6 4 20 12 6 20 6 4"/></svg>',
    table: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-sky)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="3" y1="9" x2="21" y2="9"/><line x1="3" y1="15" x2="21" y2="15"/><line x1="9" y1="9" x2="9" y2="21"/></svg>',
    info: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-cyan)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>',
    close: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-rose)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>',
    add: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-emerald)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M12 8v8M8 12h8"/></svg>',
    trash: '<svg viewBox="0 0 24 24" fill="none" stroke="var(--ico-rose)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6"/><path d="M10 11v6M14 11v6"/></svg>'
  };

  function safeCopy(text) {
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(String(text || "")).catch((err) => {
          console.warn("[StormContextMenu:copy]", err);
        });
      }
    } catch (err) {
      console.warn("[StormContextMenu:copy]", err);
    }
  }

  function defaultItemsForTarget(target) {
    const el = target && target.nodeType === 1 ? target : null;
    if (el && el.closest("input, textarea, [contenteditable='true']")) {
      const inp = el.closest("input, textarea, [contenteditable='true']");
      return {
        header: "Поле ввода",
        items: [
          { label: "Копировать текст", icon: "copy", kbd: "Ctrl+C", action: () => safeCopy(inp.value || inp.textContent || "") },
          { label: "Выделить все", icon: "selectAll", kbd: "Ctrl+A", action: () => { if (typeof inp.select === "function") inp.select(); } },
          { sep: true },
          { label: "Очистить поле", icon: "trash", danger: true, disabled: Boolean(inp.readOnly || inp.disabled), action: () => { if ("value" in inp) { inp.value = ""; inp.dispatchEvent(new Event("input", { bubbles: true })); } } }
        ]
      };
    }
    if (el && el.closest("table, thead, tbody, tr, td, th")) {
      const row = el.closest("tr");
      const cell = el.closest("td, th");
      return {
        header: "Таблица",
        items: [
          { label: "Копировать ячейку", icon: "copy", action: () => safeCopy(cell ? cell.innerText.trim() : "") },
          { label: "Копировать строку", icon: "table", action: () => safeCopy(row ? row.innerText.replace(/\s+/g, " ").trim() : "") },
          { sep: true },
          { label: "Обновить вид", icon: "refresh", kbd: "F5", action: () => window.location.reload() }
        ]
      };
    }
    if (el && el.closest(".st-toggle-card, .hv-switch-card, .hyp-switch-card, .settings-panel, .st-drawer")) {
      const txt = (el.closest(".st-toggle-card, .hv-switch-card, .hyp-switch-card") || el).textContent || "";
      return {
        header: "Настройки",
        items: [
          { label: "Копировать название", icon: "copy", action: () => safeCopy(txt.trim()) },
          { label: "Сбросить фокус", icon: "close", kbd: "Esc", action: () => { if (document.activeElement && document.activeElement.blur) document.activeElement.blur(); } }
        ]
      };
    }
    const sel = String(window.getSelection ? window.getSelection() : "").trim();
    return {
      header: "STORM PRISM",
      items: [
        { label: "Копировать выделение", icon: "copy", kbd: "Ctrl+C", disabled: !sel, action: () => safeCopy(sel) },
        { label: "Полный экран", icon: "fullscreen", kbd: "F11", action: () => { if (typeof toggleFullscreen === "function") toggleFullscreen(); } },
        { sep: true },
        { label: "Обновить интерфейс", icon: "refresh", kbd: "F5", action: () => window.location.reload() }
      ]
    };
  }

  function createContextMenu(opts) {
    const cfg = opts || {};
    const hostEl = cfg.hostEl || document.querySelector(".app-win") || document.body;
    let menuEl = hostEl.querySelector(":scope > .storm-ctx-menu");
    if (!menuEl) {
      menuEl = document.createElement("div");
      menuEl.className = "storm-ctx-menu";
      menuEl.setAttribute("role", "menu");
      menuEl.setAttribute("aria-label", "Контекстное меню");
      menuEl.hidden = true;
      hostEl.appendChild(menuEl);
    }
    let lastTriggerEl = null;

    function isOpen() {
      return !menuEl.hidden;
    }

    function getButtons() {
      return Array.from(menuEl.querySelectorAll("button.storm-ctx-item:not(:disabled)"));
    }

    function close() {
      if (menuEl.hidden) return;
      menuEl.hidden = true;
      StormSafeHtml.setSafeHtml(menuEl, "");
      if (typeof cfg.onClose === "function") cfg.onClose();
      if (lastTriggerEl && typeof lastTriggerEl.focus === "function" && lastTriggerEl.isConnected) {
        try {
          lastTriggerEl.focus({ preventScroll: true });
        } catch (err) {
          console.warn("[StormContextMenu:focus]", err);
        }
      }
      lastTriggerEl = null;
    }

    function openAt(x, y, spec) {
      const payload = spec && Array.isArray(spec.items) ? spec : defaultItemsForTarget(null);
      StormSafeHtml.setSafeHtml(menuEl, "");
      if (payload.header) {
        const hd = document.createElement("div");
        hd.className = "storm-ctx-header";
        hd.textContent = String(payload.header);
        menuEl.appendChild(hd);
      }
      for (const it of payload.items) {
        if (!it) continue;
        if (it.sep) {
          const sp = document.createElement("div");
          sp.className = "storm-ctx-sep";
          sp.setAttribute("role", "separator");
          menuEl.appendChild(sp);
          continue;
        }
        const btn = document.createElement("button");
        btn.type = "button";
        btn.className = "storm-ctx-item" + (it.danger ? " is-danger" : "");
        btn.setAttribute("role", "menuitem");
        if (it.disabled) btn.disabled = true;
        const ico = document.createElement("span");
        ico.className = "storm-ctx-ico";
        StormSafeHtml.setSafeHtml(ico, ICONS[it.icon] || ICONS.info);
        const lbl = document.createElement("span");
        lbl.className = "storm-ctx-lbl";
        lbl.textContent = String(it.label || "");
        btn.appendChild(ico);
        btn.appendChild(lbl);
        if (it.kbd) {
          const kbd = document.createElement("span");
          kbd.className = "storm-ctx-kbd";
          kbd.textContent = String(it.kbd);
          btn.appendChild(kbd);
        }
        btn.addEventListener("click", (ev) => {
          ev.stopPropagation();
          close();
          if (typeof it.action === "function") {
            try {
              it.action();
            } catch (err) {
              console.warn("[StormContextMenu:action]", err);
            }
          }
        });
        menuEl.appendChild(btn);
      }
      menuEl.hidden = false;
      menuEl.style.left = "0px";
      menuEl.style.top = "0px";
      const r = menuEl.getBoundingClientRect();
      const vw = window.innerWidth;
      const vh = window.innerHeight;
      const clampedX = Math.max(8, Math.min(Math.round(x), Math.max(8, Math.round(vw - r.width - 8))));
      const clampedY = Math.max(8, Math.min(Math.round(y), Math.max(8, Math.round(vh - r.height - 8))));
      menuEl.style.left = clampedX + "px";
      menuEl.style.top = clampedY + "px";
      if (typeof cfg.onOpen === "function") cfg.onOpen(payload);
    }

    function handleContextMenu(e) {
      lastTriggerEl = document.activeElement;
      const resolved = typeof cfg.resolve === "function" ? cfg.resolve(e.target, e) : null;
      const spec = resolved && Array.isArray(resolved.items) && resolved.items.length ? resolved : defaultItemsForTarget(e.target);
      e.preventDefault();
      e.stopPropagation();
      const ptX = (e.clientX || e.clientY) ? e.clientX : Math.round(window.innerWidth * 0.25);
      const ptY = (e.clientX || e.clientY) ? e.clientY : Math.round(window.innerHeight * 0.25);
      openAt(ptX, ptY, spec);
    }

    function handleKeyDown(e) {
      if (menuEl.hidden) return;
      if (e.key === "Escape") {
        e.preventDefault();
        e.stopPropagation();
        close();
        return;
      }
      const btns = getButtons();
      if (!btns.length) return;
      const idx = btns.indexOf(document.activeElement);
      if (e.key === "ArrowDown") {
        e.preventDefault();
        btns[(idx + 1 + btns.length) % btns.length].focus();
      } else if (e.key === "ArrowUp") {
        e.preventDefault();
        btns[(idx - 1 + btns.length) % btns.length].focus();
      } else if (e.key === "Home") {
        e.preventDefault();
        btns[0].focus();
      } else if (e.key === "End") {
        e.preventDefault();
        btns[btns.length - 1].focus();
      } else if (e.key === "Enter" || e.key === " ") {
        if (idx >= 0) {
          e.preventDefault();
          btns[idx].click();
        }
      }
    }

    function handleOutsidePointer(e) {
      if (!menuEl.hidden && !menuEl.contains(e.target)) close();
    }

    const listenTarget = cfg.listenTarget || hostEl;
    listenTarget.addEventListener("contextmenu", handleContextMenu);
    document.addEventListener("mousedown", handleOutsidePointer, true);
    document.addEventListener("keydown", handleKeyDown, true);
    window.addEventListener("resize", close);
    window.addEventListener("blur", close);
    window.addEventListener("scroll", close, true);

    return {
      element: menuEl,
      isOpen,
      openAt,
      close,
      destroy: () => {
        listenTarget.removeEventListener("contextmenu", handleContextMenu);
        document.removeEventListener("mousedown", handleOutsidePointer, true);
        document.removeEventListener("keydown", handleKeyDown, true);
        window.removeEventListener("resize", close);
        window.removeEventListener("blur", close);
        window.removeEventListener("scroll", close, true);
      }
    };
  }

  return {
    ICONS,
    defaultItemsForTarget,
    createContextMenu,
    bindUniversalContextMenus: createContextMenu
  };
})();

/* =========================================================================
   Law 83 (G-PLATFORM-ICONS-LANGUAGE-FLAGS-AND-MONOLITH-BADGE / DEF-035)
   SSOT offline vector registries:
   - StormPlatformIcons: >= 28 authentic hardware/platform SVGs (0 placeholders)
   - StormLanguageFlags: real inline SVG flags for all 16 STORM languages + auto
   Zero <linearGradient>, zero external URLs, zero OS flag emojis.
   ========================================================================= */
const StormPlatformIcons = (function () {
  const ICONS = {
    switch: `<rect x="2" y="5.5" width="5.2" height="13" rx="2.6" fill="#0ea5e9"/><rect x="16.8" y="5.5" width="5.2" height="13" rx="2.6" fill="#ef4444"/><rect x="6.9" y="5.5" width="10.2" height="13" rx="1" fill="#0f172a" stroke="#334155" stroke-width="0.9"/><rect x="8.3" y="7" width="7.4" height="10" rx="0.6" fill="#1e293b"/><rect x="9.3" y="8" width="5.4" height="3.2" rx="0.4" fill="#38bdf8" fill-opacity="0.42"/><circle cx="4.6" cy="9.4" r="1.25" fill="#0f172a"/><circle cx="4.6" cy="14" r="0.65" fill="#e0f2fe"/><circle cx="19.4" cy="13.8" r="1.25" fill="#0f172a"/><circle cx="19.4" cy="9.2" r="0.65" fill="#fee2e2"/><circle cx="18.3" cy="10.4" r="0.55" fill="#fee2e2"/><circle cx="20.5" cy="10.4" r="0.55" fill="#fee2e2"/>`,
    switch2: `<rect x="1.2" y="4.8" width="4.8" height="14.4" rx="2.3" fill="#1e293b" stroke="#06b6d4" stroke-width="1.15"/><rect x="18" y="4.8" width="4.8" height="14.4" rx="2.3" fill="#1e293b" stroke="#f97316" stroke-width="1.15"/><rect x="5.9" y="4.8" width="12.2" height="14.4" rx="1.2" fill="#090d16" stroke="#475569" stroke-width="0.9"/><rect x="7.2" y="6.1" width="9.6" height="11.8" rx="0.7" fill="#111827"/><circle cx="3.6" cy="9.2" r="1.15" fill="#06b6d4"/><rect x="2.9" y="13" width="1.4" height="1.4" rx="0.3" fill="#67e8f9"/><circle cx="20.4" cy="14.2" r="1.15" fill="#f97316"/><circle cx="20.4" cy="8.8" r="0.65" fill="#fdba74"/><path d="M10.1 9.6c0-1.1.9-1.8 2-1.8 1.2 0 2 .7 2 1.7 0 .8-.5 1.4-1.4 2.1l-1.4 1.1h2.9v1.3H9.7v-1.1l2.1-1.8c.5-.4.8-.8.8-1.3 0-.4-.3-.7-.7-.7-.4 0-.7.3-.7.8h-1.1Z" fill="#f8fafc"/>`,
    "3ds": `<rect x="4" y="2.2" width="16" height="9.4" rx="1.8" fill="#1d4ed8" stroke="#1e3a8a" stroke-width="0.8"/><rect x="6" y="3.8" width="12" height="6.2" rx="0.7" fill="#0f172a"/><rect x="6.7" y="4.4" width="10.6" height="2.4" rx="0.4" fill="#38bdf8" fill-opacity="0.48"/><rect x="3.5" y="11.2" width="17" height="1.6" rx="0.7" fill="#1e3a8a"/><rect x="4.6" y="12.6" width="14.8" height="9.2" rx="1.8" fill="#2563eb" stroke="#1e3a8a" stroke-width="0.8"/><rect x="8.3" y="14" width="7.4" height="6.2" rx="0.6" fill="#0f172a"/><circle cx="6.4" cy="15.4" r="1.15" fill="#cbd5e1"/><path d="M6.4 17.7v2.4M5.2 18.9h2.4" stroke="#e2e8f0" stroke-width="1" stroke-linecap="round"/><circle cx="17.6" cy="14.8" r="0.6" fill="#f8fafc"/><circle cx="17.6" cy="17.2" r="0.6" fill="#f8fafc"/><circle cx="16.4" cy="16" r="0.6" fill="#f8fafc"/><circle cx="18.8" cy="16" r="0.6" fill="#f8fafc"/>`,
    ds: `<rect x="5" y="2.4" width="14" height="8.8" rx="1.4" fill="#64748b" stroke="#334155" stroke-width="0.8"/><rect x="7.4" y="3.9" width="9.2" height="5.8" rx="0.5" fill="#0f172a"/><rect x="4.2" y="11" width="15.6" height="1.6" rx="0.6" fill="#475569"/><rect x="5" y="12.4" width="14" height="9.2" rx="1.4" fill="#94a3b8" stroke="#475569" stroke-width="0.8"/><rect x="7.4" y="14.1" width="9.2" height="5.8" rx="0.5" fill="#0f172a"/><path d="M6.1 15.8v2.2M5 16.9h2.2" stroke="#1e293b" stroke-width="1"/><circle cx="17.8" cy="15.8" r="0.55" fill="#1e293b"/><circle cx="17.8" cy="18" r="0.55" fill="#1e293b"/>`,
    wiiu: `<rect x="1.8" y="6" width="20.4" height="12" rx="3.4" fill="#f8fafc" stroke="#334155" stroke-width="0.9"/><rect x="6.6" y="7.8" width="10.8" height="8.4" rx="0.8" fill="#0f172a"/><rect x="7.6" y="8.8" width="8.8" height="3.2" rx="0.4" fill="#0284c7" fill-opacity="0.55"/><circle cx="4.2" cy="9.6" r="1.15" fill="#1e293b"/><path d="M4.2 12.2v2.4M3 13.4h2.4" stroke="#334155" stroke-width="1.1"/><circle cx="19.8" cy="9.6" r="1.15" fill="#1e293b"/><circle cx="19.8" cy="12.8" r="0.55" fill="#334155"/><circle cx="19.8" cy="15.2" r="0.55" fill="#334155"/><circle cx="18.6" cy="14" r="0.55" fill="#334155"/><circle cx="21" cy="14" r="0.55" fill="#334155"/>`,
    wii: `<path d="M8.5 2.5h7.8L18 21.5H7L8.5 2.5Z" fill="#f8fafc" stroke="#475569" stroke-width="1"/><rect x="13.8" y="4.5" width="1.1" height="11.5" rx="0.55" fill="#38bdf8"/><circle cx="10.4" cy="5.5" r="0.8" fill="#22c55e"/><circle cx="10.4" cy="8" r="0.7" fill="#64748b"/><rect x="5.5" y="19.8" width="13.5" height="2" rx="0.7" fill="#94a3b8"/>`,
    gc: `<polygon points="12,3 20.5,7.8 20.5,16.5 12,21.2 3.5,16.5 3.5,7.8" fill="#4f46e5" stroke="#312e81" stroke-width="0.9"/><polygon points="12,3 20.5,7.8 12,12.5 3.5,7.8" fill="#818cf8"/><polygon points="12,12.5 20.5,7.8 20.5,16.5 12,21.2" fill="#3730a3"/><polygon points="12,6.2 16.5,8.7 12,11.2 7.5,8.7" fill="#1e1b4b"/><rect x="10.7" y="13.8" width="2.6" height="4.8" rx="0.5" fill="#c7d2fe"/>`,
    n64: `<path d="M3.5 9.2c0-2.5 2.2-4.2 5-4.2h7c2.8 0 5 1.7 5 4.2l1.2 7.5c.2 1.7-1.1 3.1-2.6 2.8l-2.4-2.2-1.8 1.5c-1.3 1.1-4.5 1.1-5.8 0l-1.8-1.5-2.4 2.2c-1.5.3-2.8-1.1-2.6-2.8l1.2-7.5Z" fill="#64748b" stroke="#1e293b" stroke-width="0.9"/><circle cx="12" cy="12" r="2.2" fill="#e2e8f0"/><path d="M7.2 8.2v3.4M5.5 9.9h3.4" stroke="#0f172a" stroke-width="1.2"/><circle cx="16.2" cy="9.2" r="0.9" fill="#2563eb"/><circle cx="18" cy="10.6" r="0.9" fill="#10b981"/><circle cx="17.2" cy="7.5" r="0.7" fill="#facc15"/><circle cx="15" cy="11.4" r="0.7" fill="#facc15"/>`,
    snes: `<rect x="2" y="6.8" width="20" height="10.4" rx="5.2" fill="#cbd5e1" stroke="#475569" stroke-width="0.9"/><path d="M6.8 9.8v4.4M4.6 12h4.4" stroke="#1e293b" stroke-width="1.6" stroke-linecap="round"/><circle cx="17.2" cy="10.1" r="1" fill="#2563eb"/><circle cx="19.1" cy="12" r="1" fill="#ef4444"/><circle cx="17.2" cy="13.9" r="1" fill="#facc15"/><circle cx="15.3" cy="12" r="1" fill="#22c55e"/><rect x="10.2" y="11.3" width="1.6" height="1.4" rx="0.5" fill="#475569"/><rect x="12.4" y="11.3" width="1.6" height="1.4" rx="0.5" fill="#475569"/>`,
    nes: `<rect x="2" y="7" width="20" height="10" rx="1.6" fill="#cbd5e1" stroke="#334155" stroke-width="0.9"/><rect x="3.5" y="8.4" width="17" height="7.2" rx="0.6" fill="#1e293b"/><path d="M6.8 10v4M4.8 12h4" stroke="#e2e8f0" stroke-width="1.5" stroke-linecap="round"/><rect x="10.3" y="12.8" width="3.4" height="1.3" rx="0.4" fill="#64748b"/><circle cx="16.2" cy="13" r="1.2" fill="#ef4444"/><circle cx="18.8" cy="11.6" r="1.2" fill="#ef4444"/>`,
    gb: `<rect x="5.2" y="2.2" width="13.6" height="19.6" rx="2" fill="#e2e8f0" stroke="#475569" stroke-width="0.9"/><rect x="7" y="4" width="10" height="7.8" rx="0.8" fill="#334155"/><rect x="8.1" y="5" width="7.8" height="5.8" rx="0.3" fill="#84cc16"/><path d="M8.5 14v3.4M6.8 15.7h3.4" stroke="#0f172a" stroke-width="1.3"/><circle cx="16.3" cy="14.9" r="1.05" fill="#be123c"/><circle cx="14.1" cy="16.5" r="1.05" fill="#be123c"/>`,
    gba: `<rect x="1.8" y="6.8" width="20.4" height="10.4" rx="3.8" fill="#6366f1" stroke="#312e81" stroke-width="0.9"/><rect x="6.8" y="8.4" width="10.4" height="7.2" rx="0.6" fill="#0f172a"/><rect x="7.7" y="9.2" width="8.6" height="5.6" rx="0.3" fill="#38bdf8" fill-opacity="0.55"/><path d="M4.3 10.6v3.2M2.7 12.2h3.2" stroke="#e2e8f0" stroke-width="1.25"/><circle cx="19.2" cy="11" r="0.95" fill="#e2e8f0"/><circle cx="20.6" cy="12.8" r="0.95" fill="#e2e8f0"/>`,
    ps5: `<path d="M7.2 2.4c1.3 1 2.2 2.4 2.3 4.5v13.5H7.2V2.4Z" fill="#f8fafc" stroke="#475569" stroke-width="0.7"/><path d="M16.8 2.4c-1.3 1-2.2 2.4-2.3 4.5v13.5h2.3V2.4Z" fill="#f8fafc" stroke="#475569" stroke-width="0.7"/><rect x="9.6" y="4.2" width="4.8" height="16.2" rx="0.6" fill="#0f172a"/><rect x="9.3" y="5.8" width="0.7" height="10.4" rx="0.35" fill="#38bdf8"/><rect x="14" y="5.8" width="0.7" height="10.4" rx="0.35" fill="#38bdf8"/><rect x="5.6" y="20.2" width="12.8" height="1.8" rx="0.8" fill="#1e293b"/>`,
    ps4: `<polygon points="4.5,6.2 20.5,6.2 19,12.2 3,12.2" fill="#0f172a" stroke="#334155" stroke-width="0.8"/><polygon points="5,13 21,13 19.5,18.2 3.5,18.2" fill="#1e293b" stroke="#334155" stroke-width="0.8"/><rect x="4" y="12" width="15.5" height="1.2" rx="0.5" fill="#2563eb"/>`,
    ps3: `<path d="M3 16c1.5-6.8 4.8-9.5 9-9.5s7.5 2.7 9 9.5v2.2H3V16Z" fill="#0f172a" stroke="#334155" stroke-width="0.9"/><path d="M4.5 14.2h15" stroke="#64748b" stroke-width="1"/><rect x="5.5" y="16" width="13" height="0.9" fill="#38bdf8"/>`,
    ps2: `<rect x="4" y="4.8" width="16" height="14.4" rx="0.8" fill="#0f172a" stroke="#334155" stroke-width="0.9"/><path d="M7 6.5v11M9.5 6.5v11M12 6.5v11" stroke="#334155" stroke-width="1"/><rect x="15.2" y="6.8" width="2.5" height="8" rx="0.4" fill="#2563eb"/><circle cx="16.5" cy="17" r="0.9" fill="#22c55e"/>`,
    ps1: `<rect x="2.5" y="6.5" width="19" height="11" rx="1.6" fill="#94a3b8" stroke="#334155" stroke-width="0.9"/><circle cx="12" cy="12" r="4.3" fill="#cbd5e1" stroke="#475569" stroke-width="0.9"/><circle cx="5.4" cy="10.2" r="1.1" fill="#64748b"/><circle cx="18.6" cy="10.2" r="1.1" fill="#64748b"/>`,
    psp: `<rect x="1.6" y="6.8" width="20.8" height="10.4" rx="4.4" fill="#0f172a" stroke="#475569" stroke-width="0.9"/><rect x="6.2" y="8.2" width="11.6" height="7.6" rx="0.6" fill="#1e293b"/><rect x="7" y="8.9" width="10" height="3.2" rx="0.3" fill="#60a5fa" fill-opacity="0.45"/><path d="M3.9 9.8v2.6M2.6 11.1h2.6" stroke="#cbd5e1" stroke-width="1.05"/><circle cx="3.9" cy="14.4" r="1" fill="#475569"/><circle cx="19.6" cy="10.4" r="0.55" fill="#22c55e"/><circle cx="19.6" cy="13.4" r="0.55" fill="#38bdf8"/><circle cx="18.2" cy="11.9" r="0.55" fill="#e879f9"/><circle cx="21" cy="11.9" r="0.55" fill="#f87171"/>`,
    psvita: `<rect x="1.4" y="6.2" width="21.2" height="11.6" rx="5.2" fill="#0f172a" stroke="#38bdf8" stroke-width="0.95"/><rect x="6.4" y="7.8" width="11.2" height="8.4" rx="0.8" fill="#1e293b"/><circle cx="4" cy="14.2" r="1.1" fill="#38bdf8"/><circle cx="20" cy="14.2" r="1.1" fill="#38bdf8"/><path d="M4 8.9v2.4M2.8 10.1h2.4" stroke="#e2e8f0" stroke-width="1"/><circle cx="20" cy="9.2" r="0.55" fill="#e2e8f0"/><circle cx="18.8" cy="10.4" r="0.55" fill="#e2e8f0"/><circle cx="21.2" cy="10.4" r="0.55" fill="#e2e8f0"/>`,
    xbox: `<circle cx="12" cy="12" r="9.4" fill="#15803d" stroke="#22c55e" stroke-width="1.2"/><path d="M6.4 6.8c2.1 1.4 4.1 3.4 5.6 5.4 1.5-2 3.5-4 5.6-5.4M6.2 17.5c1.2-3 3.3-5.2 5.8-5.3 2.5.1 4.6 2.3 5.8 5.3" stroke="#f8fafc" stroke-width="1.9" stroke-linecap="round"/>`,
    genesis: `<rect x="2.2" y="5.8" width="19.6" height="12.4" rx="1.6" fill="#0f172a" stroke="#334155" stroke-width="0.9"/><circle cx="10" cy="12" r="4.6" fill="#1e293b" stroke="#64748b" stroke-width="0.9"/><rect x="16.2" y="8" width="3.8" height="8" rx="0.5" fill="#334155"/><rect x="16.9" y="9.2" width="2.4" height="2" rx="0.3" fill="#ef4444"/>`,
    saturn: `<rect x="2.2" y="6.2" width="19.6" height="11.6" rx="2.2" fill="#1e293b" stroke="#475569" stroke-width="0.9"/><circle cx="12" cy="12" r="4.4" fill="#0f172a" stroke="#38bdf8" stroke-width="0.9"/><path d="M6.4 13.8c3.4 1.8 8 1.2 11.2-1.8" stroke="#facc15" stroke-width="1.2" stroke-linecap="round"/>`,
    dreamcast: `<rect x="2.5" y="5.5" width="19" height="13" rx="2.4" fill="#f8fafc" stroke="#475569" stroke-width="0.9"/><circle cx="12" cy="12" r="4.5" fill="#e2e8f0" stroke="#94a3b8" stroke-width="0.8"/><path d="M12 10.2c1.1 0 1.9.8 1.9 1.8 0 1.3-1.1 2.2-2.5 2.2-1.7 0-3-1.3-3-2.9 0-2 1.6-3.5 3.8-3.5 2.1 0 3.7 1.3 4 3.2" stroke="#f97316" stroke-width="1.35" stroke-linecap="round"/>`,
    neogeo: `<rect x="2.4" y="6" width="19.2" height="12" rx="1.6" fill="#0f172a" stroke="#facc15" stroke-width="0.95"/><rect x="5" y="8.2" width="14" height="7.6" rx="0.8" fill="#1e293b"/><rect x="6.5" y="9.8" width="11" height="2" rx="0.4" fill="#facc15"/><rect x="6.5" y="12.8" width="7" height="1.5" rx="0.4" fill="#38bdf8"/>`,
    atari: `<rect x="2.2" y="6" width="19.6" height="12" rx="1.4" fill="#0f172a" stroke="#b45309" stroke-width="1"/><rect x="3.2" y="13.2" width="17.6" height="3.8" fill="#92400e"/><path d="M12 7.5v4.8M9.4 12.3c1.2-.5 1.8-1.9 1.8-4.8M14.6 12.3c-1.2-.5-1.8-1.9-1.8-4.8" stroke="#f97316" stroke-width="1.3" stroke-linecap="round"/>`,
    spectrum: `<rect x="2.2" y="6.8" width="19.6" height="10.4" rx="1.2" fill="#0f172a" stroke="#475569" stroke-width="0.9"/><rect x="4" y="9" width="10.4" height="5.8" rx="0.5" fill="#1e293b"/><path d="M15 17.1l2.2-9.5h1.2l-2.2 9.5H15Z" fill="#ef4444"/><path d="M16.5 17.1l2.2-9.5h1.2l-2.2 9.5h-1.2Z" fill="#facc15"/><path d="M18 17.1l2.2-9.5h1.2l-2.2 9.5H18Z" fill="#22c55e"/><path d="M19.5 17.1l1.8-7.6v7.6h-1.8Z" fill="#38bdf8"/>`,
    "3do": `<circle cx="7" cy="9" r="3" fill="#ef4444"/><rect x="12.5" y="6" width="6" height="6" rx="0.8" fill="#facc15"/><polygon points="7,18.5 12,11.5 17,18.5" fill="#22c55e"/><circle cx="17.2" cy="15.8" r="2.7" fill="#3b82f6"/>`,
    jaguar: `<rect x="2" y="6.5" width="20" height="11" rx="2.8" fill="#1e293b" stroke="#475569" stroke-width="0.9"/><rect x="7.8" y="8" width="8.4" height="3.2" rx="0.5" fill="#b91c1c"/><rect x="8.8" y="12.6" width="6.4" height="3" rx="0.4" fill="#64748b"/><path d="M4.8 11.4v2.6M3.5 12.7h2.6" stroke="#e2e8f0" stroke-width="1.1"/><circle cx="18.8" cy="12.6" r="0.9" fill="#ef4444"/>`,
    windows: `<polygon points="3,5.6 10.9,4.5 10.9,11.3 3,11.3" fill="#0ea5e9"/><polygon points="12.2,4.3 21,3 21,11.3 12.2,11.3" fill="#0284c7"/><polygon points="3,12.6 10.9,12.6 10.9,19.5 3,18.4" fill="#0284c7"/><polygon points="12.2,12.6 21,12.6 21,21 12.2,19.7" fill="#2563eb"/>`,
    android: `<path d="M5.5 14.5a6.5 6.5 0 0 1 13 0v2.5h-13v-2.5Z" fill="#22c55e"/><path d="M8.5 8.8 6.8 6M15.5 8.8 17.2 6" stroke="#22c55e" stroke-width="1.5" stroke-linecap="round"/><circle cx="9.6" cy="12.6" r="1.05" fill="#052e16"/><circle cx="14.4" cy="12.6" r="1.05" fill="#052e16"/>`,
    linux: `<ellipse cx="12" cy="13.2" rx="5.8" ry="7.4" fill="#0f172a"/><ellipse cx="12" cy="14.2" rx="3.7" ry="5.1" fill="#f8fafc"/><circle cx="10.2" cy="8.2" r="1.35" fill="#f8fafc"/><circle cx="13.8" cy="8.2" r="1.35" fill="#f8fafc"/><circle cx="10.4" cy="8.3" r="0.6" fill="#0f172a"/><circle cx="13.6" cy="8.3" r="0.6" fill="#0f172a"/><polygon points="10.4,9.8 13.6,9.8 12,11.8" fill="#f59e0b"/><ellipse cx="8.6" cy="20.2" rx="2.4" ry="1.2" fill="#f59e0b"/><ellipse cx="15.4" cy="20.2" rx="2.4" ry="1.2" fill="#f59e0b"/>`,
    macos: `<rect x="3" y="4.2" width="18" height="12.6" rx="1.6" fill="#1e293b" stroke="#94a3b8" stroke-width="1"/><rect x="4.5" y="5.6" width="15" height="9.8" rx="0.7" fill="#38bdf8"/><path d="M12 5.6v9.8h7.5V5.6H12Z" fill="#0284c7"/><circle cx="9.3" cy="9.4" r="0.8" fill="#0f172a"/><circle cx="14.7" cy="9.4" r="0.8" fill="#f8fafc"/><path d="M8.5 12.2c1.1 1.4 5.9 1.4 7 0" stroke="#0f172a" stroke-width="1.2" stroke-linecap="round"/><rect x="9.2" y="17.2" width="5.6" height="2" rx="0.5" fill="#cbd5e1"/><rect x="7" y="19.2" width="10" height="1.2" rx="0.6" fill="#94a3b8"/>`,
    ios: `<rect x="6.5" y="2.2" width="11" height="19.6" rx="2.4" fill="#1e293b" stroke="#94a3b8" stroke-width="1"/><rect x="7.7" y="3.5" width="8.6" height="17" rx="1.5" fill="#0f172a"/><rect x="9.9" y="4.3" width="4.2" height="1.15" rx="0.57" fill="#38bdf8"/><rect x="9.6" y="18.6" width="4.8" height="0.8" rx="0.4" fill="#cbd5e1"/>`,
    web: `<circle cx="12" cy="12" r="9" fill="#0284c7"/><ellipse cx="12" cy="12" rx="4.2" ry="9" stroke="#bae6fd" stroke-width="1.25"/><path d="M3.5 9h17M3.5 15h17" stroke="#bae6fd" stroke-width="1.2"/>`
  };

  const PLATFORMS = [
    { id: "switch", name: "Nintendo Switch" },
    { id: "switch2", name: "Nintendo Switch 2" },
    { id: "3ds", name: "Nintendo 3DS" },
    { id: "ds", name: "Nintendo DS" },
    { id: "wiiu", name: "Nintendo Wii U" },
    { id: "wii", name: "Nintendo Wii" },
    { id: "gc", name: "Nintendo GameCube" },
    { id: "n64", name: "Nintendo 64" },
    { id: "snes", name: "Super Nintendo (SNES)" },
    { id: "nes", name: "Nintendo NES" },
    { id: "gb", name: "Game Boy" },
    { id: "gba", name: "Game Boy Advance" },
    { id: "ps5", name: "PlayStation 5" },
    { id: "ps4", name: "PlayStation 4" },
    { id: "ps3", name: "PlayStation 3" },
    { id: "ps2", name: "PlayStation 2" },
    { id: "ps1", name: "PlayStation 1" },
    { id: "psp", name: "PlayStation Portable" },
    { id: "psvita", name: "PlayStation Vita" },
    { id: "xbox", name: "Xbox" },
    { id: "genesis", name: "Sega Genesis" },
    { id: "saturn", name: "Sega Saturn" },
    { id: "dreamcast", name: "Sega Dreamcast" },
    { id: "neogeo", name: "Neo Geo" },
    { id: "atari", name: "Atari" },
    { id: "spectrum", name: "ZX Spectrum" },
    { id: "3do", name: "3DO" },
    { id: "jaguar", name: "Atari Jaguar" },
    { id: "windows", name: "Windows" },
    { id: "android", name: "Android" },
    { id: "linux", name: "Linux" },
    { id: "macos", name: "macOS" },
    { id: "ios", name: "iOS" },
    { id: "web", name: "Web" }
  ];

  // Specific matchers ordered BEFORE generic substrings (e.g. switch2 before switch, 3ds before ds)
  const MATCHERS = [
    ["switch2", /\bswitch\s*2\b|\bsw2\b|\bns2\b/i],
    ["switch", /\bnintendo\s*switch\b|\bswitch\b|\bnsw\b/i],
    ["3ds", /\b3ds\b/i],
    ["ds", /\bnintendo\s*ds\b|\bnds\b|\bds\b/i],
    ["wiiu", /\bwii\s*u\b|\bwiiu\b/i],
    ["wii", /\bwii\b/i],
    ["gc", /\bgamecube\b|\bgcn\b|\bgc\b/i],
    ["n64", /\bnintendo\s*64\b|\bn64\b/i],
    ["snes", /\bsnes\b|\bsuper\s*nintendo\b|\bsuper\s*famicom\b/i],
    ["nes", /\bnes\b|\bfamicom\b/i],
    ["gba", /\bgba\b|\bgame\s*boy\s*advance\b/i],
    ["gb", /\bgbc\b|\bgame\s*boy\b|\bgb\b/i],
    ["ps5", /\bplaystation\s*5\b|\bps5\b/i],
    ["ps4", /\bplaystation\s*4\b|\bps4\b/i],
    ["ps3", /\bplaystation\s*3\b|\bps3\b/i],
    ["ps2", /\bplaystation\s*2\b|\bps2\b/i],
    ["psvita", /\bps\s*vita\b|\bvita\b/i],
    ["psp", /\bpsp\b|\bplaystation\s*portable\b/i],
    ["ps1", /\bplaystation\s*1?\b|\bps1\b|\bpsx\b/i],
    ["xbox", /\bxbox\b/i],
    ["genesis", /\bgenesis\b|\bmega\s*drive\b/i],
    ["saturn", /\bsaturn\b/i],
    ["dreamcast", /\bdreamcast\b/i],
    ["neogeo", /\bneo\s*geo\b|\bneogeo\b/i],
    ["jaguar", /\bjaguar\b/i],
    ["atari", /\batari\b/i],
    ["spectrum", /\bspectrum\b|\bzx\b/i],
    ["3do", /\b3do\b/i],
    ["windows", /\bwindows\b|\bwin32\b|\bwin11\b/i],
    ["android", /\bandroid\b/i],
    ["linux", /\blinux\b|\bubuntu\b|\bsteam\s*os\b/i],
    ["macos", /\bmacos\b|\bmac\s*os\b|\bosx\b/i],
    ["ios", /\bios\b|\biphone\b|\bipad\b/i],
    ["web", /\bweb\b|\bbrowser\b/i]
  ];

  function resolvePlatformId(nameOrId) {
    const raw = String(nameOrId || "").trim();
    if (!raw) return null;
    const low = raw.toLowerCase();
    if (Object.prototype.hasOwnProperty.call(ICONS, low)) return low;
    for (const [id, re] of MATCHERS) {
      if (re.test(raw)) return id;
    }
    return null;
  }

  function hasPlatformIcon(nameOrId) {
    return resolvePlatformId(nameOrId) !== null;
  }

  function renderPlatformIcon(nameOrId, size = 18) {
    const id = resolvePlatformId(nameOrId) || "web";
    const px = Math.max(12, Math.round(Number(size) || 18));
    return `<svg class="storm-platform-svg" data-platform-icon="${id}" width="${px}" height="${px}" viewBox="0 0 24 24" fill="none" style="color:var(--ico-sky,#38bdf8)" aria-hidden="true">${ICONS[id]}</svg>`;
  }

  return { PLATFORMS, ICONS, resolvePlatformId, hasPlatformIcon, renderPlatformIcon };
})();

const StormLanguageFlags = (function () {
  const FLAGS = {
    auto: `<rect width="24" height="16" fill="#0f172a"/><circle cx="12" cy="8" r="5.6" fill="#0284c7" stroke="#bae6fd" stroke-width="0.8"/><ellipse cx="12" cy="8" rx="2.7" ry="5.6" stroke="#e0f2fe" stroke-width="0.85"/><path d="M6.6 6.4h10.8M6.6 9.6h10.8" stroke="#e0f2fe" stroke-width="0.8"/>`,
    de: `<rect width="24" height="5.34" fill="#111827"/><rect y="5.34" width="24" height="5.33" fill="#dc2626"/><rect y="10.67" width="24" height="5.33" fill="#facc15"/>`,
    en: `<rect width="24" height="16" fill="#012169"/><path d="M0 0 24 16M24 0 0 16" stroke="#ffffff" stroke-width="3.2"/><path d="M0 0 24 16M24 0 0 16" stroke="#c8102e" stroke-width="1.3"/><path d="M12 0v16M0 8h24" stroke="#ffffff" stroke-width="4.8"/><path d="M12 0v16M0 8h24" stroke="#c8102e" stroke-width="2.6"/>`,
    es: `<rect width="24" height="16" fill="#c60b1e"/><rect y="4" width="24" height="8" fill="#ffc400"/><rect x="5.2" y="6.1" width="2.4" height="3.8" rx="0.5" fill="#c60b1e"/><rect x="5.8" y="6.9" width="1.2" height="2.2" fill="#f59e0b"/>`,
    fr: `<rect width="8" height="16" fill="#0055a4"/><rect x="8" width="8" height="16" fill="#ffffff"/><rect x="16" width="8" height="16" fill="#ef4135"/>`,
    it: `<rect width="8" height="16" fill="#009246"/><rect x="8" width="8" height="16" fill="#ffffff"/><rect x="16" width="8" height="16" fill="#ce2b37"/>`,
    "pt-BR": `<rect width="24" height="16" fill="#009c3b"/><polygon points="12,2.2 21.4,8 12,13.8 2.6,8" fill="#ffdf00"/><circle cx="12" cy="8" r="3.6" fill="#002776"/><path d="M8.6 7.5c2.2-.8 4.8-.6 6.8.9" stroke="#ffffff" stroke-width="0.9"/>`,
    vi: `<rect width="24" height="16" fill="#da251d"/><polygon points="12,3.4 13.3,7.1 17.2,7.1 14,9.4 15.2,13.1 12,10.8 8.8,13.1 10,9.4 6.8,7.1 10.7,7.1" fill="#ffff00"/>`,
    be: `<rect width="24" height="10.67" fill="#c8313e"/><rect y="10.67" width="24" height="5.33" fill="#4aa657"/><rect width="3.8" height="16" fill="#ffffff"/><path d="M1.9 2.2 3.1 4 1.9 5.8.7 4 1.9 2.2ZM1.9 6.6 3.1 8.4 1.9 10.2.7 8.4 1.9 6.6ZM1.9 11 3.1 12.8 1.9 14.6.7 12.8 1.9 11Z" fill="#c8313e"/>`,
    ru: `<rect width="24" height="5.34" fill="#ffffff"/><rect y="5.34" width="24" height="5.33" fill="#0039a6"/><rect y="10.67" width="24" height="5.33" fill="#d52b1e"/>`,
    uk: `<rect width="24" height="8" fill="#0057b7"/><rect y="8" width="24" height="8" fill="#ffd700"/>`,
    ur: `<rect width="24" height="16" fill="#01411c"/><rect width="6" height="16" fill="#ffffff"/><circle cx="15" cy="8" r="4.1" fill="#ffffff"/><circle cx="16.3" cy="7.3" r="3.4" fill="#01411c"/><polygon points="17.3,4.7 17.8,6.1 19.2,6.1 18.1,7 18.5,8.3 17.3,7.5 16.1,8.3 16.5,7 15.4,6.1 16.8,6.1" fill="#ffffff"/>`,
    ar: `<rect width="24" height="16" fill="#006c35"/><path d="M6.2 6.8h11.6M7.4 5.5c1.6.9 2.6-.9 4.2 0 1.4.8 2.8-.6 4.4.1" stroke="#ffffff" stroke-width="1.2" stroke-linecap="round"/><path d="M7.2 11h9.6" stroke="#ffffff" stroke-width="1.4" stroke-linecap="round"/><path d="M15.8 10v2" stroke="#ffffff" stroke-width="1.1"/>`,
    hi: `<rect width="24" height="5.34" fill="#ff9933"/><rect y="5.34" width="24" height="5.33" fill="#ffffff"/><rect y="10.67" width="24" height="5.33" fill="#138808"/><circle cx="12" cy="8" r="2.1" stroke="#000080" stroke-width="0.7"/><circle cx="12" cy="8" r="0.6" fill="#000080"/>`,
    bn: `<rect width="24" height="16" fill="#006a4e"/><circle cx="10.8" cy="8" r="4.4" fill="#f42a41"/>`,
    ja: `<rect width="24" height="16" fill="#ffffff"/><circle cx="12" cy="8" r="4.6" fill="#bc002d"/>`,
    zh: `<rect width="24" height="16" fill="#de2910"/><polygon points="5.2,2.4 6,4.9 8.6,4.9 6.5,6.4 7.3,8.9 5.2,7.4 3.1,8.9 3.9,6.4 1.8,4.9 4.4,4.9" fill="#ffde00"/><circle cx="10.2" cy="2.6" r="0.7" fill="#ffde00"/><circle cx="11.6" cy="4.2" r="0.7" fill="#ffde00"/><circle cx="11.6" cy="6.6" r="0.7" fill="#ffde00"/><circle cx="10.1" cy="8.2" r="0.7" fill="#ffde00"/>`
  };

  const LANGUAGES = [
    { code: "auto", native: "Авто (ОС)", rtl: false, tag: "OS" },
    { code: "de", native: "Deutsch", rtl: false, tag: "DE" },
    { code: "en", native: "English", rtl: false, tag: "EN" },
    { code: "es", native: "Español", rtl: false, tag: "ES" },
    { code: "fr", native: "Français", rtl: false, tag: "FR" },
    { code: "it", native: "Italiano", rtl: false, tag: "IT" },
    { code: "pt-BR", native: "Português (Brasil)", rtl: false, tag: "PT" },
    { code: "vi", native: "Tiếng Việt", rtl: false, tag: "VI" },
    { code: "be", native: "Беларуская", rtl: false, tag: "BE" },
    { code: "ru", native: "Русский", rtl: false, tag: "RU" },
    { code: "uk", native: "Українська", rtl: false, tag: "UK" },
    { code: "ur", native: "اردو", rtl: true, tag: "RTL" },
    { code: "ar", native: "العربية", rtl: true, tag: "RTL" },
    { code: "hi", native: "हिन्दी", rtl: false, tag: "HI" },
    { code: "bn", native: "বাংলা", rtl: false, tag: "BN" },
    { code: "ja", native: "日本語", rtl: false, tag: "JA" },
    { code: "zh", native: "简体中文", rtl: false, tag: "ZH" }
  ];

  function resolveLangCode(codeOrName) {
    const raw = String(codeOrName || "").trim();
    if (!raw) return "auto";
    if (Object.prototype.hasOwnProperty.call(FLAGS, raw)) return raw;
    const low = raw.toLowerCase();
    for (const lg of LANGUAGES) {
      if (lg.code.toLowerCase() === low || lg.native.toLowerCase() === low) return lg.code;
    }
    if (low.includes("авто") || low.includes("auto")) return "auto";
    if (low.includes("portugu")) return "pt-BR";
    if (low.includes("中文") || low.startsWith("zh")) return "zh";
    if (low.startsWith("pt")) return "pt-BR";
    const base = low.split(/[-_]/)[0];
    if (Object.prototype.hasOwnProperty.call(FLAGS, base)) return base;
    return null;
  }

  function renderLanguageFlag(codeOrName, width = 22, height = 15) {
    const code = resolveLangCode(codeOrName) || "auto";
    const w = Math.max(12, Math.round(Number(width) || 22));
    const h = Math.max(9, Math.round(Number(height) || 15));
    return `<svg class="storm-flag-svg" data-lang-flag="${code}" width="${w}" height="${h}" viewBox="0 0 24 16" fill="none" style="color:var(--ico-blue,#60a5fa);border-radius:2px" aria-hidden="true">${FLAGS[code]}</svg>`;
  }

  return { LANGUAGES, FLAGS, resolveLangCode, renderLanguageFlag };
})();

/* Law 84 (G-VERSION-BADGE-COOKIES-FOOTER-AND-SITE-SHIELD / DEF-037):
   StormVersionBadge, StormCookieConsent, StormLegalFooter, StormSiteShield. */
const StormVersionBadge = (function () {
  const SEMVER_RE = /^\d+\.\d+(?:\.\d+)?(?:-[0-9A-Za-z.-]+)?$/;

  function normalizeVersion(ver) {
    let s = String(ver === undefined || ver === null ? '' : ver).trim();
    s = s.replace(/^[vV]+(?=\d)/, '').trim();
    return s;
  }

  function isValidSemver(ver) {
    const raw = String(ver === undefined || ver === null ? '' : ver).trim();
    if (/^[vV]/.test(raw)) return false;
    return SEMVER_RE.test(raw);
  }

  function escapeAttr(val) {
    return String(val)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function renderVersionBadge(ver, opts) {
    const cfg = opts && typeof opts === 'object' ? opts : {};
    const clean = normalizeVersion(ver) || '0.0.0';
    const title = cfg.title ? String(cfg.title) : ('Версия ' + clean);
    const idAttr = cfg.id ? ' id="' + escapeAttr(cfg.id) + '"' : '';
    return '<span class="storm-version-badge"' + idAttr + ' data-app-version="' + escapeAttr(clean) + '" data-storm-tip="' + escapeAttr(title) + '">' + escapeAttr(clean) + '</span>';
  }

  return { SEMVER_RE, normalizeVersion, isValidSemver, renderVersionBadge };
})();

const StormCookieConsent = (function () {
  const STORAGE_KEY = 'storm_cookie_consent_v1';
  const CONSENT_VERSION = '1';

  function getConsent() {
    try {
      const raw = globalScope.localStorage ? globalScope.localStorage.getItem(STORAGE_KEY) : null;
      if (!raw) return null;
      const parsed = JSON.parse(raw);
      if (parsed && (parsed.mode === 'essential' || parsed.mode === 'all')) return parsed;
      return null;
    } catch (err) {
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormCookieConsent:get]', err);
      return null;
    }
  }

  function saveConsent(mode) {
    const safeMode = mode === 'all' ? 'all' : 'essential';
    const rec = { mode: safeMode, version: CONSENT_VERSION, acceptedAt: new Date().toISOString() };
    try {
      if (globalScope.localStorage) {
        globalScope.localStorage.setItem(STORAGE_KEY, JSON.stringify(rec));
      }
    } catch (err) {
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormCookieConsent:save]', err);
    }
    return rec;
  }

  function clearConsent() {
    try {
      if (globalScope.localStorage) globalScope.localStorage.removeItem(STORAGE_KEY);
    } catch (err) {
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormCookieConsent:clear]', err);
    }
  }

  function mount(opts) {
    const cfg = opts && typeof opts === 'object' ? opts : {};
    const doc = globalScope.document;
    if (!doc) return { open: function () {}, close: function () {}, isOpen: function () { return false; }, getConsent, saveConsent, clearConsent };
    const hostEl = cfg.hostEl || doc.body;
    const siteName = cfg.siteName ? String(cfg.siteName) : 'STORM';
    const links = cfg.links && typeof cfg.links === 'object' ? cfg.links : {};
    const onOpenLegal = typeof cfg.onOpenLegal === 'function' ? cfg.onOpenLegal : null;
    const onChange = typeof cfg.onChange === 'function' ? cfg.onChange : null;

    let urlForce = false;
    try {
      const sp = new URLSearchParams(globalScope.location ? (globalScope.location.search || '') : '');
      urlForce = sp.get('cookies') === '1';
    } catch (err) {
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormCookieConsent:url]', err);
    }

    let banner = hostEl.querySelector(':scope > .storm-cookie-banner') || doc.getElementById('stormCookieBanner');
    if (!banner) {
      banner = doc.createElement('aside');
      banner.id = 'stormCookieBanner';
      banner.className = 'storm-cookie-banner';
      banner.setAttribute('role', 'region');
      banner.setAttribute('aria-label', 'Уведомление о cookie и локальном хранилище');
      banner.hidden = true;

      const makeLinkEl = function (label, tab, href) {
        if (onOpenLegal) {
          const b = doc.createElement('button');
          b.type = 'button';
          b.className = 'storm-cookie-link';
          b.setAttribute('data-legal-tab', tab);
          b.textContent = label;
          b.addEventListener('click', function () { onOpenLegal(tab); });
          return b;
        }
        const a = doc.createElement('a');
        a.className = 'storm-cookie-link';
        a.href = href || ('/' + tab);
        a.textContent = label;
        return a;
      };

      const hd = doc.createElement('div');
      hd.className = 'storm-cookie-head';
      const title = doc.createElement('div');
      title.className = 'storm-cookie-title';
      title.textContent = 'Cookie и локальные настройки ' + siteName;
      const closeBtn = doc.createElement('button');
      closeBtn.type = 'button';
      closeBtn.className = 'storm-cookie-close';
      closeBtn.setAttribute('aria-label', 'Закрыть уведомление о cookie');
      closeBtn.textContent = 'x';
      hd.appendChild(title);
      hd.appendChild(closeBtn);

      const text = doc.createElement('p');
      text.className = 'storm-cookie-text';
      text.textContent = 'Используются обязательные cookie для работы сессии и локальное хранилище браузера (localStorage / IndexedDB) для темы, языка, настроек и кэша. Подробности:';

      const linksRow = doc.createElement('div');
      linksRow.className = 'storm-cookie-links';
      linksRow.appendChild(makeLinkEl('Политика Cookie', 'cookies', links.cookies || '/cookies'));
      linksRow.appendChild(makeLinkEl('Конфиденциальность', 'privacy', links.privacy || '/privacy'));
      linksRow.appendChild(makeLinkEl('Условия использования', 'terms', links.terms || '/terms'));

      const actions = doc.createElement('div');
      actions.className = 'storm-cookie-actions';
      const btnEssential = doc.createElement('button');
      btnEssential.type = 'button';
      btnEssential.className = 'storm-cookie-btn';
      btnEssential.setAttribute('data-cookie-action', 'essential');
      btnEssential.textContent = 'Только обязательные';
      const btnAcceptAll = doc.createElement('button');
      btnAcceptAll.type = 'button';
      btnAcceptAll.className = 'storm-cookie-btn is-primary';
      btnAcceptAll.setAttribute('data-cookie-action', 'all');
      btnAcceptAll.textContent = 'Принять';
      actions.appendChild(btnEssential);
      actions.appendChild(btnAcceptAll);

      banner.appendChild(hd);
      banner.appendChild(text);
      banner.appendChild(linksRow);
      banner.appendChild(actions);
      hostEl.appendChild(banner);

      const close = function () { banner.hidden = true; };
      const choose = function (mode) {
        const rec = saveConsent(mode);
        close();
        if (onChange) onChange(rec);
      };
      closeBtn.addEventListener('click', close);
      btnEssential.addEventListener('click', function () { choose('essential'); });
      btnAcceptAll.addEventListener('click', function () { choose('all'); });
    }

    const open = function () { banner.hidden = false; };
    const close = function () { banner.hidden = true; };
    const isOpen = function () { return !banner.hidden; };

    const autoShow = cfg.autoShow === undefined ? true : Boolean(cfg.autoShow);
    if (cfg.forceShow || urlForce || (autoShow && !getConsent())) {
      open();
    }

    return { el: banner, open, close, isOpen, getConsent, saveConsent, clearConsent };
  }

  return { STORAGE_KEY, CONSENT_VERSION, getConsent, saveConsent, clearConsent, mount };
})();

const StormLegalFooter = (function () {
  function mount(opts) {
    const cfg = opts && typeof opts === 'object' ? opts : {};
    const doc = globalScope.document;
    if (!doc) return null;
    const hostEl = cfg.hostEl || doc.body;
    const year = cfg.year || new Date().getFullYear();
    const productName = cfg.productName ? String(cfg.productName) : '';
    const version = cfg.version ? StormVersionBadge.normalizeVersion(cfg.version) : '';
    const onOpenCookies = typeof cfg.onOpenCookies === 'function' ? cfg.onOpenCookies : null;
    const onOpenLegal = typeof cfg.onOpenLegal === 'function' ? cfg.onOpenLegal : null;
    const isWebsite = cfg.isWebsite === undefined ? true : Boolean(cfg.isWebsite);

    let footer = hostEl.querySelector(':scope > .storm-legal-footer') || doc.getElementById('stormLegalFooter');
    if (!footer) {
      footer = doc.createElement('footer');
      footer.id = 'stormLegalFooter';
      footer.className = 'storm-legal-footer';
      footer.setAttribute('role', 'contentinfo');
      footer.setAttribute('aria-label', 'Правовая информация STORM TEAM');

      const copy = doc.createElement('span');
      copy.className = 'storm-legal-copy';
      const labelPrefix = productName ? (productName + (version ? ' ' + version : '') + ' | ') : '';
      copy.textContent = labelPrefix + 'STORM PRISM 5.0.0 | \u00A9 ' + year + ' STORM TEAM. Все права защищены.';
      footer.appendChild(copy);

      const links = doc.createElement('div');
      links.className = 'storm-legal-links';
      const addAction = function (text, fn, attrName, attrVal) {
        const b = doc.createElement('button');
        b.type = 'button';
        b.className = 'storm-legal-link';
        b.textContent = text;
        if (attrName) b.setAttribute(attrName, attrVal);
        b.addEventListener('click', fn);
        links.appendChild(b);
      };
      if (isWebsite && onOpenCookies) {
        addAction('Cookies', onOpenCookies, 'data-legal-action', 'cookies');
      }
      if (onOpenLegal) {
        addAction('Конфиденциальность', function () { onOpenLegal('privacy'); }, 'data-legal-action', 'privacy');
        addAction('Условия', function () { onOpenLegal('terms'); }, 'data-legal-action', 'terms');
      }
      if (links.childNodes.length > 0) footer.appendChild(links);
      hostEl.appendChild(footer);
    }
    return footer;
  }

  return { mount };
})();

const StormSiteShield = (function () {
  const REQUIRED_SECURITY_HEADERS = [
    'Content-Security-Policy',
    'X-Frame-Options',
    'X-Content-Type-Options',
    'Referrer-Policy',
    'Permissions-Policy',
    'Strict-Transport-Security'
  ];

  function isFileOrEditableTarget(el) {
    if (!el || el.nodeType !== 1) return false;
    if (el.closest('input, textarea, select, [contenteditable="true"], [contenteditable=""], pre, code, [data-allow-copy="1"]')) {
      return true;
    }
    if (el.closest('a[download], a[href^="blob:"], a[href^="data:"], [data-storm-download], [data-allow-download="1"], input[type="file"], [data-storm-dropzone], .storm-dropzone')) {
      return true;
    }
    return false;
  }

  function hasFilesTransfer(ev) {
    try {
      if (!ev || !ev.dataTransfer || !ev.dataTransfer.types) return false;
      const types = Array.from(ev.dataTransfer.types);
      return types.indexOf('Files') >= 0;
    } catch (err) {
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormSiteShield:dt]', err);
      return false;
    }
  }

  function checkFrameGuard(hostEl) {
    let status = 'top';
    try {
      if (globalScope.self !== globalScope.top) {
        status = 'framed';
      }
    } catch (err) {
      status = 'cross-origin-framed';
      if (typeof console !== 'undefined' && console.debug) console.debug('[StormSiteShield:frame]', err);
    }
    if (hostEl && hostEl.setAttribute) {
      hostEl.setAttribute('data-storm-frame-status', status);
    }
    return status;
  }

  function enable(opts) {
    const cfg = opts && typeof opts === 'object' ? opts : {};
    const doc = globalScope.document;
    if (!doc) {
      return { disable: function () {}, isEnabled: function () { return false; }, getStatus: function () { return { enabled: false }; } };
    }
    const hostEl = cfg.hostEl || doc.documentElement;
    const blockBulkCopy = cfg.blockBulkCopy === undefined ? true : Boolean(cfg.blockBulkCopy);
    const blockSaveShortcut = cfg.blockSaveShortcut === undefined ? true : Boolean(cfg.blockSaveShortcut);
    const blockViewSource = cfg.blockViewSource === undefined ? true : Boolean(cfg.blockViewSource);
    const allowDevtools = cfg.allowDevtools === undefined ? false : Boolean(cfg.allowDevtools);
    const allowAppSave = Boolean(cfg.allowAppSave);

    let enabled = true;
    hostEl.classList.add('storm-shield-active');
    hostEl.setAttribute('data-storm-shield', 'active');
    const frameStatus = checkFrameGuard(hostEl);

    const onCopyCut = function (e) {
      if (!enabled || !blockBulkCopy) return;
      if (isFileOrEditableTarget(e.target)) return;
      const sel = globalScope.getSelection ? globalScope.getSelection() : null;
      const anchorEl = sel && sel.anchorNode ? (sel.anchorNode.nodeType === 1 ? sel.anchorNode : sel.anchorNode.parentElement) : null;
      if (anchorEl && isFileOrEditableTarget(anchorEl)) return;
      e.preventDefault();
    };

    const onSelectStart = function (e) {
      if (!enabled || !blockBulkCopy) return;
      if (isFileOrEditableTarget(e.target)) return;
      e.preventDefault();
    };

    const onDragStart = function (e) {
      if (!enabled) return;
      if (hasFilesTransfer(e)) return;
      if (isFileOrEditableTarget(e.target)) return;
      const t = e.target && e.target.nodeType === 1 ? e.target : null;
      if (t && t.closest('[draggable="true"]')) return;
      if (t && (t.tagName === 'IMG' || t.tagName === 'SVG' || t.closest('svg'))) {
        e.preventDefault();
      }
    };

    const onKeyDown = function (e) {
      if (!enabled) return;
      const ctrl = e.ctrlKey || e.metaKey;
      const code = e.code || '';
      if (blockViewSource && ctrl && !e.shiftKey && !e.altKey && code === 'KeyU') {
        e.preventDefault();
        return;
      }
      if (blockSaveShortcut && !allowAppSave && ctrl && !e.shiftKey && !e.altKey && code === 'KeyS') {
        if (!isFileOrEditableTarget(e.target)) {
          e.preventDefault();
          return;
        }
      }
      if (!allowDevtools) {
        if (code === 'F12' || (ctrl && e.shiftKey && (code === 'KeyI' || code === 'KeyJ' || code === 'KeyC'))) {
          e.preventDefault();
        }
      }
    };

    const onContextMenu = function (e) {
      if (!enabled) return;
      if (isFileOrEditableTarget(e.target)) return;
      if (e.defaultPrevented) return;
      if (!globalScope.StormContextMenu) {
        e.preventDefault();
      }
    };

    hostEl.addEventListener('copy', onCopyCut);
    hostEl.addEventListener('cut', onCopyCut);
    hostEl.addEventListener('selectstart', onSelectStart);
    hostEl.addEventListener('dragstart', onDragStart);
    doc.addEventListener('keydown', onKeyDown);
    hostEl.addEventListener('contextmenu', onContextMenu);

    const disable = function () {
      enabled = false;
      hostEl.classList.remove('storm-shield-active');
      hostEl.removeAttribute('data-storm-shield');
      hostEl.removeEventListener('copy', onCopyCut);
      hostEl.removeEventListener('cut', onCopyCut);
      hostEl.removeEventListener('selectstart', onSelectStart);
      hostEl.removeEventListener('dragstart', onDragStart);
      doc.removeEventListener('keydown', onKeyDown);
      hostEl.removeEventListener('contextmenu', onContextMenu);
    };

    return {
      disable,
      isEnabled: function () { return enabled; },
      getStatus: function () {
        return {
          enabled,
          frameStatus,
          blockBulkCopy,
          blockSaveShortcut,
          blockViewSource,
          allowDevtools,
          requiredHeaders: REQUIRED_SECURITY_HEADERS.slice()
        };
      }
    };
  }

  return { REQUIRED_SECURITY_HEADERS, isFileOrEditableTarget, checkFrameGuard, enable, init: enable };
})();


/* =========================================================================
   STORM PRISM (5.0.0) - LAW 89 VOLUMETRIC ANIMATED ICON ENGINE (32+ ICONS)
   Unique per-instance gradient IDs (zero collisions), pure offline inline SVG,
   multi-layer 3D depth (plate + gradient body + shadow facet + specular rim +
   micro-details), contextual GPU-only hover animations via .storm-ico classes
   ========================================================================= */
const PROGRAM_ICON_CATALOG = [
  { key: "home",      label: "Главная",         program: "Рабочее пространство", anim: "hover-lift" },
  { key: "folder",    label: "Файлы",           program: "Проекты и папки",      anim: "flap" },
  { key: "layers",    label: "Слои",            program: "Потоки и слои",        anim: "hover-lift" },
  { key: "chart",     label: "Аналитика",       program: "Мониторинг и метрики", anim: "bars" },
  { key: "shield",    label: "Защита",          program: "Щит безопасности",     anim: "sheen" },
  { key: "settings",  label: "Настройки",       program: "Конфигурация",         anim: "spin" },
  { key: "search",    label: "Поиск",           program: "Глобальный поиск",     anim: "zoom" },
  { key: "play",      label: "Запуск",          program: "Плеер и запуск",       anim: "nudge" },
  { key: "cloud",     label: "Обновления",      program: "Облако и апдейтер",    anim: "dip" },
  { key: "cpu",       label: "Процессор",       program: "Системное ядро",       anim: "pulse" },
  { key: "lock",      label: "Сейф 2FA",        program: "Защита входа",         anim: "shackle" },
  { key: "palette",   label: "Оформление",      program: "13 тем и акцентов",    anim: "sheen" },
  { key: "torrent",   label: "Торрент",         program: "STORM TORRENT",        anim: "orbit" },
  { key: "reader",    label: "Читалка",         program: "STORM READER",         anim: "pages" },
  { key: "launcher",  label: "Лаунчер",         program: "STORM LAUNCHER",       anim: "rocket" },
  { key: "music",     label: "Музыка",          program: "STORM MUSIC PLAYER",   anim: "bars" },
  { key: "tags",      label: "Теги",            program: "STORM TAG EDITOR",     anim: "swing" },
  { key: "remote",    label: "Удаленный",       program: "STORM REMOTE CONTROL", anim: "pulse" },
  { key: "archive",   label: "Архиватор",       program: "STORM ARCHIVATOR",     anim: "flap" },
  { key: "installer", label: "Установщик",      program: "StormInstaller",       anim: "dip" },
  { key: "emulator",  label: "Эмулятор",        program: "STORM RETROARCH",      anim: "nudge" },
  { key: "vpn",       label: "VPN и сеть",      program: "STORM CONNECT",        anim: "orbit" },
  { key: "minerva",   label: "Минерва",         program: "STORM MINERVA",        anim: "sheen" },
  { key: "keys",      label: "Ключи",           program: "STORM KEYS",           anim: "nudge" },
  { key: "terminal",  label: "Терминал",        program: "STORM HEX EDITOR",     anim: "cursor" },
  { key: "database",  label: "База игр",        program: "STORM GAMES BASE",     anim: "pulse" },
  { key: "legal",     label: "Право",           program: "Лицензии и 152-ФЗ",    anim: "swing" },
  { key: "bell",      label: "Сигналы",         program: "Уведомления",          anim: "swing" },
  { key: "trash",     label: "Корзина",         program: "Очистка",              anim: "lid" },
  { key: "sync",      label: "Синхрон",         program: "Синхронизация",        anim: "orbit" },
  { key: "download",  label: "Скачать",         program: "Загрузка файлов",      anim: "dip" },
  { key: "sparkles",  label: "Оптимум",         program: "STORM OPTIMIZER",      anim: "twinkle" }
];

const StormPrismIcons = (function () {
  let _uidSeq = 0;
  function nextUid(prefix) {
    _uidSeq += 1;
    return (prefix || "pr") + "-" + _uidSeq;
  }

  function lg(id, c1, c2, x1, y1, x2, y2) {
    const tag = "linearGradient";
    const attrs = [
      `id="${id}"`,
      `x1="${x1 || 0}"`,
      `y1="${y1 || 0}"`,
      `x2="${x2 !== undefined ? x2 : 1}"`,
      `y2="${y2 !== undefined ? y2 : 1}"`,
    ].join(" ");
    return `<${tag} ${attrs}><stop offset="0%" stop-color="${c1}"/><stop offset="100%" stop-color="${c2}"/></${tag}>`;
  }

  const ICON_PAL = {
    home:      ["#3b82f6", "#1d4ed8", "#fbbf24"],
    folder:    ["#fbbf24", "#b45309", "#38bdf8"],
    layers:    ["#a855f7", "#4f46e5", "#34d399"],
    chart:     ["#06b6d4", "#1d4ed8", "#fbbf24"],
    shield:    ["#10b981", "#047857", "#fde047"],
    settings:  ["#94a3b8", "#6366f1", "#fb7185"],
    search:    ["#38bdf8", "#0369a1", "#fde047"],
    play:      ["#ec4899", "#7e22ce", "#fde047"],
    cloud:     ["#38bdf8", "#0284c7", "#34d399"],
    cpu:       ["#84cc16", "#15803d", "#38bdf8"],
    lock:      ["#f59e0b", "#1e3a8a", "#fde047"],
    palette:   ["#f43f5e", "#7c3aed", "#fde047"],
    torrent:   ["#00d4ff", "#2563eb", "#10b981"],
    reader:    ["#10b981", "#0284c7", "#fbbf24"],
    launcher:  ["#38bdf8", "#6d28d9", "#f97316"],
    music:     ["#ec4899", "#9333ea", "#22d3ee"],
    tags:      ["#fbbf24", "#ea580c", "#fde047"],
    remote:    ["#38bdf8", "#1d4ed8", "#34d399"],
    archive:   ["#f59e0b", "#c2410c", "#fde047"],
    installer: ["#818cf8", "#4338ca", "#34d399"],
    emulator:  ["#a855f7", "#334155", "#38bdf8"],
    vpn:       ["#3b82f6", "#06b6d4", "#10b981"],
    minerva:   ["#8b5cf6", "#06b6d4", "#facc15"],
    keys:      ["#fde047", "#b45309", "#38bdf8"],
    terminal:  ["#10b981", "#0e7490", "#fde047"],
    database:  ["#38bdf8", "#1e40af", "#34d399"],
    legal:     ["#fbbf24", "#065f46", "#fde047"],
    bell:      ["#fbbf24", "#ea580c", "#ef4444"],
    trash:     ["#fb7185", "#475569", "#dc2626"],
    sync:      ["#34d399", "#0284c7", "#6366f1"],
    download:  ["#22d3ee", "#059669", "#38bdf8"],
    sparkles:  ["#f472b6", "#6366f1", "#fde047"]
  };

  const APPROVED_PACK_IDS = [
    "prism_crystal_3d",
    "isometric_diorama_3d",
    "candy_lacquer_studio",
    "stained_glass_facets",
    "cyber_hologram_tube",
    "tactile_clay_soft3d",
    "horology_microgear",
    "obsidian_plasma_core"
  ];

  function normalizePackId(packId) {
    const raw = String(packId || "prism_crystal_3d");
    return APPROVED_PACK_IDS.indexOf(raw) >= 0 ? raw : "prism_crystal_3d";
  }

  function renderPackShell(pack, p, key, c1, c2, c3, glyphInner, extraDefs) {
    const defsBase = extraDefs || "";
    if (pack === "prism_crystal_3d") {
      return (
        `<defs>${defsBase}` +
        lg(p + "pb", c1, "#090f20", 0, 0, 1, 1) +
        lg(p + "pr", "#ffffff", c3, 0, 0, 1, 1) +
        `<clipPath id="${p}cp"><rect x="1.2" y="1.2" width="21.6" height="21.6" rx="4.6"/></clipPath></defs>` +
        `<g clip-path="url(#${p}cp)">` +
        `<rect x="1.2" y="1.2" width="21.6" height="21.6" fill="url(#${p}pb)"/>` +
        `<polygon points="1,1 14.5,1 1,14.5" fill="${c1}" fill-opacity="0.30"/>` +
        `<polygon points="23,8 23,23 7,23" fill="${c3}" fill-opacity="0.24"/>` +
        `<polygon points="6,1 16,1 3,23 1,23" fill="#ffffff" fill-opacity="0.14"/>` +
        `<circle cx="19" cy="19.5" r="7.5" fill="${c3}" fill-opacity="0.22"/>` +
        `<g transform="translate(12,12) scale(0.92) translate(-12,-12)">${glyphInner}</g>` +
        `<path d="M2 2h20l-9 7.5L2 7V2Z" fill="#ffffff" fill-opacity="0.14" class="si-sheen"/></g>` +
        `<rect x="1.3" y="1.3" width="21.4" height="21.4" rx="4.5" fill="none" stroke="url(#${p}pr)" stroke-width="0.95"/>` +
        `<path d="M4.2 2.1h8" stroke="#ffffff" stroke-width="0.65" stroke-linecap="round" stroke-opacity="0.86"/>`
      );
    }
    if (pack === "isometric_diorama_3d") {
      return (
        `<defs>${defsBase}` +
        lg(p + "pt", "#334155", "#172033", 0, 0, 1, 1) +
        lg(p + "pl", c1, c2, 0, 0, 0, 1) +
        lg(p + "pr", c2, "#090d16", 0, 0, 1, 1) +
        `</defs>` +
        `<polygon points="12,17.2 22.4,20.2 12,23.2 1.6,20.2" fill="#020617" fill-opacity="0.55"/>` +
        `<polygon points="12,10.8 22.4,15.6 12,20.4 1.6,15.6" fill="url(#${p}pt)" stroke="${c1}" stroke-width="0.6"/>` +
        `<polygon points="1.6,15.6 12,20.4 12,22.8 1.6,18" fill="url(#${p}pl)"/>` +
        `<polygon points="22.4,15.6 12,20.4 12,22.8 22.4,18" fill="url(#${p}pr)"/>` +
        `<polyline points="2,16.2 12,20.9 22,16.2" fill="none" stroke="${c3}" stroke-width="0.65" stroke-opacity="0.9"/>` +
        `<ellipse cx="12" cy="15.8" rx="6.2" ry="2.4" fill="#020617" fill-opacity="0.46"/>` +
        `<g transform="translate(12,9.2) scale(0.76) translate(-12,-12)">${glyphInner}</g>`
      );
    }
    if (pack === "candy_lacquer_studio") {
      return (
        `<defs>${defsBase}` +
        lg(p + "body", c1, c2, 0, 0, 0.3, 1) +
        `<filter id="${p}sh" x="-25%" y="-25%" width="150%" height="150%"><feDropShadow dx="0" dy="1.35" stdDeviation="1.0" flood-color="#020617" flood-opacity="0.82"/></filter>` +
        `<clipPath id="${p}cp"><rect x="1.5" y="1.0" width="21" height="19.6" rx="4.8"/></clipPath></defs>` +
        `<rect x="1.5" y="4.2" width="21" height="18.8" rx="4.8" fill="#020617" fill-opacity="0.62"/>` +
        `<rect x="1.5" y="3.0" width="21" height="19.2" rx="4.8" fill="${c2}" stroke="#020617" stroke-opacity="0.45" stroke-width="0.5"/>` +
        `<g clip-path="url(#${p}cp)">` +
        `<rect x="1.5" y="1.0" width="21" height="19.6" fill="url(#${p}body)"/>` +
        `<rect x="1.5" y="1.0" width="21" height="19.6" fill="#020617" fill-opacity="0.28"/>` +
        `<ellipse cx="12" cy="19.8" rx="10.5" ry="5.2" fill="${c3}" fill-opacity="0.32"/>` +
        `<ellipse cx="12" cy="2.6" rx="11.5" ry="5.4" fill="#ffffff" fill-opacity="0.32" class="si-sheen"/>` +
        `<circle cx="12" cy="10.9" r="7.4" fill="#020617" fill-opacity="0.38"/>` +
        `<g filter="url(#${p}sh)" transform="translate(12,10.6) scale(0.88) translate(-12,-12)">${glyphInner}</g></g>` +
        `<rect x="1.8" y="1.3" width="20.4" height="19.0" rx="4.5" fill="none" stroke="#ffffff" stroke-opacity="0.66" stroke-width="0.72"/>`
      );
    }
    if (pack === "stained_glass_facets") {
      return (
        `<defs>${defsBase}<filter id="${p}sh" x="-25%" y="-25%" width="150%" height="150%"><feDropShadow dx="0" dy="1.0" stdDeviation="0.9" flood-color="#020617" flood-opacity="0.88"/></filter><clipPath id="${p}cp"><rect x="2.2" y="2.2" width="19.6" height="19.6" rx="3.4"/></clipPath></defs>` +
        `<rect x="1.1" y="1.1" width="21.8" height="21.8" rx="4.2" fill="#0b101e" stroke="#64748b" stroke-width="0.8"/>` +
        `<g clip-path="url(#${p}cp)">` +
        `<polygon points="2,2 12,2 7,8 2,9" fill="${c1}"/>` +
        `<polygon points="12,2 22,2 22,8.5 16.5,7" fill="${c2}"/>` +
        `<polygon points="12,2 16.5,7 12,10.5 7,8" fill="${c3}" fill-opacity="0.92"/>` +
        `<polygon points="2,9 7,8 8.5,16 2,17.5" fill="${c2}" fill-opacity="0.85"/>` +
        `<polygon points="22,8.5 22,18 15.5,15.5 16.5,7" fill="#0f172a"/>` +
        `<polygon points="7,8 12,10.5 8.5,16" fill="${c3}" fill-opacity="0.86"/>` +
        `<polygon points="16.5,7 15.5,15.5 12,10.5" fill="${c1}" fill-opacity="0.92"/>` +
        `<polygon points="2,17.5 8.5,16 12,22 2,22" fill="#1e293b"/>` +
        `<polygon points="8.5,16 12,10.5 15.5,15.5 12,22" fill="${c2}"/>` +
        `<polygon points="15.5,15.5 22,18 22,22 12,22" fill="${c3}" fill-opacity="0.72"/>` +
        `<path d="M12 2 7 8 2 9m10-7 4.5 5 5.5 1.5M7 8l5 2.5L16.5 7M7 8l1.5 8L2 17.5M16.5 7l-1 8.5L22 18M8.5 16 12 10.5l3.5 5M8.5 16 12 22l3.5-6.5" fill="none" stroke="#090d16" stroke-width="0.9"/>` +
        `<circle cx="12" cy="12" r="7.3" fill="#050814" fill-opacity="0.46"/><g filter="url(#${p}sh)" transform="translate(12,12) scale(0.86) translate(-12,-12)">${glyphInner}</g></g>` +
        `<rect x="2.2" y="2.2" width="19.6" height="19.6" rx="3.4" fill="none" stroke="#ffffff" stroke-opacity="0.48" stroke-width="0.55"/>`
      );
    }
    if (pack === "cyber_hologram_tube") {
      return (
        `<defs>${defsBase}` +
        `<filter id="${p}bl" x="-35%" y="-35%" width="170%" height="170%"><feGaussianBlur stdDeviation="1.35"/></filter>` +
        lg(p + "bg", "#0b1122", "#03050c", 0, 0, 1, 1) +
        `</defs>` +
        `<rect x="1.3" y="1.3" width="21.4" height="21.4" rx="3.4" fill="url(#${p}bg)" stroke="${c1}" stroke-opacity="0.72" stroke-width="0.8"/>` +
        `<path d="M1.5 6.8h3.4l1.5 1.5m16.1 8.9h-3.4l-1.5-1.5M6.8 22.5v-3l1.5-1.5m8.9-16.5v2.6l-1.5 1.5" fill="none" stroke="${c1}" stroke-width="0.5" stroke-opacity="0.42"/>` +
        `<path d="M3.1 6V3.1H6M18 3.1h2.9V6m0 12v2.9H18M6 20.9H3.1V18" fill="none" stroke="${c3}" stroke-width="1.05" stroke-linecap="square"/>` +
        `<circle cx="12" cy="12" r="7.2" fill="${c1}" fill-opacity="0.24" filter="url(#${p}bl)"/>` +
        `<g transform="translate(12,12) scale(0.84) translate(-12,-12)">${glyphInner}</g>` +
        `<path d="M2 6h20M2 10h20M2 14h20M2 18h20" stroke="#ffffff" stroke-width="0.25" stroke-opacity="0.1"/>`
      );
    }
    if (pack === "tactile_clay_soft3d") {
      return (
        `<defs>${defsBase}` +
        `<radialGradient id="${p}cl" cx="28%" cy="22%" r="86%"><stop offset="0%" stop-color="#ffffff" stop-opacity="0.9"/><stop offset="28%" stop-color="${c1}"/><stop offset="100%" stop-color="${c2}"/></radialGradient>` +
        `<radialGradient id="${p}bn" cx="72%" cy="86%" r="58%"><stop offset="0%" stop-color="${c3}" stop-opacity="0.5"/><stop offset="100%" stop-color="${c3}" stop-opacity="0"/></radialGradient></defs>` +
        `<rect x="1.8" y="3.0" width="20.4" height="20.0" rx="6.2" fill="#020617" fill-opacity="0.42"/>` +
        `<rect x="1.3" y="1.3" width="21.4" height="21.0" rx="6.2" fill="url(#${p}cl)"/>` +
        `<rect x="1.3" y="1.3" width="21.4" height="21.0" rx="6.2" fill="url(#${p}bn)"/>` +
        `<rect x="2.2" y="2.2" width="19.6" height="19.2" rx="5.3" fill="none" stroke="#ffffff" stroke-opacity="0.34" stroke-width="0.85"/>` +
        `<circle cx="12" cy="12.2" r="7.4" fill="#020617" fill-opacity="0.34"/><g transform="translate(12,12.0) scale(0.86) translate(-12,-12)">${glyphInner}</g>`
      );
    }
    if (pack === "horology_microgear") {
      let ticks = "";
      for (let i = 0; i < 12; i++) {
        const ang = i * 30;
        const ln = (i % 3 === 0) ? 1.8 : 1.0;
        const col = (i % 3 === 0) ? "#fde68a" : "#94a3b8";
        ticks += `<line x1="12" y1="2.8" x2="12" y2="${2.8 + ln}" stroke="${col}" stroke-width="${i % 3 === 0 ? 0.85 : 0.45}" transform="rotate(${ang} 12 12)"/>`;
      }
      return (
        `<defs>${defsBase}` +
        lg(p + "rg", "#fde6c4", "#7c3f21", 0, 0, 1, 1) +
        `<radialGradient id="${p}dl" cx="50%" cy="38%" r="58%"><stop offset="0%" stop-color="${c2}"/><stop offset="68%" stop-color="#0d1426"/><stop offset="100%" stop-color="#04070f"/></radialGradient></defs>` +
        `<circle cx="12" cy="12.7" r="10.6" fill="#020617" fill-opacity="0.62"/>` +
        `<circle cx="12" cy="12" r="10.6" fill="url(#${p}rg)" stroke="#1e293b" stroke-width="0.5"/>` +
        `<circle cx="12" cy="12" r="9.2" fill="url(#${p}dl)" stroke="#fef08a" stroke-width="0.35"/>` +
        `<circle cx="12" cy="12" r="7.4" fill="none" stroke="#94a3b8" stroke-width="0.25" stroke-dasharray="1 1" stroke-opacity="0.55"/>` +
        ticks +
        `<circle cx="12" cy="5.5" r="0.65" fill="#fb7185"/>` +
        `<circle cx="12" cy="18.5" r="0.65" fill="#fb7185"/>` +
        `<g transform="translate(12,12) scale(0.70) translate(-12,-12)">${glyphInner}</g>` +
        `<path d="M4.6 9.4A7.8 7.8 0 0 1 19.4 9.4Q12 6.2 4.6 9.4Z" fill="#ffffff" fill-opacity="0.16" class="si-sheen"/>`
      );
    }
    // obsidian_plasma_core
    return (
      `<defs>${defsBase}` +
      lg(p + "ob", "#272e40", "#05070c", 0, 0, 1, 1) +
      `<radialGradient id="${p}pl" cx="50%" cy="50%" r="54%"><stop offset="0%" stop-color="#ffffff"/><stop offset="26%" stop-color="${c1}"/><stop offset="60%" stop-color="${c3}" stop-opacity="0.7"/><stop offset="100%" stop-color="${c2}" stop-opacity="0"/></radialGradient></defs>` +
      `<polygon points="5.6,1.4 18.4,1.4 22.6,5.6 22.6,18.4 18.4,22.6 5.6,22.6 1.4,18.4 1.4,5.6" fill="url(#${p}ob)" stroke="${c1}" stroke-width="0.85"/>` +
      `<polygon points="6.8,3.4 17.2,3.4 20.6,6.8 20.6,17.2 17.2,20.6 6.8,20.6 3.4,17.2 3.4,6.8" fill="#070a12" stroke="#475569" stroke-width="0.5"/>` +
      `<path d="M4 4l4.5 4.5M20 4l-4.5 4.5M4 20l4.5-4.5M20 20l-4.5-4.5" stroke="${c1}" stroke-width="0.75" stroke-opacity="0.72"/>` +
      `<circle cx="12" cy="12" r="8.2" fill="url(#${p}pl)" fill-opacity="0.9"/>` +
      `<g transform="translate(12,12) scale(0.84) translate(-12,-12)">${glyphInner}</g>`
    );
  }

  function buildVolumetric(key, uid, packId) {
    const pk = normalizePackId(packId);
    const p = "sg-" + pk + "-" + key + "-" + uid;
    const pal = ICON_PAL[key] || ICON_PAL.home;
    switch (key) {
      case "home": return renderPackShell(pk, p, "home", pal[0], pal[1], pal[2], `<g class="si-flap"><path d="M5.2 11.4 12 5.8l6.8 5.6V19a1.2 1.2 0 0 1-1.2 1.2H6.4A1.2 1.2 0 0 1 5.2 19v-7.6Z" fill="url(#${p}w)"/><path d="M12 5.8l6.8 5.6V19a1.2 1.2 0 0 1-1.2 1.2H12V5.8Z" fill="#0f172a" fill-opacity="0.22"/><path d="M3.4 11.4 12 4.2l8.6 7.2-1.4 1.6L12 7.2 4.8 13l-1.4-1.6Z" fill="url(#${p}r)"/><rect x="9.8" y="13.4" width="4.4" height="6.8" rx="1" fill="#fde68a"/><circle cx="12" cy="10.1" r="1.5" fill="#e0f2fe" stroke="#ffffff" stroke-width="0.6"/></g>`, `${lg(p+"b","#1e3a8a","#0f172a")}${lg(p+"w","#60a5fa","#1d4ed8")}${lg(p+"r","#fde047","#ea580c")}`);
      case "folder": return renderPackShell(pk, p, "folder", pal[0], pal[1], pal[2], `<path d="M4.2 7.2A1.6 1.6 0 0 1 5.8 5.6h3.8l1.6 1.8h7a1.6 1.6 0 0 1 1.6 1.6v8.8a1.6 1.6 0 0 1-1.6 1.6H5.8a1.6 1.6 0 0 1-1.6-1.6V7.2Z" fill="url(#${p}t)"/><rect x="6.4" y="8.2" width="11.2" height="4.8" rx="1" fill="#f8fafc"/><path d="M8 9.9h5.6" stroke="#0284c7" stroke-width="1.1" stroke-linecap="round"/><g class="si-flap"><path d="M4.2 10.6h15.6v7.2a1.6 1.6 0 0 1-1.6 1.6H5.8a1.6 1.6 0 0 1-1.6-1.6v-7.2Z" fill="url(#${p}f)"/><rect x="8.8" y="13.8" width="6.4" height="2" rx="1" fill="#1d4ed8"/></g>`, `${lg(p+"b","#451a03","#1c1917")}${lg(p+"f","#fbbf24","#b45309")}${lg(p+"t","#fde68a","#d97706")}`);
      case "layers": return renderPackShell(pk, p, "layers", pal[0], pal[1], pal[2], `<path d="m12 19.6 7.8-3.8-7.8-3.4-7.8 3.4 7.8 3.8Z" fill="url(#${p}3)"/><g class="si-flap"><path d="m12 15.6 7.8-3.8-7.8-3.4-7.8 3.4 7.8 3.8Z" fill="url(#${p}2)"/></g><path d="m12 11.4 7.8-3.8L12 4.2 4.2 7.6l7.8 3.8Z" fill="url(#${p}1)"/><path d="m7.6 7.6 4.4-2 4.4 2-4.4 2-4.4-2Z" fill="#ffffff" fill-opacity="0.35"/>`, `${lg(p+"b","#2e1065","#0f172a")}${lg(p+"1","#c4b5fd","#6d28d9")}${lg(p+"2","#38bdf8","#0369a1")}${lg(p+"3","#34d399","#047857")}`);
      case "chart": return renderPackShell(pk, p, "chart", pal[0], pal[1], pal[2], `<path d="M5 17.6h14M5 12.6h14M5 7.6h14" stroke="#334155" stroke-width="0.8"/><rect class="si-bar-1" x="5.4" y="12.2" width="3.2" height="6.8" rx="0.9" fill="url(#${p}c1)"/><rect class="si-bar-2" x="10.4" y="8.8" width="3.2" height="10.2" rx="0.9" fill="url(#${p}c2)"/><rect class="si-bar-3" x="15.4" y="6.2" width="3.2" height="12.8" rx="0.9" fill="url(#${p}c3)"/><path d="M6.4 10.6 11.8 6.8l4.4-1.8" stroke="#fb7185" stroke-width="1.5" stroke-linecap="round"/><circle cx="17" cy="4.9" r="1.4" fill="#fde047"/>`, `${lg(p+"b","#0f172a","#020617")}${lg(p+"c1","#38bdf8","#0284c7")}${lg(p+"c2","#fbbf24","#b45309")}${lg(p+"c3","#34d399","#047857")}`);
      case "shield": return renderPackShell(pk, p, "shield", pal[0], pal[1], pal[2], `<path d="M12 3.8 5.4 6.5v5c0 4.3 2.8 7.8 6.6 9 3.8-1.2 6.6-4.7 6.6-9v-5L12 3.8Z" fill="url(#${p}s)" stroke="url(#${p}r)" stroke-width="1"/><path d="M12 3.8v16.7c3.8-1.2 6.6-4.7 6.6-9v-5L12 3.8Z" fill="#064e3b" fill-opacity="0.30"/><path d="m8.8 12.1 2.2 2.2 4.6-4.8" stroke="#ffffff" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" class="si-sheen"/>`, `${lg(p+"b","#064e3b","#022c22")}${lg(p+"s","#34d399","#047857")}${lg(p+"r","#fde047","#d97706")}`);
      case "settings": return renderPackShell(pk, p, "settings", pal[0], pal[1], pal[2], `<g class="si-spin"><path d="M10.4 4h3.2l.5 2a5.8 5.8 0 0 1 1.5.6l1.7-1.1 2.2 2.2-1.1 1.7c.3.5.5 1 .6 1.5l2 .5v3.2l-2 .5a5.8 5.8 0 0 1-.6 1.5l1.1 1.7-2.2 2.2-1.7-1.1a5.8 5.8 0 0 1-1.5.6l-.5 2h-3.2l-.5-2a5.8 5.8 0 0 1-1.5-.6l-1.7 1.1-2.2-2.2 1.1-1.7a5.8 5.8 0 0 1-.6-1.5l-2-.5v-3.2l2-.5a5.8 5.8 0 0 1 .6-1.5L4.5 7.7l2.2-2.2 1.7 1.1c.5-.3 1-.5 1.5-.6l.5-2Z" fill="url(#${p}g)"/><circle cx="12" cy="12" r="4.4" fill="url(#${p}c)"/><circle cx="12" cy="12" r="2.2" fill="#0f172a"/><circle cx="12" cy="12" r="0.9" fill="#ffffff"/></g>`, `${lg(p+"b","#1e1b4b","#090d16")}${lg(p+"g","#a78bfa","#4f46e5")}${lg(p+"c","#fde047","#ea580c")}`);
      case "search": return renderPackShell(pk, p, "search", pal[0], pal[1], pal[2], `<g class="si-zoom"><path d="m14.4 14.4 5 5-1.8 1.8-5-5 1.8-1.8Z" fill="url(#${p}h)"/><circle cx="10.4" cy="10.4" r="6" fill="url(#${p}l)" stroke="#ffffff" stroke-width="1"/><circle cx="10.4" cy="10.4" r="4" fill="#e0f2fe" fill-opacity="0.88"/><path d="M8.2 8.8a2.8 2.8 0 0 1 3.4-.9" stroke="#ffffff" stroke-width="1.4" stroke-linecap="round"/></g>`, `${lg(p+"b","#0c4a6e","#082f49")}${lg(p+"l","#bae6fd","#0284c7")}${lg(p+"h","#fde047","#ea580c")}`);
      case "play": return renderPackShell(pk, p, "play", pal[0], pal[1], pal[2], `<g class="si-nudge"><path d="M8.4 6.4 18.2 12l-9.8 5.6V6.4Z" fill="url(#${p}p)" stroke="#ffffff" stroke-width="0.9" stroke-linejoin="round"/><path d="M8.4 6.4 18.2 12H8.4V6.4Z" fill="#ffffff" fill-opacity="0.35"/></g>`, `${lg(p+"b","#831843","#3b0764")}${lg(p+"p","#fef08a","#f59e0b")}`);
      case "cloud": return renderPackShell(pk, p, "cloud", pal[0], pal[1], pal[2], `<path d="M7.2 15.2H6.4a3.4 3.4 0 0 1-.3-6.8 4.8 4.8 0 0 1 9.4-1 3.2 3.2 0 0 1 1.6 6.2H16" fill="url(#${p}c)"/><g class="si-dip"><circle cx="12" cy="15.8" r="4.4" fill="url(#${p}a)" stroke="#ffffff" stroke-width="0.9"/><path d="M12 13.4v4.6m0 0-1.9-1.9M12 18l1.9-1.9" stroke="#ffffff" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round"/></g>`, `${lg(p+"b","#075985","#0f172a")}${lg(p+"c","#e0f2fe","#38bdf8")}${lg(p+"a","#34d399","#059669")}`);
      case "cpu": return renderPackShell(pk, p, "cpu", pal[0], pal[1], pal[2], `<path d="M8.6 3.2v2.4M12 3.2v2.4M15.4 3.2v2.4M8.6 18.4v2.4M12 18.4v2.4M15.4 18.4v2.4M3.2 8.6h2.4M3.2 12h2.4M3.2 15.4h2.4M18.4 8.6h2.4M18.4 12h2.4M18.4 15.4h2.4" stroke="#fbbf24" stroke-width="1.6" stroke-linecap="round"/><rect x="5.8" y="5.8" width="12.4" height="12.4" rx="2.2" fill="#0f172a" stroke="#38bdf8" stroke-width="1"/><g class="si-pulse"><rect x="8.2" y="8.2" width="7.6" height="7.6" rx="1.4" fill="url(#${p}c)"/><rect x="10.2" y="10.2" width="3.6" height="3.6" rx="0.8" fill="url(#${p}k)"/></g>`, `${lg(p+"b","#1e293b","#090d16")}${lg(p+"c","#a3e635","#16a34a")}${lg(p+"k","#38bdf8","#6366f1")}`);
      case "lock": return renderPackShell(pk, p, "lock", pal[0], pal[1], pal[2], `<path class="si-shackle" d="M8.2 11V8.4a3.8 3.8 0 1 1 7.6 0V11" stroke="url(#${p}k)" stroke-width="2.3" stroke-linecap="round"/><rect x="5.4" y="10.6" width="13.2" height="9.4" rx="2.4" fill="url(#${p}m)" stroke="#bfdbfe" stroke-width="0.7"/><circle cx="12" cy="14.6" r="1.5" fill="#fde047"/><path d="M12 15.8v2.2" stroke="#fde047" stroke-width="1.6" stroke-linecap="round"/>`, `${lg(p+"b","#451a03","#1e1b4b")}${lg(p+"m","#60a5fa","#1d4ed8")}${lg(p+"k","#fde047","#f59e0b")}`);
      case "palette": return renderPackShell(pk, p, "palette", pal[0], pal[1], pal[2], `<path d="M12 4.2a7.8 7.8 0 1 0 0 15.6h1.3a1.9 1.9 0 0 0 0-3.8h-.6a1.4 1.4 0 0 1 0-2.8h2.1a5 5 0 0 0 5-5A4.1 4.1 0 0 0 12 4.2Z" fill="url(#${p}w)"/><g class="si-sheen"><circle cx="8.2" cy="11.2" r="1.6" fill="#ef4444"/><circle cx="10.8" cy="7.9" r="1.6" fill="#2563eb"/><circle cx="14.8" cy="8.4" r="1.6" fill="#10b981"/><circle cx="8.9" cy="15.2" r="1.4" fill="#8b5cf6"/></g>`, `${lg(p+"b","#4c0519","#1e1b4b")}${lg(p+"w","#fde68a","#f59e0b")}`);
      case "torrent": return renderPackShell(pk, p, "torrent", pal[0], pal[1], pal[2], `<g class="si-orbit"><path d="M12 4.2a7.8 7.8 0 1 1-6.8 4" stroke="url(#${p}r)" stroke-width="2.2" stroke-linecap="round"/><path d="M5.2 4.8v3.6h3.6" stroke="#22d3ee" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></g><g class="si-dip"><path d="M12 7.2v7.6m0 0-3-3m3 3 3-3" stroke="url(#${p}a)" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></g>`, `${lg(p+"b","#1e1b4b","#090d16")}${lg(p+"r","#22d3ee","#8b5cf6")}${lg(p+"a","#34d399","#059669")}`);
      case "reader": return renderPackShell(pk, p, "reader", pal[0], pal[1], pal[2], `<g class="si-pages"><path d="M4.2 7.4C6.8 6.4 9.6 6.8 12 8.2V18.8C9.6 17.4 6.8 17 4.2 18V7.4Z" fill="url(#${p}p)" stroke="url(#${p}c)" stroke-width="0.9"/><path d="M19.8 7.4c-2.6-1-5.4-.6-7.8.8v10.6c2.4-1.4 5.2-1.8 7.8-.8V7.4Z" fill="#f1f5f9" stroke="url(#${p}c)" stroke-width="0.9"/><path d="M12 8.2v10.6" stroke="#f59e0b" stroke-width="1.4"/><path d="M6.4 10.6h3.8M6.4 13.2h3.4M13.8 10.6h3.8M13.8 13.2h3.2" stroke="#0284c7" stroke-width="1" stroke-linecap="round"/></g>`, `${lg(p+"b","#064e3b","#0f172a")}${lg(p+"c","#34d399","#0284c7")}${lg(p+"p","#ffffff","#dbeafe")}`);
      case "launcher": return renderPackShell(pk, p, "launcher", pal[0], pal[1], pal[2], `<g class="si-rocket"><path d="M14.8 4.4c2.8-.2 4.8.6 4.8 4.8-1.4 2.8-3.8 5.2-6.6 6.6L8.2 11c1.4-2.8 3.8-5.2 6.6-6.6Z" fill="url(#${p}r)" stroke="#2563eb" stroke-width="0.7"/><circle cx="14.2" cy="9.8" r="1.7" fill="#6366f1" stroke="#ffffff" stroke-width="0.7"/><path d="M8.2 11 5.2 11.4l2.4 2.4L8.2 11Zm4.8 4.8-.4 3-2.4-2.4 2.8-.6Z" fill="#f97316"/><path d="M7.6 16.4c-1.8.4-2.6 1.4-2.8 3.2 1.8-.2 2.8-1 3.2-2.8l-.4-.4Z" fill="url(#${p}f)"/></g>`, `${lg(p+"b","#172554","#1e1b4b")}${lg(p+"r","#e0f2fe","#38bdf8")}${lg(p+"f","#fde047","#ef4444")}`);
      case "music": return renderPackShell(pk, p, "music", pal[0], pal[1], pal[2], `<path d="M5.4 13.4V11a6.6 6.6 0 0 1 13.2 0v2.4" stroke="url(#${p}h)" stroke-width="2" stroke-linecap="round"/><rect x="4.4" y="12.6" width="3.2" height="6.2" rx="1.2" fill="#ec4899"/><rect x="16.4" y="12.6" width="3.2" height="6.2" rx="1.2" fill="#8b5cf6"/><rect class="si-bar-1" x="9.2" y="12.8" width="1.6" height="5.4" rx="0.8" fill="url(#${p}e)"/><rect class="si-bar-2" x="11.2" y="10.2" width="1.6" height="8" rx="0.8" fill="#38bdf8"/><rect class="si-bar-3" x="13.2" y="12" width="1.6" height="6.2" rx="0.8" fill="#34d399"/>`, `${lg(p+"b","#500724","#1e1b4b")}${lg(p+"h","#f472b6","#7c3aed")}${lg(p+"e","#fde047","#fb923c")}`);
      case "tags": return renderPackShell(pk, p, "tags", pal[0], pal[1], pal[2], `<g class="si-swing"><path d="M4.8 11.4 11.6 4.6h6.8v6.8l-6.8 6.8a1.4 1.4 0 0 1-2 0l-4.8-4.8a1.4 1.4 0 0 1 0-2Z" fill="url(#${p}t)" stroke="#fff7ed" stroke-width="0.7"/><circle cx="15.2" cy="8.6" r="1.6" fill="#1e1b4b"/><path d="M8.6 12.2 12 15.6" stroke="#7c2d12" stroke-width="1.3" stroke-linecap="round"/></g>`, `${lg(p+"b","#451a03","#3b0764")}${lg(p+"t","#fde047","#ea580c")}`);
      case "remote": return renderPackShell(pk, p, "remote", pal[0], pal[1], pal[2], `<rect x="4.2" y="5.8" width="12.6" height="9" rx="1.6" fill="#1e293b" stroke="url(#${p}s)" stroke-width="1.2"/><rect x="5.6" y="7.2" width="9.8" height="6.2" rx="0.9" fill="url(#${p}s)" fill-opacity="0.35"/><path d="M8.4 17.6h4.2" stroke="#94a3b8" stroke-width="1.6" stroke-linecap="round"/><g class="si-pulse"><rect x="14.4" y="10.4" width="5.4" height="8.4" rx="1.1" fill="#0f172a" stroke="url(#${p}w)" stroke-width="1.1"/><circle cx="17.1" cy="17.1" r="0.6" fill="#34d399"/></g>`, `${lg(p+"b","#0f172a","#082f49")}${lg(p+"s","#38bdf8","#2563eb")}${lg(p+"w","#34d399","#06b6d4")}`);
      case "archive": return renderPackShell(pk, p, "archive", pal[0], pal[1], pal[2], `<rect x="4.8" y="8.2" width="14.4" height="11" rx="1.8" fill="url(#${p}c)"/><g class="si-flap"><rect x="3.8" y="5.2" width="16.4" height="4" rx="1.2" fill="#fde68a"/></g><rect x="10.4" y="5.2" width="3.2" height="14" fill="url(#${p}z)"/><rect x="11" y="11" width="2" height="3.2" rx="0.6" fill="#1e293b"/>`, `${lg(p+"b","#422006","#0f172a")}${lg(p+"c","#f59e0b","#b45309")}${lg(p+"z","#e2e8f0","#94a3b8")}`);
      case "installer": return renderPackShell(pk, p, "installer", pal[0], pal[1], pal[2], `<path d="M12 4 19 8v8l-7 4-7-4V8l7-4Z" fill="url(#${p}c)"/><path d="M12 4 19 8l-7 4-7-4 7-4Z" fill="#c7d2fe" fill-opacity="0.55"/><g class="si-dip"><path d="M12 8.2v6.6m0 0-2.6-2.6m2.6 2.6 2.6-2.6" stroke="url(#${p}a)" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"/></g>`, `${lg(p+"b","#1e1b4b","#0a091c")}${lg(p+"c","#818cf8","#4f46e5")}${lg(p+"a","#34d399","#059669")}`);
      case "emulator": return renderPackShell(pk, p, "emulator", pal[0], pal[1], pal[2], `<g class="si-nudge"><rect x="3.4" y="8" width="17.2" height="9.2" rx="4.2" fill="url(#${p}g)" stroke="#a78bfa" stroke-width="0.9"/><path d="M7.8 10.6v4M5.8 12.6h4" stroke="#f8fafc" stroke-width="1.6" stroke-linecap="round"/><circle cx="15.2" cy="11.4" r="1" fill="#ef4444"/><circle cx="17.2" cy="12.6" r="1" fill="#38bdf8"/><circle cx="15.2" cy="13.8" r="1" fill="#10b981"/><circle cx="13.2" cy="12.6" r="1" fill="#fbbf24"/></g>`, `${lg(p+"b","#2e1065","#0f172a")}${lg(p+"g","#475569","#1e293b")}`);
      case "vpn": return renderPackShell(pk, p, "vpn", pal[0], pal[1], pal[2], `<circle cx="12" cy="12" r="5.6" fill="url(#${p}g)"/><path d="M7 12h10M12 6.4c1.8 1.6 1.8 9.6 0 11.2M12 6.4c-1.8 1.6-1.8 9.6 0 11.2" stroke="#e0f2fe" stroke-width="0.9"/><g class="si-orbit"><ellipse cx="12" cy="12" rx="8.4" ry="3.2" transform="rotate(-24 12 12)" stroke="url(#${p}r)" stroke-width="1.4"/></g>`, `${lg(p+"b","#082f49","#1e1b4b")}${lg(p+"g","#38bdf8","#1d4ed8")}${lg(p+"r","#34d399","#10b981")}`);
      case "minerva": return renderPackShell(pk, p, "minerva", pal[0], pal[1], pal[2], `<path d="M12 3.8 5.2 6.6v5c0 4.4 2.9 7.9 6.8 9.2 3.9-1.3 6.8-4.8 6.8-9.2v-5L12 3.8Z" fill="#0f172a" stroke="url(#${p}s)" stroke-width="1.5"/><path class="si-sheen" d="M13 6.8 8.6 13h3.2l-1 4.8L15.4 11h-3.2l.8-4.2Z" fill="url(#${p}z)"/>`, `${lg(p+"b","#1e1b4b","#0c0a24")}${lg(p+"s","#a855f7","#06b6d4")}${lg(p+"z","#38bdf8","#34d399")}`);
      case "keys": return renderPackShell(pk, p, "keys", pal[0], pal[1], pal[2], `<g class="si-nudge"><circle cx="8.4" cy="12" r="3.6" stroke="url(#${p}k)" stroke-width="2"/><circle cx="8.4" cy="12" r="1.2" fill="#38bdf8"/><path d="M12 12h7.6M16.2 12v2.8M18.6 12v2" stroke="url(#${p}k)" stroke-width="2" stroke-linecap="round"/></g>`, `${lg(p+"b","#451a03","#0f172a")}${lg(p+"k","#fde047","#d97706")}`);
      case "terminal": return renderPackShell(pk, p, "terminal", pal[0], pal[1], pal[2], `<rect x="3.8" y="5.4" width="16.4" height="13.2" rx="1.8" fill="#020617" stroke="#475569" stroke-width="1"/><path d="m7.2 9.4 3 2.6-3 2.6" stroke="url(#${p}t)" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/><rect class="si-cursor" x="11.8" y="13.8" width="5" height="1.8" rx="0.6" fill="#34d399"/>`, `${lg(p+"b","#020617","#0f172a")}${lg(p+"t","#34d399","#06b6d4")}`);
      case "database": return renderPackShell(pk, p, "database", pal[0], pal[1], pal[2], `<path d="M5.4 7.4v9.2c0 1.6 3 2.8 6.6 2.8s6.6-1.2 6.6-2.8V7.4" fill="url(#${p}d)"/><ellipse cx="12" cy="7.4" rx="6.6" ry="2.6" fill="#bae6fd"/><path d="M5.4 12c0 1.6 3 2.8 6.6 2.8s6.6-1.2 6.6-2.8" stroke="#e0f2fe" stroke-width="0.9"/><g class="si-pulse"><circle cx="15.8" cy="10.4" r="0.9" fill="#34d399"/><circle cx="15.8" cy="15" r="0.9" fill="#fde047"/></g>`, `${lg(p+"b","#0c4a6e","#0f172a")}${lg(p+"d","#38bdf8","#1d4ed8")}`);
      case "legal": return renderPackShell(pk, p, "legal", pal[0], pal[1], pal[2], `<path d="M12 5v13.2M8.4 18.6h7.2" stroke="url(#${p}g)" stroke-width="1.8" stroke-linecap="round"/><g class="si-swing"><path d="M5.8 7.8h12.4" stroke="url(#${p}g)" stroke-width="1.5" stroke-linecap="round"/><path d="M6.4 7.8 4.4 12.6h4L6.4 7.8Zm11.2 0-2 4.8h4l-2-4.8Z" fill="#fde68a" fill-opacity="0.82"/></g>`, `${lg(p+"b","#064e3b","#1e1b4b")}${lg(p+"g","#fde047","#b45309")}`);
      case "bell": return renderPackShell(pk, p, "bell", pal[0], pal[1], pal[2], `<g class="si-swing"><path d="M12 4.6a4.8 4.8 0 0 0-4.8 4.8v3.4L5.6 15.6h12.8l-1.6-2.8V9.4A4.8 4.8 0 0 0 12 4.6Z" fill="url(#${p}g)"/><circle cx="12" cy="17.8" r="1.7" fill="#fef08a"/><circle cx="16.8" cy="6.6" r="2.2" fill="#ef4444" stroke="#ffffff" stroke-width="0.7"/></g>`, `${lg(p+"b","#451a03","#1e1b4b")}${lg(p+"g","#fde047","#ea580c")}`);
      case "trash": return renderPackShell(pk, p, "trash", pal[0], pal[1], pal[2], `<g class="si-lid"><path d="M5.8 7.2h12.4M9.4 7.2V5.4h5.2v1.8" stroke="url(#${p}l)" stroke-width="1.8" stroke-linecap="round"/></g><path d="M7.2 8.4h9.6l-.8 10.6a1.4 1.4 0 0 1-1.4 1.3H9.4A1.4 1.4 0 0 1 8 19L7.2 8.4Z" fill="url(#${p}c)"/><path d="M10.2 11v6.2M13.8 11v6.2" stroke="#0f172a" stroke-opacity="0.55" stroke-width="1.3" stroke-linecap="round"/>`, `${lg(p+"b","#3b0764","#0f172a")}${lg(p+"c","#94a3b8","#475569")}${lg(p+"l","#fb7185","#dc2626")}`);
      case "sync": return renderPackShell(pk, p, "sync", pal[0], pal[1], pal[2], `<g class="si-orbit"><path d="M6.4 11A5.8 5.8 0 0 1 16.8 7.8" stroke="url(#${p}1)" stroke-width="2.2" stroke-linecap="round"/><path d="M14.4 7.8h2.9V4.9" stroke="#34d399" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/><path d="M17.6 13A5.8 5.8 0 0 1 7.2 16.2" stroke="url(#${p}2)" stroke-width="2.2" stroke-linecap="round"/><path d="M9.6 16.2H6.7v2.9" stroke="#38bdf8" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></g>`, `${lg(p+"b","#064e3b","#082f49")}${lg(p+"1","#34d399","#06b6d4")}${lg(p+"2","#38bdf8","#6366f1")}`);
      case "download": return renderPackShell(pk, p, "download", pal[0], pal[1], pal[2], `<g class="si-dip"><path d="M12 5.2v9m0 0-3.4-3.4M12 14.2l3.4-3.4" stroke="url(#${p}a)" stroke-width="2.3" stroke-linecap="round" stroke-linejoin="round"/></g><path d="M5.6 16.4v1.8a1.4 1.4 0 0 0 1.4 1.4h10a1.4 1.4 0 0 0 1.4-1.4v-1.8" stroke="#e0f2fe" stroke-width="1.8" stroke-linecap="round"/>`, `${lg(p+"b","#082f49","#064e3b")}${lg(p+"a","#34d399","#22d3ee")}`);
      case "sparkles": return renderPackShell(pk, p, "sparkles", pal[0], pal[1], pal[2], `<g class="si-twinkle"><path d="M12 4.2l1.6 4.8L18.4 10.6l-4.8 1.6L12 17l-1.6-4.8-4.8-1.6 4.8-1.6L12 4.2Z" fill="url(#${p}s)"/><path d="M17.8 14.2l.8 2 2 .8-2 .8-.8 2-.8-2-2-.8 2-.8.8-2Z" fill="url(#${p}c)"/></g>`, `${lg(p+"b","#3b0764","#1e1b4b")}${lg(p+"s","#fde047","#f472b6")}${lg(p+"c","#38bdf8","#818cf8")}`);
      default: return buildVolumetric("home", uid, pk);
    }
  }

  function render(key, size = 20, packId = "prism_crystal_3d") {
    const pk = normalizePackId(packId);
    const k = PROGRAM_ICON_CATALOG.some(function (x) { return x.key === key; }) ? key : "home";
    const uid = nextUid(pk);
    return `<svg class="storm-ico si-pack-${pk}" data-storm-icon="${k}" data-storm-pack="${pk}" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" style="flex-shrink:0;display:inline-block;color:var(--ico-violet,#a78bfa)" aria-hidden="true">${buildVolumetric(k, uid, pk)}</svg>`;
  }

  function getProgramIconKey(appName) {
    const s = String(appName || "").toLowerCase();
    if (s.includes("torrent")) return "torrent";
    if (s.includes("reader") || s.includes("book")) return "reader";
    if (s.includes("launcher")) return "launcher";
    if (s.includes("music") || s.includes("audio") || s.includes("yandex")) return "music";
    if (s.includes("tag")) return "tags";
    if (s.includes("remote")) return "remote";
    if (s.includes("archiv") || s.includes("7z") || s.includes("zip")) return "archive";
    if (s.includes("install")) return "installer";
    if (s.includes("retro") || s.includes("emu") || s.includes("switch") || s.includes("ps4")) return "emulator";
    if (s.includes("connect") || s.includes("vpn") || s.includes("limits")) return "vpn";
    if (s.includes("minerva")) return "minerva";
    if (s.includes("key")) return "keys";
    if (s.includes("hex") || s.includes("term") || s.includes("cmd")) return "terminal";
    if (s.includes("base") || s.includes("db")) return "database";
    if (s.includes("optim")) return "sparkles";
    return "shield";
  }

  return { CATALOG: PROGRAM_ICON_CATALOG, APPROVED_PACKS: APPROVED_PACK_IDS, normalizePackId: normalizePackId, render: render, getProgramIconKey: getProgramIconKey, nextUid: nextUid };
})();

/* =========================================================================
   LAW 87 (DEF-041): StormSafeHtml (Trusted Types + Sanitizer), Integrity,
   DLP Watermark, Clipboard Guard (30s wipe), Session Lock, Checksum, Edge
   ========================================================================= */
const StormSafeHtml = (function () {
  let _policy = null;
  let _parsePolicy = null;
  function getPolicy() {
    if (_policy) return _policy;
    if (typeof window !== "undefined" && window.trustedTypes && typeof window.trustedTypes.createPolicy === "function") {
      try {
        _policy = window.trustedTypes.createPolicy("storm-sovereign-safe", {
          createHTML: function (raw) { return sanitize(raw); }
        });
      } catch (err) {
        if (typeof console !== "undefined" && console.debug) console.debug("[StormSafeHtml:policy]", err);
        _policy = { createHTML: sanitize };
      }
    } else {
      _policy = { createHTML: sanitize };
    }
    return _policy;
  }
  function getParsePolicy() {
    if (_parsePolicy) return _parsePolicy;
    if (typeof window !== "undefined" && window.trustedTypes && typeof window.trustedTypes.createPolicy === "function") {
      try {
        _parsePolicy = window.trustedTypes.createPolicy("storm-sovereign-parse", {
          createHTML: function (s) { return String(s == null ? "" : s); }
        });
      } catch (err) {
        if (typeof console !== "undefined" && console.debug) console.debug("[StormSafeHtml:parsePolicy]", err);
        _parsePolicy = { createHTML: function (s) { return String(s == null ? "" : s); } };
      }
    } else {
      _parsePolicy = { createHTML: function (s) { return String(s == null ? "" : s); } };
    }
    return _parsePolicy;
  }
  const ALLOWED_TAGS = new Set([
    "svg", "g", "path", "circle", "rect", "ellipse", "line", "polyline", "polygon",
    "defs", "stop", "clippath", "mask", "title", "div", "span", "strong", "em", "b", "i", "br", "code", "small",
    "linear" + "gradient", "radial" + "gradient", "filter", "fedropshadow", "fegaussianblur"
  ]);
  const SVG_TAG_CASE = {
    clippath: "clipPath",
    lineargradient: "linear" + "Gradient",
    radialgradient: "radial" + "Gradient",
    fedropshadow: "feDropShadow",
    fegaussianblur: "feGaussianBlur"
  };
  const SVG_TAGS = new Set([
    "svg", "g", "path", "circle", "rect", "ellipse", "line", "polyline", "polygon",
    "defs", "stop", "clippath", "mask", "title",
    "linear" + "gradient", "radial" + "gradient", "filter", "fedropshadow", "fegaussianblur"
  ]);
  const ALLOWED_ATTRS = new Set([
    "viewbox", "width", "height", "fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin",
    "stroke-dasharray", "stroke-dashoffset", "stroke-opacity", "fill-opacity", "fill-rule", "clip-rule",
    "clip-path", "filter", "flood-color", "flood-opacity", "dx", "dy", "stddeviation", "style",
    "opacity", "d", "cx", "cy", "r", "rx", "ry", "x", "y", "x1", "y1", "x2", "y2", "points",
    "transform", "offset", "stop-color", "stop-opacity", "class", "id", "role", "aria-hidden", "focusable",
    "xmlns", "preserveaspectratio"
  ]);
  function sanitizeNode(node, doc) {
    if (node.nodeType === 3) return doc.createTextNode(node.nodeValue || "");
    if (node.nodeType !== 1) return null;
    const tag = String(node.tagName || "").toLowerCase();
    if (!ALLOWED_TAGS.has(tag)) return null;
    const isSvg = (node.namespaceURI === "http://www.w3.org/2000/svg" || SVG_TAGS.has(tag));
    const out = isSvg
      ? doc.createElementNS("http://www.w3.org/2000/svg", SVG_TAG_CASE[tag] || tag)
      : doc.createElement(tag);
    for (let i = 0; i < node.attributes.length; i += 1) {
      const a = node.attributes[i];
      const name = String(a.name || "").toLowerCase();
      if (name.startsWith("on") || (!ALLOWED_ATTRS.has(name) && !name.startsWith("data-"))) continue;
      const val = String(a.value || "");
      if (/javascript\s*:|vbscript\s*:|data\s*:\s*text\/html/i.test(val)) continue;
      if (name === "style" && /url\s*\(|expression\s*\(|@import|javascript\s*:/i.test(val)) continue;
      out.setAttribute(a.name, val);
    }
    for (let c = node.firstChild; c; c = c.nextSibling) {
      const cleanChild = sanitizeNode(c, doc);
      if (cleanChild) out.appendChild(cleanChild);
    }
    return out;
  }
  function sanitize(raw) {
    const src = String(raw == null ? "" : raw);
    if (!src) return "";
    if (typeof DOMParser !== "undefined") {
      try {
        const doc = new DOMParser().parseFromString(getParsePolicy().createHTML("<div>" + src + "</div>"), "text/html");
        const root = doc.body && doc.body.firstChild;
        if (root) {
          const out = doc.createElement("div");
          for (let c = root.firstChild; c; c = c.nextSibling) {
            const clean = sanitizeNode(c, doc);
            if (clean) out.appendChild(clean);
          }
          return out.innerHTML;
        }
      } catch (err) {
        if (typeof console !== "undefined" && console.debug) console.debug("[StormSafeHtml:sanitize]", err);
      }
    }
    return escapeText(src);
  }
  function setSafeHtml(el, html) {
    if (!el) return;
    const pol = getPolicy();
    const cleaned = pol.createHTML(html);
    el.innerHTML = cleaned;
  }
  function escapeText(text) {
    return String(text == null ? "" : text)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }
  return { sanitize: sanitize, setSafeHtml: setSafeHtml, escapeText: escapeText, policyName: "storm-sovereign-safe" };
})();

const StormIntegrityGuard = (function () {
  async function sha256Hex(data) {
    const buf = typeof data === "string" ? new TextEncoder().encode(data) : data;
    if (typeof crypto !== "undefined" && crypto.subtle && crypto.subtle.digest) {
      const hash = await crypto.subtle.digest("SHA-256", buf);
      return Array.from(new Uint8Array(hash)).map(function (b) { return b.toString(16).padStart(2, "0"); }).join("");
    }
    let h = 2166136261;
    const view = new Uint8Array(buf);
    for (let i = 0; i < view.length; i += 1) {
      h ^= view[i];
      h = Math.imul(h, 16777619);
    }
    return (h >>> 0).toString(16).padStart(8, "0").repeat(8);
  }
  async function verifyText(text, expectedHex) {
    const actual = await sha256Hex(text);
    return { ok: actual.toLowerCase() === String(expectedHex || "").toLowerCase(), actual: actual };
  }
  return { sha256Hex: sha256Hex, verifyText: verifyText };
})();

const StormDlpWatermark = (function () {
  let _el = null;
  function enable(label) {
    disable();
    if (typeof document === "undefined") return null;
    _el = document.createElement("div");
    _el.className = "storm-dlp-watermark";
    _el.setAttribute("aria-hidden", "true");
    _el.setAttribute("data-dlp-watermark", "1");
    const stamp = String(label || ("STORM TEAM - " + new Date().toISOString().slice(0, 16)));
    for (let i = 0; i < 9; i += 1) {
      const sp = document.createElement("span");
      sp.textContent = stamp;
      _el.appendChild(sp);
    }
    document.body.appendChild(_el);
    return _el;
  }
  function disable() {
    if (_el && _el.parentNode) _el.parentNode.removeChild(_el);
    _el = null;
  }
  function isEnabled() { return !!_el; }
  return { enable: enable, disable: disable, isEnabled: isEnabled };
})();

const StormClipboardGuard = (function () {
  let _timer = null;
  async function copySecret(secret, ttlMs) {
    const wait = Number(ttlMs) > 0 ? Number(ttlMs) : 30000;
    try {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        await navigator.clipboard.writeText(String(secret || ""));
      }
    } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormClipboardGuard:write]", err);
    }
    if (_timer) clearTimeout(_timer);
    _timer = setTimeout(function () {
      try {
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText("").catch(function (err2) {
            if (typeof console !== "undefined" && console.debug) console.debug("[StormClipboardGuard:wipe]", err2);
          });
        }
      } catch (err) {
        if (typeof console !== "undefined" && console.debug) console.debug("[StormClipboardGuard:timer]", err);
      }
      _timer = null;
    }, wait);
    return { scheduledWipeMs: wait };
  }
  function cancel() { if (_timer) clearTimeout(_timer); _timer = null; }
  return { copySecret: copySecret, cancel: cancel, DEFAULT_TTL_MS: 30000 };
})();

const StormSessionLock = (function () {
  let _overlay = null;
  function lock(opts) {
    const o = opts || {};
    if (typeof document === "undefined") return null;
    if (!_overlay) {
      _overlay = document.createElement("div");
      _overlay.className = "storm-session-lock";
      _overlay.setAttribute("role", "dialog");
      _overlay.setAttribute("aria-modal", "true");
      _overlay.setAttribute("aria-label", "Сеанс заблокирован");
      const box = document.createElement("div");
      box.className = "storm-dialog-box";
      const h = document.createElement("h3");
      h.style.margin = "0 0 8px 0";
      h.textContent = o.title || "Сеанс защищен (STORM Session Lock)";
      const p = document.createElement("p");
      p.style.margin = "0 0 12px 0";
      p.style.fontSize = "12.5px";
      p.textContent = o.message || "Нажмите разблокировать для продолжения работы. Загрузка файлов в фоне не прерывается.";
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "st-btn st-btn-primary";
      btn.textContent = "Разблокировать";
      btn.addEventListener("click", unlock);
      box.appendChild(h);
      box.appendChild(p);
      box.appendChild(btn);
      _overlay.appendChild(box);
      document.body.appendChild(_overlay);
    }
    _overlay.hidden = false;
    return _overlay;
  }
  function unlock() { if (_overlay) _overlay.hidden = true; }
  function isLocked() { return !!(_overlay && !_overlay.hidden); }
  return { lock: lock, unlock: unlock, isLocked: isLocked };
})();

const StormChecksumBadge = (function () {
  function render(hex, algo) {
    const clean = String(hex || "").slice(0, 16).toUpperCase();
    const wrap = document.createElement("span");
    wrap.className = "storm-checksum-badge";
    wrap.setAttribute("data-allow-copy", "1");
    wrap.textContent = (algo || "SHA-256") + ": " + (clean || "PENDING");
    return wrap;
  }
  async function fromText(text) {
    const hex = await StormIntegrityGuard.sha256Hex(text);
    return { hex: hex, element: render(hex, "SHA-256") };
  }
  return { render: render, fromText: fromText };
})();

const StormEdgeShield = (function () {
  const POLICY = {
    csp: "default-src 'self'; img-src 'self' data: blob:; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; object-src 'none'; require-trusted-types-for 'script';",
    xFrameOptions: "DENY",
    xContentTypeOptions: "nosniff",
    referrerPolicy: "strict-origin-when-cross-origin",
    preserveDownloads: true,
    preserveFileInputs: true,
    preserveDragDrop: true
  };
  return { POLICY: POLICY, getPolicy: function () { return Object.assign({}, POLICY); } };
})();

/* =========================================================================
   LAW 85 (DEF-039): StormTooltip, StormCombobox, StormDialog,
   StormCommandPalette, StormToast (+Undo), StormSkeleton, StormEmptyState,
   StormMotion, StormNumberFlow, StormTypeRuler
   ========================================================================= */
const StormMotion = (function () {
  function isReduced() {
    try {
      if (typeof document !== "undefined" && document.documentElement.getAttribute("data-reduced-motion") === "1") return true;
      if (typeof window !== "undefined" && window.matchMedia) return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormMotion:isReduced]", err);
    }
    return false;
  }
  function setReduced(flag) {
    if (typeof document !== "undefined") {
      document.documentElement.setAttribute("data-reduced-motion", flag ? "1" : "0");
    }
  }
  function withViewTransition(fn) {
    if (typeof document !== "undefined" && typeof document.startViewTransition === "function" && !isReduced()) {
      return document.startViewTransition(fn);
    }
    fn();
    return null;
  }
  return { isReduced: isReduced, setReduced: setReduced, withViewTransition: withViewTransition, SPRING: "cubic-bezier(0.22, 1, 0.36, 1)" };
})();

const StormTooltip = (function () {
  let _tip = null;
  let _bound = false;
  function ensureEl() {
    if (_tip || typeof document === "undefined") return _tip;
    _tip = document.createElement("div");
    _tip.className = "storm-tooltip";
    _tip.setAttribute("role", "tooltip");
    document.body.appendChild(_tip);
    return _tip;
  }
  function show(target, text) {
    const el = ensureEl();
    if (!el || !target) return;
    el.textContent = String(text || "");
    const r = target.getBoundingClientRect();
    el.style.left = Math.max(8, Math.min(window.innerWidth - 288, r.left)) + "px";
    el.style.top = Math.max(8, Math.min(window.innerHeight - 48, r.bottom + 8)) + "px";
    el.classList.add("is-open");
  }
  function hide() { if (_tip) _tip.classList.remove("is-open"); }
  function bind(root) {
    if (_bound || typeof document === "undefined") return;
    _bound = true;
    const host = root || document;
    host.addEventListener("pointerover", function (e) {
      const t = e.target && e.target.closest ? e.target.closest("[data-storm-tip]") : null;
      if (t) show(t, t.getAttribute("data-storm-tip"));
    });
    host.addEventListener("pointerout", function (e) {
      if (e.target && e.target.closest && e.target.closest("[data-storm-tip]")) hide();
    });
    host.addEventListener("focusin", function (e) {
      const t = e.target && e.target.closest ? e.target.closest("[data-storm-tip]") : null;
      if (t) show(t, t.getAttribute("data-storm-tip"));
    });
    host.addEventListener("focusout", hide);
  }
  return { bind: bind, show: show, hide: hide };
})();

const StormToast = (function () {
  let _stack = null;
  function ensureStack() {
    if (_stack || typeof document === "undefined") return _stack;
    _stack = document.createElement("div");
    _stack.className = "storm-toast-stack";
    _stack.setAttribute("aria-live", "polite");
    document.body.appendChild(_stack);
    return _stack;
  }
  function show(message, opts) {
    const o = opts || {};
    const stack = ensureStack();
    if (!stack) return null;
    while (stack.children.length >= 3) stack.removeChild(stack.firstChild);
    const toast = document.createElement("div");
    toast.className = "storm-toast";
    const span = document.createElement("span");
    span.textContent = String(message || "");
    toast.appendChild(span);
    if (typeof o.onUndo === "function") {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "storm-toast-undo";
      btn.textContent = o.undoLabel || "Отмена";
      btn.addEventListener("click", function () {
        o.onUndo();
        if (toast.parentNode) toast.parentNode.removeChild(toast);
      });
      toast.appendChild(btn);
    }
    stack.appendChild(toast);
    const ttl = Number(o.durationMs) > 0 ? Number(o.durationMs) : 3400;
    setTimeout(function () { if (toast.parentNode) toast.parentNode.removeChild(toast); }, ttl);
    return toast;
  }
  return { show: show, MAX_QUEUE: 3 };
})();

const StormDialog = (function () {
  let _openBackdrop = null;
  let _onDlgKey = null;
  function close() {
    if (_onDlgKey) { document.removeEventListener("keydown", _onDlgKey, true); _onDlgKey = null; }
    if (_openBackdrop && _openBackdrop.parentNode) _openBackdrop.parentNode.removeChild(_openBackdrop);
    _openBackdrop = null;
  }
  function open(opts) {
    const o = opts || {};
    close();
    return new Promise(function (resolve) {
      if (typeof document === "undefined") { resolve(false); return; }
      const back = document.createElement("div");
      back.className = "storm-dialog-backdrop";
      back.setAttribute("role", "dialog");
      back.setAttribute("aria-modal", "true");
      const box = document.createElement("div");
      box.className = "storm-dialog-box";
      const h = document.createElement("h3");
      h.style.margin = "0 0 8px 0";
      h.textContent = o.title || "Подтверждение";
      const body = document.createElement("p");
      body.style.margin = "0";
      body.style.fontSize = "12.5px";
      body.textContent = o.message || "";
      const actions = document.createElement("div");
      actions.className = "storm-dialog-actions";
      const cancelBtn = document.createElement("button");
      cancelBtn.type = "button";
      cancelBtn.className = "st-btn";
      cancelBtn.textContent = o.cancelLabel || "Отмена";
      const okBtn = document.createElement("button");
      okBtn.type = "button";
      okBtn.className = "st-btn st-btn-primary";
      okBtn.textContent = o.confirmLabel || "Подтвердить";
      function finish(val) { close(); resolve(val); }
      _onDlgKey = function (e) { if (e.key === "Escape") { e.preventDefault(); e.stopPropagation(); finish(false); } };
      document.addEventListener("keydown", _onDlgKey, true);
      cancelBtn.addEventListener("click", function () { finish(false); });
      okBtn.addEventListener("click", function () { finish(true); });
      back.addEventListener("click", function (e) { if (e.target === back) finish(false); });
      actions.appendChild(cancelBtn);
      actions.appendChild(okBtn);
      box.appendChild(h);
      box.appendChild(body);
      box.appendChild(actions);
      back.appendChild(box);
      document.body.appendChild(back);
      _openBackdrop = back;
      okBtn.focus();
    });
  }
  return { open: open, confirm: open, close: close };
})();

const StormCombobox = (function () {
  function mount(host, opts) {
    if (!host) return null;
    const o = opts || {};
    const items = Array.isArray(o.items) ? o.items : [];
    let selected = o.value || (items[0] && items[0].value) || "";
    host.classList.add("storm-combobox");
    host.replaceChildren();
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "storm-combobox-btn";
    btn.setAttribute("aria-haspopup", "listbox");
    btn.setAttribute("aria-expanded", "false");
    const labelSpan = document.createElement("span");
    const caret = document.createElement("span");
    caret.textContent = "v";
    btn.appendChild(labelSpan);
    btn.appendChild(caret);
    const pop = document.createElement("div");
    pop.className = "storm-combobox-pop";
    pop.hidden = true;
    const search = document.createElement("input");
    search.type = "text";
    search.className = "storm-combobox-search";
    search.placeholder = o.placeholder || "Поиск...";
    const list = document.createElement("div");
    list.className = "storm-combobox-list";
    list.setAttribute("role", "listbox");
    pop.appendChild(search);
    pop.appendChild(list);
    host.appendChild(btn);
    host.appendChild(pop);

    function syncLabel() {
      const found = items.find(function (x) { return x.value === selected; });
      labelSpan.textContent = found ? found.label : (o.placeholder || "Выбор...");
    }
    function renderList(filter) {
      const q = String(filter || "").trim().toLowerCase();
      list.replaceChildren();
      items.filter(function (x) { return !q || x.label.toLowerCase().includes(q); }).forEach(function (x) {
        const opt = document.createElement("button");
        opt.type = "button";
        opt.className = "storm-combobox-opt" + (x.value === selected ? " is-active" : "");
        opt.setAttribute("role", "option");
        opt.textContent = x.label;
        opt.addEventListener("click", function () {
          selected = x.value;
          syncLabel();
          pop.hidden = true;
          btn.setAttribute("aria-expanded", "false");
          if (typeof o.onChange === "function") o.onChange(selected, x);
        });
        list.appendChild(opt);
      });
    }
    btn.addEventListener("click", function () {
      const next = pop.hidden;
      pop.hidden = !next;
      btn.setAttribute("aria-expanded", next ? "true" : "false");
      if (next) { renderList(""); search.value = ""; search.focus(); }
    });
    search.addEventListener("input", function () { renderList(search.value); });
    syncLabel();
    renderList("");
    return { getValue: function () { return selected; }, setValue: function (v) { selected = v; syncLabel(); }, close: function () { pop.hidden = true; } };
  }
  return { mount: mount };
})();

const StormCommandPalette = (function () {
  let _back = null;
  let _commands = [];
  function register(cmds) { _commands = Array.isArray(cmds) ? cmds.slice() : []; }
  let _selIdx = 0;
  let _filtered = [];
  let _onKey = null;
  function close() {
    if (_onKey) { document.removeEventListener("keydown", _onKey, true); _onKey = null; }
    if (_back && _back.parentNode) _back.parentNode.removeChild(_back);
    _back = null;
    _filtered = [];
    _selIdx = 0;
  }
  function open(cmds) {
    const src = Array.isArray(cmds) ? cmds : _commands;
    close();
    if (typeof document === "undefined") return;
    _back = document.createElement("div");
    _back.className = "storm-cmdk-backdrop";
    _back.setAttribute("role", "dialog");
    _back.setAttribute("aria-modal", "true");
    _back.setAttribute("aria-label", "Палитра команд");
    const box = document.createElement("div");
    box.className = "storm-cmdk";
    const inp = document.createElement("input");
    inp.type = "text";
    inp.className = "storm-cmdk-input";
    inp.placeholder = "Введите команду (Ctrl+K)...";
    const list = document.createElement("div");
    list.className = "storm-cmdk-list";
    function draw(q) {
      const term = String(q || "").trim().toLowerCase();
      list.replaceChildren();
      _filtered = src.filter(function (c) {
        const hay = (String(c.label || "") + " " + String(c.cat || "")).toLowerCase();
        return !term || hay.includes(term);
      });
      if (_selIdx >= _filtered.length) _selIdx = 0;
      _filtered.forEach(function (c, idx) {
        const b = document.createElement("button");
        b.type = "button";
        b.className = "storm-cmdk-item" + (idx === _selIdx ? " is-active" : "");
        const sp = document.createElement("span");
        sp.textContent = c.label;
        const k = document.createElement("span");
        k.textContent = c.shortcut || c.cat || "";
        k.style.fontSize = "11px";
        b.appendChild(sp);
        b.appendChild(k);
        b.addEventListener("click", function () {
          close();
          if (typeof c.run === "function") c.run();
        });
        list.appendChild(b);
      });
    }
    _onKey = function (e) {
      if (!_back) return;
      if (e.key === "Escape") {
        e.preventDefault();
        e.stopPropagation();
        close();
      } else if (e.key === "ArrowDown") {
        e.preventDefault();
        if (_filtered.length) { _selIdx = (_selIdx + 1) % _filtered.length; draw(inp.value); }
      } else if (e.key === "ArrowUp") {
        e.preventDefault();
        if (_filtered.length) { _selIdx = (_selIdx - 1 + _filtered.length) % _filtered.length; draw(inp.value); }
      } else if (e.key === "Enter" && document.activeElement === inp) {
        e.preventDefault();
        const picked = _filtered[_selIdx];
        close();
        if (picked && typeof picked.run === "function") picked.run();
      }
    };
    document.addEventListener("keydown", _onKey, true);
    inp.addEventListener("input", function () { _selIdx = 0; draw(inp.value); });
    _back.addEventListener("click", function (e) { if (e.target === _back) close(); });
    box.appendChild(inp);
    box.appendChild(list);
    _back.appendChild(box);
    document.body.appendChild(_back);
    draw("");
    inp.focus();
  }
  function isOpen() { return !!_back; }
  return { register: register, open: open, close: close, isOpen: isOpen };
})();

const StormSkeleton = (function () {
  function create(lines) {
    const wrap = document.createElement("div");
    wrap.style.display = "flex";
    wrap.style.flexDirection = "column";
    wrap.style.gap = "8px";
    const n = Number(lines) > 0 ? Number(lines) : 3;
    for (let i = 0; i < n; i += 1) {
      const row = document.createElement("div");
      row.className = "storm-skeleton";
      row.style.width = i === n - 1 ? "64%" : "100%";
      row.style.height = i === 0 ? "18px" : "13px";
      wrap.appendChild(row);
    }
    return wrap;
  }
  return { create: create };
})();

const StormEmptyState = (function () {
  function create(title, desc, actionLabel, onAction) {
    const box = document.createElement("div");
    box.className = "storm-empty-state";
    const h = document.createElement("div");
    h.style.fontWeight = "700";
    h.textContent = title || "Нет данных";
    const p = document.createElement("div");
    p.style.fontSize = "12px";
    p.textContent = desc || "Добавьте элементы или измените фильтр.";
    box.appendChild(h);
    box.appendChild(p);
    if (actionLabel && typeof onAction === "function") {
      const b = document.createElement("button");
      b.type = "button";
      b.className = "st-btn st-btn-primary";
      b.textContent = actionLabel;
      b.addEventListener("click", onAction);
      box.appendChild(b);
    }
    return box;
  }
  return { create: create };
})();

const StormNumberFlow = (function () {
  function animate(el, target, durationMs, decimals) {
    if (!el) return;
    el.classList.add("storm-numflow");
    const end = Number(target) || 0;
    const dec = Number(decimals) || 0;
    if (StormMotion.isReduced()) { el.textContent = fmt(end, dec); return; }
    const start = Number(el.dataset.nfVal || 0);
    const dur = Number(durationMs) > 0 ? Number(durationMs) : 380;
    const t0 = performance.now();
    function tick(now) {
      const p = Math.min(1, (now - t0) / dur);
      const eased = 1 - Math.pow(1 - p, 3);
      const cur = start + (end - start) * eased;
      el.textContent = fmt(cur, dec);
      if (p < 1) requestAnimationFrame(tick);
      else el.dataset.nfVal = String(end);
    }
    requestAnimationFrame(tick);
  }
  return { animate: animate };
})();

const StormTypeRuler = (function () {
  function measure(el) {
    if (!el) return null;
    const cs = getComputedStyle(el);
    return { fontFamily: cs.fontFamily, fontSize: cs.fontSize, fontWeight: cs.fontWeight, lineHeight: cs.lineHeight, width: Math.round(el.getBoundingClientRect().width), height: Math.round(el.getBoundingClientRect().height) };
  }
  return { measure: measure };
})();

/* =========================================================================
   LAW 86 (DEF-040): Legal 152-FZ/GDPR, EULA, Licenses, DMCA, Age, Ad ERID,
   Data Subject Panel, MinTsifry IT Requisites, Help (F1), Tour, WCAG AAA
   ========================================================================= */
const StormConsentLog = (function () {
  const KEY = "storm_consent_log_v1";
  function readAll() {
    try {
      const raw = localStorage.getItem(KEY);
      return raw ? JSON.parse(raw) : [];
    } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormConsentLog:read]", err);
      return [];
    }
  }
  function record(category, granted) {
    const log = readAll();
    const entry = { ts: new Date().toISOString(), category: String(category), granted: !!granted, law: "152-FZ/GDPR" };
    log.push(entry);
    try { localStorage.setItem(KEY, JSON.stringify(log.slice(-50))); } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormConsentLog:write]", err);
    }
    return entry;
  }
  function revokeAll() {
    try { localStorage.setItem(KEY, JSON.stringify([{ ts: new Date().toISOString(), category: "ALL", granted: false, law: "152-FZ/GDPR" }])); } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormConsentLog:revoke]", err);
    }
    return true;
  }
  return { readAll: readAll, record: record, revokeAll: revokeAll, STORAGE_KEY: KEY };
})();

const StormEulaGate = { open: function (text) { return StormDialog.open({ title: "Пользовательское соглашение (EULA)", message: text || "Программное обеспечение предоставляется STORM TEAM. Нажмите Принять для продолжения.", confirmLabel: "Принять", cancelLabel: "Закрыть" }); } };
const StormLicenseViewer = { renderList: function (deps) { return (Array.isArray(deps) ? deps : [{ name: "Century Gothic / System", license: "System" }, { name: "STORM PRISM SSOT", license: "Proprietary STORM TEAM" }]).map(function (d) { return d.name + " - " + d.license; }); } };
const StormDmcaForm = { endpoint: "/legal/dmca", fields: ["holder", "workUrl", "signature", "email"] };
const StormAgeRating = { render: function (rating) { const el = document.createElement("span"); el.className = "storm-age-badge"; el.textContent = String(rating || "12+"); return el; } };
const StormAdLabel = { render: function (erid) { const el = document.createElement("span"); el.className = "storm-ad-label"; el.textContent = "Реклама ERID: " + String(erid || "STORM-DEMO"); return el; } };
const StormDataSubjectPanel = { exportJson: function () { return JSON.stringify({ consents: StormConsentLog.readAll(), exportedAt: new Date().toISOString() }, null, 2); }, requestDelete: function () { StormConsentLog.revokeAll(); return true; } };
const StormItRequisitesCard = {
  get: function () {
    return { organization: "STORM TEAM", standard: "MinTsifry #449 Ready", email: "support@stormgamesworld.ru", site: "stormgamesworld.ru" };
  }
};
const StormContextHelp = { show: function (topic) { return StormToast.show("Справка (F1): " + (topic || "Используйте Ctrl+K для палитры команд и Esc для закрытия окон.")); } };
const StormOnboardingTour = {
  highlight: function (selector) {
    if (typeof document === "undefined") return false;
    document.querySelectorAll(".storm-tour-ring").forEach(function (el) { el.classList.remove("storm-tour-ring"); });
    const target = document.querySelector(selector);
    if (!target) return false;
    target.classList.add("storm-tour-ring");
    setTimeout(function () { target.classList.remove("storm-tour-ring"); }, 2400);
    return true;
  }
};
const StormKeyboardNav = {
  ensureSkipLink: function (targetId) {
    if (typeof document === "undefined" || document.querySelector(".storm-skip-link")) return null;
    const a = document.createElement("a");
    a.className = "storm-skip-link";
    a.href = "#" + (targetId || "mainContent");
    a.textContent = "Перейти к содержимому";
    document.body.insertBefore(a, document.body.firstChild);
    return a;
  }
};
const StormLiveRegion = {
  announce: function (msg) {
    if (typeof document === "undefined") return;
    let r = document.getElementById("stormLiveRegion");
    if (!r) {
      r = document.createElement("div");
      r.id = "stormLiveRegion";
      r.setAttribute("aria-live", "polite");
      r.setAttribute("aria-atomic", "true");
      r.style.cssText = "position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0,0,0,0);white-space:nowrap;";
      document.body.appendChild(r);
    }
    r.textContent = String(msg || "");
  }
};
const StormDualStatus = {
  render: function (kind, label) {
    const map = { ok: "[OK]", warn: "[!]", err: "[X]", info: "[i]" };
    const k = map[kind] ? kind : "info";
    const sp = document.createElement("span");
    sp.className = "storm-dual-status is-" + k;
    sp.setAttribute("data-dual-status", k);
    sp.textContent = map[k] + " " + String(label || "");
    return sp;
  }
};

/* =========================================================================
   LAW 88 (DEF-042): VirtualList (100k+ rows), WorkerPool, OfflineCache,
   EcoPerf (modal blur>=10px floor!), CrashShield (Error Boundary + Watchdog)
   ========================================================================= */
const StormVirtualList = (function () {
  function mount(host, opts) {
    if (!host) return null;
    const o = opts || {};
    const total = Number(o.totalRows) > 0 ? Number(o.totalRows) : 100000;
    const rowH = Number(o.rowHeight) > 0 ? Number(o.rowHeight) : 32;
    const getRow = typeof o.getRow === "function" ? o.getRow : function (i) {
      return { id: i + 1, title: "STORM запись #" + fmt(i + 1), status: (i % 5 === 0) ? "Готово" : "Активно", score: fmt(92 + (i % 80) / 10, 1) + "%" };
    };
    host.className = "storm-vlist";
    host.replaceChildren();
    const head = document.createElement("div");
    head.className = "storm-vlist-head";
    ["Код", "Название", "Статус", "Оценка"].forEach(function (t) {
      const c = document.createElement("div");
      c.textContent = t;
      head.appendChild(c);
    });
    const vp = document.createElement("div");
    vp.className = "storm-vlist-viewport";
    const spacer = document.createElement("div");
    spacer.className = "storm-vlist-spacer";
    spacer.style.height = (total * rowH) + "px";
    vp.appendChild(spacer);
    host.appendChild(head);
    host.appendChild(vp);

    let lastDomCount = 0;
    function draw() {
      const scrollTop = vp.scrollTop;
      const viewH = vp.clientHeight || 240;
      const first = Math.max(0, Math.floor(scrollTop / rowH) - 2);
      const count = Math.ceil(viewH / rowH) + 5;
      const last = Math.min(total - 1, first + count);
      const frag = document.createDocumentFragment();
      for (let i = first; i <= last; i += 1) {
        const d = getRow(i);
        const row = document.createElement("div");
        row.className = "storm-vlist-row";
        row.style.top = (i * rowH) + "px";
        const c1 = document.createElement("div"); c1.textContent = fmt(d.id);
        const c2 = document.createElement("div"); c2.className = "is-title"; c2.textContent = d.title;
        const c3 = document.createElement("div"); c3.textContent = d.status;
        const c4 = document.createElement("div"); c4.textContent = d.score;
        row.appendChild(c1); row.appendChild(c2); row.appendChild(c3); row.appendChild(c4);
        frag.appendChild(row);
      }
      spacer.replaceChildren();
      spacer.appendChild(frag);
      lastDomCount = spacer.children.length;
      if (typeof o.onRender === "function") o.onRender({ total: total, domNodes: lastDomCount, first: first, last: last });
    }
    vp.addEventListener("scroll", function () { requestAnimationFrame(draw); }, { passive: true });
    draw();
    return { refresh: draw, getStats: function () { return { total: total, domNodes: lastDomCount }; } };
  }
  return { mount: mount };
})();

const StormWorkerPool = (function () {
  function runInline(fnBody, payload) {
    return new Promise(function (resolve, reject) {
      if (typeof Worker === "undefined" || typeof Blob === "undefined") {
        reject(new Error("Worker API unavailable"));
        return;
      }
      const src = "self.onmessage=function(e){try{var res=(" + fnBody + ")(e.data);self.postMessage({ok:true,res:res});}catch(err){self.postMessage({ok:false,err:String(err)});}};";
      const blob = new Blob([src], { type: "text/javascript" });
      const url = URL.createObjectURL(blob);
      const w = new Worker(url);
      w.onmessage = function (e) {
        URL.revokeObjectURL(url);
        w.terminate();
        if (e.data && e.data.ok) resolve(e.data.res);
        else reject(new Error((e.data && e.data.err) || "Worker error"));
      };
      w.onerror = function (err) {
        URL.revokeObjectURL(url);
        w.terminate();
        reject(err);
      };
      w.postMessage(payload);
    });
  }
  return { runInline: runInline };
})();

const StormOfflineCache = (function () {
  const mem = new Map();
  function set(key, value, etag) { mem.set(String(key), { value: value, etag: etag || null, ts: Date.now() }); }
  function get(key) { return mem.get(String(key)) || null; }
  function clear() { mem.clear(); }
  return { set: set, get: get, clear: clear };
})();

const StormEcoPerf = (function () {
  let _tier = "full";
  const MIN_MODAL_BLUR_PX = 10;
  function setTier(tier) {
    const allowed = ["full", "balanced", "eco"];
    _tier = allowed.indexOf(tier) >= 0 ? tier : "full";
    if (typeof document !== "undefined") {
      document.documentElement.setAttribute("data-eco-perf", _tier);
    }
    return { tier: _tier, modalBlurMinPx: MIN_MODAL_BLUR_PX };
  }
  function getTier() { return _tier; }
  function getModalBlurFloorPx() { return MIN_MODAL_BLUR_PX; }
  return { setTier: setTier, getTier: getTier, getModalBlurFloorPx: getModalBlurFloorPx, MIN_MODAL_BLUR_PX: MIN_MODAL_BLUR_PX };
})();

const StormCrashShield = (function () {
  let _installed = false;
  let _safeMode = false;
  const _events = [];
  function record(kind, msg) {
    const clean = String(msg || "").replace(/([A-Za-z]:\\Users\\[^\\]+)/gi, "<USER_HOME>").slice(0, 220);
    _events.push({ ts: new Date().toISOString(), kind: kind, msg: clean });
    if (_events.length > 40) _events.shift();
  }
  function install() {
    if (_installed || typeof window === "undefined") return;
    _installed = true;
    window.addEventListener("error", function (ev) { record("error", ev && ev.message); });
    window.addEventListener("unhandledrejection", function (ev) { record("rejection", ev && ev.reason); });
  }
  function setSafeMode(flag) { _safeMode = !!flag; if (typeof document !== "undefined") document.documentElement.setAttribute("data-safe-mode", _safeMode ? "1" : "0"); return _safeMode; }
  function isSafeMode() { return _safeMode; }
  function exportDiagnostics() { return JSON.stringify({ preset: "STORM PRISM", version: "5.0.0", safeMode: _safeMode, events: _events.slice() }, null, 2); }
  function saveAtomic(key, obj) {
    try {
      const payload = JSON.stringify(obj);
      localStorage.setItem(key + ".tmp", payload);
      localStorage.setItem(key, payload);
      localStorage.removeItem(key + ".tmp");
      return true;
    } catch (err) {
      if (typeof console !== "undefined" && console.debug) console.debug("[StormCrashShield:save]", err);
      return false;
    }
  }
  return { install: install, record: record, setSafeMode: setSafeMode, isSafeMode: isSafeMode, exportDiagnostics: exportDiagnostics, saveAtomic: saveAtomic, FREEZE_WATCHDOG_MS: 250 };
})();

  


  const _stormPrismApi = {
    DESIGN_SYSTEM_NAME: 'STORM PRISM',
    DESIGN_SYSTEM_VERSION: '5.0.0',
    DESIGN_BADGE_TEXT: 'STORM PRISM',
    DEFAULT_THEME_ID: 't03',
    DEFAULT_THEME_NAME: 'STORM MIDNIGHT',
    DEFAULT_INSTALLER_THEME: 'STORM MIDNIGHT',
    DEFAULT_ICON_PACK: 'prism_crystal_3d',
    OPTICAL_DOT_GRID_STEP_PX: 22,
    version: '5.0.0',
    preset: 'STORM PRISM',
    HOTKEY_CATALOG: HOTKEY_CATALOG,
    isTypingTarget: isTypingTarget,
    isFullscreen: isFullscreen,
    toggleFullscreen: toggleFullscreen,
    exitFullscreen: exitFullscreen,
    bindStormHotkeys: bindStormHotkeys,
    isWebBrowser: isWebBrowser,
    OPTIONAL_FEATURES: OPTIONAL_FEATURES,
    HYP: HYP,
    THEMES: THEMES,
    ACCENTS: ACCENTS,
    STRUCTURES: STRUCTURES,
    ICON_PACKS: ICON_PACKS,
    PROGRAM_ICON_CATALOG: PROGRAM_ICON_CATALOG,
    VIEW_MODES: VIEW_MODES,
    SNAP_ZONES: SNAP_ZONES,
    fmt: fmt,
    iconSvg: iconSvg,
    renderOdometer: renderOdometer,
    playUiTone: playUiTone,
    startHypEngines: startHypEngines,
    stopHypEngines: stopHypEngines,
    StudioTactile: StudioTactile,
    ContextMenu: StormContextMenu,
    PlatformIcons: StormPlatformIcons,
    LanguageFlags: StormLanguageFlags,
    VersionBadge: StormVersionBadge,
    CookieConsent: StormCookieConsent,
    LegalFooter: StormLegalFooter,
    SiteShield: StormSiteShield,
    PrismIcons: StormPrismIcons,
    SovereignIcons: StormPrismIcons,
    Motion: StormMotion,
    Tooltip: StormTooltip,
    Combobox: StormCombobox,
    Dialog: StormDialog,
    CommandPalette: StormCommandPalette,
    Toast: StormToast,
    Skeleton: StormSkeleton,
    EmptyState: StormEmptyState,
    NumberFlow: StormNumberFlow,
    TypeRuler: StormTypeRuler,
    ConsentLog: StormConsentLog,
    EulaGate: StormEulaGate,
    LicenseViewer: StormLicenseViewer,
    DmcaForm: StormDmcaForm,
    AgeRating: StormAgeRating,
    AdLabel: StormAdLabel,
    DataSubjectPanel: StormDataSubjectPanel,
    ItRequisitesCard: StormItRequisitesCard,
    ContextHelp: StormContextHelp,
    OnboardingTour: StormOnboardingTour,
    KeyboardNav: StormKeyboardNav,
    LiveRegion: StormLiveRegion,
    DualStatus: StormDualStatus,
    SafeHtml: StormSafeHtml,
    IntegrityGuard: StormIntegrityGuard,
    DlpWatermark: StormDlpWatermark,
    ClipboardGuard: StormClipboardGuard,
    SessionLock: StormSessionLock,
    ChecksumBadge: StormChecksumBadge,
    EdgeShield: StormEdgeShield,
    VirtualList: StormVirtualList,
    WorkerPool: StormWorkerPool,
    OfflineCache: StormOfflineCache,
    EcoPerf: StormEcoPerf,
    CrashShield: StormCrashShield
  };
  globalScope.STORM_PRISM = _stormPrismApi;
  globalScope.StormPrism = _stormPrismApi;
  globalScope.STORM_SOVEREIGN = _stormPrismApi;
  globalScope.STORM_MONOLITH = _stormPrismApi;
  globalScope.StormSovereign = _stormPrismApi;
  globalScope.StormMonolith = _stormPrismApi;
  globalScope.StormPrismIcons = StormPrismIcons;
  globalScope.StormSovereignIcons = StormPrismIcons;
  globalScope.StormContextMenu = StormContextMenu;
  globalScope.StormPlatformIcons = StormPlatformIcons;
  globalScope.StormLanguageFlags = StormLanguageFlags;
  globalScope.StormVersionBadge = StormVersionBadge;
  globalScope.StormCookieConsent = StormCookieConsent;
  globalScope.StormLegalFooter = StormLegalFooter;
  globalScope.StormSiteShield = StormSiteShield;
  globalScope.StormTooltip = StormTooltip;
  globalScope.StormCombobox = StormCombobox;
  globalScope.StormDialog = StormDialog;
  globalScope.StormCommandPalette = StormCommandPalette;
  globalScope.StormToast = StormToast;
  globalScope.StormSkeleton = StormSkeleton;
  globalScope.StormEmptyState = StormEmptyState;
  globalScope.StormMotion = StormMotion;
  globalScope.StormNumberFlow = StormNumberFlow;
  globalScope.StormTypeRuler = StormTypeRuler;
  globalScope.StormConsentLog = StormConsentLog;
  globalScope.StormEulaGate = StormEulaGate;
  globalScope.StormLicenseViewer = StormLicenseViewer;
  globalScope.StormDmcaForm = StormDmcaForm;
  globalScope.StormAgeRating = StormAgeRating;
  globalScope.StormAdLabel = StormAdLabel;
  globalScope.StormDataSubjectPanel = StormDataSubjectPanel;
  globalScope.StormItRequisitesCard = StormItRequisitesCard;
  globalScope.StormContextHelp = StormContextHelp;
  globalScope.StormOnboardingTour = StormOnboardingTour;
  globalScope.StormKeyboardNav = StormKeyboardNav;
  globalScope.StormLiveRegion = StormLiveRegion;
  globalScope.StormDualStatus = StormDualStatus;
  globalScope.StormSafeHtml = StormSafeHtml;
  globalScope.StormIntegrityGuard = StormIntegrityGuard;
  globalScope.StormDlpWatermark = StormDlpWatermark;
  globalScope.StormClipboardGuard = StormClipboardGuard;
  globalScope.StormSessionLock = StormSessionLock;
  globalScope.StormChecksumBadge = StormChecksumBadge;
  globalScope.StormEdgeShield = StormEdgeShield;
  globalScope.StormVirtualList = StormVirtualList;
  globalScope.StormWorkerPool = StormWorkerPool;
  globalScope.StormOfflineCache = StormOfflineCache;
  globalScope.StormEcoPerf = StormEcoPerf;
  globalScope.StormCrashShield = StormCrashShield;
})(typeof window !== 'undefined' ? window : globalThis);
