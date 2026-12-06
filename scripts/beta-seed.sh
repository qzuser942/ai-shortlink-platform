#!/usr/bin/env bash
# ============================================================================
# AI ShortLink Platform · Beta 造数脚本
# 作用：创建 1 个 Beta 管理员 + 3 条演示短链（生效 / 已禁用 / 即将过期），
#       并打印可直接发给测试同学的账号信息。
# 前置：scripts/start.sh 已启动全栈；deploy/.env 存在（读取 MYSQL_ROOT_PASSWORD）
# 用法：scripts/beta-seed.sh [API_BASE]
# ============================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
API_BASE="${1:-http://localhost}"
SUFFIX="$(date +%s)"
USERNAME="beta-admin-${SUFFIX}"
EMAIL="beta-admin-${SUFFIX}@example.com"
PASSWORD="${SUFFIX}Beta!Aa1"
COMPOSE_FILE="${ROOT}/deploy/docker-compose.yml"

# .env 统一放在仓库根目录（与 scripts/start.sh 一致）
if [ -f "${ROOT}/.env" ]; then
  # shellcheck disable=SC1091
  set -a; . "${ROOT}/.env"; set +a
fi

DC=(docker compose -f "${COMPOSE_FILE}")
if [ -f "${ROOT}/.env" ]; then
  DC=(docker compose --env-file "${ROOT}/.env" -f "${COMPOSE_FILE}")
fi

json_get() { python3 -c "import sys,json;d=json.load(sys.stdin);print(eval('d'+sys.argv[1]))" "$1"; }
fail() { echo "[FAIL] $1" >&2; exit 1; }

echo "== 1. 等待 API 就绪 =="
for i in $(seq 1 60); do
  code=$(curl -s -o /dev/null -w '%{http_code}' -X POST "${API_BASE}/api/v1/auth/login" \
    -H 'Content-Type: application/json' -H 'Host: api.aislp.local' -d '{}' || true)
  if [ "$code" != "000" ] && [ "$code" != "502" ] && [ "$code" != "503" ]; then
    echo "  API ready (http=$code)"; break
  fi
  [ "$i" = "60" ] && fail "API 未在 5 分钟内就绪"
  sleep 5
done

echo "== 2. 注册 Beta 管理员 =="
REG=$(curl -sS -X POST "${API_BASE}/api/v1/auth/register" \
  -H 'Content-Type: application/json' -H 'Host: api.aislp.local' \
  -d "{\"username\":\"${USERNAME}\",\"email\":\"${EMAIL}\",\"password\":\"${PASSWORD}\"}")
echo "$REG" | grep -q '"success":true' || fail "注册失败：$REG"
echo "  已创建 ${USERNAME}"

echo "== 3. 提升为 ROLE_ADMIN =="
: "${MYSQL_ROOT_PASSWORD:?需要 MYSQL_ROOT_PASSWORD（仓库根目录 .env）}"
"${DC[@]}" exec -T mysql \
  mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" -e "
    USE shortlink_user;
    INSERT IGNORE INTO sys_user_role (user_id, role_id)
    SELECT u.id, r.id FROM sys_user u JOIN sys_role r ON r.role_code = 'ROLE_ADMIN'
    WHERE u.username = '${USERNAME}';
  " >/dev/null
echo "  已授权 ROLE_ADMIN（重新登录后菜单出现「管理后台」）"

echo "== 4. 登录并创建演示短链 =="
LOGIN=$(curl -sS -X POST "${API_BASE}/api/v1/auth/login" \
  -H 'Content-Type: application/json' -H 'Host: api.aislp.local' \
  -d "{\"account\":\"${USERNAME}\",\"password\":\"${PASSWORD}\"}")
TOKEN=$(echo "$LOGIN" | json_get "['data']['accessToken']")
[ -n "${TOKEN}" ] || fail "登录失败：$LOGIN"

create_link() {
  local url="$1" title="$2" code="$3" expire="$4"
  curl -sS -X POST "${API_BASE}/api/v1/links" \
    -H "Authorization: Bearer ${TOKEN}" -H 'Content-Type: application/json' \
    -H 'Host: api.aislp.local' -H "Idempotency-Key: beta-${SUFFIX}-${code}" \
    -d "{\"originalUrl\":\"${url}\",\"title\":\"${title}\",\"customCode\":\"${code}\",\"expireAt\":${expire}}"
}

L1=$(create_link "https://example.com/docs" "Beta 文档入口" "beta${SUFFIX: -6}" null)
CODE1=$(echo "$L1" | json_get "['data']['shortCode']" 2>/dev/null || true)
if [ -z "${CODE1}" ] || [ "${CODE1}" = "None" ]; then
  fail "演示链创建失败：${L1}"
fi
echo "  生效链：${CODE1}"

L2=$(create_link "https://example.com/broken" "Beta 禁用示例" "off${SUFFIX: -6}" null)
CODE2=$(echo "$L2" | json_get "['data']['shortCode']" 2>/dev/null || true)
LINK2=$(echo "$L2" | json_get "['data']['linkId']" 2>/dev/null || true)
if [ -z "${CODE2}" ] || [ "${CODE2}" = "None" ] || [ -z "${LINK2}" ] || [ "${LINK2}" = "None" ]; then
  fail "禁用示例链创建失败：${L2}"
fi

curl -sS -X PUT "${API_BASE}/api/v1/links/${LINK2}/disable" \
  -H "Authorization: Bearer ${TOKEN}" -H 'Host: api.aislp.local' >/dev/null
echo "  禁用链：${CODE2}（用于验证 410）"

# 机器可读输出（供 CI 使用）：只写文件，不打印到 stdout，避免口令进入构建日志
if [ -n "${BETA_SEED_OUT:-}" ]; then
  umask 077
  cat > "${BETA_SEED_OUT}" <<ENVFILE
BETA_SEED_USERNAME=${USERNAME}
BETA_SEED_PASSWORD=${PASSWORD}
BETA_SEED_ACTIVE_CODE=${CODE1}
BETA_SEED_DISABLED_CODE=${CODE2}
ENVFILE
  echo "  机器可读结果已写入 ${BETA_SEED_OUT}"
fi

cat <<SUMMARY

============================================================
Beta 测试账号
  控制台   ${API_BASE}
  账号     ${USERNAME}
  密码     ${PASSWORD}
  角色     ROLE_ADMIN（可访问管理后台）
  生效短链 ${CODE1:-<创建失败>}  →  ${API_BASE}/${CODE1:-}
  禁用短链 ${CODE2:-<未创建>}    →  期望 410 + X-Error-Code: LINK_DISABLED
============================================================
后续动作：
  1) 用该账号登录，验证「数据总览」有数据需要先产生访问（curl 一次短链）
  2) 管理员菜单 → 审计日志，可看到 USER / LINK / AI 三域记录
  3) 若 AI 接口返回 503，请确认 .env 中 AI_API_KEY 是否已配置
SUMMARY
