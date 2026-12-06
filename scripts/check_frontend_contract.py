"""前端调用 ↔ OpenAPI 契约比对。

目的：保证「前端实际发起的请求」都能在后端契约里找到对应端点，避免联调期出现 404。

做法：
1. 从 frontend/src/api/index.ts 提取 url 字面量（含模板串 ${id}）与就近的 method；
2. 从 docs/api/openapi/*.yaml 汇总 method + path（去掉 servers 的 /api/v1 前缀）；
3. 将前端模板串归一为 {param} 后与契约做正则匹配；
4. 输出缺失项，任一缺失即 FAIL。

用法：python scripts/check_frontend_contract.py
"""
import glob
import os
import re
import sys

import yaml

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
API_FILE = os.path.join(ROOT, "frontend", "src", "api", "index.ts")
OPENAPI_DIR = os.path.join(ROOT, "docs", "api", "openapi")
BASE_PATH = "/api/v1"

URL_RE = re.compile(r"url:\s*[`'\"]([^`'\"]+)[`'\"]")
METHOD_RE = re.compile(r"method:\s*'([A-Z]+)'")


def load_contract():
    endpoints = set()
    for path in glob.glob(os.path.join(OPENAPI_DIR, "*.yaml")):
        with open(path, encoding="utf-8") as handle:
            doc = yaml.safe_load(handle)
        for route, item in (doc.get("paths") or {}).items():
            for method, op in (item or {}).items():
                if not isinstance(op, dict):
                    continue
                endpoints.add((method.upper(), route.rstrip("/") or "/"))
    return endpoints


def load_frontend_calls():
    with open(API_FILE, encoding="utf-8") as handle:
        lines = handle.readlines()

    calls = []
    current_method = "GET"
    for index, line in enumerate(lines):
        method_match = METHOD_RE.search(line)
        if method_match:
            current_method = method_match.group(1)
        url_match = URL_RE.search(line)
        if not url_match:
            continue
        raw = url_match.group(1)
        # url 与 method 的书写顺序不固定（多行 request({...}) 常见 url 在前），
        # 在同一请求对象附近双向查找，避免把 POST 误判成默认 GET。
        nearby = [line]
        if "})" not in line and ")," not in line:
            for follow in lines[index + 1: index + 5]:
                nearby.append(follow)
                if "})" in follow or ")," in follow:
                    break
        near_method = METHOD_RE.search("".join(nearby))
        if near_method:
            current_method = near_method.group(1)
        # 模板串 ${linkId} → {linkId}；查询参数不参与路径匹配
        path = re.sub(r"\$\{[^}]+\}", "{param}", raw).split("?")[0]
        if BASE_PATH and path.startswith(BASE_PATH):
            path = path[len(BASE_PATH):]
        if not path.startswith("/"):
            path = "/" + path
        calls.append((current_method, path.rstrip("/") or "/", index + 1, raw))
        current_method = "GET"
    return calls


def to_regex(route):
    parts = re.split(r"(\{[^}]+\})", route)
    pattern = "".join(r"[^/]+" if part.startswith("{") else re.escape(part) for part in parts)
    return re.compile(f"^{pattern}$")


def main():
    contract = load_contract()
    if not contract:
        print("[FAIL] 未能从 docs/api/openapi 读取到任何端点")
        return 1

    matchers = [(method, route, to_regex(route)) for method, route in contract]
    calls = load_frontend_calls()
    if not calls:
        print("[FAIL] 未从 frontend/src/api/index.ts 解析到任何请求")
        return 1

    problems = []
    for method, path, lineno, raw in calls:
        matched = any(
            method == c_method and regex.match(path)
            for c_method, c_route, regex in matchers
        )
        if not matched:
            problems.append(f"index.ts:{lineno} {method} {raw} → 归一为 {path}，契约中不存在")

    print(f"[INFO] 前端请求 {len(calls)} 条，契约端点 {len(contract)} 个")
    if problems:
        for item in problems:
            print(f"[FAIL] {item}")
        print(f"结论：FAIL（{len(problems)} 条前端调用与契约不符）")
        return 1
    print("结论：ALL_OK（前端调用全部能在 OpenAPI 契约中找到）")
    return 0


if __name__ == "__main__":
    sys.exit(main())
