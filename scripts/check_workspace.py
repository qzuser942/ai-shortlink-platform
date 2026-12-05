"""工程一致性自检（交付前终检）。

检查项：
1. 根 POM 的 <module> 与磁盘目录一一对应，子模块 parent/artifactId 正确；
2. deploy/mysql/*.sql 与 Flyway 脚本内容一致（避免两套 DDL 漂移）；
3. docs/ 下的文档副本与工作区原始文档一致（原始文档不存在时跳过并告警）；
4. docs/api/openapi 的接口集合覆盖 API 设计文档中的端点；
5. application.yml 中的 app.* 键与配置字典登记一致；
6. 各服务数据源默认账号与 deploy/mysql/00-create-databases.sql 创建的账号一致；
7. docker-compose.yml 引用的本地挂载文件均存在。

用法：python scripts/check_workspace.py
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORKSPACE = os.path.dirname(ROOT)
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
METHODS = ("get", "post", "put", "delete", "patch")

problems = []
notes = []


def fail(msg):
    problems.append(msg)
    print(f"[FAIL] {msg}")


def ok(msg):
    print(f"[OK  ] {msg}")


def skip(msg):
    print(f"[SKIP] {msg}")


def rel(p):
    return os.path.relpath(p, ROOT).replace("\\", "/")


def step(title):
    print(f"=== {title} ===")
    before = len(problems)
    return before


def done(title, before):
    if len(problems) == before:
        ok(f"{title} 通过")


# ---------- 1：POM 结构 ----------
def check_poms():
    root_pom = os.path.join(ROOT, "pom.xml")
    tree = ET.parse(root_pom)
    modules = [m.text.strip() for m in tree.getroot().findall("m:modules/m:module", NS)]
    on_disk = []
    for module in modules:
        p = os.path.join(ROOT, module.replace("/", os.sep))
        if not os.path.isdir(p):
            fail(f"根 POM 声明了不存在的模块：{module}")
        else:
            on_disk.append(module)

    declared = set(modules)
    for dirpath, _, filenames in os.walk(os.path.join(ROOT, "backend")):
        if "pom.xml" in filenames:
            mod = os.path.relpath(dirpath, ROOT).replace("\\", "/")
            if mod not in declared:
                fail(f"磁盘存在但未在根 POM 声明：{mod}")

    artifact_ids = {}
    for module in on_disk:
        pom = os.path.join(ROOT, module.replace("/", os.sep), "pom.xml")
        t = ET.parse(pom)
        r = t.getroot()
        aid = r.findtext("m:artifactId", namespaces=NS)
        artifact_ids[aid] = module
        parent = r.find("m:parent", NS)
        rp = parent.findtext("m:relativePath", namespaces=NS) if parent is not None else None
        if not rp:
            fail(f"{module} 缺少 parent.relativePath")
            continue
        expected = os.path.normpath(os.path.join(os.path.dirname(pom), rp))
        if os.path.normpath(expected) != os.path.normpath(root_pom):
            fail(f"{module} parent.relativePath 指向错误：{rp}")

    dm_aids = [
        d.findtext("m:artifactId", namespaces=NS)
        for d in tree.getroot().findall("m:dependencyManagement/m:dependencies/m:dependency", NS)
        if (d.findtext("m:groupId", namespaces=NS) or "").startswith("com.aislp")
    ]
    missing = [a for a in dm_aids if a not in artifact_ids]
    if missing:
        fail(f"dependencyManagement 引用了不存在的内部模块：{missing}")
    print(f"[INFO] 根 POM 模块数={len(modules)}，dependencyManagement 内部构件={len(dm_aids)}")
    return artifact_ids


# ---------- 2：SQL 同源 ----------
def check_sql_same():
    pairs = {
        "user": "user-service",
        "link": "link-service",
        "analytics": "analytics-service",
        "ai": "ai-service",
    }
    for db, svc in pairs.items():
        a = os.path.join(ROOT, "deploy", "mysql", f"{db}.sql")
        b = os.path.join(
            ROOT, "backend", svc, "src", "main", "resources", "db", "migration", "V1__init.sql"
        )
        if not (os.path.exists(a) and os.path.exists(b)):
            fail(f"{db}: 缺少 SQL 文件")
            continue
        ta = open(a, encoding="utf-8").read().replace("\r\n", "\n")
        tb = open(b, encoding="utf-8").read().replace("\r\n", "\n")
        if ta != tb:
            fail(f"{db}: deploy 与 Flyway 脚本不一致")
        else:
            ok(f"{db}.sql 与 Flyway V1 完全一致")


# ---------- 3：文档副本 ----------
DOC_MAP = {
    "requirements/SRS.md": "AI + 短链接系统——企业级软件需求规格说明书（SRS）.md",
    "architecture/SAD.md": "AI ShortLink Platform 企业级系统架构设计说明书（SAD）.md",
    "domain/DDD.md": "AI ShortLink Platform 企业级领域驱动设计说明书（DDD）.md",
    "database/DB-Design.md": "AI ShortLink Platform 企业级数据库详细设计说明书（DB Design）.md",
    "api/API-Design.md": "AI ShortLink Platform 后续实施：API Design（接口详细设计）.md",
    "technical-design/TD.md": "AI ShortLink Platform 企业级核心技术详细设计说明书（TD）.md",
}


def check_docs_copy():
    """docs/ 是唯一事实源时（无工作区原文）无法做副本比对，按 SKIP 处理而不是失败。"""
    compared = 0
    for dst, src in DOC_MAP.items():
        a = os.path.join(ROOT, "docs", dst.replace("/", os.sep))
        b = os.path.join(WORKSPACE, src)
        if not os.path.exists(a):
            fail(f"docs/{dst} 不存在")
            continue
        if not os.path.exists(b):
            continue
        ta = open(a, encoding="utf-8").read().replace("\r\n", "\n")
        tb = open(b, encoding="utf-8").read().replace("\r\n", "\n")
        compared += 1
        if ta != tb:
            fail(f"docs/{dst} 与工作区原文不一致（需重新同步）")
    if compared == 0:
        skip(f"未找到工作区原始文档，副本比对跳过（docs/ 为唯一事实源，共 {len(DOC_MAP)} 份）")
    else:
        ok(f"已完成 {compared} 份文档副本比对")


# ---------- 4：OpenAPI 覆盖度 ----------
PATH_RE = re.compile(r"`?(/(?:api/v1|internal/v1)[A-Za-z0-9_\-/{}.]*)`?")


def normalize_path(p):
    p = p.split("?")[0].rstrip("/")
    p = re.sub(r"\{[^}]+\}", "{}", p)
    for prefix in ("/api/v1", "/internal/v1"):
        if p.startswith(prefix):
            p = p[len(prefix):]
    return p.lstrip("/")


def collect_doc_paths(api_doc):
    text = open(api_doc, encoding="utf-8").read()
    start = text.find("# **五、User Service API 详细设计**")
    end = text.find("# **十二、")
    seg = text[start:end] if (start > 0 and end > start) else text
    paths = set()
    for line in seg.splitlines():
        if "移除" in line or "不再提供" in line:
            continue
        for m in PATH_RE.finditer(line):
            p = m.group(1)
            if "{" in p or re.search(r"/[a-z\-]+$", p):
                paths.add(normalize_path(p))
    paths.discard("")
    if re.search(r"GET /\{shortCode\}", seg):
        paths.add("{}")
    return paths


def collect_spec_paths(api_dir):
    import yaml

    found = {}
    for name in sorted(os.listdir(api_dir)):
        if not name.endswith(".yaml"):
            continue
        doc = yaml.safe_load(open(os.path.join(api_dir, name), encoding="utf-8"))
        for p in (doc.get("paths") or {}):
            found[normalize_path(p)] = name
    return found


def check_openapi_coverage():
    doc = collect_doc_paths(os.path.join(ROOT, "docs", "api", "API-Design.md"))
    spec = collect_spec_paths(os.path.join(ROOT, "docs", "api", "openapi"))
    missing = [p for p in sorted(doc) if p not in spec]
    extra = [p for p in spec if p not in doc]
    if missing:
        fail(f"OpenAPI 缺少文档中的端点 {len(missing)} 个：{missing[:8]}")
    else:
        ok(f"OpenAPI 覆盖文档端点（{len(doc)} 个）")
    if extra:
        notes.append(f"OpenAPI 多出 {len(extra)} 个文档未列端点：{extra[:8]}")


# ---------- 5：配置字典覆盖 ----------
def check_config_dict():
    import yaml

    dict_path = os.path.join(ROOT, "docs", "deployment", "config-dictionary.md")
    text = open(dict_path, encoding="utf-8").read()
    total_keys = 0
    for svc in ["gateway", "user-service", "link-service", "redirect-service",
                "analytics-service", "ai-service"]:
        p = os.path.join(ROOT, "backend", svc, "src", "main", "resources", "application.yml")
        doc = yaml.safe_load(open(p, encoding="utf-8"))
        missing = []

        def walk(node, prefix=""):
            if isinstance(node, dict):
                for k, v in node.items():
                    key = f"{prefix}{k}"
                    if not isinstance(v, dict):
                        yield key
                    yield from walk(v, key + ".")

        for key in walk(doc):
            if key.startswith("app."):
                total_keys += 1
                leaf = key.split(".")[-1]
                if key not in text and leaf not in text:
                    missing.append(key)
        if missing:
            fail(f"{svc}: 存在未在配置字典登记的 app.* 键 {missing[:6]}")
    ok(f"app.* 配置项登记校验完成（累计 {total_keys} 项）")


# ---------- 6：数据源默认账号一致性 ----------
def check_db_accounts():
    import yaml

    sql = open(os.path.join(ROOT, "deploy", "mysql", "00-create-databases.sql"), encoding="utf-8").read()
    user_script = os.path.join(ROOT, "deploy", "mysql", "05-create-app-users.sh")
    if os.path.exists(user_script):
        sql += "\n" + open(user_script, encoding="utf-8").read()
    accounts = set(re.findall(r"CREATE USER IF NOT EXISTS '([^']+)'@", sql, re.IGNORECASE))
    if not accounts:
        fail("00-create-databases.sql 中未解析到应用账号")
        return

    services = {
        "user-service": "shortlink_user",
        "link-service": "shortlink_link",
        "analytics-service": "shortlink_analytics",
        "ai-service": "shortlink_ai",
    }
    for svc in services:
        p = os.path.join(ROOT, "backend", svc, "src", "main", "resources", "application.yml")
        doc = yaml.safe_load(open(p, encoding="utf-8"))
        raw = str(doc["spring"]["datasource"]["username"])
        m = re.search(r"\$\{[^:]+:([^}]+)\}", raw)
        default_user = m.group(1) if m else raw
        if default_user not in accounts:
            fail(f"{svc}: 数据源默认账号 {default_user} 未在 00-create-databases.sql 中创建")
        else:
            ok(f"{svc}: 默认账号 {default_user} 与建库脚本一致")


# ---------- 7：Compose 挂载文件存在 ----------
def check_compose_mounts():
    compose = os.path.join(ROOT, "deploy", "docker-compose.yml")
    text = open(compose, encoding="utf-8").read()
    missing = []
    for m in re.finditer(r"\./([\w./-]+\.(?:sql|conf|yml|yaml)):/", text):
        target = os.path.join(ROOT, "deploy", m.group(1).replace("/", os.sep))
        if not os.path.exists(target):
            missing.append(m.group(1))
    if missing:
        fail(f"docker-compose.yml 引用了不存在的挂载文件：{missing}")
    else:
        ok("docker-compose.yml 本地挂载文件齐全")


def main():
    before = step("1/7 POM 结构")
    check_poms()
    done("POM 结构", before)

    before = step("2/7 SQL 同源")
    check_sql_same()
    done("SQL 同源", before)

    before = step("3/7 文档副本")
    check_docs_copy()
    done("文档副本", before)

    before = step("4/7 OpenAPI 覆盖度")
    check_openapi_coverage()
    done("OpenAPI 覆盖度", before)

    before = step("5/7 配置字典覆盖")
    check_config_dict()
    done("配置字典", before)

    before = step("6/7 数据源账号一致性")
    check_db_accounts()
    done("数据源账号", before)

    before = step("7/7 编排挂载文件")
    check_compose_mounts()
    done("编排挂载", before)

    print("----")
    for n in notes:
        print(f"[NOTE] {n}")
    if problems:
        print(f"结论：FAIL（{len(problems)} 项问题）")
        return 1
    print("结论：ALL_OK")
    return 0


if __name__ == "__main__":
    sys.exit(main())
