"""契约与配置自检脚本。

检查项：
1. docs/api/openapi/*.yaml 可被解析，且 openapi=3.1.0；
2. 每个 $ref 都能解析到 components；
3. operationId 文件内唯一；
4. 引用的 securityScheme 已定义；
5. 六个服务的 application.yml 可解析且含必需键；
6. 统计外部接口总数，与文档口径对照。

用法：python scripts/check_contracts.py
"""
import os
import sys

import yaml

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
METHODS = ("get", "post", "put", "delete", "patch")


def load(path):
    with open(path, encoding="utf-8") as f:
        return yaml.safe_load(f)


def resolve(doc, ref):
    if not ref.startswith("#/"):
        return None
    cur = doc
    for part in ref[2:].split("/"):
        part = part.replace("~1", "/").replace("~0", "~")
        if isinstance(cur, dict) and part in cur:
            cur = cur[part]
        else:
            return None
    return cur


def walk_refs(node, out):
    if isinstance(node, dict):
        for k, v in node.items():
            if k == "$ref" and isinstance(v, str):
                out.append(v)
            else:
                walk_refs(v, out)
    elif isinstance(node, list):
        for v in node:
            walk_refs(v, out)


def check_envelope(doc, name):
    """统一响应体必须包含 data 且列入 required（API Design 3.2）。

    派生 Envelope 通过 allOf 继承基 Envelope，或在本层/内联分支声明 data，均视为合规。
    """
    def declares_data(schema):
        if "data" in (schema.get("properties") or {}):
            return True
        for sub in schema.get("allOf") or []:
            if "$ref" in sub or "data" in (sub.get("properties") or {}):
                return True
        return False

    bad = []
    for sname, schema in ((doc.get("components") or {}).get("schemas") or {}).items():
        if not (sname.endswith("Envelope") or sname == "Problem"):
            continue
        if not declares_data(schema):
            bad.append(f"{sname} 缺 data")
        if sname == "Envelope" and "data" not in (schema.get("required") or []):
            bad.append("Envelope.data 未列入 required")
    if bad:
        print(f"[FAIL] {name}: {'; '.join(bad)}")
    return not bad


def check_openapi(api_dir):
    ok = True
    total_ops = 0
    seen_op_ids = {}
    for name in sorted(os.listdir(api_dir)):
        if not name.endswith((".yaml", ".yml")):
            continue
        path = os.path.join(api_dir, name)
        try:
            doc = load(path)
        except Exception as exc:  # noqa: BLE001
            print(f"[FAIL] {name}: YAML 解析失败 -> {exc}")
            ok = False
            continue

        version = doc.get("openapi")
        paths = doc.get("paths") or {}
        ops = [(m, v[m]) for v in paths.values() for m in v if m in METHODS]
        ids = [o.get("operationId") for _, o in ops if o.get("operationId")]
        refs = []
        walk_refs(doc, refs)
        bad_refs = sorted({r for r in refs if resolve(doc, r) is None})
        dup_ids = sorted({i for i in ids if ids.count(i) > 1})
        schemes = set((doc.get("components") or {}).get("securitySchemes", {}).keys())
        used = set()
        for _, op in ops:
            for req in op.get("security") or []:
                used.update(req.keys())
        missing = sorted(used - schemes)

        envelope_ok = check_envelope(doc, name)
        for _, op in ops:
            oid = op.get("operationId")
            if oid:
                seen_op_ids.setdefault(oid, []).append(name)
        passed = (version == "3.1.0" and ops and not bad_refs
                  and not dup_ids and not missing and envelope_ok)
        ok = ok and passed
        total_ops += len(ops)
        print(
            f"[{'OK  ' if passed else 'FAIL'}] {name}: openapi={version} "
            f"paths={len(paths)} ops={len(ops)} badRef={bad_refs} "
            f"dupOpId={dup_ids} missingScheme={missing}"
        )
    cross = {k: v for k, v in seen_op_ids.items() if len(v) > 1}
    if cross:
        ok = False
        print(f"[FAIL] operationId 跨文件重复：{cross}")
    else:
        print(f"[OK  ] operationId 跨 {len(seen_op_ids)} 个 operation 全局唯一")
    print(f"---- operation 合计（含内部接口）：{total_ops}")
    return ok


