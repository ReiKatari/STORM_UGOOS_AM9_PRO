FROM ubuntu:24.04

ENV DEBIAN_FRONTEND=noninteractive

RUN apt-get update && apt-get install -y --no-install-recommends \
    erofs-utils \
    e2fsprogs \
    android-sdk-libsparse-utils \
    device-tree-compiler \
    squashfs-tools \
    cpio \
    lz4 \
    zstd \
    gzip \
    xz-utils \
    bzip2 \
    file \
    xxd \
    binutils \
    unzip \
    python3 \
    python3-pip \
    git \
    curl \
    ca-certificates \
    openjdk-21-jre-headless \
    build-essential \
    zlib1g-dev \
    libssl-dev \
    pkg-config \
    clang \
    cmake \
    jq \
    && rm -rf /var/lib/apt/lists/*

RUN mkdir -p /opt/tools/bin /opt/tools/apktool /opt/tools/jadx

COPY deps/avbtool.py deps/unpack_bootimg.py deps/mkbootimg.py /usr/local/bin/

RUN chmod +x /usr/local/bin/avbtool.py /usr/local/bin/unpack_bootimg.py /usr/local/bin/mkbootimg.py \
    && ln -sf /usr/local/bin/avbtool.py /usr/local/bin/avbtool

WORKDIR /work
