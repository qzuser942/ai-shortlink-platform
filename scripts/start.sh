#!/usr/bin/env bash
# AI ShortLink Platform · 启动脚本（SRS 31.1）
# 用法：scripts/start.sh [infra|all]
#   infra —— 只起 MySQL/Redis/RabbitMQ/Nacos（IDE 内跑服务时用）
#   all   —— 起全栈（默认）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="${1:-all}"
COMPOSE_FILE="$ROOT/deploy/docker-compose.yml"

cd "$ROOT"

command -v docker >/dev/null 2>&1 || {
  echo "[ERROR] 未检测到 docker，请先安装 Docker Desktop / Docker Engine" >&2
  exit 1
}
docker compose version >/dev/null 2>&1 || {
  echo "[ERROR] 未检测到 docker compose v2" >&2
  exit 1
}

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "[INFO] 未找到 .env，已从 .env.example 生成"
fi

# 必填项校验：缺失或仍是 change-me 占位值时快速失败，避免用弱口令启动
required=(JWT_SECRET SERVICE_TOKEN MYSQL_ROOT_PASSWORD MYSQL_APP_PASSWORD RABBITMQ_PASSWORD VISITOR_HMAC_SECRET IP_HMAC_SECRET)
missing=()
for key in "${required[@]}"; do
  val="$(grep -E "^${key}=" .env | head -n1 | cut -d= -f2- | tr -d '\r' || true)"
  if [[ -z "${val}" || "${val}" == *change-me* ]]; then
    missing+=("${key}")
  fi
done
if (( ${#missing[@]} > 0 )); then
  echo "[ERROR] .env 中以下必填项缺失或仍是占位值：" >&2
  printf '  - %s\n' "${missing[@]}" >&2
  echo "        生成与填写方式见 docs/deployment/setup-guide.md 第 3.3 节" >&2
  exit 1
fi

DC=(docker compose --env-file "$ROOT/.env" -f "$COMPOSE_FILE")

case "$MODE" in
  infra)
    echo "[INFO] 启动基础设施（mysql / redis / rabbitmq / nacos）..."
    "${DC[@]}" up -d mysql redis rabbitmq nacos
    ;;
  all)
    echo "[INFO] 构建并启动全栈（首次构建约 5–10 分钟）..."
    "${DC[@]}" up -d --build
    ;;
  *)
    echo "用法：scripts/start.sh [infra|all]" >&2
    exit 2
    ;;
esac

echo "[INFO] 等待健康检查 ..."
"$ROOT/scripts/health-check.sh" --wait
