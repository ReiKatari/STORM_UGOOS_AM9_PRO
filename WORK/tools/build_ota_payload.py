#!/usr/bin/env python3
"""Generate STORM OTA signing certificate, otacerts.zip, and signed Android 14 CrAU v2 payload.bin.

Pure Python stdlib protobuf encoder/decoder matching AOSP android-14.0.0_r50 update_metadata.proto
plus openssl (via Docker am9pro-tools:v2 when invoked on Windows host) for RSA-2048 signing and
cryptographic verification.

Subcommands:
  init-cert  Generate WORK/keys/storm_ota.pem + storm_ota.x509.pem (if missing) and build
             deterministic WORK/build/otacerts.zip containing strictly storm_ota.x509.pem
             (AOSP testkey is explicitly excluded for fail-closed OTA trust).
  build      Build signed Virtual A/B payload for all 14 stock A/B partitions (including
             cryptographically verified stock-immutable bootloader so bootloader_b is populated
             for Amlogic GPT write_boot=1 slot switching), run full cryptographic + XZ-CRC32 +
             14/14 partition SHA-256 self-verification, split into <=350 MiB parts under
             WORK/output/release_<ver>/, write payload_properties.txt and docs/ota_manifest.json,
             and post-validate the manifest.
"""

from __future__ import annotations

import base64
import concurrent.futures
import hashlib
import io
import json
import lzma
import os
import shlex
import shutil
import struct
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

BLOCK_SIZE = 4096
CHUNK_BLOCKS = 512  # 2 MiB per InstallOperation
CHUNK_BYTES = BLOCK_SIZE * CHUNK_BLOCKS
PART_SPLIT_BYTES = 350 * 1024 * 1024  # 350 MiB (<= GitHub & SGW limits)
DYNAMIC_GROUP_NAME = "amlogic_dynamic_partitions"
SECURITY_PATCH_LEVEL = cfg.SECURITY_PATCH_LEVEL
STOCK_BUILD_DATE_UTC = cfg.STOCK_BUILD_DATE_UTC

# InstallOperation::Type enum (AOSP android-14.0.0_r50)
OP_REPLACE = 0
OP_ZERO = 6
OP_REPLACE_XZ = 8

# All 14 stock A/B partitions matching product_a/etc/build.prop ro.product.ab_ota_partitions.
# Stock physical partitions (including bootloader) are cryptographically locked by SHA-256 below.
PHYSICAL_PARTS = (
    ("boot", "unpacked/img_parts/boot_a.PARTITION"),
    ("bootloader", "unpacked/img_parts/bootloader_a.PARTITION"),
    ("init_boot", "unpacked/img_parts/init_boot_a.PARTITION"),
    ("vendor_boot", "unpacked/img_parts/vendor_boot_a.PARTITION"),
    ("dtbo", "unpacked/img_parts/dtbo_a.PARTITION"),
    ("odm_ext", "build/odm_ext_a.PARTITION"),
)
STOCK_IMMUTABLE_PART_SHA256 = {
    "boot": "9901d5bff7ff3c991d27b850dd8fca0ef77e99eb0f6e9819e618bebeb7d91394",
    "bootloader": "69bf1059c2aa1005dbc3731f7ab737b2cb97e3a683fc5a9927bd7c0e645bd5cf",
    "dtbo": "1a36ae9c58f758f7c0008c9f5e3954c9a3bb7d5748c3760258bf16b4fe161f44",
    "init_boot": "fe66609073286483b1fe27efe41cc7d072fa9a68ce35f1109ab667de67a302d1",
    "vendor_boot": "612a53b6de3c1cc75653c22893a49f8b6987ccf1f226cb8a0fb0b7a1ae9709d2",
}
EXPECTED_BOOTLOADER_SIZE = 4097024
EXPECTED_BOOTLOADER_GPT_OFF = 0x3E0000
DYNAMIC_PARTS = (
    ("system", "build/erofs/system_a.img"),
    ("vendor", "build/erofs/vendor_a.img"),
    ("product", "build/erofs/product_a.img"),
    ("system_ext", "build/erofs/system_ext_a.img"),
    ("odm", "unpacked/super_raw/parts/odm_a.img"),
    ("odm_dlkm", "unpacked/super_raw/parts/odm_dlkm_a.img"),
    ("system_dlkm", "unpacked/super_raw/parts/system_dlkm_a.img"),
    ("vendor_dlkm", "unpacked/super_raw/parts/vendor_dlkm_a.img"),
)
DYNAMIC_NAMES = tuple(name for name, _ in DYNAMIC_PARTS)
EXPECTED_14_PARTS = frozenset(name for name, _ in (PHYSICAL_PARTS + DYNAMIC_PARTS))


