#!/usr/bin/env bash
# 一键构建 Windows 安装包（Linux / macOS 上均可，跳过 wine）
#   npm run dist:win
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$(pwd)"

export ELECTRON_MIRROR="${ELECTRON_MIRROR:-https://cdn.npmmirror.com/binaries/electron/}"
export ELECTRON_BUILDER_BINARIES_MIRROR="${ELECTRON_BUILDER_BINARIES_MIRROR:-https://cdn.npmmirror.com/binaries/electron-builder-binaries/}"

echo "== 1/4 生成图标"
python3 tools/make_icon.py

echo "== 2/4 打包应用目录（不编辑 exe，避免依赖 wine）"
npx electron-builder --win --x64 --dir

echo "== 3/4 写入 exe 图标与版本信息"
node tools/patch_exe.mjs "dist/win-unpacked/行程足迹.exe" build/icon.ico

echo "== 4/4 编译 NSIS 安装包"
MAKENSIS="$(ls "$HOME"/.cache/electron-builder/nsis/*/linux/makensis | head -1)"
[ -x "$MAKENSIS" ] || { echo "找不到 makensis，先跑一次 electron-builder 让它下载 NSIS"; exit 1; }
"$MAKENSIS" -DROOT="$ROOT" tools/installer.nsi

VERSION="$(node -p "require('./package.json').version")"
mv -f dist/setup-tmp.exe "dist/行程足迹-${VERSION}-安装包.exe"
echo
echo "完成 → dist/行程足迹-${VERSION}-安装包.exe"
ls -lh "dist/行程足迹-${VERSION}-安装包.exe"
