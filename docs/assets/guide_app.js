    (function () {
      "use strict";
      var RTL_LANGS = { ar: true, ur: true };
      var LIGHT_THEMES = { day: true, dream: true, elements: true, city: true };
      var ALLOWED_FONTS = [
        "Century Gothic", "Inter Variable", "Plus Jakarta Sans", "Geist Sans", "Manrope",
        "Outfit", "Montserrat", "Rubik", "Orbitron", "JetBrains Mono", "Fira Code"
      ];
      var ALLOWED_STRUCTURES = { s1: true, s2: true, s3: true, s4: true, s5: true };
      var ALLOWED_PACKS = { minimal: true, studio_3d: true, neo_enamel: true, vector_ink: true, duotone_pro: true };
      var ALLOWED_VIEWS = { flagship: true, compact: true, minimal: true, cybergrid: true };
      var ALLOWED_LANGS = { auto: true, de: true, en: true, es: true, fr: true, it: true, "pt-BR": true, vi: true, be: true, ru: true, uk: true, ur: true, ar: true, hi: true, bn: true, ja: true, zh: true };
      var THEME_CLASS = {
        day: "theme-day", night: "theme-night", midnight: "theme-midnight", dream: "theme-dream",
        elements: "theme-elements", gothic: "theme-gothic", energy: "theme-energy", blade: "theme-blade",
        electro: "theme-electro", fantasy: "theme-fantasy", cyberpunk_2077: "theme-cyberpunk-2077",
        warhammer_40k: "theme-warhammer-40k", city: "theme-city"
      };
      var THEME_BG = {
        day: "#f8fafd", night: "#06070a", midnight: "#0a091c", dream: "#e4d2fc",
        elements: "#efede4", gothic: "#100b14", energy: "#09121e", blade: "#0f1216",
        electro: "#061522", fantasy: "#130e24", cyberpunk_2077: "#08070c",
        warhammer_40k: "#0b0908", city: "#b9c3d1"
      };

      var I18N = {
        ru: {
          topbar_title: "STORM UGOOS AM9 PRO - Руководство", nav_collapse: "Свернуть панель",
          tab_overview: "Обзор и система", tab_flash: "Прошивка и OTA", tab_network: "Сеть и Zapret 2",
          tab_rma: "RMA и о системе", tab_appearance: "Оформление", st_soc: "Платформа", st_os: "Система",
          st_profile: "Профиль", st_activity: "Пульс", btn_search: "Поиск", btn_customize: "Настроить интерфейс",
          hero_title: "STORM UGOOS AM9 PRO",
          hero_desc: "Кастомная прошивка Android 14 для Ugoos AM9 Pro с 13 темами оформления, 13 акцентами, 16 языками + RTL, Virtual A/B OTA, Zapret 2 (nfqws2 + Lua), встроенным Telegram WS прокси и чистой медиаэкосистемой.",
          sec_subsystems: "Ключевые подсистемы прошивки", sec_flash: "Способы установки и обновления прошивки",
          sec_network: "Сеть: Zapret 2 (nfqws2 + Lua), VPN и Telegram WS прокси", sec_rma: "Аппаратная граница безопасности и RMA",
          sec_about: "О системе", sec_appearance: "Оформление STORM PRISM (5.0.0)",
          lbl_lang: "Язык интерфейса (16 языков и RTL)", lbl_font: "Шрифт экосистемы (11 шрифтов)",
          lbl_blur: "Размытие стекла", lbl_scale: "Масштаб интерфейса",
          lbl_themes: "Темы оформления (13 тем STORM PRISM)", lbl_accents: "Акцентный цвет (13 акцентов WCAG AA)",
          lbl_structures: "Структура навигации (5 вариантов)", lbl_packs: "Набор иконок STORM MONOLITH (5 пакетов)",
          lbl_views: "Режим отображения (4 вида)", lbl_icon_only: "Компактная панель (только иконки)",
          lbl_reduced_motion: "Уменьшить анимации", lbl_glass: "Матовое стекло (backdrop-filter)", lbl_dots: "Оптическая сетка 22px",
          btn_export: "Экспорт профиля", btn_reset: "Сбросить (STORM MIDNIGHT)",
          cmd_title: "Быстрый поиск и команды", hk_title: "Горячие клавиши",
          th_method: "Способ", th_data: "Сохранение данных", th_steps: "Файлы и действия", th_key: "Клавиша", th_action: "Действие",
          ctx_header: "Быстрые действия", ctx_copy: "Копировать текст", ctx_search: "Поиск и команды",
          ctx_hotkeys: "Горячие клавиши", ctx_theme: "Переключить день/ночь", ctx_appearance: "Оформление", ctx_reset: "Сбросить макет"
        },
        en: {
          topbar_title: "STORM UGOOS AM9 PRO - Guide", nav_collapse: "Collapse panel",
          tab_overview: "Overview & OS", tab_flash: "Flashing & OTA", tab_network: "Network & Zapret 2",
          tab_rma: "RMA & About", tab_appearance: "Appearance", st_soc: "Platform", st_os: "System",
          st_profile: "Profile", st_activity: "Pulse", btn_search: "Search", btn_customize: "Customize UI",
          hero_title: "STORM UGOOS AM9 PRO",
          hero_desc: "Custom Android 14 firmware for Ugoos AM9 Pro featuring 13 themes, 13 accents, 16 languages + RTL, Virtual A/B OTA, Zapret 2 (nfqws2 + Lua), built-in Telegram WS proxy, and clean media ecosystem.",
          sec_subsystems: "Core Firmware Subsystems", sec_flash: "Flashing & Update Methods",
          sec_network: "Network: Zapret 2 (nfqws2 + Lua), VPN & Telegram WS Proxy", sec_rma: "Hardware Security Boundary & RMA",
          sec_about: "About System", sec_appearance: "STORM PRISM (5.0.0) Appearance",
          lbl_lang: "Interface language (16 languages + RTL)", lbl_font: "Ecosystem font (11 fonts)",
          lbl_blur: "Glass blur", lbl_scale: "Interface scale",
          lbl_themes: "Themes (13 STORM PRISM themes)", lbl_accents: "Accent color (13 WCAG AA accents)",
          lbl_structures: "Navigation structure (5 layouts)", lbl_packs: "STORM MONOLITH Icon Pack (5 sets)",
          lbl_views: "Display mode (4 views)", lbl_icon_only: "Compact sidebar (icons only)",
          lbl_reduced_motion: "Reduce motion", lbl_glass: "Frosted glass (backdrop-filter)", lbl_dots: "Optical 22px dot grid",
          btn_export: "Export profile", btn_reset: "Reset (STORM MIDNIGHT)",
          cmd_title: "Quick Search & Commands", hk_title: "Hotkeys",
          th_method: "Method", th_data: "Data retention", th_steps: "Files & steps", th_key: "Key", th_action: "Action",
          ctx_header: "Quick Actions", ctx_copy: "Copy text", ctx_search: "Search & Commands",
          ctx_hotkeys: "Keyboard shortcuts", ctx_theme: "Toggle Day/Night", ctx_appearance: "Appearance", ctx_reset: "Reset layout"
        }
      };
      var EXTRA_I18N = {
        de: { tab_overview: "Ubersicht", tab_flash: "Flashen & OTA", tab_network: "Netz & Zapret 2", tab_rma: "RMA & Info", tab_appearance: "Darstellung", btn_search: "Suche", btn_customize: "Oberflache anpassen", ctx_copy: "Text kopieren", ctx_hotkeys: "Tastenkurzel", ctx_theme: "Tag/Nacht wechseln" },
        es: { tab_overview: "Resumen", tab_flash: "Flasheo y OTA", tab_network: "Red y Zapret 2", tab_rma: "RMA e Info", tab_appearance: "Apariencia", btn_search: "Buscar", btn_customize: "Personalizar UI", ctx_copy: "Copiar texto", ctx_hotkeys: "Atajos de teclado", ctx_theme: "Cambiar Dia/Noche" },
        fr: { tab_overview: "Apercu", tab_flash: "Flash & OTA", tab_network: "Reseau & Zapret 2", tab_rma: "RMA & Infos", tab_appearance: "Apparence", btn_search: "Recherche", btn_customize: "Personnaliser", ctx_copy: "Copier le texte", ctx_hotkeys: "Raccourcis clavier", ctx_theme: "Basculer Jour/Nuit" },
        it: { tab_overview: "Panoramica", tab_flash: "Flash e OTA", tab_network: "Rete e Zapret 2", tab_rma: "RMA e Info", tab_appearance: "Aspetto", btn_search: "Cerca", btn_customize: "Personalizza UI", ctx_copy: "Copia testo", ctx_hotkeys: "Scorciatoie", ctx_theme: "Cambia Giorno/Notte" },
        "pt-BR": { tab_overview: "Visao geral", tab_flash: "Flash e OTA", tab_network: "Rede e Zapret 2", tab_rma: "RMA e Sobre", tab_appearance: "Aparencia", btn_search: "Buscar", btn_customize: "Personalizar UI", ctx_copy: "Copiar texto", ctx_hotkeys: "Atalhos", ctx_theme: "Alternar Dia/Noite" },
        vi: { tab_overview: "Tong quan", tab_flash: "Nap & OTA", tab_network: "Mang & Zapret 2", tab_rma: "RMA & Thong tin", tab_appearance: "Giao dien", btn_search: "Tim kiem", btn_customize: "Tuy chinh", ctx_copy: "Sao chep", ctx_hotkeys: "Phim tat", ctx_theme: "Chuyen Ngay/Dem" },
        be: { tab_overview: "Агляд і сістэма", tab_flash: "Прашыўка і OTA", tab_network: "Сетка і Zapret 2", tab_rma: "RMA і аб сістэме", tab_appearance: "Афармленне", btn_search: "Пошук", btn_customize: "Наладзіць інтэрфейс", ctx_copy: "Капіраваць тэкст", ctx_hotkeys: "Гарачыя клавішы", ctx_theme: "Пераключыць дзень/ноч" },
        uk: { tab_overview: "Огляд і система", tab_flash: "Прошивка та OTA", tab_network: "Мережа і Zapret 2", tab_rma: "RMA і про систему", tab_appearance: "Оформлення", btn_search: "Пошук", btn_customize: "Налаштувати інтерфейс", ctx_copy: "Копіювати текст", ctx_hotkeys: "Гарячі клавіші", ctx_theme: "Перемкнути день/ніч" },
        ur: { tab_overview: "جائزہ", tab_flash: "فلیش اور OTA", tab_network: "نیٹ ورک اور Zapret 2", tab_rma: "RMA اور معلومات", tab_appearance: "ظاہری شکل", btn_search: "تلاش", btn_customize: "انٹرفیس ترتیب دیں", ctx_copy: "متن کاپی کریں", ctx_hotkeys: "شارٹ کٹس", ctx_theme: "دن/رات تبدیل کریں" },
        ar: { tab_overview: "نظرة عامة", tab_flash: "التثبيت و OTA", tab_network: "الشبكة و Zapret 2", tab_rma: "RMA ومعلومات", tab_appearance: "المظهر", btn_search: "بحث", btn_customize: "تخصيص الواجهة", ctx_copy: "نسخ النص", ctx_hotkeys: "اختصارات لوحة المفاتيح", ctx_theme: "تبديل النهار/الليل" },
        hi: { tab_overview: "अवलोकन", tab_flash: "फ्लैश और OTA", tab_network: "नेटवर्क और Zapret 2", tab_rma: "RMA और जानकारी", tab_appearance: "रूप-रंग", btn_search: "खोजें", btn_customize: "इंटरफेस अनुकूलित करें", ctx_copy: "पाठ कॉपी करें", ctx_hotkeys: "शॉर्टकट", ctx_theme: "दिन/रात बदलें" },
        bn: { tab_overview: "সারসংক্ষেপ", tab_flash: "ফ্ল্যাশ ও OTA", tab_network: "নেটওয়ার্ক ও Zapret 2", tab_rma: "RMA ও তথ্য", tab_appearance: "চেহারা", btn_search: "অনুসন্ধান", btn_customize: "ইন্টারফেস সাজান", ctx_copy: "পাঠ্য কপি", ctx_hotkeys: "শর্টকাট", ctx_theme: "দিন/রাত পরিবর্তন" },
        ja: { tab_overview: "概要とシステム", tab_flash: "フラッシュとOTA", tab_network: "ネットワークとZapret 2", tab_rma: "RMAと情報", tab_appearance: "外観", btn_search: "検索", btn_customize: "UI設定", ctx_copy: "テキストをコピー", ctx_hotkeys: "ショートカット", ctx_theme: "昼/夜切替" },
        zh: { tab_overview: "概览与系统", tab_flash: "刷机与OTA", tab_network: "网络与Zapret 2", tab_rma: "RMA与关于", tab_appearance: "外观设置", btn_search: "搜索", btn_customize: "自定义界面", ctx_copy: "复制文本", ctx_hotkeys: "快捷键", ctx_theme: "切换日夜主题" }
      };
      Object.keys(EXTRA_I18N).forEach(function (k) {
        I18N[k] = Object.assign({}, I18N.en, EXTRA_I18N[k]);
      });

      var STORAGE_KEY = "storm_am9pro_prism_v5";
      var HEX_RE = /^#[0-9a-fA-F]{6}$/;
      var state = {
        schema: "storm.ecosystem.profile/5",
        design_system_version: "5.0.0",
        preset: "STORM PRISM",
        theme: "midnight",
        accent: "#8b5cf6",
        accent_top: "#7c3aed",
        accent_bot: "#6d28d9",
        structure: "s1",
        icon_pack: "studio_3d",
        view_mode: "flagship",
        font: "Century Gothic",
        language: "auto",
        icon_only_nav: false,
        sidebar_collapsed: false,
        sidebar_width: 252,
        reduced_motion: false,
        glass_enabled: true,
        dots_enabled: true,
        glass_blur: 18,
        ui_scale: 100,
        appearance_rev: 1,
        change_source: "user_appearance"
      };
      var themeUndoStack = [];
      var themeRedoStack = [];

      /* Hardened allowlisted localStorage hydrate (prevents prototype pollution & CSS injection) */
      try {
        var raw = localStorage.getItem(STORAGE_KEY);
        if (raw) {
          var s = JSON.parse(raw);
          if (s && typeof s === "object" && !Array.isArray(s)) {
            if (THEME_CLASS[s.theme]) state.theme = s.theme;
            if (HEX_RE.test(String(s.accent || ""))) state.accent = s.accent;
            if (HEX_RE.test(String(s.accent_top || ""))) state.accent_top = s.accent_top;
            if (HEX_RE.test(String(s.accent_bot || ""))) state.accent_bot = s.accent_bot;
            if (ALLOWED_STRUCTURES[s.structure]) state.structure = s.structure;
            if (ALLOWED_PACKS[s.icon_pack]) state.icon_pack = s.icon_pack;
            if (ALLOWED_VIEWS[s.view_mode]) state.view_mode = s.view_mode;
            if (ALLOWED_FONTS.indexOf(s.font) >= 0) state.font = s.font;
            if (ALLOWED_LANGS[s.language]) state.language = s.language;
            if (typeof s.icon_only_nav === "boolean") state.icon_only_nav = s.icon_only_nav;
            if (typeof s.sidebar_collapsed === "boolean") state.sidebar_collapsed = s.sidebar_collapsed;
            if (typeof s.sidebar_width === "number") state.sidebar_width = Math.max(224, Math.min(420, Math.round(s.sidebar_width)));
            if (typeof s.reduced_motion === "boolean") state.reduced_motion = s.reduced_motion;
            if (typeof s.glass_enabled === "boolean") state.glass_enabled = s.glass_enabled;
            if (typeof s.dots_enabled === "boolean") state.dots_enabled = s.dots_enabled;
            if (typeof s.glass_blur === "number") state.glass_blur = Math.max(0, Math.min(32, Math.round(s.glass_blur)));
            if (typeof s.ui_scale === "number") state.ui_scale = Math.max(85, Math.min(125, Math.round(s.ui_scale)));
            if (typeof s.appearance_rev === "number" && s.appearance_rev >= 1) state.appearance_rev = Math.floor(s.appearance_rev);
          }
        }
      } catch (err) {
        if (window.console) console.warn("Failed to hydrate state", err);
      }

      var sidebarEl = document.getElementById("guideSidebar");
      var drawerBackdrop = document.getElementById("drawerBackdrop");
      var chkIconOnly = document.getElementById("chkIconOnly");
      var chkReducedMotion = document.getElementById("chkReducedMotion");
      var chkGlass = document.getElementById("chkGlass");
      var chkDots = document.getElementById("chkDots");
      var rngBlur = document.getElementById("rngBlur");
      var rngScale = document.getElementById("rngScale");
      var ctxMenu = document.getElementById("stormCtxMenu");
      var modalStack = [];
      var preFsState = null;

      function currentDict() {
        var r = state.language === "auto" ? (navigator.language || "ru").slice(0, 2).toLowerCase() : state.language;
        if (I18N[r]) return I18N[r];
        return (r === "ru" || r === "uk" || r === "be") ? I18N.ru : I18N.en;
      }

      function saveState(userAppearance) {
        if (userAppearance) {
          state.appearance_rev = (state.appearance_rev || 0) + 1;
          state.change_source = "user_appearance";
        }
        try {
          localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
        } catch (err) {
          if (window.console) console.warn("Failed to persist state", err);
        }
      }

      function hexToRgb(hex) {
        var h = String(hex || "#8b5cf6").replace("#", "");
        return parseInt(h.slice(0, 2), 16) + ", " + parseInt(h.slice(2, 4), 16) + ", " + parseInt(h.slice(4, 6), 16);
      }

      function syncBodyClasses() {
        var cls = THEME_CLASS[state.theme] || "theme-midnight";
        var parts = [cls];
        if (!state.glass_enabled) parts.push("st-no-glass");
        if (!state.dots_enabled) parts.push("st-no-dots");
        document.body.className = parts.join(" ");
        document.body.setAttribute("data-theme", state.theme);
        document.body.setAttribute("data-structure", state.structure);
        document.body.setAttribute("data-icon-pack", state.icon_pack);
        document.body.setAttribute("data-view", state.view_mode);
      }

      function syncRangeFill(el, labelId, suffix) {
        if (!el) return;
        var mn = parseFloat(el.min || "0");
        var mx = parseFloat(el.max || "100");
        var val = parseFloat(el.value || "0");
        var pct = mx > mn ? ((val - mn) / (mx - mn)) * 100 : 0;
        el.style.setProperty("--st-pct", pct.toFixed(1) + "%");
        var lbl = document.getElementById(labelId);
        if (lbl) lbl.textContent = val + suffix;
      }

      function updateStatus() {
        var el = document.getElementById("statusProfile");
        if (el) el.textContent = state.theme.toUpperCase() + " / " + state.accent;
      }

      function applyTheme(tkey, persist, skipUndo) {
        if (!THEME_CLASS[tkey]) tkey = "midnight";
        if (!skipUndo && tkey !== state.theme) {
          themeUndoStack.push(state.theme);
          themeRedoStack = [];
        }
        state.theme = tkey;
        syncBodyClasses();
        var isLight = !!LIGHT_THEMES[tkey];
        var mcs = document.getElementById("metaColorScheme");
        var mtc = document.getElementById("metaThemeColor");
        if (mcs) mcs.setAttribute("content", isLight ? "only light" : "only dark");
        if (mtc) mtc.setAttribute("content", THEME_BG[tkey] || "#f8fafd");
        document.querySelectorAll("[data-pick-theme]").forEach(function (b) {
          var on = b.getAttribute("data-pick-theme") === tkey;
          b.classList.toggle("selected", on);
          b.setAttribute("aria-pressed", on ? "true" : "false");
        });
        updateStatus();
        if (persist) saveState(true);
      }

      function applyAccent(hex, top, bot, persist) {
        if (!HEX_RE.test(String(hex || ""))) return;
        state.accent = hex;
        state.accent_top = HEX_RE.test(String(top || "")) ? top : "#7c3aed";
        state.accent_bot = HEX_RE.test(String(bot || "")) ? bot : "#6d28d9";
        document.documentElement.style.setProperty("--accent", hex);
        document.documentElement.style.setProperty("--t-accent", hex);
        document.documentElement.style.setProperty("--accent-rgb", hexToRgb(hex));
        document.documentElement.style.setProperty("--s-btn-top", state.accent_top);
        document.documentElement.style.setProperty("--s-btn-bot", state.accent_bot);
        document.querySelectorAll("[data-pick-accent]").forEach(function (b) {
          var on = b.getAttribute("data-pick-accent") === hex;
          b.classList.toggle("selected", on);
          b.setAttribute("aria-pressed", on ? "true" : "false");
        });
        updateStatus();
        if (persist) saveState(true);
      }

      function applyStructure(sid, persist) {
        if (!ALLOWED_STRUCTURES[sid]) sid = "s1";
        state.structure = sid;
        syncBodyClasses();
        document.querySelectorAll("[data-pick-structure]").forEach(function (b) {
          var on = b.getAttribute("data-pick-structure") === sid;
          b.classList.toggle("selected", on);
          b.setAttribute("aria-pressed", on ? "true" : "false");
        });
        if (persist) saveState(true);
      }

      function applyIconPack(pid, persist) {
        if (!ALLOWED_PACKS[pid]) pid = "studio_3d";
        state.icon_pack = pid;
        syncBodyClasses();
        document.querySelectorAll("[data-pick-pack]").forEach(function (b) {
          var on = b.getAttribute("data-pick-pack") === pid;
          b.classList.toggle("selected", on);
          b.setAttribute("aria-pressed", on ? "true" : "false");
        });
        renderUiIcons(pid);
        if (persist) saveState(true);
      }

      function applyView(vid, persist) {
        if (!ALLOWED_VIEWS[vid]) vid = "flagship";
        state.view_mode = vid;
        syncBodyClasses();
        document.querySelectorAll("[data-pick-view]").forEach(function (b) {
          var on = b.getAttribute("data-pick-view") === vid;
          b.classList.toggle("selected", on);
          b.setAttribute("aria-pressed", on ? "true" : "false");
        });
        if (persist) saveState(true);
      }

      function applyFont(fontName, persist) {
        if (ALLOWED_FONTS.indexOf(fontName) < 0) fontName = "Century Gothic";
        state.font = fontName;
        document.documentElement.style.setProperty("--font-family", '"' + fontName + '", "Segoe UI", system-ui, sans-serif');
        var sel = document.getElementById("setFont");
        if (sel) sel.value = fontName;
        if (persist) saveState(true);
      }

      function applyLang(code, persist) {
        if (!ALLOWED_LANGS[code]) code = "auto";
        state.language = code;
        var resolved = code === "auto" ? (navigator.language || "ru").slice(0, 2).toLowerCase() : code;
        document.documentElement.lang = resolved;
        document.documentElement.dir = RTL_LANGS[resolved] ? "rtl" : "ltr";
        var dict = currentDict();
        document.querySelectorAll("[data-i18n]").forEach(function (el) {
          var k = el.getAttribute("data-i18n");
          if (dict[k]) el.textContent = dict[k];
        });
        var sel = document.getElementById("setLang");
        if (sel) sel.value = code;
        if (persist) saveState(true);
      }

      function applySidebarState(collapsed, persist) {
        state.sidebar_collapsed = !!collapsed;
        if (!collapsed) state.icon_only_nav = false;
        sidebarEl.classList.toggle("collapsed", state.sidebar_collapsed);
        document.body.setAttribute("data-icon-only", state.icon_only_nav ? "1" : "0");
        if (chkIconOnly) chkIconOnly.checked = !!state.icon_only_nav;
        var w = Math.max(224, Math.min(420, state.sidebar_width || 252));
        document.documentElement.style.setProperty("--sb-w", w + "px");
        if (window.StormUniformIconGrid) window.StormUniformIconGrid.sync(document.getElementById("featureTileGrid"));
        if (persist) saveState(false);
      }

      function applyBlur(px, persist) {
        state.glass_blur = Math.max(0, Math.min(32, parseInt(px, 10) || 0));
        if (rngBlur) rngBlur.value = String(state.glass_blur);
        document.documentElement.style.setProperty("--st-glass-blur", state.glass_blur + "px");
        syncRangeFill(rngBlur, "valBlur", "px");
        if (persist) saveState(true);
      }

      function applyScale(pct, persist) {
        state.ui_scale = Math.max(85, Math.min(125, parseInt(pct, 10) || 100));
        if (rngScale) rngScale.value = String(state.ui_scale);
        document.documentElement.style.fontSize = state.ui_scale === 100 ? "" : (state.ui_scale + "%");
        syncRangeFill(rngScale, "valScale", "%");
        if (persist) saveState(true);
      }

      function switchTab(tabKey) {
        document.querySelectorAll(".nav-item[data-tab]").forEach(function (b) {
          var on = b.getAttribute("data-tab") === tabKey;
          b.classList.toggle("active", on);
          b.setAttribute("aria-selected", on ? "true" : "false");
        });
        document.querySelectorAll(".tab-panel").forEach(function (p) {
          p.classList.toggle("active", p.id === "panel-" + tabKey);
        });
        closeMobileDrawer();
        renderUiIcons(state.icon_pack);
        if (typeof renderPrismShowcase === "function") renderPrismShowcase(state.icon_pack);
        if (tabKey === "overview" && window.StormUniformIconGrid) {
          window.StormUniformIconGrid.sync(document.getElementById("featureTileGrid"));
        }
      }

      function openMobileDrawer() { sidebarEl.classList.add("mobile-open"); drawerBackdrop.classList.add("open"); }
      function closeMobileDrawer() { sidebarEl.classList.remove("mobile-open"); drawerBackdrop.classList.remove("open"); }

      function openModal(id) {
        var el = document.getElementById(id);
        if (!el) return;
        closeCtxMenu();
        el.classList.add("open");
        modalStack = modalStack.filter(function (x) { return x !== id; });
        modalStack.push(id);
        if (window.StormModalStack && window.StormModalStack.push) {
          window.StormModalStack.push(id, function () { closeModal(id); return true; });
        }
        if (id === "cmdModal") {
          var inp = document.getElementById("cmdInput");
          if (inp) { inp.value = ""; renderCmdResults(""); setTimeout(function () { inp.focus(); }, 10); }
        }
      }
      function closeModal(id) {
        var el = document.getElementById(id);
        if (el) el.classList.remove("open");
        modalStack = modalStack.filter(function (x) { return x !== id; });
        if (window.StormModalStack && window.StormModalStack.remove) {
          window.StormModalStack.remove(id);
        }
      }

      var CMD_LIST = [
        { title: "Обзор и подсистемы", action: function () { switchTab("overview"); } },
        { title: "Прошивка и Virtual A/B OTA (14/14)", action: function () { switchTab("flash"); } },
        { title: "Сеть, Zapret 2 и Telegram WS прокси", action: function () { switchTab("network"); } },
        { title: "RMA, диагностика и О системе", action: function () { switchTab("rma"); } },
        { title: "Оформление и темы", action: function () { switchTab("appearance"); } },
        { title: "Тема: STORM DAY", action: function () { applyTheme("day", true); } },
        { title: "Тема: STORM NIGHT", action: function () { applyTheme("night", true); } },
        { title: "Тема: STORM MIDNIGHT", action: function () { applyTheme("midnight", true); } },
        { title: "Тема: STORM CYBERPUNK 2077", action: function () { applyTheme("cyberpunk_2077", true); } },
        { title: "Тема: STORM WARHAMMER 40K", action: function () { applyTheme("warhammer_40k", true); } },
        { title: "Экспорт ecosystem_profile.json", action: function () { exportProfile(); } }
      ];

      function renderCmdResults(q) {
        var box = document.getElementById("cmdResults");
        if (!box) return;
        var ql = (q || "").trim().toLowerCase();
        var items = CMD_LIST.filter(function (c) { return !ql || c.title.toLowerCase().indexOf(ql) >= 0; });
        box.replaceChildren();
        items.forEach(function (c) {
          var btn = document.createElement("button");
          btn.type = "button";
          btn.className = "cmd-item";
          btn.textContent = c.title;
          btn.addEventListener("click", function () { closeModal("cmdModal"); c.action(); });
          box.appendChild(btn);
        });
      }

      function exportProfile() {
        var payload = {
          schema: "storm.ecosystem.profile/5",
          design_system_version: "5.0.0",
          preset: "STORM PRISM",
          theme: state.theme, accent: state.accent, structure: state.structure,
          icon_pack: state.icon_pack, view_mode: state.view_mode, font: state.font,
          language: state.language, glass_blur: state.glass_blur, ui_scale: state.ui_scale,
          appearance_rev: state.appearance_rev, change_source: "user_appearance"
        };
        var blob = new Blob([JSON.stringify(payload, null, 2)], { type: "application/json" });
        var url = URL.createObjectURL(blob);
        var a = document.createElement("a");
        a.href = url;
        a.download = "ecosystem_profile.json";
        a.click();
        setTimeout(function () { URL.revokeObjectURL(url); }, 1000);
      }

      function resetAllAppearance() {
        applyTheme("midnight", true);
        applyAccent("#8b5cf6", "#7c3aed", "#6d28d9", true);
        applyStructure("s1", true);
        applyIconPack("studio_3d", true);
        applyView("flagship", true);
        applyFont("Century Gothic", true);
        applyBlur(18, true);
        applyScale(100, true);
        state.glass_enabled = true;
        state.dots_enabled = true;
        if (chkGlass) chkGlass.checked = true;
        if (chkDots) chkDots.checked = true;
        syncBodyClasses();
        applySidebarState(false, true);
      }

      function toggleFullscreen() {
        if (!document.fullscreenElement) {
          preFsState = { w: window.innerWidth, h: window.innerHeight, scrollY: window.scrollY };
          if (document.documentElement.requestFullscreen) {
            document.documentElement.requestFullscreen().catch(function (err) {
              if (window.console) console.warn("Fullscreen denied", err);
            });
          }
        } else if (document.exitFullscreen) {
          document.exitFullscreen().then(function () {
            if (preFsState) window.scrollTo(0, preFsState.scrollY || 0);
            preFsState = null;
          }).catch(function (err) {
            if (window.console) console.warn("Exit fullscreen error", err);
          });
        }
      }

      function isTypingTarget(el) {
        if (!el) return false;
        var tag = (el.tagName || "").toUpperCase();
        return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || el.isContentEditable;
      }

      /* Law 82 (DEF-034) Universal 13-Theme Context Menu */
      function closeCtxMenu() {
        if (ctxMenu) ctxMenu.hidden = true;
      }
      function openCtxMenu(x, y, target) {
        if (!ctxMenu) return;
        var dict = currentDict();
        var selText = "";
        try { selText = (window.getSelection() || "").toString().trim(); } catch (err) { selText = ""; }
        var rowText = "";
        if (!selText && target && target.closest) {
          var row = target.closest("tr, .hv-icon-tile, .info-card, .kpi-card");
          if (row) rowText = (row.textContent || "").trim().slice(0, 220);
        }
        var items = [
          { lbl: dict.ctx_search || "Search", kbd: "Ctrl+K", fn: function () { openModal("cmdModal"); } },
          { lbl: dict.ctx_appearance || "Appearance", kbd: "Ctrl+,", fn: function () { switchTab("appearance"); } },
          { lbl: dict.ctx_theme || "Toggle Day/Night", kbd: "", fn: function () { applyTheme(LIGHT_THEMES[state.theme] ? "night" : "day", true); } },
          { sep: true },
          {
            lbl: dict.ctx_copy || "Copy text", kbd: "Ctrl+C", disabled: !(selText || rowText),
            fn: function () {
              var txt = selText || rowText;
              if (txt && navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(txt).catch(function (err) {
                  if (window.console) console.warn("Clipboard write failed", err);
                });
              }
            }
          },
          { lbl: dict.ctx_hotkeys || "Hotkeys", kbd: "F1", fn: function () { openModal("hotkeyModal"); } },
          { sep: true },
          { lbl: dict.ctx_reset || "Reset layout", kbd: "", danger: true, fn: resetAllAppearance }
        ];
        ctxMenu.replaceChildren();
        var hdr = document.createElement("div");
        hdr.className = "storm-ctx-header";
        hdr.textContent = dict.ctx_header || "Quick Actions";
        ctxMenu.appendChild(hdr);
        items.forEach(function (it) {
          if (it.sep) {
            var sep = document.createElement("div");
            sep.className = "storm-ctx-sep";
            ctxMenu.appendChild(sep);
            return;
          }
          var btn = document.createElement("button");
          btn.type = "button";
          btn.className = "storm-ctx-item" + (it.danger ? " is-danger" : "");
          btn.setAttribute("role", "menuitem");
          if (it.disabled) btn.disabled = true;
          var lbl = document.createElement("span");
          lbl.className = "storm-ctx-lbl";
          lbl.textContent = it.lbl;
          btn.appendChild(lbl);
          if (it.kbd) {
            var kb = document.createElement("span");
            kb.className = "storm-ctx-kbd";
            kb.textContent = it.kbd;
            btn.appendChild(kb);
          }
          btn.addEventListener("click", function () {
            closeCtxMenu();
            it.fn();
          });
          ctxMenu.appendChild(btn);
        });
        ctxMenu.hidden = false;
        var mw = ctxMenu.offsetWidth || 228;
        var mh = ctxMenu.offsetHeight || 220;
        var lx = Math.max(8, Math.min(window.innerWidth - mw - 8, x));
        var ly = Math.max(8, Math.min(window.innerHeight - mh - 8, y));
        ctxMenu.style.left = lx + "px";
        ctxMenu.style.top = ly + "px";
      }

      document.addEventListener("contextmenu", function (e) {
        e.preventDefault();
        openCtxMenu(e.clientX, e.clientY, e.target);
      });
      document.addEventListener("click", function (e) {
        if (ctxMenu && !ctxMenu.hidden && !ctxMenu.contains(e.target)) closeCtxMenu();
      });

      /* Wire UI events */
      document.getElementById("btnToggleSidebar").addEventListener("click", function () {
        applySidebarState(!(sidebarEl.classList.contains("collapsed") || state.icon_only_nav), true);
      });
      document.getElementById("btnMobileMenu").addEventListener("click", openMobileDrawer);
      drawerBackdrop.addEventListener("click", closeMobileDrawer);
      document.getElementById("btnOpenCmd").addEventListener("click", function () { openModal("cmdModal"); });
      document.getElementById("btnOpenHotkeys").addEventListener("click", function () { openModal("hotkeyModal"); });
      document.getElementById("btnFullscreen").addEventListener("click", toggleFullscreen);
      document.getElementById("btnJumpAppearance").addEventListener("click", function () { switchTab("appearance"); });
      document.getElementById("btnExportProfile").addEventListener("click", exportProfile);
      document.getElementById("btnResetAppearance").addEventListener("click", resetAllAppearance);
      document.getElementById("cmdInput").addEventListener("input", function (e) { renderCmdResults(e.target.value); });
      document.querySelectorAll("[data-close-modal]").forEach(function (b) {
        b.addEventListener("click", function () { closeModal(b.getAttribute("data-close-modal")); });
      });
      document.querySelectorAll(".modal-backdrop").forEach(function (bg) {
        bg.addEventListener("click", function (e) { if (e.target === bg) closeModal(bg.id); });
      });
      document.querySelectorAll(".nav-item[data-tab]").forEach(function (b) {
        b.addEventListener("click", function () { switchTab(b.getAttribute("data-tab")); });
      });
      document.querySelectorAll("[data-pick-theme]").forEach(function (b) {
        b.addEventListener("click", function () { applyTheme(b.getAttribute("data-pick-theme"), true); });
      });
      document.querySelectorAll("[data-pick-accent]").forEach(function (b) {
        b.addEventListener("click", function () {
          applyAccent(b.getAttribute("data-pick-accent"), b.getAttribute("data-top"), b.getAttribute("data-bot"), true);
        });
      });
      document.querySelectorAll("[data-pick-structure]").forEach(function (b) {
        b.addEventListener("click", function () { applyStructure(b.getAttribute("data-pick-structure"), true); });
      });
      document.querySelectorAll("[data-pick-pack]").forEach(function (b) {
        b.addEventListener("click", function () { applyIconPack(b.getAttribute("data-pick-pack"), true); });
      });
      document.querySelectorAll("[data-pick-view]").forEach(function (b) {
        b.addEventListener("click", function () { applyView(b.getAttribute("data-pick-view"), true); });
      });
      document.getElementById("setFont").addEventListener("change", function (e) { applyFont(e.target.value, true); });
      document.getElementById("setLang").addEventListener("change", function (e) { applyLang(e.target.value, true); if (typeof syncLangFlagButton === "function") syncLangFlagButton(e.target.value); });
      chkIconOnly.addEventListener("change", function (e) { state.icon_only_nav = !!e.target.checked; applySidebarState(state.icon_only_nav, true); });
      function applyReducedMotion(on, persist) {
        state.reduced_motion = !!on;
        document.documentElement.setAttribute("data-reduced-motion", state.reduced_motion ? "1" : "0");
        document.documentElement.style.scrollBehavior = state.reduced_motion ? "auto" : "";
        if (window.STORM_PRISM && window.STORM_PRISM.Motion && window.STORM_PRISM.Motion.setReduced) {
          try { window.STORM_PRISM.Motion.setReduced(state.reduced_motion); } catch (err) { void err; }
        }
        if (chkReducedMotion) chkReducedMotion.checked = state.reduced_motion;
        if (persist) saveState(true);
      }
      chkReducedMotion.addEventListener("change", function (e) { applyReducedMotion(e.target.checked, true); });
      chkGlass.addEventListener("change", function (e) { state.glass_enabled = !!e.target.checked; syncBodyClasses(); saveState(true); });
      chkDots.addEventListener("change", function (e) { state.dots_enabled = !!e.target.checked; syncBodyClasses(); saveState(true); });
      rngBlur.addEventListener("input", function (e) { applyBlur(e.target.value, true); });
      rngScale.addEventListener("input", function (e) { applyScale(e.target.value, true); });

      /* Sidebar drag resizer */
      var resizer = document.getElementById("sbResizer");
      if (resizer) {
        var dragging = false;
        resizer.addEventListener("mousedown", function (e) { dragging = true; resizer.classList.add("dragging"); sidebarEl.classList.add("dragging"); e.preventDefault(); });
        window.addEventListener("mousemove", function (e) {
          if (!dragging) return;
          var isRtl = document.documentElement.dir === "rtl";
          var raw = isRtl ? (window.innerWidth - e.clientX) : e.clientX;
          state.sidebar_width = Math.max(224, Math.min(420, Math.round(raw)));
          document.documentElement.style.setProperty("--sb-w", state.sidebar_width + "px");
        });
        window.addEventListener("mouseup", function () { if (dragging) { dragging = false; resizer.classList.remove("dragging"); sidebarEl.classList.remove("dragging"); saveState(false); } });
        resizer.addEventListener("dblclick", function () { state.sidebar_width = 252; document.documentElement.style.setProperty("--sb-w", "252px"); saveState(false); });
      }

      /* Law 77 Full Keyboard Hotkeys (RU/EN e.code + isTypingTarget guard + LIFO Esc) */
      var TABS_ORDER = ["overview", "flash", "network", "rma", "appearance"];
      var STRUCT_ORDER = ["s1", "s2", "s3", "s4", "s5"];
      document.addEventListener("keydown", function (e) {
        if (e.code === "Escape") {
          if (ctxMenu && !ctxMenu.hidden) { closeCtxMenu(); e.preventDefault(); }
          else if (modalStack.length) { closeModal(modalStack[modalStack.length - 1]); e.preventDefault(); }
          else if (sidebarEl.classList.contains("mobile-open")) { closeMobileDrawer(); e.preventDefault(); }
          else if (document.fullscreenElement && document.exitFullscreen) { toggleFullscreen(); e.preventDefault(); }
          return;
        }
        if (ctxMenu && !ctxMenu.hidden && (e.code === "ArrowDown" || e.code === "ArrowUp")) {
          var btns = Array.prototype.slice.call(ctxMenu.querySelectorAll(".storm-ctx-item:not(:disabled)"));
          if (btns.length) {
            e.preventDefault();
            var idx = btns.indexOf(document.activeElement);
            var next = e.code === "ArrowDown" ? (idx + 1) % btns.length : (idx - 1 + btns.length) % btns.length;
            btns[next].focus();
          }
          return;
        }
        if (e.code === "F11") { e.preventDefault(); toggleFullscreen(); return; }
        var typing = isTypingTarget(document.activeElement);
        if (e.code === "F1" && !typing) { e.preventDefault(); openModal("hotkeyModal"); return; }
        if (e.code === "F5" && !typing) { e.preventDefault(); applyLang(state.language, false); updateStatus(); return; }
        var ctrl = e.ctrlKey || e.metaKey;
        if (ctrl && (e.code === "KeyK" || e.code === "KeyF")) { e.preventDefault(); openModal("cmdModal"); return; }
        if (ctrl && e.code === "KeyB" && !typing) { e.preventDefault(); applySidebarState(!(sidebarEl.classList.contains("collapsed") || state.icon_only_nav), true); return; }
        if (ctrl && e.code === "KeyS") { e.preventDefault(); exportProfile(); return; }
        if (ctrl && e.code === "KeyR") { e.preventDefault(); applyLang(state.language, false); updateStatus(); return; }
        if (ctrl && e.code === "KeyZ" && !typing && themeUndoStack.length) {
          e.preventDefault();
          var prevT = themeUndoStack.pop();
          themeRedoStack.push(state.theme);
          applyTheme(prevT, true, true);
          return;
        }
        if (ctrl && e.code === "KeyY" && !typing && themeRedoStack.length) {
          e.preventDefault();
          var nextT = themeRedoStack.pop();
          themeUndoStack.push(state.theme);
          applyTheme(nextT, true, true);
          return;
        }
        if (ctrl && e.code === "Comma") { e.preventDefault(); switchTab("appearance"); return; }
        if (ctrl && (e.code === "Equal" || e.code === "NumpadAdd")) { e.preventDefault(); applyScale(state.ui_scale + 5, true); return; }
        if (ctrl && (e.code === "Minus" || e.code === "NumpadSubtract")) { e.preventDefault(); applyScale(state.ui_scale - 5, true); return; }
        if (ctrl && (e.code === "Digit0" || e.code === "Numpad0")) { e.preventDefault(); applyScale(100, true); return; }
        if (ctrl && !typing && /^Digit[1-5]$/.test(e.code)) { e.preventDefault(); switchTab(TABS_ORDER[parseInt(e.code.slice(5), 10) - 1]); return; }
        if (e.altKey && !typing && /^Digit[1-5]$/.test(e.code)) { e.preventDefault(); applyStructure(STRUCT_ORDER[parseInt(e.code.slice(5), 10) - 1], true); return; }
        if (!typing && e.key === "?") { e.preventDefault(); openModal("hotkeyModal"); }
      });

      /* Initial hydrate */
      applyTheme(state.theme, false, true);
      applyAccent(state.accent, state.accent_top, state.accent_bot, false);
      applyStructure(state.structure, false);
      applyIconPack(state.icon_pack, false);
      applyView(state.view_mode, false);
      applyFont(state.font, false);
      applyLang(state.language, false);
      applyBlur(state.glass_blur, false);
      applyScale(state.ui_scale, false);
      if (chkGlass) chkGlass.checked = state.glass_enabled;
      if (chkDots) chkDots.checked = state.dots_enabled;
      applyReducedMotion(state.reduced_motion, false);
      applySidebarState(state.sidebar_collapsed, false);

      /* === STORM PRISM (5.0.0) Runtime Wiring (Laws 83-89 / DEF-035..DEF-043) === */
      var PRISM = window.STORM_PRISM;
      function renderUiIcons(packId) {
        var prism = PRISM || window.STORM_PRISM;
        if (!prism || !prism.PrismIcons || !prism.SafeHtml) return;
        var pk = ALLOWED_PACKS[packId] ? packId : "studio_3d";
        document.querySelectorAll("[data-storm-icon-slot]").forEach(function (el) {
          var key = el.getAttribute("data-storm-icon-slot") || "home";
          var sz = parseInt(el.getAttribute("data-storm-icon-size"), 10) || 20;
          prism.SafeHtml.setSafeHtml(el, prism.PrismIcons.render(key, sz, pk));
        });
      }

      function renderPrismShowcase(packId) {
        var host = document.getElementById("prismIconShowcase");
        if (!host || !PRISM || !PRISM.PrismIcons || !PRISM.SafeHtml) return;
        var pk = ALLOWED_PACKS[packId] ? packId : "studio_3d";
        var cat = PRISM.PrismIcons.CATALOG || [];
        var frag = document.createDocumentFragment();
        cat.slice(0, 36).forEach(function (entry) {
          var cell = document.createElement("div");
          cell.className = "prism-ico-cell";
          var wrap = document.createElement("span");
          PRISM.SafeHtml.setSafeHtml(wrap, PRISM.PrismIcons.render(entry.key, 26, pk));
          var lbl = document.createElement("span");
          lbl.textContent = entry.label || entry.key;
          cell.appendChild(wrap);
          cell.appendChild(lbl);
          frag.appendChild(cell);
        });
        host.replaceChildren(frag);
      }

      function renderPlatformStrip() {
        var strip = document.getElementById("platformStrip");
        if (!strip || !PRISM || !PRISM.PlatformIcons || !PRISM.SafeHtml) return;
        var items = [
          { id: "android", label: "Android TV 14" },
          { id: "linux", label: "Linux / Amlogic" },
          { id: "windows", label: "USB Burning Tool" },
          { id: "web", label: "GitHub / SGW" }
        ];
        var frag = document.createDocumentFragment();
        items.forEach(function (it) {
          var chip = document.createElement("span");
          chip.className = "platform-chip";
          var ico = document.createElement("span");
          ico.style.display = "inline-flex";
          PRISM.SafeHtml.setSafeHtml(ico, PRISM.PlatformIcons.renderPlatformIcon(it.id, 16));
          var txt = document.createElement("span");
          txt.textContent = it.label;
          chip.appendChild(ico);
          chip.appendChild(txt);
          frag.appendChild(chip);
        });
        strip.replaceChildren(frag);
      }

      function syncLangFlagButton(code) {
        if (!PRISM || !PRISM.LanguageFlags || !PRISM.SafeHtml) return;
        var ic = document.getElementById("langFlagIcon");
        var tx = document.getElementById("langFlagText");
        var list = PRISM.LanguageFlags.LANGUAGES || [];
        var found = null;
        for (var i = 0; i < list.length; i++) {
          if (list[i].code === code || list[i].id === code) { found = list[i]; break; }
        }
        if (ic) PRISM.SafeHtml.setSafeHtml(ic, PRISM.LanguageFlags.renderLanguageFlag(code || "auto", 22, 15));
        if (tx) tx.textContent = found ? (found.native || found.name || code) : "Auto (OS)";
        document.querySelectorAll(".storm-flag-opt").forEach(function (b) {
          b.setAttribute("aria-selected", b.getAttribute("data-lang-opt") === (code || "auto") ? "true" : "false");
        });
      }

      function initLangFlagDropdown() {
        var btn = document.getElementById("btnLangFlag");
        var listEl = document.getElementById("langFlagList");
        if (!btn || !listEl || !PRISM || !PRISM.LanguageFlags || !PRISM.SafeHtml) return;
        var closeLangDropdown = function () {
          listEl.hidden = true;
          btn.setAttribute("aria-expanded", "false");
          if (window.StormModalStack && window.StormModalStack.remove) {
            window.StormModalStack.remove("langFlagDropdown");
          }
        };
        var openLangDropdown = function () {
          listEl.hidden = false;
          btn.setAttribute("aria-expanded", "true");
          if (window.StormModalStack && window.StormModalStack.push) {
            window.StormModalStack.push("langFlagDropdown", function () { closeLangDropdown(); return true; });
          }
        };
        var langs = [
          { code: "auto", label: "Auto (OS)" }, { code: "de", label: "Deutsch" }, { code: "en", label: "English" },
          { code: "es", label: "Español" }, { code: "fr", label: "Français" }, { code: "it", label: "Italiano" },
          { code: "pt-BR", label: "Português (Brasil)" }, { code: "vi", label: "Tiếng Việt" }, { code: "be", label: "Беларуская" },
          { code: "ru", label: "Русский" }, { code: "uk", label: "Українська" }, { code: "ur", label: "اردو" },
          { code: "ar", label: "العربية" }, { code: "hi", label: "हिन्दी" }, { code: "bn", label: "বাংলা" },
          { code: "ja", label: "日本語" }, { code: "zh", label: "简体中文" }
        ];
        var frag = document.createDocumentFragment();
        langs.forEach(function (lg) {
          var opt = document.createElement("button");
          opt.type = "button";
          opt.className = "storm-flag-opt";
          opt.setAttribute("role", "option");
          opt.setAttribute("data-lang-opt", lg.code);
          var fl = document.createElement("span");
          fl.style.display = "inline-flex";
          PRISM.SafeHtml.setSafeHtml(fl, PRISM.LanguageFlags.renderLanguageFlag(lg.code, 22, 15));
          var nm = document.createElement("span");
          nm.textContent = lg.label;
          opt.appendChild(fl);
          opt.appendChild(nm);
          opt.addEventListener("mouseenter", function () {
            if (typeof previewAppearance === "function") previewAppearance("lang", lg.code);
          });
          opt.addEventListener("focus", function () {
            if (typeof previewAppearance === "function") previewAppearance("lang", lg.code);
          });
          opt.addEventListener("mouseleave", function () {
            if (typeof revertAppearancePreview === "function") revertAppearancePreview();
          });
          opt.addEventListener("blur", function () {
            if (typeof revertAppearancePreview === "function") revertAppearancePreview();
          });
          opt.addEventListener("click", function () {
            applyLang(lg.code, true);
            syncLangFlagButton(lg.code);
            if (typeof revertAppearancePreview === "function") revertAppearancePreview();
            closeLangDropdown();
          });
          frag.appendChild(opt);
        });
        listEl.replaceChildren(frag);
        btn.addEventListener("click", function (ev) {
          ev.stopPropagation();
          if (listEl.hidden) openLangDropdown();
          else closeLangDropdown();
        });
        document.addEventListener("click", function (ev) {
          if (!listEl.hidden && !listEl.contains(ev.target) && ev.target !== btn) {
            closeLangDropdown();
          }
        });
        syncLangFlagButton(state.language);
      }

      if (PRISM) {
        if (PRISM.CrashShield && PRISM.CrashShield.install) PRISM.CrashShield.install();
        if (PRISM.KeyboardNav && PRISM.KeyboardNav.ensureSkipLink) PRISM.KeyboardNav.ensureSkipLink("guideMain");
        if (PRISM.SiteShield && PRISM.SiteShield.enable) {
          PRISM.SiteShield.enable({ hostEl: document.documentElement });
        }
        var footerHost = document.getElementById("stormLegalFooterMount");
        var openLegalInfo = function (tab) {
          if (PRISM.Toast && PRISM.Toast.show) {
            var msgs = {
              cookies: "Cookies: используются только локальные настройки темы и языка.",
              privacy: "Конфиденциальность: телеметрия отключена, данные остаются на устройстве.",
              terms: "Условия: открытые компоненты указаны в THIRD_PARTY_NOTICES.md."
            };
            PRISM.Toast.show(msgs[tab] || msgs.terms);
          }
        };
        if (PRISM.LegalFooter && PRISM.LegalFooter.mount && footerHost) {
          PRISM.LegalFooter.mount({
            hostEl: footerHost,
            productName: "STORM UGOOS AM9 PRO",
            version: "2.2.39",
            onOpenCookies: function () { openLegalInfo("cookies"); },
            onOpenLegal: openLegalInfo
          });
        }
        if (PRISM.CookieConsent && PRISM.CookieConsent.mount) {
          PRISM.CookieConsent.mount({ onOpenLegal: openLegalInfo });
        }
        if (PRISM.ModalStack && PRISM.ModalStack.installGlobalEscapeListener) {
          PRISM.ModalStack.installGlobalEscapeListener();
        }
        var PREVIEW_THEME_MAP = {
          day: "t01", night: "t02", midnight: "t03", dream: "t04", elements: "t05",
          gothic: "t06", energy: "t07", blade: "t08", electro: "t09", fantasy: "t10",
          cyberpunk_2077: "t11", warhammer_40k: "t12", city: "t13"
        };
        var PREVIEW_ACCENT_MAP = {
          "#8b5cf6": "violet", "#06b6d4": "cyan", "#3b82f6": "blue", "#6366f1": "indigo",
          "#14b8a6": "teal", "#10b981": "emerald", "#84cc16": "lime", "#f59e0b": "amber",
          "#f97316": "orange", "#ef4444": "crimson", "#f43f5e": "rose", "#ec4899": "pink",
          "#e2e8f0": "platinum"
        };
        var mapPreviewTheme = function (k) {
          var low = String(k || "midnight").toLowerCase();
          return PREVIEW_THEME_MAP[low] || low;
        };
        var mapPreviewAccent = function (hx) {
          var low = String(hx || "").toLowerCase();
          return PREVIEW_ACCENT_MAP[low] || "violet";
        };
        var previewHost = document.getElementById("stormLivePreviewHost");
        var getPreviewState = function () {
          return {
            theme: mapPreviewTheme(state.theme),
            accent: mapPreviewAccent(state.accent),
            font: state.font,
            scale: (state.ui_scale || 100) / 100,
            lang: state.language || "ru",
            viewMode: state.view_mode || "flagship",
            structId: state.structure || "s1",
            iconPack: state.icon_pack || "studio_3d"
          };
        };
        var revertAppearancePreview = function () {
          if (previewHost && PRISM.LivePreview && PRISM.LivePreview.renderStage) {
            PRISM.LivePreview.renderStage(previewHost, getPreviewState(), { isPreview: false });
          }
        };
        var previewAppearance = function (kind, val) {
          if (previewHost && PRISM.LivePreview && PRISM.LivePreview.renderFocusedPreview) {
            var mapped = val;
            if (kind === "theme") mapped = mapPreviewTheme(val);
            else if (kind === "accent") mapped = mapPreviewAccent(val);
            PRISM.LivePreview.renderFocusedPreview(previewHost, kind, mapped, getPreviewState());
          }
        };
        revertAppearancePreview();
        var bindPreview = function (selector, kind, attr) {
          document.querySelectorAll(selector).forEach(function (btn) {
            var val = btn.getAttribute(attr);
            btn.addEventListener("mouseenter", function () { previewAppearance(kind, val); });
            btn.addEventListener("focus", function () { previewAppearance(kind, val); });
            btn.addEventListener("mouseleave", revertAppearancePreview);
            btn.addEventListener("blur", revertAppearancePreview);
            btn.addEventListener("click", function () { setTimeout(revertAppearancePreview, 0); });
          });
        };
        bindPreview("[data-pick-theme]", "theme", "data-pick-theme");
        bindPreview("[data-pick-accent]", "accent", "data-pick-accent");
        bindPreview("[data-pick-structure]", "struct", "data-pick-structure");
        bindPreview("[data-pick-pack]", "icon-pack", "data-pick-pack");
        bindPreview("[data-pick-view]", "view", "data-pick-view");
        var selFont = document.getElementById("setFont");
        if (selFont) {
          selFont.addEventListener("focus", function () { previewAppearance("font", selFont.value); });
          selFont.addEventListener("blur", revertAppearancePreview);
          selFont.addEventListener("change", function () { previewAppearance("font", selFont.value); setTimeout(revertAppearancePreview, 0); });
        }
        if (rngBlur) {
          rngBlur.addEventListener("input", function () { setTimeout(revertAppearancePreview, 0); });
          rngBlur.addEventListener("focus", function () { revertAppearancePreview(); });
        }
        if (rngScale) rngScale.addEventListener("input", function () { previewAppearance("scale", (parseFloat(rngScale.value) || 100) / 100); });
        renderPlatformStrip();
        renderUiIcons(state.icon_pack);
        renderPrismShowcase(state.icon_pack);
        initLangFlagDropdown();
        document.querySelectorAll("[data-pick-pack]").forEach(function (b) {
          var pkVal = b.getAttribute("data-pick-pack");
          var previewPack = function () {
            renderUiIcons(pkVal);
            renderPrismShowcase(pkVal);
          };
          var revertPack = function () {
            renderUiIcons(state.icon_pack);
            renderPrismShowcase(state.icon_pack);
          };
          b.addEventListener("mouseenter", previewPack);
          b.addEventListener("focus", previewPack);
          b.addEventListener("mouseleave", revertPack);
          b.addEventListener("blur", revertPack);
          b.addEventListener("click", function () {
            renderPrismShowcase(pkVal);
          });
        });
      }
      // Law 71 (G-DRAG-DROP-LIVE): working drag-and-drop JSON profile import
      document.body.addEventListener("dragover", function (ev) {
        if (ev.dataTransfer && ev.dataTransfer.types && Array.prototype.indexOf.call(ev.dataTransfer.types, "Files") >= 0) {
          ev.preventDefault();
          ev.dataTransfer.dropEffect = "copy";
        }
      });
      document.body.addEventListener("drop", function (ev) {
        if (!ev.dataTransfer || !ev.dataTransfer.files || !ev.dataTransfer.files.length) return;
        ev.preventDefault();
        var prismDrop = PRISM || window.STORM_PRISM;
        var file = ev.dataTransfer.files[0];
        if (!file || !/\.json$/i.test(file.name || "")) {
          if (prismDrop && prismDrop.Toast && prismDrop.Toast.show) prismDrop.Toast.show("Поддерживается профиль .json (ecosystem_profile.json)");
          return;
        }
        var reader = new FileReader();
        reader.onload = function () {
          try {
            var p = JSON.parse(String(reader.result || "{}"));
            if (p.theme && /^[a-z0-9_-]+$/i.test(String(p.theme))) applyTheme(String(p.theme), true, true);
            if (p.accent && /^#[0-9a-f]{6}$/i.test(String(p.accent))) applyAccent(String(p.accent), p.accent_top, p.accent_bot, true);
            if (p.structure && ALLOWED_STRUCTURES[p.structure]) applyStructure(p.structure, true);
            if (p.icon_pack && ALLOWED_PACKS[p.icon_pack]) { applyIconPack(p.icon_pack, true); renderPrismShowcase(p.icon_pack); }
            if (p.view_mode && ALLOWED_VIEWS[p.view_mode]) applyView(p.view_mode, true);
            if (p.font && ALLOWED_FONTS.indexOf(p.font) >= 0) applyFont(p.font, true);
            if (p.language && ALLOWED_LANGS[p.language]) applyLang(p.language, true);
            if (typeof p.glass_blur === "number") applyBlur(Math.max(0, Math.min(32, p.glass_blur)), true);
            if (typeof p.ui_scale === "number") applyScale(Math.max(85, Math.min(125, p.ui_scale)), true);
            if (prismDrop && prismDrop.Toast && prismDrop.Toast.show) prismDrop.Toast.show("Профиль применен: " + file.name);
          } catch (err) {
            if (window.console && console.warn) console.warn("Profile drop parse error:", err);
            if (prismDrop && prismDrop.Toast && prismDrop.Toast.show) prismDrop.Toast.show("Некорректный JSON профиля: " + file.name);
          }
        };
        reader.readAsText(file, "utf-8");
      });
      if (window.StormUniformIconGrid) window.StormUniformIconGrid.observe(document.getElementById("featureTileGrid"));
    })();