def validate_stock_physical_source(pname: str, src_path: Path) -> None:
    """Fail-closed SHA-256 and structural validation for immutable stock physical partitions."""
    expected_sha = STOCK_IMMUTABLE_PART_SHA256.get(pname)
    if expected_sha is None:
        return
    if not src_path.is_file():
        raise FileNotFoundError(f"Missing immutable stock partition for {pname}: {src_path}")
    h = hashlib.sha256()
    with src_path.open("rb") as f:
        while chunk := f.read(4 * 1024 * 1024):
            h.update(chunk)
    actual_sha = h.hexdigest().lower()
    if actual_sha != expected_sha.lower():
        raise RuntimeError(
            f"STOCK IMMUTABILITY VIOLATION for {pname}: sha256 {actual_sha} != {expected_sha}"
        )
    if pname == "bootloader":
        sz = src_path.stat().st_size
        if sz != EXPECTED_BOOTLOADER_SIZE:
            raise RuntimeError(
                f"bootloader size mismatch: {sz} != {EXPECTED_BOOTLOADER_SIZE}"
            )
        with src_path.open("rb") as f:
            head4 = f.read(4)
            f.seek(EXPECTED_BOOTLOADER_GPT_OFF)
            efi_sig = f.read(8)
        if head4 != b"@ML ":
            raise RuntimeError(f"Unexpected bootloader magic: {head4!r} (expected b'@ML ')")
        if efi_sig != b"EFI PART":
            raise RuntimeError(
                f"Missing embedded GPT signature in bootloader at 0x{EXPECTED_BOOTLOADER_GPT_OFF:x}: {efi_sig!r}"
            )


# ---------------------------------------------------------------- protobuf wire helpers
def _varint(n: int) -> bytes:
    if n < 0:
        raise ValueError(f"Negative varint unsupported: {n}")
    out = bytearray()
    while True:
        b = n & 0x7F
        n >>= 7
        if n:
            out.append(b | 0x80)
        else:
            out.append(b)
            return bytes(out)


def _f_varint(field: int, val: int) -> bytes:
    return _varint((field << 3) | 0) + _varint(val)


def _f_bytes(field: int, data: bytes) -> bytes:
    return _varint((field << 3) | 2) + _varint(len(data)) + data


def _f_str(field: int, text: str) -> bytes:
    return _f_bytes(field, text.encode("utf-8"))


def _f_fixed32(field: int, val: int) -> bytes:
    return _varint((field << 3) | 5) + struct.pack("<I", val)


def _decode_varint(buf: bytes | memoryview, pos: int) -> tuple[int, int]:
    shift = 0
    val = 0
    while True:
        b = buf[pos]
        pos += 1
        val |= (b & 0x7F) << shift
        if not (b & 0x80):
            return val, pos
        shift += 7
        if shift > 70:
            raise ValueError("Malformed protobuf varint")


def _parse_proto(buf: bytes | memoryview) -> list[tuple[int, int, int | bytes]]:
    pos = 0
    end = len(buf)
    fields: list[tuple[int, int, int | bytes]] = []
    while pos < end:
        tag, pos = _decode_varint(buf, pos)
        field = tag >> 3
        wtype = tag & 0x7
        if wtype == 0:
            val, pos = _decode_varint(buf, pos)
            fields.append((field, wtype, val))
        elif wtype == 2:
            ln, pos = _decode_varint(buf, pos)
            fields.append((field, wtype, bytes(buf[pos : pos + ln])))
            pos += ln
        elif wtype == 5:
            val = struct.unpack_from("<I", buf, pos)[0]
            pos += 4
            fields.append((field, wtype, val))
        elif wtype == 1:
            val = struct.unpack_from("<Q", buf, pos)[0]
            pos += 8
            fields.append((field, wtype, val))
        else:
            raise ValueError(f"Unsupported wire type {wtype} for field {field}")
    return fields


def encode_extent(start_block: int, num_blocks: int) -> bytes:
    return _f_varint(1, start_block) + _f_varint(2, num_blocks)


def encode_partition_info(size: int, sha256_digest: bytes) -> bytes:
    assert len(sha256_digest) == 32
    return _f_varint(1, size) + _f_bytes(2, sha256_digest)


def encode_install_op(
    op_type: int,
    start_block: int,
    num_blocks: int,
    data_offset: int = 0,
    data_length: int = 0,
    data_sha256: bytes | None = None,
) -> bytes:
    out = bytearray()
    out += _f_varint(1, op_type)
    if data_length > 0:
        out += _f_varint(2, data_offset)
        out += _f_varint(3, data_length)
    out += _f_bytes(6, encode_extent(start_block, num_blocks))
    if data_length > 0 and data_sha256 is not None:
        out += _f_bytes(8, data_sha256)
    return bytes(out)


def encode_signatures(raw_sig: bytes) -> bytes:
    sig_msg = _f_bytes(2, raw_sig) + _f_fixed32(3, len(raw_sig))
    return _f_bytes(1, sig_msg)


