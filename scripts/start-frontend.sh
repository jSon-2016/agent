#!/usr/bin/env bash
# Linux/macOS：启动 Vite 前端（开发模式）
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT/frontend"

if [[ ! -d node_modules ]]; then
  echo "首次运行，安装依赖 npm install ..."
  npm install
fi

echo "前端开发服务器 http://localhost:5173"
exec npm run dev
