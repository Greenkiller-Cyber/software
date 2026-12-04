#!/usr/bin/env python3
"""check-api-contract.py — 比对代码里的 HTTP 端点与 openapi.yaml 是否一一对应。

为什么需要：任务书把"文档与代码不一致"列为扣分项，而接口清单是最容易漂移的地方
（改名、加参数、删接口都会发生）。靠人眼看 §3.5 的表格不可靠，这里用两个集合相减，
差集非空就以非零码退出，可以放进提交前检查。

用法：
    python check-api-contract.py <backend src/main/java/com/fitmate> <openapi.yaml>

依赖：pyyaml（`pip install pyyaml`）。没有 pyyaml 时会退化为只列代码端点。
"""
import glob
import os
import re
import sys

VERBS = ("get", "post", "put", "delete", "patch")
MAPPING = re.compile(
    r'@(Get|Post|Put|Delete|Patch)Mapping(?:\(\s*(?:value\s*=\s*)?"([^"]*)"[^)]*\))?'
)
CLASS_MAPPING = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?"([^"]+)"')


def norm(path):
    path = re.sub(r"/+", "/", path)
    if not path.startswith("/"):
        path = "/" + path
    return path.rstrip("/") or "/"


def scan_code(root):
    ops = {}
    for f in glob.glob(os.path.join(root, "**", "*Controller.java"), recursive=True):
        txt = open(f, encoding="utf-8").read()
        m = CLASS_MAPPING.search(txt)
        prefix = m.group(1) if m else ""
        for mm in MAPPING.finditer(txt):
            verb = mm.group(1).upper()
            sub = mm.group(2) or ""
            ops[(verb, norm(prefix + sub))] = os.path.basename(f)
    return ops


def scan_spec(path):
    try:
        import yaml
    except ImportError:
        return None
    doc = yaml.safe_load(open(path, encoding="utf-8"))
    ops = {}
    for p, item in (doc.get("paths") or {}).items():
        for verb, op in item.items():
            if verb in VERBS:
                ops[(verb.upper(), norm(p))] = op.get("operationId", "-")
    return ops


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 1
    code = scan_code(sys.argv[1])
    spec = scan_spec(sys.argv[2])
    print(f"代码端点 {len(code)} 个")
    if spec is None:
        print("[WARN] 未安装 pyyaml，只列出代码端点：")
        for (v, p), src in sorted(code.items()):
            print(f"  {v:6} {p:52} {src}")
        return 0
    print(f"契约端点 {len(spec)} 个")

    missing_in_spec = sorted(set(code) - set(spec))
    missing_in_code = sorted(set(spec) - set(code))
    if missing_in_spec:
        print("\n[FAIL] 代码里有、openapi 里没有：")
        for v, p in missing_in_spec:
            print(f"  {v:6} {p:52} {code[(v, p)]}")
    if missing_in_code:
        print("\n[FAIL] openapi 里有、代码里没有（纸面接口）：")
        for v, p in missing_in_code:
            print(f"  {v:6} {p:52} {spec[(v, p)]}")
    if missing_in_spec or missing_in_code:
        return 2
    print("\n[OK] 端点集合一致（%d 个），未发现纸面接口或漏登记的接口。" % len(code))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())