def encode_dynamic_partition_metadata() -> bytes:
    group_msg = bytearray()
    group_msg += _f_str(1, DYNAMIC_GROUP_NAME)
    group_msg += _f_varint(2, cfg.GROUP_MAX_SIZE)
    for name in DYNAMIC_NAMES:
        group_msg += _f_str(3, name)

    vabc_fs = _f_varint(1, 1) + _f_varint(2, 1)  # threaded=true, batch_writes=true
    dpm = bytearray()
    dpm += _f_bytes(1, bytes(group_msg))
    dpm += _f_varint(2, 1)  # snapshot_enabled=true
    dpm += _f_varint(3, 1)  # vabc_enabled=true
    dpm += _f_str(4, "gz")  # vabc_compression_param="gz"
    dpm += _f_varint(5, 2)  # cow_version=2
    dpm += _f_bytes(6, vabc_fs)
    dpm += _f_varint(7, BLOCK_SIZE)  # compression_factor=4096
    return bytes(dpm)


def encode_partition_update(
    name: str,
    padded_size: int,
    img_sha256: bytes,
    ops: list[bytes],
    is_dynamic: bool,
) -> bytes:
    out = bytearray()
    out += _f_str(1, name)
    out += _f_bytes(7, encode_partition_info(padded_size, img_sha256))
    for op_bytes in ops:
        out += _f_bytes(8, op_bytes)
    if is_dynamic:
        out += _f_varint(19, padded_size + 4 * 1024 * 1024)
    return bytes(out)


def encode_manifest(
    total_blob_bytes: int,
    sig_blob_len: int,
    part_updates: list[bytes],
    max_timestamp: int,
) -> bytes:
    out = bytearray()
    out += _f_varint(3, BLOCK_SIZE)
    out += _f_varint(4, total_blob_bytes)
    out += _f_varint(5, sig_blob_len)
    out += _f_varint(12, 0)  # minor_version = 0 (full payload)
    for pu in part_updates:
        out += _f_bytes(13, pu)
    out += _f_varint(14, max_timestamp)
    out += _f_bytes(15, encode_dynamic_partition_metadata())
    out += _f_str(18, SECURITY_PATCH_LEVEL)
    return bytes(out)


# ---------------------------------------------------------------- openssl / docker helpers
def run_docker_sh(cmd_str: str, mount_keys: bool = False) -> bytes:
    if cfg.IN_DOCKER:
        p = subprocess.run(["sh", "-c", cmd_str], capture_output=True)
    else:
        cmd = [
            "docker", "run", "--rm", *cfg.docker_limits(),
            "-v", f"{cfg.HOST_WORK}:/work",
        ]
        if mount_keys:
            cmd.extend(["-v", f"{cfg.resolve_keys_dir()}:/keys:rw"])
        cmd.extend([cfg.DOCKER_IMAGE, "sh", "-c", cmd_str])
        p = subprocess.run(cmd, capture_output=True, **cfg.silent_subprocess_kwargs())
    if p.returncode != 0:
        raise RuntimeError(f"Docker cmd failed rc={p.returncode}: {p.stderr.decode('utf-8', 'replace')}")
    return p.stdout


def work_to_container(p: Path) -> str:
    resolved = p.resolve()
    try:
        rel = resolved.relative_to(cfg.WORK.resolve()).as_posix()
        return f"/work/{rel}"
    except ValueError:
        keys_root = cfg.resolve_keys_dir().resolve()
        rel = resolved.relative_to(keys_root).as_posix()
        return f"/keys/{rel}"


def openssl_sign_digest_rsa(digest32: bytes, key_path: Path) -> bytes:
    assert len(digest32) == 32
    tmp_dir = cfg.WORK / "build" / "tmp"
    tmp_dir.mkdir(parents=True, exist_ok=True)
    in_p = tmp_dir / f"_ota_dgst_{os.getpid()}_{time.monotonic_ns()}.bin"
    out_p = tmp_dir / f"_ota_sig_{os.getpid()}_{time.monotonic_ns()}.bin"
    try:
        in_p.write_bytes(digest32)
        run_docker_sh(
            f"openssl pkeyutl -sign -inkey {shlex.quote(work_to_container(key_path))} "
            f"-pkeyopt digest:sha256 -in {shlex.quote(work_to_container(in_p))} -out {shlex.quote(work_to_container(out_p))}",
            mount_keys=True,
        )
        sig = out_p.read_bytes()
        if len(sig) != 256:
            raise RuntimeError(f"Expected 256-byte RSA-2048 signature, got {len(sig)}")
        return sig
    finally:
        in_p.unlink(missing_ok=True)
        out_p.unlink(missing_ok=True)


def openssl_verify_digest_cert(digest32: bytes, sig256: bytes, cert_pem: bytes) -> None:
    tmp_dir = cfg.WORK / "build" / "tmp"
    tmp_dir.mkdir(parents=True, exist_ok=True)
    stamp = f"{os.getpid()}_{time.monotonic_ns()}"
    dgst_p = tmp_dir / f"_ota_vdgst_{stamp}.bin"
    sig_p = tmp_dir / f"_ota_vsig_{stamp}.bin"
    crt_p = tmp_dir / f"_ota_vcrt_{stamp}.pem"
    pub_p = tmp_dir / f"_ota_vpub_{stamp}.pem"
    try:
        dgst_p.write_bytes(digest32)
        sig_p.write_bytes(sig256)
        crt_p.write_bytes(cert_pem)
        run_docker_sh(
            f"openssl x509 -in {shlex.quote(work_to_container(crt_p))} -pubkey -noout > {shlex.quote(work_to_container(pub_p))} && "
            f"openssl pkeyutl -verify -pubin -inkey {shlex.quote(work_to_container(pub_p))} "
            f"-pkeyopt digest:sha256 -in {shlex.quote(work_to_container(dgst_p))} -sigfile {shlex.quote(work_to_container(sig_p))}"
        )
    finally:
        for fp in (dgst_p, sig_p, crt_p, pub_p):
            fp.unlink(missing_ok=True)


