#!/usr/bin/env bash
# Copyright (C) 2026 Daryan Kamaran Karim
# SPDX-License-Identifier: GPL-3.0-or-later
#
# Builds the ARM Mali GPU driver overlay (mesa-panvk.tgz) from source for Tessera Linux:
# open Mesa PanVK (Vulkan) talking to Android's mali_kbase (/dev/mali0), for Debian trixie
# arm64. Contains only libvulkan_panfrost.so and its Vulkan ICD manifest, unpacked alongside
# mesa-turnip.tgz's shared Zink, EGL and GLX libraries in /opt/tessera-gpu.
#
# Sources (both pinned):
#   - Mesa 26.3.0-devel commit from zenithblue-oss/panvk-kbase-android's sources.lock
#   - zenithblue-oss/panvk-kbase-android patch stack, from our mirror daryan044/panvk-kbase-android
#     (universal v6/v7/v9-v14, MIT + Mesa patch headers + GPL-2.0 WITH Linux-syscall-note kbase
#     UAPI headers)
#
# Cross-compiles inside the Debian trixie root used by scripts/gpu/build-mesa.sh (building
# the native mesa_clc/vtn_bindgen2/panfrost_compile host tools first):
#   sudo scripts/gpu/build-panvk.sh
# Or, on a Debian trixie host that already has the build packages installed (F-Droid):
#   TESSERA_ON_HOST=1 PANVK_PREFETCH_ONLY=1 scripts/gpu/build-panvk.sh   # prebuild (network)
#   TESSERA_ON_HOST=1 PANVK_OFFLINE=1 scripts/gpu/build-panvk.sh         # build (offline)
# Env: TRIXIE (default /opt/trixie), PANVK_JOBS (default nproc),
#      PANVK_PREFETCH_ONLY (1 = fetch and verify sources only),
#      PANVK_OFFLINE (1 = never touch network; fail if sources are not pre-staged),
#      PANVK_PATCHES_DIR (default $WORK/src/panvk-patches),
#      MESA_ARCHIVE (default $WORK/dl/mesa-$MESA_COMMIT.tar.bz2).
set -euo pipefail

PANVK_VERSION=${PANVK_VERSION:-26.3.0-devel}
PANVK_REVISION=t1
MESA_COMMIT=5a07217f034b3e50d8c7c7794f97a2df1742613b
# gitlab.freedesktop.org answers automated archive downloads with HTTP 429, so the same archive
# (byte for byte: git archive | bzip2 -9 of the commit) is kept with our patch mirror, first.
MESA_URLS="https://github.com/daryan044/panvk-kbase-android/releases/download/mesa-${MESA_COMMIT:0:7}/mesa-$MESA_COMMIT.tar.bz2 https://gitlab.freedesktop.org/mesa/mesa/-/archive/$MESA_COMMIT/mesa-$MESA_COMMIT.tar.bz2"
MESA_SHA256=9e3d3ee02fbbf074c29a7bcf7dbb319daf731fbfcb72b7a552a61d9e6c310840
# Our mirror of the files this build reads from zenithblue-oss/panvk-kbase-android at
# cf70e02b918e1864cbcd746a7fefa57b96c673ce, unchanged, so builds don't depend on another account.
PANVK_PATCHES_REPO=https://github.com/daryan044/panvk-kbase-android.git
PANVK_PATCHES_COMMIT=5cabc334867ad5a2c3b64cf0832c0ccbb42eafb5
PANVK_CSF_MAX=233
PANVK_WIP_MAX=175

TRIXIE=${TRIXIE:-/opt/trixie}
PREFIX=/opt/tessera-gpu
HERE=$(cd "$(dirname "$0")" && pwd)
OUT="$HERE/../../build/gpu/assets/gpu"
ON_HOST=${TESSERA_ON_HOST:-}
PREFETCH_ONLY=${PANVK_PREFETCH_ONLY:-}
OFFLINE=${PANVK_OFFLINE:-}
PATCHES_OVERRIDE=${PANVK_PATCHES_DIR:-}
ARCHIVE_OVERRIDE=${MESA_ARCHIVE:-}
JOBS=${PANVK_JOBS:-$(getconf _NPROCESSORS_ONLN 2>/dev/null || echo 4)}

if [ -n "$PREFETCH_ONLY" ] && [ -n "$OFFLINE" ]; then
  echo "PANVK_PREFETCH_ONLY=1 and PANVK_OFFLINE=1 cannot both be set" >&2
  exit 1
fi

