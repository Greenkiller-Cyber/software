#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""Markdown 结构自检：表格列数 + 代码块围栏平衡。

为什么需要这个脚本
------------------
有一类缺陷在编辑器里**看不出来**，只有导出 PDF/Word 才暴露：

* 一行表格多了一个 `|`，渲染出来是"某一列特别宽"，肉眼不会觉得错；
* 一个 ``` 没闭合，后面整章被吞进代码块，页数会突然掉一半。

这两类问题都真实发生过（见 `02-开发Skill/usage-log.md` 2026-12-05 与 2026-12-08 两次记录），
所以做成脚本，提交前跑一次，3 秒出结果。

用法
----
    python check-md-tables.py <markdown 文件> [更多文件...]

退出码
------
    0 = 通过
    1 = 发现结构问题
    2 = 参数或路径错误

只报事实，不改文件：修哪种由人决定（多一列可能是漏了单元格，也可能是漏了表头）。
"""
import sys
import os

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")


def check_tables(lines):
    """返回 [(行号, 表头列数, 实际列数, 行内容)]。"""
    problems = []
    header_cols = None
    for idx, line in enumerate(lines, start=1):
        stripped = line.strip()
        if stripped.startswith("|"):
            # 去掉首尾竖线后按 | 切分；转义的 \| 不算分隔符
            body = stripped.strip("|")
            cells = [c for c in body.replace("\\|", "\x00").split("|")]
            cols = len(cells)
            if header_cols is None:
                header_cols = cols
            elif cols != header_cols:
                problems.append((idx, header_cols, cols, stripped[:80]))
        else:
            header_cols = None
    return problems


def check_fences(lines):
    """返回未闭合的围栏起始行号（0 个 = 平衡）。"""
    opens = []
    for idx, line in enumerate(lines, start=1):
        if line.lstrip().startswith("```"):
            if opens and line.strip() == "```":
                opens.pop()
            elif not opens:
                opens.append(idx)
            # ``` 后带语言标记时是开围栏；开围栏不会关闭
            elif line.strip() != "```":
                opens.append(idx)
    return opens


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    failed = False
    for path in argv[1:]:
        if not os.path.isfile(path):
            print("[ERROR] 文件不存在：%s" % path)
            return 2
        with open(path, encoding="utf-8") as fh:
            lines = fh.read().splitlines()
        tables = check_tables(lines)
        fences = check_fences(lines)
        name = os.path.basename(path)
        if tables:
            failed = True
            print("[FAIL] %s：%d 行表格列数不一致" % (name, len(tables)))
            for line_no, expect, got, text in tables[:10]:
                print("       第 %d 行：表头 %d 列，本行 %d 列 → %s" % (line_no, expect, got, text))
        if fences:
            failed = True
            print("[FAIL] %s：%d 个代码块围栏未闭合（起始行 %s）"
                  % (name, len(fences), ", ".join(map(str, fences[:5]))))
        if not tables and not fences:
            fence_count = sum(1 for l in lines if l.lstrip().startswith("```"))
            print("[OK] %s：表格列数一致、%d 个代码块围栏平衡" % (name, fence_count // 2))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))