# ---------------------------------------------------------------- parallel chunk compression
def _compress_chunk(args: tuple[int, int, bytes]) -> tuple[int, int, int, bytes, bytes]:
    start_block, num_blocks, raw = args
    if not any(raw):
        return (start_block, num_blocks, OP_ZERO, b"", b"")
    comp = lzma.compress(raw, format=lzma.FORMAT_XZ, check=lzma.CHECK_CRC32, preset=4)
    if len(comp) < len(raw):
        # Verify XZ header magic + CRC32 check byte
        if comp[:6] != b"\xfd7zXZ\x00" or comp[7] != 0x01:
            raise RuntimeError("Unexpected XZ stream flags (expected CRC32)")
        blob = comp
        op_type = OP_REPLACE_XZ
    else:
        blob = raw
        op_type = OP_REPLACE
    return (start_block, num_blocks, op_type, blob, hashlib.sha256(blob).digest())


def _iter_padded_chunks(src_path: Path, state: dict):
    """Stream 2 MiB padded blocks without loading the entire partition image into RAM."""
    hasher = hashlib.sha256()
    blk = 0
    total_bytes = 0
    with src_path.open("rb") as f:
        while True:
            piece = f.read(CHUNK_BYTES)
            if not piece:
                break
            rem = (-len(piece)) % BLOCK_SIZE
            if rem:
                piece += b"\x00" * rem
            hasher.update(piece)
            nblk = len(piece) // BLOCK_SIZE
            total_bytes += len(piece)
            yield (blk, nblk, piece)
            blk += nblk
    state["padded_size"] = total_bytes
    state["img_sha"] = hasher.digest()


# ---------------------------------------------------------------- subcommand: init-cert
def cmd_init_cert() -> None:
    cfg.set_low_priority()
    keys_dir = cfg.resolve_keys_dir()
    key_p = keys_dir / "storm_ota.pem"
    cert_p = keys_dir / "storm_ota.x509.pem"
    key_p.parent.mkdir(parents=True, exist_ok=True)

    if not key_p.is_file() or not cert_p.is_file():
        print("Generating 2048-bit RSA STORM OTA signing keypair...", flush=True)
        run_docker_sh(
            f"openssl req -x509 -newkey rsa:2048 -nodes -sha256 -days 10950 "
            f"-subj '/C=RU/O=STORM TEAM/CN=STORM AM9PRO OTA' "
            f"-keyout {shlex.quote(work_to_container(key_p))} -out {shlex.quote(work_to_container(cert_p))}",
            mount_keys=True,
        )
        print(f"Created {key_p} and {cert_p}", flush=True)
    else:
        print(f"Reusing existing OTA keypair: {cert_p}", flush=True)

    # Build STORM-only otacerts.zip (exclude public AOSP testkey.x509.pem)
    entries: dict[str, bytes] = {
        "storm_ota.x509.pem": cert_p.read_bytes(),
    }

    out_zip = cfg.WORK / "build" / "otacerts.zip"
    out_zip.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(out_zip, "w") as zout:
        for name in sorted(entries.keys()):
            zi = zipfile.ZipInfo(name, date_time=cfg.ZIP_DATE_TIME)
            zi.compress_type = zipfile.ZIP_DEFLATED
            zi.external_attr = 0o644 << 16
            zi.create_system = 0
            zout.writestr(zi, entries[name])

    # Verify otacerts.zip contains strictly storm_ota.x509.pem (never AOSP testkey)
    verify_cmd = (
        f"openssl x509 -in '{work_to_container(cert_p)}' -noout -subject && "
        "python3 -c \"import zipfile, subprocess; z=zipfile.ZipFile('/work/build/otacerts.zip'); "
        "names=set(z.namelist()); "
        "assert 'testkey.x509.pem' not in names, f'Forbidden testkey in otacerts: {names}'; "
        "assert names == {'storm_ota.x509.pem'}, f'Unexpected otacerts entries: {names}'; "
        "subprocess.run(['openssl','x509','-noout','-subject'], input=z.read('storm_ota.x509.pem'), check=True)\""
    )
    subj = run_docker_sh(verify_cmd).decode("utf-8", "replace").strip()
    print(f"WROTE {out_zip} ({out_zip.stat().st_size:,} B) | certs={sorted(entries.keys())}")
    print(subj)


