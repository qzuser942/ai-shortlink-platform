#!/usr/bin/env bash
# AI ShortLink Platform · 启动脚本（SRS 31.1）
# 用法：scripts/start.sh [infra|all]
#   infra —— 只起 MySQL/Redis/RabbitMQ/Nacos（IDE 内跑服务时用）
#   all   —— 起全栈（默认）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="${1:-all}"

cd "$ROOT"

if [[ ! -f .env ]]; then
  echo "[INFO] 未找到 .env，从 .env.example 生成"
  cp .env.example .env
fi

if ! docker compose version >/dev/null 2>&1; then
  echo "[ERROR] 未检测到 docker compose，请先安装 Docker Desktop / Docker Engine" >&2
  exit 1
fi

if [[ "$MODE" == "infra" ]]; then
  echo "[INFO] 启动基础设施 ..."
  docker compose up -d mysql redis rabbitmq nacos
else
  echo "[INFO] 构建并启动全栈（首次构建约 5-10 分钟）..."
  docker compose up -d --build
fi

echo "[INFO] 等待健康检查 ..."
"$ROOT/scripts/health-check.sh" --wait
