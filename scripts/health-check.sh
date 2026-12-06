#!/usr/bin/env bash
# AI ShortLink Platform · 健康检查脚本（SRS 31.1、SAD 15.1）
# 用法：scripts/health-check.sh [--wait] [--timeout 180]
#   检查 6 个部署单元的 /actuator/health（Compose 内网或本机映射端口均可）
set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WAIT=0
TIMEOUT=180

while [[ $# -gt 0 ]]; do
  case "$1" in
    --wait) WAIT=1; shift ;;
    --timeout) TIMEOUT="$2"; shift 2 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
done

# Compose 调用统一带上 .env（compose 文件中使用 ${VAR:?} 强校验）
DC=(docker compose -f "$ROOT/deploy/docker-compose.yml")
[[ -f "$ROOT/.env" ]] && DC=(docker compose --env-file "$ROOT/.env" -f "$ROOT/deploy/docker-compose.yml")

# 宿主机端口（IDE 运行）与 Compose 服务名（容器内运行）都尝试
declare -A NAMES=(
  [gateway]="aislp-gateway:8080"
  [user-service]="user-service:8081"
  [link-service]="link-service:8082"
  [redirect-service]="redirect-service:8083"
  [analytics-service]="analytics-service:8084"
  [ai-service]="ai-service:8085"
)
declare -A HOSTPORTS=(
  [gateway]=8080 [user-service]=8081 [link-service]=8082
  [redirect-service]=8083 [analytics-service]=8084 [ai-service]=8085
)

probe() {
  local svc="$1"
  local host_port="${HOSTPORTS[$svc]}"
  local url="http://127.0.0.1:${host_port}/actuator/health"
  if curl -fsS --max-time 2 "$url" 2>/dev/null | grep -q '"status":"UP"'; then
    echo "[UP  ] $svc  ($url)"
    return 0
  fi
  # 回退：容器内用 bash /dev/tcp 探测（JRE 镜像不含 wget/curl）
  if "${DC[@]}" exec -T "$svc" \
      sh -c "timeout 2 bash -c '</dev/tcp/127.0.0.1/${host_port}'" 2>/dev/null; then
    echo "[UP  ] $svc  (compose:${svc})"
    return 0
  fi
  echo "[DOWN] $svc"
  return 1
}

deadline=$(( $(date +%s) + TIMEOUT ))
while :; do
  fail=0
  for svc in "${!NAMES[@]}"; do
    probe "$svc" || fail=$((fail+1))
  done
  if [[ $fail -eq 0 ]]; then
    echo "---- ALL SERVICES UP ----"
    exit 0
  fi
  if [[ $WAIT -eq 0 || $(date +%s) -ge $deadline ]]; then
    echo "---- $fail 个服务未就绪 ----"
    exit 1
  fi
  echo "[WAIT] 还有 $fail 个服务未就绪，5s 后重试 ..."
  sleep 5
done
