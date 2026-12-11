#!/usr/bin/env python3
"""前端调用 ↔ 后端路由 交叉校验。

起因：`endpoints.ts` 里 10 条新接口漏了 `/v1/` 前缀，页面报"接口不存在"，
而所有门禁全绿 —— `check-api-contract.py` 只比对「后端 Controller ↔ openapi.yaml」，
根本没看前端；`npm run build` 只查类型，不查路径是否存在。于是这一整类 bug
谁都没拦住，只能靠人点到那个页面才发现。

这个脚本补的就是那一段：把前端每个 HTTP 调用解析出来，按 baseURL 拼成完整路径，
再和后端 Controller 的实际路由（方法 + 路径模板）逐一匹配。

用法：
    python check-frontend-api.py <backend src root> <frontend endpoints.ts> [--frontend-client client.ts]

退出码：0 全部匹配；1 有前端调用了后端不存在的接口。
"""

import io
import os
import re
import sys

# ---------------------------------------------------------------- 后端解析

CLASS_MAPPING_RE = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?"([^"]*)"', re.S)
# 注解里可能还有 consumes / produces 等属性，所以先取出整个参数列表再找第一个字符串
METHOD_ANN_RE = re.compile(
    r'@(Get|Post|Put|Delete|Patch)Mapping\s*(?:\(([^)]*)\))?', re.S)
ANNOTATION_STRING_RE = re.compile(r'"([^"]*)"')


def parse_backend(root):
    """返回 [(方法, 完整路径模板)]，例如 ('GET', '/api/v1/coach/requests/inbox')。"""
    routes = []
    for dirpath, _dirnames, filenames in os.walk(root):
        for name in filenames:
            if not name.endswith("Controller.java"):
                continue
            text = io.open(os.path.join(dirpath, name), encoding="utf-8").read()
            class_match = CLASS_MAPPING_RE.search(text)
            prefix = class_match.group(1) if class_match else ""
            for ann in METHOD_ANN_RE.finditer(text):
                verb = ann.group(1).upper()
                args = ann.group(2) or ""
                found = ANNOTATION_STRING_RE.search(args)
                path = found.group(1) if found else ""
                routes.append((verb, (prefix + path).replace("//", "/")))
    return routes


# ---------------------------------------------------------------- 前端解析

HTTP_CALL_RE = re.compile(
    r"(?:http)?\.(get|post|put|delete|patch)\s*(?:<[^<>]*>)?\s*\(\s*[`'\"]([^`'\"]+)[`'\"]", re.I)
BASE_URL_RE = re.compile(r"baseURL\s*:\s*[^,]+?\|\|\s*'([^']+)'")


def parse_frontend(path, client_path=None):
    """返回 (baseURL, [(方法, 路径)])。"""
    base = "/api"
    if client_path and os.path.exists(client_path):
        match = BASE_URL_RE.search(io.open(client_path, encoding="utf-8").read())
        if match:
            base = match.group(1).rstrip("/")

    calls = []
    for match in HTTP_CALL_RE.finditer(io.open(path, encoding="utf-8").read()):
        verb = match.group(1).upper()
        raw = match.group(2)
        # 模板里的 ${xxx} 只是占位符，统一换成 {} 再匹配
        normalized = re.sub(r"\$\{[^}]*\}", "{}", raw)
        calls.append((verb, base + normalized))
    return base, calls


def to_regex(template):
    """把后端的 {id} 与前端归一化后的 {} 都变成 [^/]+。"""
    pattern = re.escape(template)
    pattern = pattern.replace(r"\{", "{").replace(r"\}", "}")
    pattern = re.sub(r"\{[^}]*\}", "[^/]+", pattern)
    return re.compile("^" + pattern + "$")


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2

    backend_root, frontend_file = sys.argv[1], sys.argv[2]
    client_file = None
    if "--frontend-client" in sys.argv:
        client_file = sys.argv[sys.argv.index("--frontend-client") + 1]

    routes = parse_backend(backend_root)
    base, calls = parse_frontend(frontend_file, client_file)

    compiled = [(verb, to_regex(path), path) for verb, path in routes]
    unmatched = []
    for verb, path in calls:
        hit = any(verb == r_verb and r_re.search(path) for r_verb, r_re, _ in compiled)
        if not hit:
            unmatched.append((verb, path))

    print("后端路由：%d 条；前端调用：%d 条（baseURL=%s）" % (len(routes), len(calls), base))
    if unmatched:
        print("发现 %d 条前端调用了后端不存在的接口：" % len(unmatched))
        for verb, path in unmatched:
            print("  - %-6s %s" % (verb, path))
            # 给出最接近的后端路由，便于定位是漏前缀还是拼错
            best = [r for r in routes if r[0] == verb and path.rsplit("/", 1)[-1] in r[1]]
            for verb2, path2 in best[:3]:
                print("        后端有：%s %s" % (verb2, path2))
        return 1

    print("[OK] 前端调用的每个接口在后端都有对应路由。")
    return 0


if __name__ == "__main__":
    sys.exit(main())