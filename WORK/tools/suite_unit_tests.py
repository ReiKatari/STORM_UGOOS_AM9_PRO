#!/usr/bin/env python3
"""Fast offline unit, localization parity, XML/JSON, and standards test suite for STORM UGOOS AM9 PRO."""
import json
import re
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
        self.assertGreaterEqual(cfg.BUILD_NUM, 26)
        self.assertEqual(cfg.FW_VERSION, f"2.2.{cfg.BUILD_NUM}")
        self.assertFalse(cfg.FW_VERSION.startswith(("v", "V")))
        self.assertLessEqual(cfg.MIN_OTA_BUILD_NUM, 25)
        self.assertTrue(cfg.OTA_CHANGELOG_RU.strip())
        self.assertTrue(cfg.OTA_CHANGELOG_EN.strip())
        self.assertEqual(cfg.OTA_MAX_TIMESTAMP, cfg.STOCK_BUILD_DATE_UTC + cfg.BUILD_NUM * 3600)

    def test_aligned_group_bytes(self):
        mib = cfg.SUPER_ALIGN_BYTES
        self.assertEqual(cfg.aligned_group_bytes([1, mib, mib + 1]), 4 * mib)
        self.assertGreaterEqual(cfg.VAB_MIN_HEADROOM_BYTES, 256 * 1024 * 1024)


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


class TestLocalizationAndStandards(unittest.TestCase):
    PAIRS = [
        (
            WORK_DIR / "atvupdater_src" / "res" / "values" / "strings.xml",
            WORK_DIR / "atvupdater_src" / "res" / "values-ru" / "strings.xml",
        ),
        (
            WORK_DIR / "tvkeyboard_src" / "res" / "values" / "strings.xml",
            WORK_DIR / "tvkeyboard_src" / "res" / "values-ru" / "strings.xml",
        ),
        (
            WORK_DIR / "build" / "overlays_src" / "tvsettings" / "res" / "values" / "strings.xml",
            WORK_DIR / "build" / "overlays_src" / "tvsettings" / "res" / "values-ru" / "strings.xml",
        ),
    ]

    def test_strings_xml_100pct_parity_and_format_specs(self):
        for en_p, ru_p in self.PAIRS:
            with self.subTest(en=en_p.name, parent=en_p.parent.parent.parent.name):
                en = parse_android_strings(en_p)
                ru = parse_android_strings(ru_p)
                self.assertEqual(set(en.keys()), set(ru.keys()), f"Key mismatch between {en_p} and {ru_p}")
                for key in sorted(en.keys()):
                    en_specs = sorted(FMT_SPEC_RE.findall(en[key]))
                    ru_specs = sorted(FMT_SPEC_RE.findall(ru[key]))
                    self.assertEqual(en_specs, ru_specs, f"Format specifier mismatch for {key} in {en_p}")
                    for bad in FORBIDDEN_DASHES:
                        self.assertNotIn(bad, en[key], f"Forbidden dash in EN {key}")
                        self.assertNotIn(bad, ru[key], f"Forbidden dash in RU {key}")

    def test_no_forbidden_dashes_in_code_and_scripts(self):
        scan_files = (
            list((WORK_DIR / "tools").glob("*.py"))
            + list((WORK_DIR / "build" / "scripts").glob("storm_*.sh"))
            + list((WORK_DIR / "build" / "scripts").glob("storm_*.rc"))
            + [REPO_ROOT / "README.md", REPO_ROOT / "docs" / "ota_manifest.json"]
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
        ):
            json.loads(json_p.read_text(encoding="utf-8"))

        audit = json.loads((WORK_DIR / "apks" / "apks_audit.json").read_text(encoding="utf-8"))
        st_vc = int(audit["SmartTube.apk"]["versionCode"])
        self.assertEqual(st_vc, 2489, "Update storm_smarttube_tweaks.txt check when SmartTube versionCode changes")
        st_txt = (WORK_DIR / "build" / "scripts" / "storm_smarttube_tweaks.txt").read_text(encoding="utf-8").strip()
        self.assertEqual(len(st_txt.split("%OB%")), 27)
        self.assertTrue(st_txt.endswith("%OB%1"))


if __name__ == "__main__":
    cfg.set_low_priority()
    unittest.main(verbosity=2)
