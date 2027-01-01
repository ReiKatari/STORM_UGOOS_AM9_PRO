#!/usr/bin/env python3
"""Comprehensive offline unit, STORM MONOLITH (4.0.0) parity, 16-lang l10n, thermal/OTA, and DLP test suite."""
import json
import re
import subprocess
import sys
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
WORK_DIR = TOOLS_DIR.parent
REPO_ROOT = WORK_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))

import build_config as cfg  # noqa: E402
import build_custom_firmware as bcf  # noqa: E402
import build_ota_payload as bop  # noqa: E402

FORBIDDEN_DASHES = ("\u2012", "\u2013", "\u2014", "\u2015")
FMT_SPEC_RE = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]")

CANONICAL_LOCALE_DIRS = (
    "values",
    "values-de",
    "values-es",
    "values-fr",
    "values-it",
    "values-pt-rBR",
    "values-vi",
    "values-be",
    "values-ru",
    "values-uk",
    "values-ur",
    "values-ar",
    "values-hi",
    "values-bn",
    "values-ja",
    "values-zh-rCN",
)


def parse_android_strings(xml_path: Path) -> dict[str, str]:
    root = ET.parse(xml_path).getroot()
    out: dict[str, str] = {}
    for el in root.findall("string"):
        name = el.attrib["name"]
        if name in out:
            raise AssertionError(f"Duplicate <string name={name!r}> in {xml_path}")
        out[name] = "".join(el.itertext())
    return out


class TestBuildConfigSSOT(unittest.TestCase):
    def test_version_and_ota_compatibility(self):
        self.assertGreaterEqual(cfg.BUILD_NUM, 30)
        self.assertEqual(cfg.FW_VERSION, f"2.2.{cfg.BUILD_NUM}")
        self.assertFalse(cfg.FW_VERSION.startswith(("v", "V")))
        self.assertLessEqual(cfg.MIN_OTA_BUILD_NUM, 25)
        self.assertTrue(cfg.OTA_CHANGELOG_RU.strip())
        self.assertTrue(cfg.OTA_CHANGELOG_EN.strip())
        self.assertEqual(cfg.OTA_MAX_TIMESTAMP, cfg.STOCK_BUILD_DATE_UTC + cfg.BUILD_NUM * 3600)

    def test_aligned_group_bytes_and_silent_kwargs(self):
        mib = cfg.SUPER_ALIGN_BYTES
        self.assertEqual(cfg.aligned_group_bytes([1, mib, mib + 1]), 4 * mib)
        self.assertGreaterEqual(cfg.VAB_MIN_HEADROOM_BYTES, 256 * 1024 * 1024)
        kw = cfg.silent_subprocess_kwargs()
        if sys.platform == "win32":
            self.assertIn("creationflags", kw)


class TestFirmwareHelpers(unittest.TestCase):
    def test_render_added_file_bytes_substitutes_ssot(self):
        sample = b"ver=__STORM_BUILD_NUM__\r\npq=__STORM_PQ_EPOCH__\r\nfw=__STORM_FW_VERSION__\r\n"
        out = bcf.render_added_file_bytes("/bin/storm_tune.sh", sample, True)
        self.assertNotIn(b"\r", out)
        self.assertIn(f"ver={cfg.BUILD_NUM}".encode(), out)
        self.assertIn(f"pq={cfg.PQ_EPOCH}".encode(), out)
        self.assertIn(f"fw={cfg.FW_VERSION}".encode(), out)

    def test_apply_append_line_rejects_conflict(self):
        with self.assertRaises(RuntimeError):
            bcf._apply_append_line("foo=bar\n", "foo=", "foo=baz\n", "test.prop")
        res = bcf._apply_append_line("a=1\n", "b=", "b=2\n", "test.prop")
        self.assertEqual(res, "a=1\nb=2\n")


class TestOtaProtobufHelpers(unittest.TestCase):
    def test_varint_and_install_op_roundtrip(self):
        for val in (0, 1, 127, 128, 4096, 1_403_040_867):
            enc = bop._varint(val)
            dec, pos = bop._decode_varint(enc, 0)
            self.assertEqual(dec, val)
            self.assertEqual(pos, len(enc))

        sha = b"\xab" * 32
        op = bop.encode_install_op(bop.OP_REPLACE_XZ, 10, 512, 4096, 12345, sha)
        by_fnum = {fnum: val for fnum, _wt, val in bop._parse_proto(op)}
        self.assertEqual(by_fnum[1], bop.OP_REPLACE_XZ)
        self.assertEqual(by_fnum[2], 4096)
        self.assertEqual(by_fnum[3], 12345)
        self.assertEqual(by_fnum[8], sha)


