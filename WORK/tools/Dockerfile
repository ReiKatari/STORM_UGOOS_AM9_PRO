# Unified multi-stage Dockerfile for STORM UGOOS AM9 PRO toolchain (am9pro-tools:v2)
# Build: docker build -t am9pro-tools:v2 WORK/tools
FROM ubuntu:24.04 AS erofs-builder

ENV DEBIAN_FRONTEND=noninteractive
ARG EROFS_TARBALL_SHA256=05eb4edebe11decce6ecb34e98d2f80c8cd283c2f2967d8ba7efd58418570514

RUN apt-get update && apt-get install -y --no-install-recommends \
    autoconf \
    automake \
    build-essential \
    ca-certificates \
    liblz4-dev \
    liblzma-dev \
    libtool \
    libzstd-dev \
    pkg-config \
    python3 \
    uuid-dev \
    zlib1g-dev \
    && rm -rf /var/lib/apt/lists/*

COPY deps/erofs-utils_1.8.10.orig.tar.gz /tmp/erofs-utils_1.8.10.orig.tar.gz
COPY patch_erofs.py /tmp/patch_erofs.py

RUN echo "${EROFS_TARBALL_SHA256}  /tmp/erofs-utils_1.8.10.orig.tar.gz" | sha256sum -c - \
    && mkdir -p /tmp/erofs-src \
    && tar -xf /tmp/erofs-utils_1.8.10.orig.tar.gz -C /tmp/erofs-src \
    && python3 /tmp/patch_erofs.py /tmp/erofs-src/erofs-utils-1.8.10 \
    && cd /tmp/erofs-src/erofs-utils-1.8.10 \
    && ./autogen.sh \
    && ./configure --prefix=/usr/local --enable-lz4 --enable-lzma --with-libzstd \
    && make -j2 \
    && make install

FROM ubuntu:24.04 AS runtime

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update && apt-get install -y --no-install-recommends \
    android-sdk-libsparse-utils \
    binutils \
    build-essential \
    bzip2 \
    ca-certificates \
    clang \
    cmake \
    cpio \
    curl \
    device-tree-compiler \
    e2fsprogs \
    file \
    git \
    gzip \
    jq \
    liblz4-1 \
    liblzma5 \
    libssl-dev \
    libuuid1 \
    libzstd1 \
    lz4 \
    openjdk-21-jdk-headless \
    pkg-config \
    python3 \
    python3-pip \
    shellcheck \
    squashfs-tools \
    unzip \
    xxd \
    xz-utils \
    zlib1g-dev \
    zstd \
    && rm -rf /var/lib/apt/lists/*

COPY --from=erofs-builder /usr/local/bin/mkfs.erofs /usr/local/bin/
COPY --from=erofs-builder /usr/local/bin/fsck.erofs /usr/local/bin/
COPY --from=erofs-builder /usr/local/bin/dump.erofs /usr/local/bin/

RUN mkdir -p /opt/tools/bin /opt/tools/apktool /opt/tools/jadx

COPY deps/avbtool.py deps/unpack_bootimg.py deps/mkbootimg.py /usr/local/bin/

RUN chmod +x /usr/local/bin/avbtool.py /usr/local/bin/unpack_bootimg.py /usr/local/bin/mkbootimg.py \
    && ln -sf /usr/local/bin/avbtool.py /usr/local/bin/avbtool

WORKDIR /work
