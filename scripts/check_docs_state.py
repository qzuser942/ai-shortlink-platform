"""文档状态门禁：防止「代码已落地但文档仍写未实现」的漂移。

只校验**与实现状态直接冲突**的固定表述与事实，不判断是否应保留真实限制
（如 RETENTION_* 无定时清理、Testcontainers/springdoc 未实现）。
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
errors = []


def read(rel):
    path = os.path.join(ROOT, rel)
    if not os.path.exists(path):
        errors.append(f"缺少文件：{rel}")
        return ""
    with open(path, encoding="utf-8") as fh:
        return fh.read()


def forbid(rel, phrases):
    text = read(rel)
    for p in phrases:
        if p in text:
            errors.append(f"{rel} 仍含过时表述：{p}")


def require(rel, needles):
    text = read(rel).lower()
    for n in needles:
        if n.lower() not in text:
            errors.append(f"{rel} 缺少事实陈述：{n}")


def exists(rel):
    if not os.path.exists(os.path.join(ROOT, rel)):
        errors.append(f"缺少文件：{rel}")


# 1. 已知过时表述（本轮修正过的真实漂移）
forbidden = {
    "docs/DELIVERY-CHECKLIST.md": [
        "src/test 未建",
        "frontend 为 D-02 延后",
        "编码首周引入 springdoc",
        "推送后自动执行四个 job",
        "两个 Python 自检脚本",
        "三个 job 全绿",
    ],
    "docs/testing/testing.md": ["编码首周落地"],
    "docs/domain/DDD.md": ["待确认事项"],
    "docs/technical-design/TD.md": ["三 个 job 全绿", "三个 job 全绿"],
}
for rel, phrases in forbidden.items():
    forbid(rel, phrases)

# 2. 必须存在的事实陈述
require("docs/testing/testing.md", ["8.1 运行期回归清单", "partial=false", "PV=3"])
require("docs/architecture/SAD.md", ["provisioning/datasources/prometheus.yml", "D-02：已纳入 V1.0", "8 个"])
require("docs/deployment/config-dictionary.md", ["GRAFANA_ADMIN_PASSWORD", "RETENTION_*", "未实现定时清理任务"])
require("docs/deployment/setup-guide.md", ["GRAFANA_ADMIN_PASSWORD", "Grafana 11.3.0"])
require("docs/DELIVERY-CHECKLIST.md", ["22 例", "frontend", "五个 job", "StripPrefix=2"])
require("backend/gateway/src/main/resources/application.yml", ["StripPrefix=2"])

# 3. 真实文件与契约一致性
for rel in [
    "frontend/src/views/LandingView.vue",
    "frontend/public/assets/moments/moments.js",
    "deploy/grafana/dashboards/aislp-overview.json",
    "deploy/grafana/provisioning/datasources/prometheus.yml",
    "deploy/grafana/provisioning/dashboards/dashboards.yml",
    "backend/common/common-mq/src/main/java/com/aislp/mq/RabbitTopologyConfig.java",
    "backend/gateway/src/main/java/com/aislp/gateway/security/JwtRolesResolver.java",
    "scripts/check_frontend_contract.py",
    "scripts/check_secrets.py",
    "scripts/beta-seed.sh",
]:
    exists(rel)

views = os.path.join(ROOT, "frontend", "src", "views")
n_views = len([f for f in os.listdir(views) if f.endswith(".vue")]) if os.path.isdir(views) else 0
if n_views != 8:
    errors.append(f"frontend/src/views 实际 {n_views} 个页面，文档写 8 个")

user_yaml = read("docs/api/openapi/user-service.yaml")
if "permissionCodes" in user_yaml or "permissionIds" not in user_yaml:
    errors.append("user-service.yaml 的 AssignPermissionsRequest 字段应为 permissionIds")

ci = read(".github/workflows/ci.yml")
for script in [
    "check_contracts.py",
    "check_workspace.py",
    "check_secrets.py",
    "check_frontend_contract.py",
    "check_docs_state.py",
]:
    if script not in ci:
        errors.append(f"ci.yml contract job 未接入 {script}")

# 4. 结果
if errors:
    print(f"[FAIL] 文档状态检查发现 {len(errors)} 项：")
    for e in errors:
        print("  -", e)
    sys.exit(1)

print("[INFO] 文档状态检查：过时表述 0，事实陈述与实际文件全部匹配")
print("结论：ALL_OK")
