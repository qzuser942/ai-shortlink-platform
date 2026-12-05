-- ============================================================================
-- AI ShortLink Platform · 建库脚本（仅建库，不含任何口令）
-- 账号与授权在 05-create-app-users.sh 中按环境变量创建，避免口令进入 Git
-- 四个逻辑库严格对应四个服务，禁止跨库访问；Redirect 不持有数据库
-- ============================================================================
CREATE DATABASE IF NOT EXISTS shortlink_user
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_link
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_analytics
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS shortlink_ai
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