def check_events(events_dir):
    import json

    ok = True
    for name in sorted(os.listdir(events_dir)):
        if not name.endswith(".json"):
            continue
        path = os.path.join(events_dir, name)
        try:
            with open(path, encoding="utf-8") as f:
                schema = json.load(f)
            required = schema.get("required") or []
            has_payload = "payload" in (schema.get("properties") or {})
            passed = "$schema" in schema and bool(required) and has_payload
            ok = ok and passed
            print(f"[{'OK  ' if passed else 'FAIL'}] {name}: title={schema.get('title')} required={len(required)}")
        except Exception as exc:  # noqa: BLE001
            ok = False
            print(f"[FAIL] {name}: {exc}")
    return ok


REQUIRED_KEYS = {
    "gateway": ["server.port", "spring.application.name",
                "spring.cloud.gateway.server.webflux.routes",
                "app.security.jwt.secret", "app.rate-limit.default-qps"],
    "user-service": ["server.port", "spring.datasource.url", "spring.flyway.enabled",
                     "app.security.jwt.access-token-ttl-seconds"],
    "link-service": ["server.port", "spring.datasource.url", "spring.flyway.enabled",
                     "app.shortcode.auto-length", "app.shortcode.conflict-retry",
                     "app.redirect.base-url", "app.outbox.publish-retry-max"],
    "redirect-service": ["server.port", "spring.data.redis.host",
                         "app.redirect.cache-key-prefix", "app.redirect.cache-ttl-seconds",
                         "app.event.queue-capacity"],
    "analytics-service": ["server.port", "spring.datasource.url", "spring.flyway.enabled",
                          "app.analytics.stat-zone", "app.mq.consumer-retry-max"],
    "ai-service": ["server.port", "spring.datasource.url", "spring.flyway.enabled",
                   "app.ai.tool-whitelist", "app.ai.suggestion-ttl-minutes"],
}


def dig(doc, dotted):
    cur = doc
    for part in dotted.split("."):
        if not isinstance(cur, dict) or part not in cur:
            return None
        cur = cur[part]
    return cur


def check_configs(backend_dir):
    ok = True
    for svc, keys in REQUIRED_KEYS.items():
        path = os.path.join(backend_dir, svc, "src", "main", "resources", "application.yml")
        try:
            doc = load(path)
        except Exception as exc:  # noqa: BLE001
            ok = False
            print(f"[FAIL] {svc}/application.yml: {exc}")
            continue
        missing = [k for k in keys if dig(doc, k) in (None, "")]
        passed = not missing
        ok = ok and passed
        print(f"[{'OK  ' if passed else 'FAIL'}] {svc}/application.yml: 缺失键={missing}")
    return ok


def check_migrations(backend_dir):
    ok = True
    total = 0
    for svc in ("user-service", "link-service", "analytics-service", "ai-service"):
        path = os.path.join(backend_dir, svc, "src", "main", "resources", "db", "migration", "V1__init.sql")
        if not os.path.exists(path):
            ok = False
            print(f"[FAIL] 缺少迁移脚本：{path}")
            continue
        with open(path, encoding="utf-8") as f:
            sql = f.read()
        tables = sql.count("CREATE TABLE")
        total += tables
        ended = []
        for stmt in sql.split("CREATE TABLE")[1:]:
            ended.append(";" in stmt)
        passed = tables > 0 and all(ended)
        ok = ok and passed
        print(f"[{'OK  ' if passed else 'FAIL'}] {svc}/V1__init.sql: CREATE TABLE={tables}")
    print(f"---- 迁移脚本表数量合计：{total}（文档要求 23）")
    return ok and total == 23


def main():
    api_dir = os.path.join(ROOT, "docs", "api", "openapi")
    events_dir = os.path.join(ROOT, "docs", "api", "events")
    backend_dir = os.path.join(ROOT, "backend")

    results = {
        "OpenAPI": check_openapi(api_dir),
        "事件 Schema": check_events(events_dir),
        "服务配置": check_configs(backend_dir),
        "迁移脚本": check_migrations(backend_dir),
    }
    print("----")
    for k, v in results.items():
        print(f"{k}: {'PASS' if v else 'FAIL'}")
    if all(results.values()):
        print("ALL_OK")
        return 0
    print("HAS_FAILURE")
    return 1


if __name__ == "__main__":
    sys.exit(main())