if [ -n "$ON_HOST" ]; then
  mkdir -p "$HERE/../../build/panvk-work"
  WORK=$(cd "$HERE/../../build/panvk-work" && pwd)
  SCRIPT="$WORK/build-panvk-inner.sh"
else
  WORK="$TRIXIE/panvk-work"
  SCRIPT="$TRIXIE/build-panvk-inner.sh"
fi

if [ -z "$ON_HOST" ] && [ ! -x "$TRIXIE/usr/bin/apt-get" ]; then
  apt-get install -y debootstrap
  debootstrap --variant=buildd --include=ca-certificates trixie "$TRIXIE" http://deb.debian.org/debian
fi

cat > "$SCRIPT" <<EOF
set -euo pipefail
WORK=\$1
export GIT_AUTHOR_NAME=tessera-build
export GIT_AUTHOR_EMAIL=build@localhost
export GIT_COMMITTER_NAME=tessera-build
export GIT_COMMITTER_EMAIL=build@localhost

if [ -z "$ON_HOST" ] && [ -z "$OFFLINE" ]; then
  export DEBIAN_FRONTEND=noninteractive
  dpkg --add-architecture arm64
  apt-get update -qq
  apt-get install -y -qq --no-install-recommends \
    ca-certificates git curl bzip2 xz-utils patch \
    crossbuild-essential-arm64 meson ninja-build pkgconf pkgconf:arm64 bison flex \
    python3-mako python3-yaml python3-packaging python3-ply glslang-tools \
    llvm-dev libclang-dev libclang-cpp19-dev libclc-19-dev libclc-19 \
    libllvmspirvlib-19-dev spirv-tools libelf-dev \
    libdrm-dev libexpat1-dev zlib1g-dev libzstd-dev \
    libdrm-dev:arm64 libexpat1-dev:arm64 zlib1g-dev:arm64 libzstd-dev:arm64 \
    libx11-dev:arm64 libxext-dev:arm64 libxfixes-dev:arm64 libxrandr-dev:arm64 libxxf86vm-dev:arm64 \
    libxshmfence-dev:arm64 libx11-xcb-dev:arm64 libxcb1-dev:arm64 libxcb-glx0-dev:arm64 libxcb-shm0-dev:arm64 \
    libxcb-dri3-dev:arm64 libxcb-present-dev:arm64 libxcb-randr0-dev:arm64 libxcb-sync-dev:arm64 \
    libxcb-xfixes0-dev:arm64 libxcb-keysyms1-dev:arm64 >/dev/null
fi

retry() {
  local attempts=\$1 delay=\$2 n=1
  shift 2
  until "\$@"; do
    if [ "\$n" -ge "\$attempts" ]; then
      return 1
    fi
    echo "attempt \$n/\$attempts failed, retrying in \${delay}s: \$*" >&2
    sleep "\$delay"
    n=\$((n + 1))
    delay=\$((delay * 2))
  done
}

mkdir -p "\$WORK/src" "\$WORK/dl"

PATCHES="${PATCHES_OVERRIDE:-\$WORK/src/panvk-patches}"
clone_panvk_patches() {
  rm -rf "\$PATCHES"
  git clone --quiet --depth 1 --single-branch --no-tags --filter=blob:none --sparse "$PANVK_PATCHES_REPO" "\$PATCHES"
  git -C "\$PATCHES" sparse-checkout set --no-cone \
    /sources.lock /LICENSES \
    /patches/common /patches/android /patches/kbase-common /patches/app-loader \
    /patches/wsi /patches/csf /patches/csf-v11 /patches/jm-v9 /patches/jm-v7 /patches/jm-v7-wip
  git -C "\$PATCHES" fetch --quiet --depth 1 origin "$PANVK_PATCHES_COMMIT"
  git -C "\$PATCHES" checkout --quiet --detach "$PANVK_PATCHES_COMMIT"
}

if [ -d "\$PATCHES/.git" ]; then
  if [ "\$(git -C "\$PATCHES" rev-parse HEAD 2>/dev/null || true)" != "$PANVK_PATCHES_COMMIT" ]; then
    if [ -n "$OFFLINE" ]; then
      echo "PANVK_OFFLINE=1: \$PATCHES HEAD != $PANVK_PATCHES_COMMIT" >&2; exit 1
    fi
    retry 3 10 clone_panvk_patches
  fi
elif [ -f "\$PATCHES/sources.lock" ]; then
  echo "Using pre-staged non-git panvk-patches at \$PATCHES"
