#!/usr/bin/env python3
"""Build STORM RRO overlays (Framework, Settings, TvSettings), AndroidTvBoxUpdater and StormTvKeyboard APKs.

Toolchain is pinned to Android 14 (platforms/android-34, build-tools/34.0.0). APK ZIP entries are
rewritten with a fixed timestamp so identical sources produce byte-identical APKs.
Usage: python build_apks.py [all|overlays|updater|keyboard]
"""
import os
import shlex
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

WORK = cfg.HOST_WORK
SDK = cfg.resolve_android_sdk()
BT_DIR = SDK / "build-tools" / cfg.BUILD_TOOLS
EXE = ".exe" if os.name == "nt" else ""
AAPT2 = str(BT_DIR / f"aapt2{EXE}")
ZIPALIGN = str(BT_DIR / f"zipalign{EXE}")
ANDROID_JAR = SDK / "platforms" / f"android-{cfg.COMPILE_SDK}" / "android.jar"
# Container-side paths (SDK mounted read-only at /sdk, WORK at /work)
C_BT = f"/sdk/build-tools/{cfg.BUILD_TOOLS}"
C_ANDROID_JAR = f"/sdk/platforms/android-{cfg.COMPILE_SDK}/android.jar"
C_KEYSTORE = "/keys/storm_am9pro.p12"

BUILD_TMP = WORK / "build" / "tmp"
OUT_APKS = WORK / "build" / "apks"


def check_toolchain():
    missing = [str(p) for p in (Path(AAPT2), Path(ZIPALIGN), ANDROID_JAR,
                                BT_DIR / "lib" / "apksigner.jar",
                                SDK / "build-tools" / cfg.D8_BUILD_TOOLS / "lib" / "d8.jar",
                                BT_DIR / "core-lambda-stubs.jar") if not Path(p).exists()]
    if missing:
        raise FileNotFoundError("Android toolchain incomplete (install platforms;android-34 and build-tools;34.0.0): "
                                + ", ".join(missing))


def run(cmd, env=None):
    print("+", " ".join(str(c) for c in cmd), flush=True)
    p = subprocess.run([str(c) for c in cmd], capture_output=True, text=True, errors="replace", env=env, **cfg.silent_subprocess_kwargs())
    if p.stdout.strip():
        print(p.stdout.strip(), flush=True)
    if p.stderr.strip():
        print(p.stderr.strip(), flush=True)
    if p.returncode != 0:
        raise RuntimeError(f"Command failed rc={p.returncode}: {cmd[0]}")
    return p.stdout


def docker_bash(script: str, env_names=()):
    env = dict(os.environ)
    keys_dir = cfg.resolve_keys_dir()
    cmd = ["docker", "run", "--rm", *cfg.docker_limits()]
    for name in env_names:
        cmd.extend(["-e", name])
    cmd.extend([
        "-v", f"{WORK}:/work",
        "-v", f"{SDK}:/sdk:ro",
        "-v", f"{keys_dir}:/keys:ro",
        cfg.DOCKER_IMAGE, "bash", "-c", script,
    ])
    if "STORM_KS_PASS" in env_names:
        env["STORM_KS_PASS"] = cfg.keystore_password()
    return run(cmd, env=env)


def normalize_zip(src: Path, dst: Path, extra=()):
    """Copy src ZIP to dst with fixed timestamps/permissions; append extra (arcname, path, compress_type)."""
    with zipfile.ZipFile(src, "r") as zin, zipfile.ZipFile(dst, "w") as zout:
        for info in zin.infolist():
            data = zin.read(info.filename)
            zi = zipfile.ZipInfo(info.filename, date_time=cfg.ZIP_DATE_TIME)
            zi.compress_type = info.compress_type
            zi.external_attr = 0o644 << 16
            zi.create_system = 0
            zout.writestr(zi, data)
        for arcname, path, ctype in extra:
            zi = zipfile.ZipInfo(arcname, date_time=cfg.ZIP_DATE_TIME)
            zi.compress_type = ctype
            zi.external_attr = 0o644 << 16
            zi.create_system = 0
            zout.writestr(zi, Path(path).read_bytes())


