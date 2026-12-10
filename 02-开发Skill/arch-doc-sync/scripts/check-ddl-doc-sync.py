#!/usr/bin/env python3
"""DDL ↔ 数据字典 一致性校验（任务书 −4 分项：ER/DDL 与文档不一致）。

用法：
    python check-ddl-doc-sync.py <db 目录> <说明书 md>

校验三件事：
1. DDL 里的每张表，在数据字典里都要有对应小节（表 4-x / 补充表清单）；
2. DDL 的每一列，都要在字典里出现（`created_at / updated_at` 这类合并写法按 ` / ` 拆开比对）；
3. 字典里写的列，DDL 必须真的有 —— 反向漏写同样会被判"文档与代码不一致"。

退出码：0 一致；1 发现不一致（打印明细）。
"""

import io
import re
import sys

# 全局约定列：所有表都有，字典里以「见全局约定」合并说明
GLOBAL_COLUMNS = {"id", "created_at", "updated_at", "deleted"}

DDL_TABLE_RE = re.compile(r"CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?`?(\w+)`?", re.I)
# 两种写法都要支持：V1 用裸标识符，V8 之后用反引号
# 排除约束行（PRIMARY KEY / UNIQUE KEY / KEY / CONSTRAINT / INDEX），它们后面不是类型
DDL_COLUMN_RE = re.compile(
    r"^\s*`?(?!primary\b|unique\b|key\b|constraint\b|index\b|fulltext\b)(\w+)`?\s+"
    r"(?:BIGINT|INT|SMALLINT|TINYINT|VARCHAR|CHAR|TEXT|DATETIME|DATE|TIME|DECIMAL|JSON|ENUM|BOOLEAN|FLOAT|DOUBLE)",
    re.I | re.M)
# 文档里核心表小节：**表 4-8 t_plan_day（计划训练日）**
DOC_SECTION_RE = re.compile(r"\*\*表\s*4-\d+\s+`?(\w+)`?\s*（[^）]*）\*\*")


def read(path):
    return io.open(path, encoding="utf-8").read()


def parse_ddl(text):
    """返回 {表名: [列名...]}（按建表顺序）。"""
    tables = {}
    for match in DDL_TABLE_RE.finditer(text):
        name = match.group(1).lower()
        start = match.end()
        end = text.find(";", start)
        body = text[start:end if end > 0 else len(text)]
        columns = [c.lower() for c in DDL_COLUMN_RE.findall(body)]
        # 过滤掉 KEY / INDEX 之类（正则已排除，因为它们不以反引号开头）
        tables[name] = columns
    return tables


def parse_doc(text):
    """返回 ({表名: [列名...]}, 补充表名集合)。"""
    sections = {}
    extra_tables = set()

    matches = list(DOC_SECTION_RE.finditer(text))
    for i, match in enumerate(matches):
        table = match.group(1).lower()
        start = match.end()
        end = matches[i + 1].start() if i + 1 < len(matches) else len(text)
        body = text[start:end]
        # 小节内可能还跟着别的章节（例如 4-15 之后就是补充表清单），在标题处截断
        for stopper in ("\n**补充表", "\n### ", "\n## "):
            cut = body.find(stopper)
            if cut > 0:
                body = body[:cut]
        columns = []
        for line in body.split("\n"):
            line = line.strip()
            if not line.startswith("|"):
                continue
            cells = [c.strip() for c in line.strip("|").split("|")]
            if len(cells) < 2:
                continue
            first = cells[0]
            if first in ("字段", "") or set(first) <= {"-", " ", ":"}:
                continue
            if first == "—":  # 索引行
                continue
            for part in first.split("/"):
                col = part.strip().strip("`").lower()
                if col and re.fullmatch(r"[a-z_][a-z0-9_]*", col):
                    columns.append(col)
        sections[table] = columns

    # 补充表清单：| t_template_item | 模板中的动作安排 | ...
    for line in text.split("\n"):
        line = line.strip()
        if not line.startswith("| t_"):
            continue
        name = line.strip("|").split("|")[0].strip().strip("`").lower()
        if re.fullmatch(r"t_[a-z0-9_]+", name):
            extra_tables.add(name)
    return sections, extra_tables


def main():
    if len(sys.argv) != 3:
        print("用法：python check-ddl-doc-sync.py <db 目录> <说明书 md>")
        return 2

    db_dir, spec_path = sys.argv[1], sys.argv[2]
    import glob
    import os

    ddl_text = "\n".join(read(p) for p in sorted(glob.glob(os.path.join(db_dir, "V*.sql"))))
    ddl = parse_ddl(ddl_text)
    doc, extra = parse_doc(read(spec_path))

    problems = []

    # 1) 表覆盖
    documented = set(doc) | extra
    for table in sorted(ddl):
        if table not in documented:
            problems.append("表 %s 在数据字典里没有小节，也没有列进补充表清单" % table)
    for table in sorted(documented):
        if table not in ddl:
            problems.append("数据字典写了 %s，但 DDL 里没有这张表" % table)

    # 2) 列对比（只对核心表小节；补充表清单不列全字段，跳过）
    for table, columns in sorted(doc.items()):
        if table not in ddl:
            continue
        ddl_cols = set(ddl[table])
        doc_cols = set(columns)
        # 文档用「见全局约定」概括审计列，DDL 侧也不强制要求逐列出现
        missing_in_doc = ddl_cols - doc_cols - GLOBAL_COLUMNS
        missing_in_ddl = doc_cols - ddl_cols - GLOBAL_COLUMNS
        for col in sorted(missing_in_doc):
            problems.append("表 %s：DDL 有列 %s，数据字典里没写" % (table, col))
        for col in sorted(missing_in_ddl):
            problems.append("表 %s：数据字典写了列 %s，DDL 里没有" % (table, col))

    print("DDL 表数：%d；字典核心表小节：%d；补充表清单：%d" % (len(ddl), len(doc), len(extra)))
    if problems:
        print("发现 %d 处不一致：" % len(problems))
        for item in problems:
            print("  - " + item)
        return 1
    print("[OK] ER / DDL / 数据字典一致：每张表都有小节，每列都能对上。")
    return 0


if __name__ == "__main__":
    sys.exit(main())