else
  if [ -n "$OFFLINE" ]; then
    echo "PANVK_OFFLINE=1: pre-staged panvk-patches missing at \$PATCHES" >&2; exit 1
  fi
  retry 3 10 clone_panvk_patches
fi

if [ -d "\$PATCHES/.git" ]; then
  [ "\$(git -C "\$PATCHES" rev-parse HEAD)" = "$PANVK_PATCHES_COMMIT" ] || {
    echo "panvk-patches HEAD mismatch" >&2; exit 1;
  }
fi

LOCK_COMMIT=\$(python3 -c "import json;print(json.load(open('\$PATCHES/sources.lock'))['mesaCommit'])")
[ "\$LOCK_COMMIT" = "$MESA_COMMIT" ] || {
  echo "sources.lock mesaCommit (\$LOCK_COMMIT) != pinned ($MESA_COMMIT)" >&2; exit 1;
}
LOCK_VERSION=\$(python3 -c "import json;print(json.load(open('\$PATCHES/sources.lock'))['mesaVersion'])")
[ "\$LOCK_VERSION" = "$PANVK_VERSION" ] || {
  echo "sources.lock mesaVersion (\$LOCK_VERSION) != pinned ($PANVK_VERSION)" >&2; exit 1;
}

ARCHIVE="${ARCHIVE_OVERRIDE:-\$WORK/dl/mesa-$MESA_COMMIT.tar.bz2}"
if [ ! -f "\$ARCHIVE" ]; then
  if [ -n "$OFFLINE" ]; then
    echo "PANVK_OFFLINE=1: Mesa archive missing at \$ARCHIVE" >&2; exit 1
  fi
  mkdir -p "\$(dirname "\$ARCHIVE")"
  got=
  for url in $MESA_URLS; do
    if retry 3 10 curl -fsSL --connect-timeout 30 --max-time 600 "\$url" -o "\$ARCHIVE.tmp"; then got=1; break; fi
  done
  [ -n "\$got" ] || { echo "couldn't download Mesa $MESA_COMMIT" >&2; exit 1; }
  mv -f "\$ARCHIVE.tmp" "\$ARCHIVE"
fi
ACTUAL_SHA=\$(sha256sum "\$ARCHIVE" | cut -d' ' -f1)
[ "\$ACTUAL_SHA" = "$MESA_SHA256" ] || {
  echo "checksum mismatch for \$ARCHIVE: got \$ACTUAL_SHA expected $MESA_SHA256" >&2
  [ -n "$ARCHIVE_OVERRIDE" ] || rm -f "\$ARCHIVE"
  exit 1
}

if [ -n "$PREFETCH_ONLY" ]; then
  echo "PanVK sources ready in \$WORK (patches=\$PATCHES, archive=\$ARCHIVE)"
  exit 0
fi