def sign_and_verify(aligned: Path, out_apk: Path):
    a_rel = aligned.relative_to(WORK).as_posix()
    o_rel = out_apk.relative_to(WORK).as_posix()
    script = (
        "set -e\n"
        f"java -jar {C_BT}/lib/apksigner.jar sign --ks {C_KEYSTORE} --ks-pass env:STORM_KS_PASS "
        f"--ks-key-alias {cfg.KEYSTORE_ALIAS} --key-pass env:STORM_KS_PASS "
        "--v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true "
        f"--out {shlex.quote('/work/' + o_rel)} {shlex.quote('/work/' + a_rel)}\n"
        f"java -jar {C_BT}/lib/apksigner.jar verify --verbose --print-certs {shlex.quote('/work/' + o_rel)}\n"
    )
    docker_bash(script, env_names=("STORM_KS_PASS",))
    idsig = out_apk.with_name(out_apk.name + ".idsig")
    if idsig.exists():
        idsig.unlink()


def clean(*paths):
    for p in paths:
        if p.is_dir():
            shutil.rmtree(p)
        elif p.exists():
            p.unlink()


def build_overlay(name, src_dir, extra_includes=None, package_id=None):
    flat = BUILD_TMP / f"{name}_res.zip"
    linked = BUILD_TMP / f"{name}_linked.apk"
    unaligned = BUILD_TMP / f"{name}_unaligned.apk"
    aligned = BUILD_TMP / f"{name}_aligned.apk"
    clean(flat, linked, unaligned, aligned)
    run([AAPT2, "compile", "--dir", src_dir / "res", "-o", flat])
    link_cmd = [AAPT2, "link", "-o", linked, "-I", ANDROID_JAR]
    for inc in (extra_includes or []):
        link_cmd.extend(["-I", inc])
    if package_id:
        link_cmd.extend(["--package-id", package_id])
    link_cmd.extend(["--manifest", src_dir / "AndroidManifest.xml", flat,
                     "--min-sdk-version", str(cfg.MIN_SDK), "--target-sdk-version", str(cfg.TARGET_SDK),
                     "--no-resource-deduping", "--no-resource-removal",
                     "--auto-add-overlay"])
    run(link_cmd)
    normalize_zip(linked, unaligned)
    run([ZIPALIGN, "-f", "-p", "4", unaligned, aligned])
    out_apk = OUT_APKS / f"{name}.apk"
    sign_and_verify(aligned, out_apk)
    run([AAPT2, "dump", "xmltree", "--file", "AndroidManifest.xml", out_apk])


