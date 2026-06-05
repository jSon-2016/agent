# Windows：加载 .env 并启动 Spring Boot 后端
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
Set-Location $Root

$envFile = Join-Path $Root '.env'
if (-not (Test-Path $envFile)) {
    $example = Join-Path $Root '.env.example'
    if (Test-Path $example) {
        Copy-Item $example $envFile
        Write-Host "已从 .env.example 创建 .env，请编辑后重新运行本脚本。" -ForegroundColor Yellow
        Write-Host "  必填: DASHSCOPE_API_KEY"
        Write-Host "  可选: DASHVECTOR_API_KEY, DASHVECTOR_ENDPOINT"
        exit 1
    }
    Write-Error "缺少 .env 与 .env.example"
    exit 1
}

. (Join-Path $PSScriptRoot 'load-env.ps1') -EnvFile $envFile

if (-not $env:DASHSCOPE_API_KEY -or $env:DASHSCOPE_API_KEY -match 'your-dashscope') {
    Write-Host "警告: DASHSCOPE_API_KEY 未配置或为占位符，对话/向量化将失败。" -ForegroundColor Yellow
}

if ($env:DASHVECTOR_API_KEY -and $env:DASHVECTOR_ENDPOINT) {
    Write-Host "DashVector: 已配置，hybrid 向量检索可用"
} else {
    Write-Host "DashVector: 未配置，RAG 将使用纯关键词检索"
}

Write-Host "启动后端 mvn spring-boot:run ..."
mvn spring-boot:run