MESA="\$WORK/src/mesa-panvk"
STAMP="\$WORK/src/.patched-$PANVK_PATCHES_COMMIT"
if [ ! -f "\$STAMP" ]; then
  rm -rf "\$MESA" && mkdir -p "\$MESA"
  tar -xjf "\$ARCHIVE" -C "\$MESA" --strip-components=1

  git -C "\$MESA" init -q
  git -C "\$MESA" add -A
  git -C "\$MESA" commit -q --no-verify -m "mesa base $MESA_COMMIT"

  # Mirror panvk-kbase-android/scripts/prepare-rc5-tree.sh (strict: fail on drift/offset/fuzz).
  strict_check() {
    local p=\$1 rc="" vout
    git -C "\$MESA" apply --check "\$p" 2>/dev/null || rc="--recount"
    if ! vout=\$(git -C "\$MESA" apply \$rc --check -v "\$p" 2>&1); then
      echo "\$vout" >&2
      echo "PATCH-DRIFT: \$p does not apply" >&2
      exit 1
    fi
    if echo "\$vout" | grep -qiE 'offset|fuzz'; then
      echo "\$vout" | grep -iE 'offset|fuzz|Checking' >&2
      echo "PATCH-DRIFT: \$p applies only with offset/fuzz" >&2
      exit 1
    fi
    echo "\$rc"
  }

  N=0
  for fam in common android kbase-common app-loader wsi csf csf-v11 jm-v9 jm-v7; do
    for p in "\$PATCHES"/patches/"\$fam"/*.patch; do
      [ -e "\$p" ] || continue
      b=\$(basename "\$p")
      if [ "\$fam" = csf-v11 ] && (( 10#\${b%%-*} > 10#$PANVK_CSF_MAX )); then continue; fi
      rc=\$(strict_check "\$p")
      git -C "\$MESA" apply \$rc "\$p"
      git -C "\$MESA" add -A
      git -C "\$MESA" commit -q --no-verify -m "series: \$fam/\$b"
      N=\$((N+1))
    done
    if [ -d "\$PATCHES/patches/\$fam/files" ]; then
      (cd "\$PATCHES/patches/\$fam/files" && find . -type f ! -name README -print0 | tar --null -cf - -T -) | (cd "\$MESA" && tar -xf -)
      git -C "\$MESA" add -A
      git -C "\$MESA" commit -q --no-verify --allow-empty -m "series: \$fam/files"
    fi
  done

  M=0
  LAST=""
  for p in "\$PATCHES"/patches/jm-v7-wip/0*.patch; do
    [ -e "\$p" ] || continue
    b=\$(basename "\$p")
    (( 10#\${b%%-*} <= 10#$PANVK_WIP_MAX )) || continue
    if ! vout=\$(git -C "\$MESA" apply --check -v "\$p" 2>&1); then
      echo "\$vout" >&2
      echo "WIP-CONFLICT: \$b" >&2
      exit 1
    fi
    if echo "\$vout" | grep -qiE 'offset|fuzz'; then
      echo "\$vout" | grep -iE 'offset|fuzz|Checking' >&2
      echo "WIP-DRIFT: \$b applies only with offset/fuzz" >&2
      exit 1
    fi
    git -C "\$MESA" am -q "\$p"
    M=\$((M+1))
    LAST=\${b%%-*}
  done
  [ -z "\$LAST" ] || printf 'p%s\n' "\$LAST" > "\$MESA/.panvk-patchlevel"
  touch "\$STAMP"
  echo "PanVK patch series applied: base=\$N wip=\$M last=p\$LAST"
fi

# 1) Build native host shader codegen tools required when cross-compiling PanVK.
HT="\$WORK/host-tools"
if [ ! -x "\$HT/bin/mesa_clc" ] || [ ! -x "\$HT/bin/vtn_bindgen2" ] || [ ! -x "\$HT/bin/panfrost_compile" ]; then
  rm -rf "\$HT"
  meson setup "\$HT" "\$MESA" \
    -Dbuildtype=release -Dgallium-drivers= -Dvulkan-drivers=panfrost \
    -Dplatforms= -Dglx=disabled -Degl=disabled -Dgbm=disabled \
    -Dopengl=false -Dgles1=disabled -Dgles2=disabled \
    -Dmesa-clc=enabled -Dinstall-mesa-clc=true \
    -Dprecomp-compiler=enabled -Dinstall-precomp-compiler=true \
    -Dllvm=enabled -Dzstd=disabled
  ninja -j"$JOBS" -C "\$HT" \
    src/compiler/clc/mesa_clc \
    src/compiler/spirv/vtn_bindgen2 \
    src/panfrost/clc/panfrost_compile
  mkdir -p "\$HT/bin"
  for tool in src/compiler/clc/mesa_clc src/compiler/spirv/vtn_bindgen2 src/panfrost/clc/panfrost_compile; do
    ln -sf "../\$tool" "\$HT/bin/\$(basename "\$tool")"
  done
fi

# 2) Cross-compile arm64 glibc PanVK (X11 only: no Wayland, no Android stubs).
cat > "\$WORK/src/arm64.cross" <<CROSS
[binaries]
c = 'aarch64-linux-gnu-gcc'
cpp = 'aarch64-linux-gnu-g++'
ar = 'aarch64-linux-gnu-ar'
strip = 'aarch64-linux-gnu-strip'
pkg-config = 'aarch64-linux-gnu-pkg-config'
[host_machine]
system = 'linux'
cpu_family = 'aarch64'
cpu = 'aarch64'
endian = 'little'
CROSS

BDIR="\$WORK/build-panvk"
rm -rf "\$BDIR"
PATH="\$HT/bin:\$PATH" meson setup "\$BDIR" "\$MESA" \
  --cross-file "\$WORK/src/arm64.cross" \
  --prefix=$PREFIX --libdir=lib --buildtype=release -Db_ndebug=true \
  -Dplatforms=x11 \
  -Dgallium-drivers= \
  -Dvulkan-drivers=panfrost -Dpanfrost-kmds=kbase \
  -Dmesa-clc=system -Dprecomp-compiler=system \
  -Dxlib-lease=disabled \
  -Degl=disabled -Dgles1=disabled -Dgles2=disabled -Dopengl=false \
  -Dglx=disabled -Dgbm=disabled -Dllvm=disabled \
  -Dvalgrind=disabled -Dlibunwind=disabled -Dzstd=disabled \
  -Dvideo-codecs= -Dtools= -Dvulkan-layers=
PATH="\$HT/bin:\$PATH" ninja -j"$JOBS" -C "\$BDIR"

SO=\$(find "\$BDIR" -name libvulkan_panfrost.so | head -n1)
[ -n "\$SO" ] || { echo "libvulkan_panfrost.so not produced" >&2; exit 1; }

# Verify architecture, glibc ABI, kbase backend, ICD exports, and absence of stubs/Wayland.
aarch64-linux-gnu-readelf -h "\$SO" | grep -q 'Machine:.*AArch64' || { echo "not an AArch64 ELF" >&2; exit 1; }
aarch64-linux-gnu-readelf --version-info "\$SO" | grep -q 'GLIBC_' || { echo "not glibc-linked" >&2; exit 1; }
aarch64-linux-gnu-readelf -s "\$SO" 2>/dev/null | grep -q 'kbase_kmod_ops' || aarch64-linux-gnu-strings "\$SO" | grep -q 'kbase_kmod' || {
  echo "kbase symbols missing in \$SO" >&2; exit 1;
}
if aarch64-linux-gnu-readelf -s "\$SO" 2>/dev/null | grep -qE '(panfrost_kmod_ops|panthor_kmod_ops)'; then
  echo "unexpected panfrost/panthor kmod ops in \$SO" >&2; exit 1;
fi
NEEDED=\$(aarch64-linux-gnu-readelf -d "\$SO" | grep NEEDED)
echo "=== DT_NEEDED for libvulkan_panfrost.so ==="
echo "\$NEEDED"
if echo "\$NEEDED" | grep -qiE 'SPIRV-Tools|wayland'; then
  echo "unexpected SPIRV-Tools/Wayland dependency in \$SO" >&2; exit 1;
fi
for sym in vk_icdGetInstanceProcAddr vk_icdNegotiateLoaderICDInterfaceVersion; do
  aarch64-linux-gnu-nm -D --defined-only "\$SO" | grep -qw "\$sym" || {
    echo "missing ICD export \$sym in \$SO" >&2; exit 1;
  }
done

rm -rf "\$WORK/stage"
mkdir -p "\$WORK/stage$PREFIX/lib" "\$WORK/stage$PREFIX/share/vulkan/icd.d"
cp "\$SO" "\$WORK/stage$PREFIX/lib/libvulkan_panfrost.so"
aarch64-linux-gnu-strip --strip-unneeded "\$WORK/stage$PREFIX/lib/libvulkan_panfrost.so"

GEN_ICD=\$(find "\$BDIR" -name 'panfrost_icd.*.json' | head -n1)
[ -n "\$GEN_ICD" ] || { echo "panfrost_icd json not produced" >&2; exit 1; }
cat "\$GEN_ICD"
python3 - "\$GEN_ICD" "\$WORK/stage$PREFIX/share/vulkan/icd.d/panfrost_icd.aarch64.json" "$PREFIX/lib/libvulkan_panfrost.so" <<'PY'
import json, sys
src, dst, lib = sys.argv[1:4]
data = json.load(open(src))
data["ICD"]["library_path"] = lib
with open(dst, "w") as f:
    json.dump(data, f, indent=4)
    f.write("\n")
PY
EOF

mkdir -p "$WORK"
if [ -n "$ON_HOST" ]; then
  bash "$SCRIPT" "$WORK"
else
  cp /etc/resolv.conf "$TRIXIE/etc/resolv.conf"
  mountpoint -q "$TRIXIE/proc" || mount -t proc proc "$TRIXIE/proc"
  trap 'umount "$TRIXIE/proc" 2>/dev/null || true' EXIT
  chroot "$TRIXIE" /bin/bash /build-panvk-inner.sh /panvk-work
fi

if [ -n "$PREFETCH_ONLY" ]; then
  exit 0
fi

mkdir -p "$OUT"
tar --format=ustar -C "$WORK/stage" -czf "$OUT/mesa-panvk.tgz" "${PREFIX#/}"
# Bump PANVK_REVISION when the patches or pinned commits change, so phones unpack the new build.
echo "$PANVK_VERSION-$PANVK_REVISION" > "$OUT/VERSION-panvk"
ls -lh "$OUT"