class TestStormHyperVelvetDesignParity(unittest.TestCase):
    def test_audit_design_strict_passes_zero_drift(self):
        cli = Path(r"F:\STORM TEAM\tools\storm_team_cli.py")
        if not cli.is_file():
            self.skipTest("STORM TEAM CLI not present on this machine")
        res = subprocess.run(
            [sys.executable, str(cli), "audit-design", "--projects", str(REPO_ROOT), "--strict"],
            capture_output=True,
            text=True,
            errors="replace",
            **cfg.silent_subprocess_kwargs(),
        )
        self.assertEqual(res.returncode, 0, f"audit-design --strict failed:\n{res.stdout}\n{res.stderr}")
        self.assertIn("Overall: PASS", res.stdout)

    def test_native_java_theme_matches_ssot_manifest(self):
        manifest_path = Path(r"F:\STORM TEAM\standards\design_system_manifest.json")
        if not manifest_path.is_file():
            self.skipTest("STORM TEAM design_system_manifest.json not present")
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
        for java_p in (
            WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "StormHyperVelvetTheme.java",
            WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormHyperVelvetTheme.java",
        ):
            txt = java_p.read_text(encoding="utf-8")
            for tkey, tmeta in manifest["themes"].items():
                self.assertIn(f'"{tkey}"', txt, f"Missing theme {tkey} in {java_p}")
                disp = tmeta["display_name"].replace("STORM ", "")
                self.assertIn(f'"{disp}"', txt, f"Missing displayName in {java_p}")
                for tok in ("--bg", "--bg-2", "--surface-solid", "--hover", "--text", "--muted"):
                    self.assertIn(tmeta["tokens"][tok].lower(), txt.lower(), f"Missing {tkey}.{tok} in {java_p}")
            for hx in manifest["accents"]:
                self.assertIn(hx.lower(), txt.lower(), f"Missing accent {hx} in {java_p}")
            for ico_v in list(manifest["icon_palette_dark"].values()) + list(manifest["icon_palette_day"].values()):
                self.assertIn(ico_v.lower(), txt.lower(), f"Missing Law 61 icon token {ico_v} in {java_p}")

    def test_android_manifests_rtl_and_cross_uid_queries(self):
        upd_m = (WORK_DIR / "atvupdater_src" / "AndroidManifest.xml").read_text(encoding="utf-8")
        kbd_m = (WORK_DIR / "tvkeyboard_src" / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn('android:supportsRtl="true"', upd_m)
        self.assertIn('android:supportsRtl="true"', kbd_m)
        self.assertIn('com.storm.atvupdater', kbd_m)


class TestScriptsThermalOtaAndSecurity(unittest.TestCase):
    def test_storm_zapret_thermal_and_hotplug_guards(self):
        z = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn("clamp_gpu_boost_freq", z)
        self.assertIn("relaxed CPU+GPU boost", z)
        common_sh = (WORK_DIR / "build" / "scripts" / "storm_common.sh").read_text(encoding="utf-8")
        self.assertIn("storm_common.sh", z)
        self.assertIn("idVendor", common_sh)
        self.assertIn("autosuspend_delay_ms", common_sh)
        self.assertIn("/sys/class/net/wlan*", common_sh)
        self.assertNotIn("persist.adb.tcp.port 5555", z)
        self.assertIn("STORM_ZAPRET_IN", z)
        self.assertIn("STORM_ZAPRET_OUT", z)
        self.assertIn("ip6tables", z)
        # Build 29: Zapret 2 (nfqws2) + VPN coexistence (UID bypass + paused_vpn)
        self.assertIn("/product/bin/nfqws2", z)
        self.assertIn("--fwmark=$FWMARK", z)
        self.assertNotIn("--dpi-desync-fwmark", z)
        self.assertIn("collect_vpn_bypass_uids", z)
        self.assertIn("is_external_vpn_up", z)
        self.assertIn("paused_vpn", z)
        self.assertIn("wssize:wsize=1:scale=6", z)
        self.assertIn("quic_upgrade", z)

        z2_lists = WORK_DIR / "build" / "zapret2" / "lists"
        self.assertIn("release-assets.githubusercontent.com", (z2_lists / "list-general.txt").read_text(encoding="utf-8"))
        self.assertIn("googlevideo.com", (z2_lists / "list-google.txt").read_text(encoding="utf-8"))
        excl = (z2_lists / "list-exclude.txt").read_text(encoding="utf-8")
        self.assertIn("stormgamesworld.ru", excl)
        self.assertIn("androidtvbox.ru", excl)
        self.assertIn("kws2.web.telegram.org", excl)
        ipex = (z2_lists / "ipset-exclude.txt").read_text(encoding="utf-8")
        self.assertIn("149.154.167.220/32", ipex)

    def test_projectivy_tryroom_unblocked_and_tg_ws_proxy(self):
        # Build 29: Projectivy Launcher must be authentic TryRoom 4.74 Mod in /preinstall & updatable via StormUpdater
        audit = json.loads((WORK_DIR / "apks" / "apks_audit.json").read_text(encoding="utf-8"))
        pj = audit["ProjectivyLauncher.apk"]
        self.assertEqual(pj["package"], "com.spocky.projengmenu")
        self.assertEqual(pj["cert_dn"], "C=TryRoom")
        self.assertEqual(pj["cert_sha256"], "00dab5f09ba1aa2eff972d1c1f5ad14a9172ce09c51c588d10f63bb7fa9f9eb2")
        self.assertEqual(pj["signature_trust"], "approved_exception")
        self.assertIn("/preinstall/ProjectivyLauncher", bcf.BASE_ADD_DIRS["product_a"])
        self.assertNotIn("/app/ProjectivyLauncher", bcf.BASE_ADD_DIRS["product_a"])

        cp = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "CatalogParser.java").read_text(encoding="utf-8")
        self.assertNotIn('"com.spocky.projengmenu".equals', cp)

        fb = (WORK_DIR / "build" / "scripts" / "storm_firstboot.sh").read_text(encoding="utf-8")
        self.assertIn("proj_tryroom_migrated", fb)
        self.assertIn("/product/preinstall/ProjectivyLauncher/ProjectivyLauncher.apk", fb)
        self.assertIn("install_proj_with_retry", fb)
        self.assertIn("/data/misc/storm_proj_prefs.bak", fb)
        rc = (WORK_DIR / "build" / "scripts" / "storm_defaults.rc").read_text(encoding="utf-8")
        self.assertIn("exec_start storm_proj_backup", rc)
        self.assertIn("umask 077", rc)

        # Build 29: Native Telegram MTProto-over-WebSocket proxy (Flowseal/tg-ws-proxy 1.12.0 protocol)
        tg = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "StormTgWsProxy.java").read_text(encoding="utf-8")
        self.assertIn("149.154.167.220", tg)
        self.assertNotIn("7a17f11b912edf7d603c2d9fa53c92f6", tg)
        self.assertIn("LEGACY_SECRET_SHA256", tg)
        self.assertIn("isLegacySecret", tg)
        self.assertIn("LISTEN_PORT = 1443", tg)
        self.assertIn("decodeCfDomain", tg)
        self.assertIn("Sec-WebSocket-Accept", tg)
        self.assertIn("ThreadPoolExecutor", tg)
        self.assertIn("IDLE_TIMEOUT_MS", tg)
        self.assertNotIn("new boolean[] { true, false }", tg)
        svc = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "TgProxyService.java").read_text(encoding="utf-8")
        self.assertIn("onTimeout(int startId", svc)
        man = (WORK_DIR / "atvupdater_src" / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn("TgProxyService", man)
        self.assertIn("FOREGROUND_SERVICE_DATA_SYNC", man)

    def test_storm_ota_lock_and_merge_timeout_guards(self):
        o = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn('OWN_P=$(read_lock_pid', o)
        self.assertIn("MERGE_TIMEOUT", o)
        self.assertIn("validate_headers", o)
        self.assertIn("compute_crau_headers", o)
        self.assertIn("scan_local", o)
        self.assertIn("apply_local", o)
        self.assertIn("--reset_status", o)
        self.assertIn("boot_id", o)
        self.assertIn("ota_debug.log", o)
        self.assertIn("*[eE]-*", o)
        # Reproducing test for P0-1: Android 14 toybox chcon has NO --reference flag
        for sh_p in (WORK_DIR / "build" / "scripts").glob("storm_*.sh"):
            sh_txt = sh_p.read_text(encoding="utf-8")
            self.assertNotIn("chcon --reference", sh_txt, f"GNU chcon --reference unsupported by Toybox in {sh_p.name}")
        common_txt = (WORK_DIR / "build" / "scripts" / "storm_common.sh").read_text(encoding="utf-8")
        self.assertIn("stat -L -c '%C'", common_txt, "Missing Toybox SELinux context read in storm_common.sh")
        for sh_name in ("storm_ota.sh", "storm_zapret.sh", "storm_firstboot.sh", "storm_delayed.sh", "storm_tune.sh"):
            sh_txt = (WORK_DIR / "build" / "scripts" / sh_name).read_text(encoding="utf-8")
            self.assertIn("/product/etc/storm_common.sh", sh_txt, f"Missing storm_common.sh source in {sh_name}")

    def test_ota_client_bypasses_and_push_ota_adb(self):
        mgr = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn("cdn.jsdelivr.net", mgr)
        self.assertIn("hasStormOtaCert", mgr)
        self.assertIn("scanLocalOta", mgr)
        self.assertIn("startLocalApply", mgr)
        self.assertIn("getKernelBootId", mgr)
        self.assertIn("TimeRegionSync.syncNow", mgr)
        self.assertNotIn('getSysProp("ro.storm.build_num", "25")', mgr)

        hosts = (WORK_DIR / "build" / "zapret2" / "lists" / "list-general.txt").read_text(encoding="utf-8")
        self.assertIn("release-assets.githubusercontent.com", hosts)

        res = subprocess.run(
            [sys.executable, str(TOOLS_DIR / "push_ota_adb.py"), "--self-check"],
            capture_output=True,
            text=True,
            **cfg.silent_subprocess_kwargs(),
        )
        self.assertEqual(res.returncode, 0, f"push_ota_adb --self-check failed:\n{res.stdout}\n{res.stderr}")
        self.assertIn("PUSH_OTA_ADB_SELF_CHECK_OK", res.stdout)

    def test_storm_aot_real_half_threshold_and_tune_usb_guard(self):
        a = (WORK_DIR / "build" / "scripts" / "storm_aot.sh").read_text(encoding="utf-8")
        self.assertIn("(TARGET_CNT + 1) / 2", a)
        t = (WORK_DIR / "build" / "scripts" / "storm_tune.sh").read_text(encoding="utf-8")
        self.assertIn("storm_tune_net_ifaces", t)
        self.assertIn("echo 60 > /proc/sys/vm/swappiness", t)
        self.assertIn("echo 4096 > /proc/sys/net/core/netdev_max_backlog", t)

    def test_dlp_zero_secrets_and_readme_hygiene(self):
        gi = (REPO_ROOT / ".gitignore").read_text(encoding="utf-8")
        self.assertIn("WORK/keys/", gi)
        readme = (REPO_ROOT / "README.md").read_text(encoding="utf-8")
        self.assertNotRegex(readme, r"\b2\.2\.\d{2}\+?\b", "README.md must not hardcode firmware release versions")
        self.assertIn("STORM PRISM (5.0.0)", readme)
        secret_pat = re.compile(r"(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|-----BEGIN " + r"RSA PRIVATE KEY-----)")
        for fp in list(TOOLS_DIR.glob("*.py")) + list((WORK_DIR / "build" / "scripts").glob("storm_*.sh")):
            if fp.resolve() == Path(__file__).resolve():
                continue
            self.assertIsNone(secret_pat.search(fp.read_text(encoding="utf-8")), f"Secret pattern in {fp}")


class TestLocalizationAndStandards(unittest.TestCase):
    def test_all_16_locales_parity_for_updater_and_keyboard(self):
        for app_res in (WORK_DIR / "atvupdater_src" / "res", WORK_DIR / "tvkeyboard_src" / "res"):
            en_p = app_res / "values" / "strings.xml"
            en = parse_android_strings(en_p)
            for loc_dir in CANONICAL_LOCALE_DIRS:
                loc_p = app_res / loc_dir / "strings.xml"
                with self.subTest(app=app_res.parent.name, locale=loc_dir):
                    self.assertTrue(loc_p.is_file(), f"Missing canonical STORM locale file: {loc_p}")
                    loc = parse_android_strings(loc_p)
                    self.assertEqual(set(en.keys()), set(loc.keys()), f"Key mismatch in {loc_p}")
                    for key, en_val in en.items():
                        self.assertEqual(
                            sorted(FMT_SPEC_RE.findall(en_val)),
                            sorted(FMT_SPEC_RE.findall(loc[key])),
                            f"Format specifier mismatch for {key} in {loc_p}",
                        )
                        for bad in FORBIDDEN_DASHES:
                            self.assertNotIn(bad, loc[key], f"Forbidden dash in {loc_p}:{key}")

        # Verify zero Russian abbreviations in RU updater strings
        ru_upd = parse_android_strings(WORK_DIR / "atvupdater_src" / "res" / "values-ru" / "strings.xml")
        for key, val in ru_upd.items():
            for bad_abbr in ("шт.", "Синхр.", "ЗАЩ."):
                self.assertNotIn(bad_abbr, val, f"Forbidden abbreviation {bad_abbr!r} in values-ru:{key}")

        # Verify overlay EN/RU parity
        ov_en = parse_android_strings(WORK_DIR / "build" / "overlays_src" / "tvsettings" / "res" / "values" / "strings.xml")
        ov_ru = parse_android_strings(WORK_DIR / "build" / "overlays_src" / "tvsettings" / "res" / "values-ru" / "strings.xml")
        self.assertEqual(set(ov_en.keys()), set(ov_ru.keys()))

    def test_no_forbidden_dashes_in_code_docs_and_scripts(self):
        scan_files = (
            list(TOOLS_DIR.glob("*.py"))
            + list((WORK_DIR / "build" / "scripts").glob("storm_*.sh"))
            + list((WORK_DIR / "build" / "scripts").glob("storm_*.rc"))
            + [
                REPO_ROOT / "README.md",
                REPO_ROOT / "RELEASE_NOTES.md",
                REPO_ROOT / "THIRD_PARTY_NOTICES.md",
                REPO_ROOT / "docs" / "ota_manifest.json",
                REPO_ROOT / "docs" / "guide.html",
            ]
        )
        for fp in scan_files:
            if not fp.is_file():
                continue
            txt = fp.read_text(encoding="utf-8")
            for bad in FORBIDDEN_DASHES:
                self.assertNotIn(bad, txt, f"Forbidden dash {hex(ord(bad))} found in {fp}")

    def test_xml_json_and_smarttube_schema(self):
        for xml_p in (WORK_DIR / "build" / "scripts").glob("*.xml"):
            ET.parse(xml_p)
        for json_p in (
            WORK_DIR / "build" / "scripts" / "powerhint.json",
            WORK_DIR / "apks" / "apks_audit.json",
            REPO_ROOT / "docs" / "ota_manifest.json",
            REPO_ROOT / ".agents" / "storm_design_parity.json",
        ):
            json.loads(json_p.read_text(encoding="utf-8"))

        audit = json.loads((WORK_DIR / "apks" / "apks_audit.json").read_text(encoding="utf-8"))
        st_vc = int(audit["SmartTube.apk"]["versionCode"])
        self.assertEqual(st_vc, 2489, "Update storm_smarttube_tweaks.txt check when SmartTube versionCode changes")
        st_txt = (WORK_DIR / "build" / "scripts" / "storm_smarttube_tweaks.txt").read_text(encoding="utf-8").strip()
        self.assertEqual(len(st_txt.split("%OB%")), 27)
        self.assertTrue(st_txt.endswith("%OB%1"))



    def test_build30_hyperion_security_and_hygiene_invariants(self):
        # 1. Single-SSOT sync_hyperion_theme.py --check
        r_ssot = subprocess.run(
            [sys.executable, str(TOOLS_DIR / "sync_hyperion_theme.py"), "--check"],
            capture_output=True, text=True, **cfg.silent_subprocess_kwargs(),
        )
        self.assertEqual(r_ssot.returncode, 0, f"SSOT drift: {r_ssot.stdout} {r_ssot.stderr}")

        # 2. All 16 locales present in StormTvSettingsOverlay
        tvs_res = WORK_DIR / "build" / "overlays_src" / "tvsettings" / "res"
        en_tvs = parse_android_strings(tvs_res / "values" / "strings.xml")
        for loc_dir in CANONICAL_LOCALE_DIRS:
            lp = tvs_res / loc_dir / "strings.xml"
            self.assertTrue(lp.is_file(), f"Missing StormTvSettingsOverlay locale {loc_dir}")
            self.assertEqual(set(parse_android_strings(lp).keys()), set(en_tvs.keys()))

        # 3. Zero RTL rightMargin in MainActivity, Content-Range in OTA, per-device SecureRandom in TgProxy, ic_stat_storm
        ma = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "MainActivity.java").read_text(encoding="utf-8")
        self.assertNotIn(".rightMargin", ma)
        self.assertIn("ACTION_EXECUTOR", ma)
        ota = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn("Content-Range", ota)
        self.assertIn("isAllowedOtaHost", ota)
        self.assertIn("ic_stat_storm", ota)
        tg = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "StormTgWsProxy.java").read_text(encoding="utf-8")
        self.assertIn("RNG.nextBytes(raw)", tg)
        self.assertIn('startsWith("HTTP/1.1 101")', tg)
        self.assertNotIn("opcode == 0x1", tg)

        # 4. Zero U+00B7 middots in docs/strings/scripts & zero duplicates between list-google and list-general
        for fp in [REPO_ROOT / "README.md", REPO_ROOT / "RELEASE_NOTES.md", REPO_ROOT / "docs" / "guide.html"]:
            self.assertNotIn("\u00b7", fp.read_text(encoding="utf-8"), f"Forbidden middot U+00B7 in {fp}")
        z2 = WORK_DIR / "build" / "zapret2" / "lists"
        g_set = {l.strip() for l in (z2 / "list-google.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")}
        gen_set = {l.strip() for l in (z2 / "list-general.txt").read_text(encoding="utf-8").splitlines() if l.strip() and not l.startswith("#")}
        self.assertFalse(g_set & gen_set, f"Duplicate domains between list-google and list-general: {g_set & gen_set}")

        # 5. Zero orphaned files and K59 zero-RGB-bleed on docs/images/icon.png
        for orphan in (TOOLS_DIR / "patch_projectivy.py", TOOLS_DIR / "Dockerfile.erofs", TOOLS_DIR / "Dockerfile.build", WORK_DIR / "build" / "scripts" / "storm_zapret_hosts.txt"):
            self.assertFalse(orphan.exists(), f"Orphan file should be removed: {orphan}")
        from PIL import Image
        import numpy as np
        icon_arr = np.array(Image.open(REPO_ROOT / "docs" / "images" / "icon.png").convert("RGBA"))
        self.assertEqual(icon_arr.shape[:2], (1024, 1024))
        self.assertEqual(int(np.sum((icon_arr[..., 3] == 0) & (icon_arr[..., :3].max(axis=2) > 20))), 0)



    def test_build30_compile_hygiene_ledger_and_live_matrix(self):
        # 1. Zero AM13 typo in any strings.xml; zero removed key_* drawables in StormImeService; zero sed \n</map>
        for xml_p in list((WORK_DIR / "atvupdater_src" / "res").rglob("strings.xml")) + list((WORK_DIR / "tvkeyboard_src" / "res").rglob("strings.xml")):
            xml_txt = xml_p.read_text(encoding="utf-8")
            self.assertNotIn("AM13", xml_txt, f"AM13 typo in {xml_p}")
            for sm in re.finditer(r'<string\b[^>]*>([^<]*)</string>', xml_txt):
                body = sm.group(1)
                if not (body.startswith('"') and body.endswith('"')):
                    self.assertIsNone(re.search(r"(?<!\\)'", body), f"Unescaped ASCII apostrophe in {xml_p}: {body[:60]!r}")
        ime = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormImeService.java").read_text(encoding="utf-8")
        self.assertNotIn("R.drawable.key_", ime)
        voice = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormOfflineVoice.java").read_text(encoding="utf-8")
        self.assertNotIn("openCaptureRecorder(extMic);", voice)
        fb = (WORK_DIR / "build" / "scripts" / "storm_firstboot.sh").read_text(encoding="utf-8")
        self.assertNotIn(r"\n</map>", fb)

        # 2. STORM TEAM verify-ledger --strict
        cli = Path(r"F:\STORM TEAM\tools\storm_team_cli.py")
        if cli.is_file():
            r_led = subprocess.run(
                [sys.executable, str(cli), "verify-ledger", "--project-dir", str(REPO_ROOT), "--strict"],
                capture_output=True, text=True, errors="replace", **cfg.silent_subprocess_kwargs(),
            )
            self.assertEqual(r_led.returncode, 0, f"verify-ledger --strict failed:\n{r_led.stdout}\n{r_led.stderr}")

        # 3. Live Playwright audit-matrix --strict on docs/guide.html (when storm_ui_runtime_audit.py is available)
        aud = Path(r"F:\STORM TEAM\tools\storm_ui_runtime_audit.py")
        if aud.is_file():
            r_ui = subprocess.run(
                [sys.executable, str(aud), "audit-matrix", str(REPO_ROOT / "docs" / "guide.html"), "--strict"],
                capture_output=True, text=True, errors="replace", **cfg.silent_subprocess_kwargs(),
            )
            self.assertEqual(r_ui.returncode, 0, f"audit-matrix --strict failed:\n{r_ui.stdout[-600:]}\n{r_ui.stderr[-400:]}")

    def test_build31_mksh_param_expansion_and_ota_reboot_guards(self):
        # Inoculation guard (DEF-MKSH-PIPE): NEVER allow unquoted '|' or extglob parens inside ${...} in any storm_*.sh
        for sh_p in sorted((WORK_DIR / "build" / "scripts").glob("*.sh")):
            txt = sh_p.read_text(encoding="utf-8")
            for li, ln in enumerate(txt.splitlines(), 1):
                if ln.lstrip().startswith("#"):
                    continue
                for m_pe in re.finditer(r"\$\{[^}]+\}", ln):
                    expr = m_pe.group(0)
                    if any(op in expr for op in ("#", "%", "/")) and any(ch in expr for ch in ("|", "(", ")")):
                        self.fail(f"mksh extglob hazard in {sh_p.name}:{li}: {expr}")

        ota_sh = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn("IFS='|' read -r STATUS_OK ERR_MSG", ota_sh)
        self.assertNotIn("${RES%%|*}", ota_sh)
        self.assertNotIn("${RES#*|}", ota_sh)
        self.assertIn("reboot_update)", ota_sh)
        self.assertIn("reboot_recovery)", ota_sh)

        zp_sh = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn("reboot_update|reboot_recovery", zp_sh)

        ota_java = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn('requestRebootToFlashMode', ota_java)
        self.assertIn('requestRebootToRecovery', ota_java)
        self.assertIn('"1|".equals(err.trim())', ota_java)

    def test_build32_ota_14_partitions_bootloader_and_auto_merge(self):
        # 1. Exact 14/14 parity with stock product_a/etc/build.prop ro.product.ab_ota_partitions
        stock_bp = WORK_DIR / "unpacked" / "fs" / "product_a" / "etc" / "build.prop"
        ab_line = next(
            ln.split("=", 1)[1].strip()
            for ln in stock_bp.read_text(encoding="utf-8").splitlines()
            if ln.startswith("ro.product.ab_ota_partitions=")
        )
        stock_ab_parts = set(p.strip() for p in ab_line.split(",") if p.strip())
        ota_parts = set(name for name, _ in (bop.PHYSICAL_PARTS + bop.DYNAMIC_PARTS))
        self.assertEqual(ota_parts, stock_ab_parts)
        self.assertEqual(len(ota_parts), 14)
        self.assertIn("bootloader", ota_parts)
        self.assertEqual(bop.EXPECTED_14_PARTS, stock_ab_parts)

        # 2. Fail-closed stock SHA-256 and structural validation on all 5 immutable stock partitions
        for pname, rel in bop.PHYSICAL_PARTS:
            if pname in bop.STOCK_IMMUTABLE_PART_SHA256:
                bop.validate_stock_physical_source(pname, WORK_DIR / rel)

        # 3. Auto-merge property on boot_completed + bootctl slot-switch guard + diag IPC
        rc = (WORK_DIR / "build" / "scripts" / "storm_defaults.rc").read_text(encoding="utf-8")
        self.assertIn("setprop vendor.ota.allow_merge 1", rc)

        ota_sh = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn("dump_slot_diag", ota_sh)
        self.assertIn("SLOT_NOT_SWITCHED", ota_sh)
        self.assertIn("get-active-boot-slot", ota_sh)
        self.assertIn("ota_sys_diag.txt", ota_sh)
        for li, ln in enumerate(ota_sh.splitlines(), 1):
            if ln.lstrip().startswith("#"):
                continue
            for m_pe in re.finditer(r"\$\{[^}]+\}", ln):
                expr = m_pe.group(0)
                if any(op in expr for op in ("#", "%", "/")) and any(ch in expr for ch in ("|", "(", ")")):
                    self.fail(f"mksh extglob hazard in storm_ota.sh:{li}: {expr}")

        zp_sh = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn("reboot_update|reboot_recovery|status|diag", zp_sh)

        ota_java = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn("ota_sys_diag.txt", ota_java)
        self.assertIn("requestDiagRefresh", ota_java)
        self.assertIn("ubootenv.var.write_boot", ota_java)
        self.assertIn("vendor.ota.allow_merge", ota_java)
        self.assertIn("MAX_TEXT_FILE_BYTES", ota_java)
        self.assertIn("readTextFileTail(", ota_java)
        self.assertIn('tail -c 8192 "$UE_LOG"', ota_sh)

    def test_build33_storm_monolith_400_and_q31_shield(self):
        # 1. SSOT constants in generated Java theme engines (upgraded to STORM PRISM 5.0.0 in Build 34)
        for rel in (
            "atvupdater_src/src/com/storm/atvupdater/StormHyperVelvetTheme.java",
            "tvkeyboard_src/src/com/storm/tvkeyboard/StormHyperVelvetTheme.java",
        ):
            txt = (WORK_DIR / rel).read_text(encoding="utf-8")
            self.assertIn('DESIGN_SYSTEM_VERSION = "5.0.0"', txt)
            self.assertIn('APPROVED_PRESET = "STORM PRISM"', txt)
            self.assertIn('DEFAULT_THEME_KEY = "midnight"', txt)
            self.assertIn('DEFAULT_ICON_PACK = "studio_3d"', txt)
            self.assertIn("stylePrismDialog", txt)
            self.assertIn("styleMonolithDialog", txt)

        # 2. External signing keys vault (Q31 Shield)
        self.assertFalse((WORK_DIR / "keys").exists(), "WORK/keys/ must not exist inside workspace")
        kdir = cfg.resolve_keys_dir()
        self.assertTrue((kdir / "storm_am9pro.p12").is_file())
        self.assertTrue((kdir / "storm_ota.pem").is_file())

        # 3. STORM PRISM Laws 79-89 parity in docs/guide.html & CSS
        guide = (REPO_ROOT / "docs" / "guide.html").read_text(encoding="utf-8")
        self.assertIn("STORM PRISM", guide)
        self.assertIn("theme-midnight", guide)
        self.assertIn("studio_3d", guide)
        self.assertIn("storm-skip-link", guide)
        self.assertIn("storm-design-badge", guide)
        self.assertIn("storm-version-badge", guide)
        self.assertIn('data-storm-shield="active"', guide)
        self.assertIn("./assets/storm_prism.css", guide)
        self.assertIn("./assets/storm_prism_runtime.js", guide)
        self.assertNotIn("STORM HYPERION 2026", guide)
        self.assertNotIn("prism_crystal_3d", guide)
        self.assertIn("storm-ctx-menu", guide)
        self.assertIn("width: 90% !important", guide)
        self.assertIn("storm-switch", guide)
        self.assertIn("st-range", guide)
        self.assertIn("Content-Security-Policy", guide)

        hv_css = (WORK_DIR / "design" / "storm_hyper_velvet.css").read_text(encoding="utf-8")
        self.assertIn("STORM PRISM", hv_css)
        self.assertIn("--st-glass-blur", hv_css)
        self.assertIn(".storm-ctx-menu", hv_css)
        self.assertTrue((WORK_DIR / "design" / "storm_prism.css").is_file())
        self.assertTrue((WORK_DIR / "design" / "storm_prism_runtime.js").is_file())
        self.assertTrue((REPO_ROOT / "docs" / "assets" / "storm_prism_runtime.js").is_file())

        # 4. Q31 Shield CLI strict check
        r = subprocess.run(
            [sys.executable, r"F:\STORM TEAM\tools\storm_team_cli.py", "audit-q31-shield", "--project-dir", str(REPO_ROOT), "--strict"],
            capture_output=True, text=True, errors="replace", **cfg.silent_subprocess_kwargs(),
        )
        self.assertEqual(r.returncode, 0, f"audit-q31-shield --strict failed:\n{r.stdout}\n{r.stderr}")

        # 5. Build 33 script & Java hardening checks
        tune_sh = (WORK_DIR / "build" / "scripts" / "storm_tune.sh").read_text(encoding="utf-8")
        self.assertIn("sed -nE", tune_sh)
        zp_sh = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn('dur="${1:-0.1}"', zp_sh)
        self.assertNotIn("persist.adb.tls_server.enable 1", zp_sh)
        fb_sh = (WORK_DIR / "build" / "scripts" / "storm_firstboot.sh").read_text(encoding="utf-8")
        self.assertIn("captive_portal_use_https 1", fb_sh)
        self.assertIn("grep -q '</map>' \"$ATV_TMP\"", fb_sh)
        ota_sh = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn(r"tr -d '\000-\010\013\014\016-\037'", ota_sh)
        manifest = (WORK_DIR / "atvupdater_src" / "AndroidManifest.xml").read_text(encoding="utf-8")
        self.assertIn('android:name=".UpdateCheckReceiver"\n            android:exported="false"', manifest.replace("\r\n", "\n"))
        self.assertIn("density", manifest)
        trs = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "TimeRegionSync.java").read_text(encoding="utf-8")
        self.assertIn("getAllNetworks()", trs)
        ota_j = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn("isPublicRoutableIp", ota_j)

    def test_build34_storm_prism_500_stability_and_perf(self):
        zp_sh = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn("read_state_file()", zp_sh)
        self.assertIn('RAW=$(read_state_file "$PROFILE_FILE")', zp_sh)
        self.assertIn('if [ "$TUN_SIG" = "$PREV_TUN_SIG" ]', zp_sh)
        self.assertIn('( /system/bin/sh /product/bin/storm_ota.sh "$O_VAL"', zp_sh)

        ota_sh = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn("merge_pid", ota_sh)
        self.assertIn("START_PCT=18", ota_sh)
        self.assertIn("pidof update_engine_client", ota_sh)

        push_py = (TOOLS_DIR / "push_ota_adb.py").read_text(encoding="utf-8")
        self.assertIn("/dev/storm_ota_adb.lock", push_py)
        self.assertIn("/dev/storm_ota_adb.lock", ota_sh)

        common_sh = (WORK_DIR / "build" / "scripts" / "storm_common.sh").read_text(encoding="utf-8")
        self.assertIn("echo c > \"$rps\"", common_sh)
        self.assertNotIn("disable_ipv6", common_sh)

        prof_j = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "EcosystemProfileStore.java").read_text(encoding="utf-8")
        self.assertIn("PROFILE_IO_EXECUTOR", prof_j)
        self.assertIn("storm.ecosystem.profile/5", prof_j)

        main_j = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "MainActivity.java").read_text(encoding="utf-8")
        self.assertIn("APP_INSTALL_BUSY", main_j)
        self.assertIn("int fwAdd = FirmwareOtaManager.hasPendingFirmwareUpdate", main_j)
        self.assertIn("pillDrawableCache", main_j)

        qs_j = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "QuickSettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn("snapshotExecutor", qs_j)
        self.assertIn("showIconPackDialog()", qs_j)

        ime_j = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormImeService.java").read_text(encoding="utf-8")
        self.assertIn("modeCache", ime_j)
        self.assertIn("reducedMotionCached", ime_j)

        voice_j = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormOfflineVoice.java").read_text(encoding="utf-8")
        self.assertIn("lastPermissionDenied", voice_j)

    def test_build35_pbr_icons_prism_def046_047_and_stability(self):
        # 1. Epoch & AdGuard VPN fixes
        zp_sh = (WORK_DIR / "build" / "scripts" / "storm_zapret.sh").read_text(encoding="utf-8")
        self.assertIn("1735689600", zp_sh)
        self.assertNotIn("1790000000", zp_sh)
        self.assertIn("found_adg = 1", zp_sh)

        dl_sh = (WORK_DIR / "build" / "scripts" / "storm_delayed.sh").read_text(encoding="utf-8")
        self.assertIn("1735689600", dl_sh)
        self.assertNotIn("1790000000", dl_sh)
        self.assertIn("setprop persist.storm.run_aot 0", dl_sh)
        tune_sh = (WORK_DIR / "build" / "scripts" / "storm_tune.sh").read_text(encoding="utf-8")
        self.assertNotIn("setprop persist.storm.a11y_ver", tune_sh)

        # 2. OTA FIFO, 64-bit awk sizing, STAGE_BIN preservation
        ota_sh = (WORK_DIR / "build" / "scripts" / "storm_ota.sh").read_text(encoding="utf-8")
        self.assertIn('exec 3<>"$UE_FIFO"', ota_sh)
        self.assertIn("__STORM_UE_EOF__", ota_sh)
        self.assertIn("preserved assembled payload in $STAGE_BIN", ota_sh)
        self.assertIn("awk -v a=", ota_sh)

        # 3. Android Java stability, locale wrapping, icon wells, TG proxy timeout
        theme_j = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "StormHyperVelvetTheme.java").read_text(encoding="utf-8")
        self.assertIn("wrapLocaleContext", theme_j)
        self.assertIn("stylePrismIconWell", theme_j)
        self.assertIn("FOCUS_INTERPOLATOR", theme_j)
        for rel in (
            "atvupdater_src/src/com/storm/atvupdater/MainActivity.java",
            "atvupdater_src/src/com/storm/atvupdater/QuickSettingsActivity.java",
            "atvupdater_src/src/com/storm/atvupdater/FirmwareUpdateActivity.java",
            "atvupdater_src/src/com/storm/atvupdater/AiColorActivity.java",
        ):
            self.assertIn("attachBaseContext", (WORK_DIR / rel).read_text(encoding="utf-8"))

        tg_svc = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "TgProxyService.java").read_text(encoding="utf-8")
        self.assertIn("scheduleTimeoutRestart()", tg_svc)
        ota_mgr = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "FirmwareOtaManager.java").read_text(encoding="utf-8")
        self.assertIn("return parseManifest(raw, customHost);", ota_mgr)

        # 4. PRISM 5.0.0 DEF-045..047 runtime & repo/in-app icons
        prism_js = (WORK_DIR / "design" / "storm_prism_runtime.js").read_text(encoding="utf-8")
        self.assertIn("StormLivePreview", prism_js)
        self.assertIn("StormModalStack", prism_js)
        self.assertIn("SameSite=Lax", prism_js)
        self.assertIn("storm-prism-safe", prism_js)

        guide_app = (REPO_ROOT / "docs" / "assets" / "guide_app.js").read_text(encoding="utf-8")
        self.assertIn("renderFocusedPreview", guide_app)
        self.assertIn("StormModalStack.push", guide_app)
        self.assertIn("data-reduced-motion", guide_app)

        self.assertTrue((REPO_ROOT / "assets" / "icon.png").is_file())
        self.assertTrue((REPO_ROOT / "assets" / "icon_128.png").is_file())
        for icon_name in ("ic_qs_iconpack.xml", "ic_qs_font.xml", "ic_qs_structure.xml", "ic_qs_afr.xml", "ic_qs_time.xml"):
            xml_txt = (WORK_DIR / "atvupdater_src" / "res" / "drawable" / icon_name).read_text(encoding="utf-8")
            # Build 38 restored multi-layer solid STORM MONOLITH vectors (zero nested plate())
            self.assertIn("android:fillColor=", xml_txt)
            self.assertNotIn("M6,1.5H18", xml_txt)

    def test_build36_icon_symmetry_and_clean_vectors(self):
        import numpy as np
        from PIL import Image

        for rel in (
            "WORK/build/art/icon_master.png",
            "WORK/build/art/keyboard_icon_master.png",
            "docs/images/icon.png",
            "assets/icon.png",
        ):
            im = Image.open(REPO_ROOT / rel).convert("RGBA")
            arr = np.array(im)
            a = arr[..., 3]
            self.assertEqual(int(a.min()), 0, f"{rel} must have transparent exterior")
            self.assertEqual(int(a.max()), 255, f"{rel} must have opaque chassis")
            ys, xs = np.where(a > 128)
            left, right = int(xs.min()), int(1023 - xs.max())
            top, bottom = int(ys.min()), int(1023 - ys.max())
            self.assertLessEqual(abs(left - right), 8, f"{rel} X asymmetric: L={left} R={right}")
            self.assertLessEqual(abs(top - bottom), 8, f"{rel} Y asymmetric: T={top} B={bottom}")
            fill = max(xs.max() - xs.min() + 1, ys.max() - ys.min() + 1) / 1024.0
            self.assertGreaterEqual(fill, 0.65, f"{rel} fill={fill:.2f} too small")
            self.assertLessEqual(fill, 0.95, f"{rel} fill={fill:.2f} too large")
            bleed = int(np.sum((a == 0) & (arr[..., :3].max(axis=2) > 0)))
            self.assertEqual(bleed, 0, f"{rel} K59 RGB bleed={bleed}")

        upd_dir = WORK_DIR / "atvupdater_src" / "res" / "drawable"
        qs_files = sorted(upd_dir.glob("ic_qs_*.xml"))
        self.assertGreaterEqual(len(qs_files), 24)
        for xf in qs_files:
            txt = xf.read_text(encoding="utf-8")
            self.assertNotIn("M6,1.5H18", txt, f"{xf.name} must not have nested double-box plate()")

        for rf in ("ic_radio_off.xml", "ic_radio_on.xml"):
            rtxt = (upd_dir / rf).read_text(encoding="utf-8")
            self.assertIn('android:width="24dp"', rtxt)

        guide = (REPO_ROOT / "docs" / "guide.html").read_text(encoding="utf-8")
        self.assertIn("object-fit: contain; border: none; background: transparent;", guide)
        self.assertNotIn('points="4,5 20,5 22,15 2,15"', guide)
        self.assertNotIn('points="12,3 21,8 21,16 12,21 3,16 3,8"', guide)

    def test_build37_android_icon_centering_and_ime_layout(self):
        ime_txt = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormImeService.java").read_text(encoding="utf-8")
        for sym in (
            "CenteredForegroundDrawable",
            "CenteredImageSpan",
            "setCenteredButtonIcon",
            "setButtonIconAndText",
            "setForegroundGravity(Gravity.CENTER)",
        ):
            self.assertIn(sym, ime_txt, f"Missing {sym} in StormImeService.java")
        # Ensure zero non-null edge-pinned setCompoundDrawables( calls remain
        self.assertNotRegex(ime_txt, r"\bsetCompoundDrawables\s*\((?!\s*null\s*,\s*null\s*,\s*null\s*,\s*null\s*\))")

        qs_txt = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "QuickSettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn("ScaleType.FIT_CENTER", qs_txt)
        bg_pos = qs_txt.index("iconWell.setBackground(StormHyperVelvetTheme.stylePrismIconWell")
        pad_pos = qs_txt.index("iconWell.setPadding(ipad, ipad, ipad, ipad)")
        self.assertLess(bg_pos, pad_pos, "setBackground() must run before setPadding() on iconWell")
        for new_ico in ("ic_qs_volume", "ic_qs_torrserve", "ic_qs_bluetooth", "ic_qs_back"):
            self.assertIn(f"R.drawable.{new_ico}", qs_txt)
            xml_p = WORK_DIR / "atvupdater_src" / "res" / "drawable" / f"{new_ico}.xml"
            self.assertTrue(xml_p.is_file(), f"Missing {xml_p}")

        upd_dir = WORK_DIR / "atvupdater_src" / "res" / "drawable"
        qs_files = sorted(upd_dir.glob("ic_qs_*.xml"))
        self.assertEqual(len(qs_files), 24)
        for xf in qs_files:
            self.assertNotIn("M6,1.5H18", xf.read_text(encoding="utf-8"))

        guide = (REPO_ROOT / "docs" / "guide.html").read_text(encoding="utf-8")
        self.assertIn("#prismIconShowcase svg", guide)

    def test_build38_studio_sculpture_and_monolith_5_packs(self):
        from PIL import Image

        # 1. Verify 9-layer Windows ICO (16..256px)
        ico_p = REPO_ROOT / "assets" / "AppIcon.ico"
        self.assertTrue(ico_p.is_file(), "Missing assets/AppIcon.ico")
        with Image.open(ico_p) as ico:
            ico_sizes = sorted(s[0] for s in ico.info.get("sizes", set()))
        self.assertEqual(ico_sizes, [16, 20, 24, 32, 40, 48, 64, 128, 256], f"Unexpected ICO layers: {ico_sizes}")

        # 2. Verify 5 restored STORM MONOLITH packs in Java & Web
        expected_packs = ("minimal", "studio_3d", "neo_enamel", "vector_ink", "duotone_pro")
        for rel in (
            "atvupdater_src/src/com/storm/atvupdater/StormHyperVelvetTheme.java",
            "tvkeyboard_src/src/com/storm/tvkeyboard/StormHyperVelvetTheme.java",
        ):
            jtxt = (WORK_DIR / rel).read_text(encoding="utf-8")
            self.assertIn('DEFAULT_ICON_PACK = "studio_3d"', jtxt)
            for pk in expected_packs:
                self.assertIn(f'"{pk}"', jtxt)
            self.assertNotIn("prism_crystal_3d", jtxt)

        guide = (REPO_ROOT / "docs" / "guide.html").read_text(encoding="utf-8")
        guide_js = (REPO_ROOT / "docs" / "assets" / "guide_app.js").read_text(encoding="utf-8")
        self.assertIn('data-icon-pack="studio_3d"', guide)
        self.assertNotIn("8 наборов иконок", guide)
        self.assertNotIn("8 пакетов", guide)
        for pk in expected_packs:
            self.assertIn(f'data-pick-pack="{pk}"', guide)
            self.assertIn(pk, guide_js)
        self.assertNotIn("prism_crystal_3d", guide)
        self.assertNotIn("prism_crystal_3d", guide_js)

        # 3. Verify Team 108 Build 37 P2 fixes & Build 38 P2-014 in StormImeService.java
        ime_txt = (WORK_DIR / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormImeService.java").read_text(encoding="utf-8")
        self.assertIn("lastVoiceMicRes", ime_txt)
        self.assertIn("b.setContentDescription(safe);", ime_txt)
        self.assertIn("LAYOUT_DIRECTION_RTL", ime_txt)
        self.assertIn("getConfiguration().getLayoutDirection()", ime_txt)
        self.assertNotIn("setCompoundDrawableTintList", ime_txt)

        # 4. Verify storm_prism_runtime.js strict CSP & TrustedTypes
        pjs = (REPO_ROOT / "docs" / "assets" / "storm_prism_runtime.js").read_text(encoding="utf-8")
        self.assertNotIn("script-src 'self' 'unsafe-inline'", pjs)
        self.assertIn("studio_3d", pjs)
        self.assertNotIn("prism_crystal_3d", pjs)

    def test_build39_all_icons_storm_monolith(self):
        import xml.etree.ElementTree as ET

        # 1. Zero hardcoded <svg> in docs/guide.html; exactly 20 live StormPrismIcons slots
        guide = (REPO_ROOT / "docs" / "guide.html").read_text(encoding="utf-8")
        self.assertNotIn("<svg", guide.lower(), "guide.html must not contain hardcoded raw <svg> tags")
        self.assertEqual(guide.count("data-storm-icon-slot="), 20, "guide.html must define 20 STORM MONOLITH icon slots")
        self.assertIn('data-app-version="2.2.39">2.2.39<', guide)
        guide_js = (REPO_ROOT / "docs" / "assets" / "guide_app.js").read_text(encoding="utf-8")
        self.assertIn('version: "2.2.39"', guide_js)
        self.assertIn("1.0.29", (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "MainActivity.java").read_text(encoding="utf-8"))

        # 2. guide_app.js renders & live-previews all 20 UI icons + 32 showcase icons across 5 packs,
        #    reverts on switchTab, syncs --t-accent for duotone_pro, and guards PRISM on drop
        self.assertRegex(guide_js, r"function\s+renderUiIcons\s*\(")
        self.assertRegex(guide_js, r"applyIconPack[\s\S]{0,450}renderUiIcons\(")
        self.assertRegex(guide_js, r"switchTab[\s\S]{0,500}renderUiIcons\(")
        self.assertIn('setProperty("--t-accent"', guide_js)
        self.assertIn("PrismIcons.render(", guide_js)
        self.assertIn("console.warn", guide_js)

        # 3. Parse ALL 38 studio_3d VectorDrawables + ALL 24 minimal cutout VectorDrawables
        hex_re = re.compile(r"^#(?:[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
        a_ns = "{http://schemas.android.com/apk/res/android}"
        upd_icos = sorted((WORK_DIR / "atvupdater_src" / "res" / "drawable").glob("ic_*.xml"))
        kbd_icos = sorted((WORK_DIR / "tvkeyboard_src" / "res" / "drawable").glob("ic_*.xml"))
        min_icos = sorted((WORK_DIR / "atvupdater_src" / "res" / "drawable").glob("min_qs_*.xml"))
        self.assertEqual(len(upd_icos), 27)
        self.assertEqual(len(kbd_icos), 11)
        self.assertEqual(len(min_icos), 24, "Expected 24 negative-space min_qs_*.xml icons (P1-001)")
        for xf in upd_icos + kbd_icos + min_icos:
            xtxt = xf.read_text(encoding="utf-8")
            root = ET.parse(xf).getroot()
            self.assertEqual(root.attrib.get(f"{a_ns}viewportWidth"), "24", xf.name)
            self.assertEqual(root.attrib.get(f"{a_ns}viewportHeight"), "24", xf.name)
            paths = root.findall("path")
            min_paths = 1 if xf.name.startswith("min_qs_") else 2
            self.assertGreaterEqual(len(paths), min_paths, f"{xf.name} path count too low")
            for p_el in paths:
                for col_attr in ("fillColor", "strokeColor"):
                    cv = p_el.attrib.get(f"{a_ns}{col_attr}")
                    if cv is not None:
                        self.assertRegex(cv, hex_re, f"{xf.name} invalid {col_attr}: {cv}")
            self.assertNotIn("M6,1.5H18", xtxt, f"{xf.name} must not have nested plate()")
            self.assertNotIn("prism_crystal_3d", xtxt, xf.name)

        # Ensure every min_qs_* icon uses true cutout (evenOdd, open stroke, or disjoint corner brackets)
        # so SRC_IN keeps every glyph crisp and legible
        for mf in min_icos:
            mtxt = mf.read_text(encoding="utf-8")
            self.assertTrue(
                'android:fillType="evenOdd"' in mtxt
                or 'android:fillColor="#00000000"' in mtxt
                or mtxt.count("Z") >= 5,
                f"{mf.name} must use evenOdd cutout, stroke geometry, or disjoint subpaths for minimal SRC_IN legibility",
            )

        # 4. Dynamic 5-pack filter (zero-offset duotone_pro ColorMatrix) + minimal resolver
        for rel in (
            "atvupdater_src/src/com/storm/atvupdater/StormHyperVelvetTheme.java",
            "tvkeyboard_src/src/com/storm/tvkeyboard/StormHyperVelvetTheme.java",
        ):
            jtxt = (WORK_DIR / rel).read_text(encoding="utf-8")
            self.assertIn("applyIconPackFilter(", jtxt)
            self.assertIn("PorterDuff.Mode.SRC_IN", jtxt)
            self.assertIn("ColorMatrixColorFilter", jtxt)
            self.assertNotIn("* 64f", jtxt, "duotone_pro ColorMatrix must stay zero-offset (P2-005)")
        qs_txt = (WORK_DIR / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "QuickSettingsActivity.java").read_text(encoding="utf-8")
        self.assertIn("StormHyperVelvetTheme.applyIconPackFilter(iconWell, hvPalette, hvProfile.iconPack, icoColor);", qs_txt)
        self.assertIn("resolveMinimalIconRes(iconRes)", qs_txt)

        # 5. Version parity across build_config.py, AndroidManifests, and RELEASE_NOTES.md
        rn_txt = (REPO_ROOT / "RELEASE_NOTES.md").read_text(encoding="utf-8")
        self.assertIn("2.2.39", rn_txt)
        self.assertIn("1.0.29", rn_txt)
        self.assertIn("1.0.21", rn_txt)
        self.assertIn('android:versionName="1.0.29"', (WORK_DIR / "atvupdater_src" / "AndroidManifest.xml").read_text(encoding="utf-8"))
        self.assertIn('android:versionName="1.0.21"', (WORK_DIR / "tvkeyboard_src" / "AndroidManifest.xml").read_text(encoding="utf-8"))
        self.assertEqual(cfg.BUILD_NUM, 39)
        self.assertEqual(cfg.FW_VERSION, "2.2.39")


if __name__ == "__main__":
    cfg.set_low_priority()
    unittest.main(verbosity=2)
