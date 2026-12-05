#!/usr/bin/env bash
# ============================================================================
# AI ShortLink Platform · 应用账号初始化（容器首次启动执行）
# 口令来自环境变量 MYSQL_APP_PASSWORD，仓库中不保存任何口令
# 每个服务一个账号，仅授予本库权限：DML + Flyway 所需 DDL
# 生产环境请由 DBA 按最小权限单独授权，并为每个服务使用不同口令
# ============================================================================
set -euo pipefail

: "${MYSQL_APP_PASSWORD:?MYSQL_APP_PASSWORD 必须通过环境变量注入}"
: "${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD 必须通过环境变量注入}"

case "${MYSQL_APP_PASSWORD}" in
  *"'"*)
    echo "[FATAL] MYSQL_APP_PASSWORD 不能包含单引号" >&2
    exit 1
    ;;
esac

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE USER IF NOT EXISTS 'aislp_user'@'%'      IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
CREATE USER IF NOT EXISTS 'aislp_link'@'%'      IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
CREATE USER IF NOT EXISTS 'aislp_analytics'@'%' IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
CREATE USER IF NOT EXISTS 'aislp_ai'@'%'        IDENTIFIED BY '${MYSQL_APP_PASSWORD}';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_user.*      TO 'aislp_user'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_link.*      TO 'aislp_link'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_analytics.* TO 'aislp_analytics'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_ai.*        TO 'aislp_ai'@'%';

FLUSH PRIVILEGES;
SQL

echo "[OK] 应用账号创建完成（口令来自环境变量）"
