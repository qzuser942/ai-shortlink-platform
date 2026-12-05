-- ============================================================================
-- AI ShortLink Platform · User Service 初始 RBAC 数据
-- 依据：DB-AISLP-001 4.9（2 个角色 + 15 条权限 + 按 permission_code 建立关联）
-- 说明：
--   1. 全部使用 INSERT IGNORE，脚本可重复执行（Flyway 与手工初始化两条路径都安全）。
--   2. 角色/权限关联通过编码查询 ID 建立，禁止硬编码自增 ID。
--   3. 新用户默认分配 ROLE_USER 由注册用例在本地事务中完成，不依赖本脚本。
-- ============================================================================
SET NAMES utf8mb4;
USE shortlink_user;

INSERT IGNORE INTO sys_role (role_code, role_name, description)
VALUES
('ROLE_USER', '普通用户', '普通平台用户'),
('ROLE_ADMIN', '管理员', '平台管理员');

INSERT IGNORE INTO sys_permission (permission_code, permission_name)
VALUES
('user:profile:read', '查看个人资料'),
('user:profile:update', '修改个人资料'),
('shortlink:create', '创建短链接'),
('shortlink:read', '查看短链接'),
('shortlink:update', '修改短链接'),
('shortlink:delete', '删除短链接'),
('shortlink:enable', '启用短链接'),
('shortlink:disable', '禁用短链接'),
('analytics:read', '查看统计数据'),
('ai:chat', 'AI 对话'),
('ai:analyze', 'AI 数据分析'),
('admin:user:manage', '用户管理'),
('admin:shortlink:manage', '短链接管理'),
('admin:risk:manage', '风险管理'),
('admin:system:manage', '系统管理');

-- ROLE_USER：个人资料 + 短链接全生命周期 + 统计查询 + AI 能力
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code IN (
    'user:profile:read',
    'user:profile:update',
    'shortlink:create',
    'shortlink:read',
    'shortlink:update',
    'shortlink:delete',
    'shortlink:enable',
    'shortlink:disable',
    'analytics:read',
    'ai:chat',
    'ai:analyze'
  )
WHERE r.role_code = 'ROLE_USER';

-- ROLE_ADMIN：全部 15 条权限
INSERT IGNORE INTO sys_role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p
  ON p.permission_code IN (
    'user:profile:read',
    'user:profile:update',
    'shortlink:create',
    'shortlink:read',
    'shortlink:update',
    'shortlink:delete',
    'shortlink:enable',
    'shortlink:disable',
    'analytics:read',
    'ai:chat',
    'ai:analyze',
    'admin:user:manage',
    'admin:shortlink:manage',
    'admin:risk:manage',
    'admin:system:manage'
  )
WHERE r.role_code = 'ROLE_ADMIN';
