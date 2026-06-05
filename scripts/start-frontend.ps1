# Windows：启动 Vite 前端（开发模式）
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
Set-Location (Join-Path $Root 'frontend')

if (-not (Test-Path 'node_modules')) {
    Write-Host "首次运行，安装依赖 npm install ..."
    npm install
}

Write-Host "前端开发服务器 http://localhost:5173"
npm run dev
