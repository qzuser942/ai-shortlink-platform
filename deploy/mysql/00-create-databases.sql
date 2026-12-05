-- ============================================================================
-- AI ShortLink Platform · 本地/测试环境建库与账号脚本（仅首次部署执行）
-- 生产环境应由 DBA 按最小权限单独授权，不要把本脚本用于生产
-- 四个逻辑库严格对应四个服务，禁止跨库访问；Redirect 不持有数据库
-- 账号与 docs/deployment/config-dictionary.md §3 的 MYSQL_USER 默认值一一对应
-- ============================================================================
CREATE DATABASE IF NOT EXISTS shortlink_user
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_link
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_analytics
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_ai
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 应用账号：每个服务一个，只授予本库权限
-- DML 为业务必需；CREATE/ALTER/INDEX/DROP/REFERENCES 供 Flyway 后续版本（V2+）执行迁移
CREATE USER IF NOT EXISTS 'aislp_user'@'%' IDENTIFIED BY 'aislp';
CREATE USER IF NOT EXISTS 'aislp_link'@'%' IDENTIFIED BY 'aislp';
CREATE USER IF NOT EXISTS 'aislp_analytics'@'%' IDENTIFIED BY 'aislp';
CREATE USER IF NOT EXISTS 'aislp_ai'@'%' IDENTIFIED BY 'aislp';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_user.* TO 'aislp_user'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_link.* TO 'aislp_link'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_analytics.* TO 'aislp_analytics'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
  ON shortlink_ai.* TO 'aislp_ai'@'%';

FLUSH PRIVILEGES;