def build_java_apk(src_root, prefix, out_apk_name, extra_jars=None, native_libs=None):
    flat = BUILD_TMP / f"{prefix}_res.zip"
    gen_dir = BUILD_TMP / f"{prefix}_gen"
    cls_dir = BUILD_TMP / f"{prefix}_cls"
    dex_dir = BUILD_TMP / f"{prefix}_dex"
    res_apk = BUILD_TMP / f"{prefix}_res.apk"
    unaligned = BUILD_TMP / f"{prefix}_unaligned.apk"
    aligned = BUILD_TMP / f"{prefix}_aligned.apk"
    clean(flat, gen_dir, cls_dir, dex_dir, res_apk, unaligned, aligned)
    for d in (gen_dir, cls_dir, dex_dir):
        d.mkdir(parents=True, exist_ok=True)

    run([AAPT2, "compile", "--dir", src_root / "res", "-o", flat])
    run([AAPT2, "link", "-o", res_apk, "-I", ANDROID_JAR, "--manifest", src_root / "AndroidManifest.xml",
         "--java", gen_dir, flat, "--min-sdk-version", str(cfg.MIN_SDK), "--target-sdk-version", str(cfg.TARGET_SDK)])

    java_files = sorted(p.relative_to(WORK).as_posix()
                        for p in list((src_root / "src").rglob("*.java")) + list(gen_dir.rglob("*.java")))
    jar_rels = [Path(j).relative_to(WORK).as_posix() for j in (extra_jars or [])]
    q = shlex.quote
    cp_flag = ("-cp " + q(":".join("/work/" + jr for jr in jar_rels)) + " ") if jar_rels else ""
    d8_jars = "".join(" " + q("/work/" + jr) for jr in jar_rels)
    cls_c = q(f"/work/build/tmp/{prefix}_cls")
    dex_c = q(f"/work/build/tmp/{prefix}_dex")
    compile_sh = (
        "set -e\n"
        f"javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options "
        f"-bootclasspath {C_ANDROID_JAR}:{C_BT}/core-lambda-stubs.jar "
        f"{cp_flag}-d {cls_c} " + " ".join(q("/work/" + jf) for jf in java_files) + "\n"
        f"find {cls_c} -name '*.class' | sort > /tmp/classes.txt\n"
        f"nice -n 10 java -Xmx2g -cp /sdk/build-tools/{cfg.D8_BUILD_TOOLS}/lib/d8.jar com.android.tools.r8.D8 "
        f"--min-api {cfg.MIN_SDK} --lib {C_ANDROID_JAR} --output {dex_c} @/tmp/classes.txt{d8_jars}\n"
    )
    docker_bash(compile_sh)

    extra = [(d.name, d, zipfile.ZIP_DEFLATED) for d in sorted(dex_dir.glob("classes*.dex"))]
    extra += [(arc, hp, zipfile.ZIP_STORED) for arc, hp in (native_libs or [])]
    normalize_zip(res_apk, unaligned, extra)
    run([ZIPALIGN, "-f", "-p", "4", unaligned, aligned])
    run([ZIPALIGN, "-c", "-p", "4", aligned])
    out_apk = OUT_APKS / out_apk_name
    sign_and_verify(aligned, out_apk)
    run([AAPT2, "dump", "badging", out_apk])


def main():
    cfg.set_low_priority()
    check_toolchain()
    BUILD_TMP.mkdir(parents=True, exist_ok=True)
    OUT_APKS.mkdir(parents=True, exist_ok=True)
    only = sys.argv[1] if len(sys.argv) > 1 else "all"
    if only not in ("all", "overlays", "updater", "keyboard"):
        raise SystemExit(f"Unknown target: {only}")
    if only in ("all", "overlays"):
        build_overlay("StormFrameworkOverlay", WORK / "build" / "overlays_src" / "framework")
        build_overlay("StormSettingsOverlay", WORK / "build" / "overlays_src" / "settings")
        build_overlay(
            "StormTvSettingsOverlay",
            WORK / "build" / "overlays_src" / "tvsettings",
            extra_includes=[WORK / "unpacked" / "fs" / "system_ext_a" / "priv-app" / "TvSettings" / "TvSettings.apk"],
            package_id="0x80",
        )
    if only in ("all", "updater"):
        build_java_apk(WORK / "atvupdater_src", "upd", "AndroidTvBoxUpdater.apk")
    if only in ("all", "keyboard"):
        vosk_dir = WORK / "build" / "vosk"
        build_java_apk(
            WORK / "tvkeyboard_src",
            "kbd",
            "StormTvKeyboard.apk",
            extra_jars=[vosk_dir / "jars" / "vosk-android.jar", vosk_dir / "jars" / "jna.jar"],
            native_libs=[
                ("lib/arm64-v8a/libvosk.so", vosk_dir / "jni" / "arm64-v8a" / "libvosk.so"),
                ("lib/arm64-v8a/libjnidispatch.so", vosk_dir / "jni" / "arm64-v8a" / "libjnidispatch.so"),
            ],
        )


if __name__ == "__main__":
    main()