# ---------------------------------------------------------------- self-verification
def verify_payload(
    payload_path: Path,
    otacerts_zip: Path,
    expected_sources: dict[str, tuple[int, bytes]],
) -> tuple[int, int, str, str]:
    print(f"Self-verifying {payload_path.name}...", flush=True)
    with zipfile.ZipFile(otacerts_zip, "r") as zf:
        cert_names = set(zf.namelist())
        if "testkey.x509.pem" in cert_names or cert_names != {"storm_ota.x509.pem"}:
            raise RuntimeError(f"otacerts.zip must contain only storm_ota.x509.pem, got {sorted(cert_names)}")
        storm_cert = zf.read("storm_ota.x509.pem")

    with payload_path.open("rb") as f:
        header = f.read(24)
        magic = header[:4]
        if magic != b"CrAU":
            raise RuntimeError(f"Bad payload magic: {magic!r}")
        major_ver, manifest_len, meta_sig_len = struct.unpack(">QQI", header[4:24])
        if major_ver != 2:
            raise RuntimeError(f"Bad payload major version: {major_ver}")
        manifest_bytes = f.read(manifest_len)
        meta_sig_blob = f.read(meta_sig_len)

        metadata_size = 24 + manifest_len
        meta_hash_calc = hashlib.sha256(header + manifest_bytes).digest()

        # Parse manifest
        mfields = _parse_proto(manifest_bytes)
        blk_sz = None
        sigs_off = None
        sigs_sz = None
        minor_ver = None
        raw_parts: list[bytes] = []
        dpm_bytes: bytes | None = None
        for fn, wt, val in mfields:
            if fn == 3:
                blk_sz = val
            elif fn == 4:
                sigs_off = val
            elif fn == 5:
                sigs_sz = val
            elif fn == 12:
                minor_ver = val
            elif fn == 13:
                raw_parts.append(val)
            elif fn == 15:
                dpm_bytes = val

        assert blk_sz == 4096, f"block_size={blk_sz}"
        assert minor_ver == 0, f"minor_version={minor_ver}"
        assert len(raw_parts) == 14, f"expected 14 partitions, got {len(raw_parts)}"
        assert sigs_sz == meta_sig_len, f"sig size mismatch {sigs_sz} != {meta_sig_len}"
        assert dpm_bytes is not None, "Missing DynamicPartitionMetadata"

        dpm_fields = _parse_proto(dpm_bytes)
        dpm_map = {fn: val for fn, _, val in dpm_fields}
        assert dpm_map.get(2) == 1, "snapshot_enabled != true"
        assert dpm_map.get(3) == 1, "vabc_enabled != true"
        assert dpm_map.get(4) == b"gz", f"vabc_compression_param={dpm_map.get(4)}"
        assert dpm_map.get(5) == 2, f"cow_version={dpm_map.get(5)}"

        # Verify metadata signature
        ms_entries = _parse_proto(meta_sig_blob)
        ms_inner = _parse_proto(ms_entries[0][2])
        ms_sig = dict((fn, val) for fn, _, val in ms_inner)[2]
        openssl_verify_digest_cert(meta_hash_calc, ms_sig, storm_cert)

        # Compute payload hash skipping metadata signature blob, verify all ops & partition SHA-256
        blobs_start = metadata_size + meta_sig_len
        total_size = payload_path.stat().st_size
        if blobs_start + sigs_off + sigs_sz != total_size:
            raise RuntimeError(
                f"Payload size mismatch: {blobs_start} + {sigs_off} + {sigs_sz} != {total_size}"
            )

        p_hasher = hashlib.sha256()
        p_hasher.update(header)
        p_hasher.update(manifest_bytes)
        f.seek(blobs_start)
        rem = sigs_off
        while rem > 0:
            chunk = f.read(min(8 * 1024 * 1024, rem))
            if not chunk:
                raise RuntimeError("Unexpected EOF hashing payload blobs")
            p_hasher.update(chunk)
            rem -= len(chunk)
        payload_hash_calc = p_hasher.digest()

        payload_sig_blob = f.read(sigs_sz)
        ps_entries = _parse_proto(payload_sig_blob)
        ps_inner = _parse_proto(ps_entries[0][2])
        ps_sig = dict((fn, val) for fn, _, val in ps_inner)[2]
        openssl_verify_digest_cert(payload_hash_calc, ps_sig, storm_cert)

        # Verify EVERY operation & reconstruct ALL 14 partitions in streaming fashion
        seen_names = set()
        for pu_bytes in raw_parts:
            pu_fields = _parse_proto(pu_bytes)
            pname = ""
            npi_bytes = b""
            op_list: list[bytes] = []
            for fn, _, val in pu_fields:
                if fn == 1:
                    pname = val.decode("utf-8")
                elif fn == 7:
                    npi_bytes = val
                elif fn == 8:
                    op_list.append(val)
            seen_names.add(pname)
            npi = {fn: val for fn, _, val in _parse_proto(npi_bytes)}
            exp_sz, exp_sha = expected_sources[pname]
            assert npi[1] == exp_sz, f"{pname} size mismatch {npi[1]} != {exp_sz}"
            assert npi[2] == exp_sha, f"{pname} manifest hash mismatch"

            part_h = hashlib.sha256()
            cursor_blk = 0
            for op_b in op_list:
                of = _parse_proto(op_b)
                otype = None
                doff = 0
                dlen = 0
                dsha = None
                ext_b = b""
                for fn, _, val in of:
                    if fn == 1:
                        otype = val
                    elif fn == 2:
                        doff = val
                    elif fn == 3:
                        dlen = val
                    elif fn == 6:
                        ext_b = val
                    elif fn == 8:
                        dsha = val
                ext_map = {fn: val for fn, _, val in _parse_proto(ext_b)}
                sblk, nblk = ext_map[1], ext_map[2]
                assert sblk == cursor_blk, f"{pname}: non-contiguous block {sblk} != {cursor_blk}"
                cursor_blk += nblk
                raw_len = nblk * BLOCK_SIZE
                if otype == OP_ZERO:
                    part_h.update(b"\x00" * raw_len)
                elif otype in (OP_REPLACE, OP_REPLACE_XZ):
                    f.seek(blobs_start + doff)
                    blob = f.read(dlen)
                    if hashlib.sha256(blob).digest() != dsha:
                        raise RuntimeError(f"{pname}: op data_sha256_hash mismatch at block {sblk}")
                    if otype == OP_REPLACE_XZ:
                        if blob[:6] != b"\xfd7zXZ\x00" or blob[7] != 0x01:
                            raise RuntimeError(f"{pname}: non-CRC32 XZ op at block {sblk}")
                        raw = lzma.decompress(blob, format=lzma.FORMAT_XZ)
                    else:
                        raw = blob
                    if len(raw) != raw_len:
                        raise RuntimeError(f"{pname}: op decompressed size {len(raw)} != {raw_len}")
                    part_h.update(raw)
                else:
                    raise RuntimeError(f"{pname}: unsupported op type {otype}")
            if part_h.digest() != exp_sha:
                raise RuntimeError(f"{pname}: reconstructed partition SHA-256 mismatch!")
            if cursor_blk * BLOCK_SIZE != exp_sz:
                raise RuntimeError(f"{pname}: reconstructed size mismatch!")

        assert seen_names == EXPECTED_14_PARTS, f"Unexpected partition set: {sorted(seen_names)}"

    # Full file SHA-256 for payload_properties.txt
    fh = hashlib.sha256()
    with payload_path.open("rb") as f:
        while b := f.read(8 * 1024 * 1024):
            fh.update(b)
    file_hash_b64 = base64.b64encode(fh.digest()).decode("ascii")
    meta_hash_b64 = base64.b64encode(meta_hash_calc).decode("ascii")
    print(f"OTA_PAYLOAD_VERIFY_OK | parts=14/14 | rsa_meta=OK | rsa_payload=OK | size={total_size:,} B", flush=True)
    return total_size, metadata_size, file_hash_b64, meta_hash_b64


