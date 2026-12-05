#!/usr/bin/env bash
# AI ShortLink Platform · 备份脚本（SRS 31.1、SAD 18.1）
# 用法：scripts/backup.sh [输出目录]，默认 ./backups/yyyyMMdd-HHmmss
# 备份四个逻辑库；不备份 Redis（缓存可重建）与 RabbitMQ（消息非事实源）
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT="${1:-$ROOT/backups/$(date +%Y%m%d-%H%M%S)}"
mkdir -p "$OUT"

# shellcheck disable=SC1091
[[ -f "$ROOT/.env" ]] && source "$ROOT/.env"

ROOT_PASS="${MYSQL_ROOT_PASSWORD:-root}"

for db in shortlink_user shortlink_link shortlink_analytics shortlink_ai; do
  echo "[INFO] dumping $db ..."
  docker compose -f "$ROOT/deploy/docker-compose.yml" exec -T mysql \
    mysqldump -uroot -p"$ROOT_PASS" --single-transaction --routines --triggers "$db" \
    > "$OUT/$db.sql"
  gzip -f "$OUT/$db.sql"
done

echo "[INFO] 备份完成：$OUT"
ls -lh "$OUT"
