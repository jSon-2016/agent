#!/usr/bin/env bash
# Linux/macOS：加载 .env 并启动 Spring Boot 后端
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

ENV_FILE="$ROOT/.env"
if [[ ! -f "$ENV_FILE" ]]; then
  if [[ -f "$ROOT/.env.example" ]]; then
    cp "$ROOT/.env.example" "$ENV_FILE"
    echo "已从 .env.example 创建 .env，请编辑后重新运行本脚本。"
    echo "  必填: DASHSCOPE_API_KEY"
    echo "  可选: DASHVECTOR_API_KEY, DASHVECTOR_ENDPOINT"
    exit 1
  fi
  echo "错误: 缺少 .env 与 .env.example" >&2
  exit 1
fi

# 加载 .env（忽略注释与空行，支持 KEY=value）
while IFS= read -r line || [[ -n "$line" ]]; do
  line="${line%%$'\r'}"
  [[ "$line" =~ ^[[:space:]]*# ]] && continue
  [[ -z "${line// /}" ]] && continue
  export "$line"
done < "$ENV_FILE"

echo "已加载环境变量: $ENV_FILE"

if [[ -z "${DASHSCOPE_API_KEY:-}" || "$DASHSCOPE_API_KEY" == *your-dashscope* ]]; then
  echo "警告: DASHSCOPE_API_KEY 未配置或为占位符，对话/向量化将失败。"
fi

if [[ -n "${DASHVECTOR_API_KEY:-}" && -n "${DASHVECTOR_ENDPOINT:-}" ]]; then
  echo "DashVector: 已配置，hybrid 向量检索可用"
else
  echo "DashVector: 未配置，RAG 将使用纯关键词检索"
fi

echo "启动后端 mvn spring-boot:run ..."
exec mvn spring-boot:run
