#!/usr/bin/env bash
# AI ShortLink Platform · 停止脚本（SRS 31.1）
# 用法：scripts/stop.sh [--volumes]
#   默认只停容器保留数据卷；--volumes 连数据卷一起删除（危险，需确认）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
COMPOSE_FILE="$ROOT/deploy/docker-compose.yml"
cd "$ROOT"

DC=(docker compose -f "$COMPOSE_FILE")
[[ -f "$ROOT/.env" ]] && DC=(docker compose --env-file "$ROOT/.env" -f "$COMPOSE_FILE")

if [[ "${1:-}" == "--volumes" ]]; then
  read -r -p "将删除全部数据卷（MySQL/Redis/RabbitMQ/Nacos/Prometheus），输入 YES 继续：" ans
  if [[ "$ans" != "YES" ]]; then
    echo "[INFO] 已取消"
    exit 0
  fi
  "${DC[@]}" down -v
else
  "${DC[@]}" down
fi
echo "[INFO] 已停止"