# ---------------------------------------------------------------- subcommand: build
def cmd_build() -> None:
    cfg.set_low_priority()
    key_p = cfg.resolve_keys_dir() / "storm_ota.pem"
    otacerts_zip = cfg.WORK / "build" / "otacerts.zip"
    if not key_p.is_file() or not otacerts_zip.is_file():
        raise FileNotFoundError("Missing OTA key or otacerts.zip; run 'init-cert' first")

    # Enforce Virtual A/B dynamic Group A headroom >= VAB_MIN_HEADROOM_BYTES
    dyn_sizes = [(cfg.WORK / r).stat().st_size for _, r in DYNAMIC_PARTS]
    dyn_aligned = cfg.aligned_group_bytes(dyn_sizes)
    headroom = cfg.GROUP_MAX_SIZE - dyn_aligned
    if headroom < cfg.VAB_MIN_HEADROOM_BYTES:
        raise RuntimeError(
            f"Dynamic Group A headroom too low: {headroom:,} B < {cfg.VAB_MIN_HEADROOM_BYTES:,} B"
        )

    fw_ver = cfg.FW_VERSION
    rel_dir = cfg.WORK / "output" / f"release_{fw_ver}"
    rel_dir.mkdir(parents=True, exist_ok=True)
    payload_name = f"STORM_AM9PRO_OTA_{fw_ver}.bin"
    payload_path = cfg.WORK / "build" / "tmp" / payload_name
    payload_path.parent.mkdir(parents=True, exist_ok=True)
    blobs_tmp = cfg.WORK / "build" / "tmp" / f"_ota_blobs_{fw_ver}.bin"

    all_parts = [(n, r, False) for n, r in PHYSICAL_PARTS] + [(n, r, True) for n, r in DYNAMIC_PARTS]
    expected_sources: dict[str, tuple[int, bytes]] = {}
    part_updates: list[bytes] = []
    blob_offset = 0
    max_workers = max(1, min(4, (os.cpu_count() or 4) // 4))

    print(f"Building OTA payload {payload_name} (14 stock A/B partitions including immutable bootloader, workers={max_workers})...", flush=True)
    with blobs_tmp.open("wb") as bf, concurrent.futures.ProcessPoolExecutor(max_workers=max_workers) as pool:
        for pname, rel_path, is_dyn in all_parts:
            src_p = cfg.WORK / rel_path
            if not src_p.is_file():
                raise FileNotFoundError(f"Missing source partition for {pname}: {src_p}")
            if not is_dyn:
                validate_stock_physical_source(pname, src_p)
            state: dict = {}
            op_bytes_list: list[bytes] = []
            part_comp_total = 0
            part_zero_cnt = 0
            for sblk, nblk, otype, blob, dsha in pool.map(_compress_chunk, _iter_padded_chunks(src_p, state), chunksize=1):
                if otype == OP_ZERO:
                    op_bytes_list.append(encode_install_op(OP_ZERO, sblk, nblk))
                    part_zero_cnt += 1
                else:
                    op_bytes_list.append(encode_install_op(otype, sblk, nblk, blob_offset, len(blob), dsha))
                    bf.write(blob)
                    blob_offset += len(blob)
                    part_comp_total += len(blob)
            padded_size = state["padded_size"]
            img_sha = state["img_sha"]
            expected_sources[pname] = (padded_size, img_sha)
            part_updates.append(encode_partition_update(pname, padded_size, img_sha, op_bytes_list, is_dyn))
            ratio = 100.0 * part_comp_total / padded_size if padded_size else 0.0
            print(
                f"  PART {pname:12s} raw={padded_size:>12,} B -> ota={part_comp_total:>12,} B "
                f"({ratio:5.1f}%, zeros={part_zero_cnt}, dyn={int(is_dyn)})",
                flush=True,
            )

    total_blob_bytes = blob_offset
    sig_blob_len = len(encode_signatures(b"\x00" * 256))
    max_ts = cfg.OTA_MAX_TIMESTAMP
    manifest_bytes = encode_manifest(total_blob_bytes, sig_blob_len, part_updates, max_ts)
    header = b"CrAU" + struct.pack(">QQI", 2, len(manifest_bytes), sig_blob_len)
    metadata_size = 24 + len(manifest_bytes)

    # Sign metadata (header + manifest)
    meta_hash = hashlib.sha256(header + manifest_bytes).digest()
    meta_sig_blob = encode_signatures(openssl_sign_digest_rsa(meta_hash, key_p))
    assert len(meta_sig_blob) == sig_blob_len

    # Sign payload (header + manifest + all data blobs, skipping metadata signature blob)
    p_hasher = hashlib.sha256()
    p_hasher.update(header)
    p_hasher.update(manifest_bytes)
    with blobs_tmp.open("rb") as bf:
        while chunk := bf.read(8 * 1024 * 1024):
            p_hasher.update(chunk)
    payload_sig_blob = encode_signatures(openssl_sign_digest_rsa(p_hasher.digest(), key_p))
    assert len(payload_sig_blob) == sig_blob_len

    # Assemble final payload.bin
    with payload_path.open("wb") as pf:
        pf.write(header)
        pf.write(manifest_bytes)
        pf.write(meta_sig_blob)
        with blobs_tmp.open("rb") as bf:
            while chunk := bf.read(8 * 1024 * 1024):
                pf.write(chunk)
        pf.write(payload_sig_blob)
    blobs_tmp.unlink(missing_ok=True)

    # Full cryptographic + XZ-CRC32 + 14/14 partition SHA-256 self-verification
    total_size, meta_sz, file_hash_b64, meta_hash_b64 = verify_payload(
        payload_path, otacerts_zip, expected_sources
    )
    assert meta_sz == metadata_size

    # Write payload_properties.txt
    headers_lines = [
        f"FILE_HASH={file_hash_b64}",
        f"FILE_SIZE={total_size}",
        f"METADATA_HASH={meta_hash_b64}",
        f"METADATA_SIZE={meta_sz}",
    ]
    props_path = rel_dir / "payload_properties.txt"
    props_path.write_text("\n".join(headers_lines) + "\n", encoding="utf-8")

    # Full payload SHA-256
    full_sha_h = hashlib.sha256()
    with payload_path.open("rb") as pf:
        while b := pf.read(8 * 1024 * 1024):
            full_sha_h.update(b)
    full_sha = full_sha_h.hexdigest()

    # Remove stale OTA chunks if re-running, then split into <= 350 MiB parts
    for old_part in rel_dir.glob(f"{payload_name}.*"):
        old_part.unlink()

    parts_meta = []
    idx = 1
    with payload_path.open("rb") as pf:
        while True:
            rem = PART_SPLIT_BYTES
            part_name = f"{payload_name}.{idx:03d}"
            part_out = rel_dir / part_name
            ph = hashlib.sha256()
            written = 0
            out_f = None
            try:
                while rem > 0:
                    buf = pf.read(min(8 * 1024 * 1024, rem))
                    if not buf:
                        break
                    if out_f is None:
                        out_f = part_out.open("wb")
                    out_f.write(buf)
                    ph.update(buf)
                    written += len(buf)
                    rem -= len(buf)
            finally:
                if out_f is not None:
                    out_f.close()
            if written == 0:
                break
            parts_meta.append({
                "name": part_name,
                "size": written,
                "sha256": ph.hexdigest(),
                "urls": [
                    f"https://stormgamesworld.ru/uploads/programs/storm_ugoos_am9_pro/{part_name}",
                    f"https://github.com/ReiKatari/STORM_UGOOS_AM9_PRO/releases/download/{fw_ver}/{part_name}",
                ],
            })
            print(f"  SPLIT {part_name} size={written:,} B sha256={ph.hexdigest()}", flush=True)
            idx += 1

    # Remove unsplit raw payload to save disk space (parts + full SHA-256 verified)
    payload_path.unlink(missing_ok=True)

    manifest_out = cfg.WORK.parent / "docs" / "ota_manifest.json"
    manifest_out.parent.mkdir(parents=True, exist_ok=True)
    ota_manifest = {
        "schema": 1,
        "device": "AM9PRO",
        "version": fw_ver,
        "build_num": cfg.BUILD_NUM,
        "min_build_num": cfg.MIN_OTA_BUILD_NUM,
        "released_at": cfg.OTA_RELEASED_AT,
        "changelog_ru": cfg.OTA_CHANGELOG_RU,
        "changelog_en": cfg.OTA_CHANGELOG_EN,
        "payload_size": total_size,
        "payload_sha256": full_sha,
        "payload_headers": headers_lines,
        "parts": parts_meta,
    }
    manifest_text = json.dumps(ota_manifest, ensure_ascii=False, indent=2) + "\n"
    for bad in ("\u2012", "\u2013", "\u2014", "\u2015"):
        if bad in manifest_text:
            raise RuntimeError(f"Forbidden dash {bad!r} in ota_manifest.json")
    manifest_out.write_text(manifest_text, encoding="utf-8")
    verify_manifest_and_parts(manifest_out, rel_dir, otacerts_zip)
    print(f"WROTE {manifest_out} | parts={len(parts_meta)} | payload_size={total_size:,} B | sha256={full_sha}")


def verify_manifest_and_parts(manifest_path: Path, rel_dir: Path, otacerts_zip: Path) -> None:
    """Post-write fail-closed verification of docs/ota_manifest.json, split parts, and otacerts.zip."""
    m = json.loads(manifest_path.read_text(encoding="utf-8"))
    if m.get("schema") != 1 or m.get("device") != "AM9PRO":
        raise RuntimeError(f"Invalid OTA manifest header: {m.get('schema')} / {m.get('device')}")
    if m.get("version") != cfg.FW_VERSION or m.get("build_num") != cfg.BUILD_NUM:
        raise RuntimeError(f"OTA manifest version drift: {m.get('version')} / {m.get('build_num')}")
    if int(m.get("min_build_num", 999)) > 25:
        raise RuntimeError(f"min_build_num={m.get('min_build_num')} would break 2.2.25 OTA clients!")
    for key in ("changelog_ru", "changelog_en"):
        if not str(m.get(key, "")).strip():
            raise RuntimeError(f"Missing {key} in {manifest_path}")
    with zipfile.ZipFile(otacerts_zip, "r") as zf:
        names = sorted(zf.namelist())
        if names != ["storm_ota.x509.pem"]:
            raise RuntimeError(f"otacerts.zip must contain strictly storm_ota.x509.pem, got {names}")

    parts = m.get("parts") or []
    if not parts:
        raise RuntimeError("OTA manifest has 0 parts")
    total_sz = 0
    full_h = hashlib.sha256()
    for p in parts:
        name = p["name"]
        if "/" in name or "\\" in name or ".." in name:
            raise RuntimeError(f"Unsafe OTA part name: {name!r}")
        fp = rel_dir / name
        if not fp.is_file():
            raise FileNotFoundError(f"Missing split OTA part: {fp}")
        ph = hashlib.sha256()
        sz = 0
        with fp.open("rb") as f:
            while chunk := f.read(8 * 1024 * 1024):
                ph.update(chunk)
                full_h.update(chunk)
                sz += len(chunk)
        if sz != p["size"] or ph.hexdigest() != p["sha256"]:
            raise RuntimeError(f"Split part mismatch for {name}: sz={sz} vs {p['size']}, sha={ph.hexdigest()}")
        for u in p.get("urls", []):
            if not u.startswith("https://") or not u.endswith("/" + name):
                raise RuntimeError(f"Invalid OTA part URL: {u!r}")
        total_sz += sz
    if total_sz != m["payload_size"] or full_h.hexdigest() != m["payload_sha256"]:
        raise RuntimeError(
            f"Reassembled OTA parts mismatch: size={total_sz} vs {m['payload_size']}, "
            f"sha={full_h.hexdigest()} vs {m['payload_sha256']}"
        )
    print(f"OTA_MANIFEST_VERIFY_OK | version={m['version']} | parts={len(parts)} | sha256={full_h.hexdigest()[:16]}...")


def main() -> None:
    if len(sys.argv) != 2 or sys.argv[1] not in ("init-cert", "build"):
        raise SystemExit("Usage: python build_ota_payload.py [init-cert|build]")
    if sys.argv[1] == "init-cert":
        cmd_init_cert()
    else:
        cmd_build()


if __name__ == "__main__":
    main()
