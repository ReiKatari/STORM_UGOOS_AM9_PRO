#!/usr/bin/env python3
"""Patch vendor_a/lib64/hw/hwcomposer.amlogic.so (AArch64) to unlock non-16:9 / VESA / WQXGA
EDID display modes (e.g. 2560x1600, 2560x1440, 1920x1200) reported by the kernel DRM connector.
Maps virtual addresses through ELF PT_LOAD program headers and verifies original instruction bytes
before patching (fail-closed).
"""
import hashlib
import os
import struct
import subprocess
from pathlib import Path

WORK = Path("/work") if Path("/work/tools").exists() else Path(__file__).resolve().parent.parent
SRC_SO = WORK / "unpacked" / "fs" / "vendor_a" / "lib64" / "hw" / "hwcomposer.amlogic.so"
DST_SO = WORK / "build" / "vendor" / "lib64" / "hw" / "hwcomposer.amlogic.so"
EXPECTED_SRC_SHA256 = "b4bbd2e07db3ce78778aea3f8c4967975168aabc16ba6eec41e614f10ab5231c"


def find_objdump() -> str | None:
    if os.name != "nt":
        for cand in ("llvm-objdump", "aarch64-linux-gnu-objdump"):
            if subprocess.run(["which", cand], capture_output=True).returncode == 0:
                return cand
        return None
    sdk_roots = [
        Path(os.environ.get("ANDROID_HOME", "")) if os.environ.get("ANDROID_HOME") else None,
        Path(os.environ.get("ANDROID_SDK_ROOT", "")) if os.environ.get("ANDROID_SDK_ROOT") else None,
        Path(os.environ.get("LOCALAPPDATA", "")) / "Android" / "Sdk" if os.environ.get("LOCALAPPDATA") else None,
    ]
    for root in sdk_roots:
        if root and (root / "ndk").is_dir():
            for p in sorted((root / "ndk").glob("*/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-objdump.exe"), reverse=True):
                if p.is_file():
                    return str(p)
    return None


# (name, vaddr, expected_orig_bytes, patched_bytes)
# 1. RealModeMgr::processModeList: bypass 7680x4320 / 3840x2160 / 1920x1080 / 1280x720 whitelist
#    at 0xe9d60: mov w24, #0x1 (38 00 80 52) -> nop (1f 20 03 d5)
#    Unused RealModeMgr::isSupportModeForCurrentDevice / ModePolicy::isModeSupported (0 callers in vendor_a)
#    are intentionally left untouched so invalid/empty mode strings cannot return true.
PATCHES = [
    (
        "RealModeMgr::processModeList whitelist bypass",
        0xE9D60,
        bytes.fromhex("38008052"),
        bytes.fromhex("1f2003d5"),
    ),
]


def vaddr_to_offset(elf_bytes: bytes, vaddr: int) -> int:
    if elf_bytes[:4] != b"\x7fELF" or elf_bytes[4] != 2:
        raise ValueError("Not an ELF64 binary")
    e_machine = struct.unpack_from("<H", elf_bytes, 18)[0]
    if e_machine != 0xB7:
        raise ValueError(f"Unexpected ELF machine: 0x{e_machine:x} (expected 0xb7 AArch64)")
    e_phoff = struct.unpack_from("<Q", elf_bytes, 32)[0]
    e_phentsize, e_phnum = struct.unpack_from("<HH", elf_bytes, 54)
    for idx in range(e_phnum):
        off = e_phoff + idx * e_phentsize
        p_type, _p_flags, p_offset, p_vaddr, _p_paddr, p_filesz, _p_memsz, _p_align = struct.unpack_from("<IIQQQQQQ", elf_bytes, off)
        if p_type == 1 and p_vaddr <= vaddr < p_vaddr + p_filesz:
            return p_offset + (vaddr - p_vaddr)
    raise ValueError(f"vaddr 0x{vaddr:x} not mapped in any PT_LOAD segment")


def main():
    if not SRC_SO.is_file():
        raise FileNotFoundError(SRC_SO)
    buf = bytearray(SRC_SO.read_bytes())
    orig_len = len(buf)
    orig_sha = hashlib.sha256(buf).hexdigest()
    print(f"Source: {SRC_SO} ({orig_len} B, sha256={orig_sha[:16]}...)")
    if orig_sha != EXPECTED_SRC_SHA256:
        raise RuntimeError(
            f"Stock hwcomposer.amlogic.so SHA-256 mismatch: got {orig_sha}, expected {EXPECTED_SRC_SHA256}"
        )

    for label, vaddr, exp, new in PATCHES:
        if len(exp) != len(new):
            raise RuntimeError(f"Patch length mismatch for {label}")
        foff = vaddr_to_offset(buf, vaddr)
        actual = bytes(buf[foff:foff + len(exp)])
        if actual != exp:
            raise RuntimeError(
                f"Mismatch at {label} (vaddr=0x{vaddr:x}, foff=0x{foff:x}): "
                f"expected {exp.hex()}, found {actual.hex()}"
            )
        buf[foff:foff + len(new)] = new
        print(f"Applied [{label}] vaddr=0x{vaddr:x} foff=0x{foff:x}: {exp.hex()} -> {new.hex()}")

    if len(buf) != orig_len:
        raise RuntimeError(f"Size changed: {orig_len} -> {len(buf)}")
    DST_SO.parent.mkdir(parents=True, exist_ok=True)
    DST_SO.write_bytes(buf)
    new_sha = hashlib.sha256(buf).hexdigest()
    print(f"Output: {DST_SO} ({len(buf)} B, sha256={new_sha})")

    objdump = find_objdump()
    if objdump:
        sym = "_ZN11RealModeMgr15processModeListERNSt3__13mapIj13drm_mode_infoNS0_4lessIjEENS0_9allocatorINS0_4pairIKjS2_EEEEEERS2_"
        r = subprocess.run([objdump, "-d", f"--disassemble-symbols={sym}", str(DST_SO)], capture_output=True, text=True, errors="replace")
        if r.returncode != 0:
            raise RuntimeError(f"objdump failed for {sym}: {r.stderr}")
        lines = [ln for ln in r.stdout.splitlines() if ln.strip()]
        print(f"--- Verified {sym} ({len(lines)} lines) ---")
        for ln in lines:
            if "e9d5" in ln or "e9d6" in ln or "e9d7" in ln:
                print(" ", ln)


if __name__ == "__main__":
    main()
