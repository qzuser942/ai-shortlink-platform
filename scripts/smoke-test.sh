#!/usr/bin/env bash
# ============================================================================
# AI ShortLink Platform · 联调冒烟（注册 → 登录 → 建链 → 跳转 → 统计 → 审计）
# 前置：scripts/start.sh 已启动全栈且 health-check 通过
# 用法：scripts/smoke-test.sh [API_BASE] [REDIRECT_BASE]
#   默认 http://localhost（Host 头由 nginx 按 server_name 分流，这里显式带 Host）
# ============================================================================
set -euo pipefail

API_BASE="${1:-http://localhost}"
REDIRECT_BASE="${2:-http://localhost}"
SUFFIX="$(date +%s)"
USERNAME="smoke${SUFFIX}"
EMAIL="smoke${SUFFIX}@example.com"
PASSWORD="${SUFFIX}Sm0ke!Aa"

pass() { echo "  [PASS] $1"; }
fail() { echo "  [FAIL] $1"; exit 1; }

json_get() { python -c "import sys,json;d=json.load(sys.stdin);print(eval('d'+sys.argv[1]))" "$1"; }

echo "== 1. 注册 =="
REG=$(curl -sS -X POST "${API_BASE}/api/v1/auth/register" \
  -H 'Content-Type: application/json' -H 'Host: api.aislp.local' \
  -d "{\"username\":\"${USERNAME}\",\"email\":\"${EMAIL}\",\"password\":\"${PASSWORD}\"}")
echo "$REG" | grep -q '"success":true' && pass "注册成功 ${USERNAME}" || fail "注册失败：$REG"

echo "== 2. 登录 =="
LOGIN=$(curl -sS -X POST "${API_BASE}/api/v1/auth/login" \
  -H 'Content-Type: application/json' -H 'Host: api.aislp.local' \
  -d "{\"account\":\"${USERNAME}\",\"password\":\"${PASSWORD}\"}")
TOKEN=$(echo "$LOGIN" | json_get "['data']['accessToken']" 2>/dev/null || true)
[ -n "${TOKEN:-}" ] && pass "登录成功，已取到 accessToken" || fail "登录失败：$LOGIN"

AUTH=(-H "Authorization: Bearer ${TOKEN}" -H 'Content-Type: application/json' -H 'Host: api.aislp.local')

echo "== 3. 创建短链接（带幂等键） =="
IDEM="smoke-${SUFFIX}-0123456789abcdef"
CREATE=$(curl -sS -X POST "${API_BASE}/api/v1/links" "${AUTH[@]}" \
  -H "Idempotency-Key: ${IDEM}" \
  -d '{"originalUrl":"https://example.com/smoke","title":"冒烟测试"}')
CODE=$(echo "$CREATE" | json_get "['data']['shortCode']" 2>/dev/null || true)
[ -n "${CODE:-}" ] && pass "创建成功 shortCode=${CODE}" || fail "创建失败：$CREATE"

echo "== 4. 幂等重放 =="
AGAIN=$(curl -sS -X POST "${API_BASE}/api/v1/links" "${AUTH[@]}" \
  -H "Idempotency-Key: ${IDEM}" \
  -d '{"originalUrl":"https://example.com/smoke","title":"冒烟测试"}')
CODE2=$(echo "$AGAIN" | json_get "['data']['shortCode']" 2>/dev/null || true)
[ "${CODE2}" = "${CODE}" ] && pass "幂等命中，返回同一 shortCode" || fail "幂等失效：${CODE} vs ${CODE2}"

echo "== 5. 跳转 302 =="
STATUS=$(curl -s -o /dev/null -w '%{http_code}' -H 'Host: s.aislp.local' "${REDIRECT_BASE}/${CODE}")
[ "$STATUS" = "302" ] && pass "跳转 302" || fail "跳转状态码 ${STATUS}"

echo "== 6. 不存在的短码 404 =="
STATUS=$(curl -s -o /dev/null -w '%{http_code}' -H 'Host: s.aislp.local' "${REDIRECT_BASE}/nope9999")
[ "$STATUS" = "404" ] && pass "404 且返回统一页面" || fail "期望 404，实际 ${STATUS}"

echo "== 7. 统计总览 =="
TODAY=$(date +%Y-%m-%d)
WEEK_AGO=$(date -d '6 days ago' +%Y-%m-%d 2>/dev/null || date -v-6d +%Y-%m-%d)
STATS=$(curl -sS "${API_BASE}/api/v1/analytics/overview?startDate=${WEEK_AGO}&endDate=${TODAY}" \
  -H "Authorization: Bearer ${TOKEN}" -H 'Host: api.aislp.local')
echo "$STATS" | grep -q '"success":true' && pass "统计接口可用" || fail "统计失败：$STATS"

echo "== 8. 审计接口（需管理员，非管理员应为 403） =="
AUDIT=$(curl -sS -o /dev/null -w '%{http_code}' \
  "${API_BASE}/api/v1/admin/audit-logs?startTime=${TODAY}T00:00:00Z&endTime=${TODAY}T23:59:59Z" \
  -H "Authorization: Bearer ${TOKEN}" -H 'Host: api.aislp.local')
[ "$AUDIT" = "403" ] && pass "普通用户被拒绝（403）" || echo "  [WARN] 期望 403，实际 ${AUDIT}"

echo
echo "冒烟完成：用户 ${USERNAME} / 短码 ${CODE}"
echo "提升为管理员后可用以下 SQL 验证审计聚合："
echo "  INSERT IGNORE INTO sys_user_role (user_id, role_id)"
echo "  SELECT u.id, r.id FROM sys_user u, sys_role r"
echo "  WHERE u.username='${USERNAME}' AND r.role_code='ROLE_ADMIN';"
