# -*- coding: utf-8 -*-
"""解析 软件工程实训报告模板.docx：标题层级 / 段落 / 表格结构，输出 UTF-8 文本供架构师汇总。"""
import sys, io
sys.stdout = open(r".tools/report-template-dump.txt", "w", encoding="utf-8")
from docx import Document
from docx.table import Table
from docx.text.paragraph import Paragraph

path = r"软件工程实训报告模板.docx"
doc = Document(path)

def iter_block_items(parent):
    from docx.oxml.ns import qn
    for child in parent.element.body.iterchildren():
        if child.tag == qn('w:p'):
            yield Paragraph(child, parent)
        elif child.tag == qn('w:tbl'):
            yield Table(child, parent)

print("=== 文档核心属性 ===")
cp = doc.core_properties
print("title:", cp.title, "| author:", cp.author, "| modified:", cp.modified)

print("\n=== 节与页面设置 ===")
for i, s in enumerate(doc.sections):
    print(f"section{i}: page={s.page_width.cm:.1f}x{s.page_height.cm:.1f}cm margins L{s.left_margin.cm:.1f} R{s.right_margin.cm:.1f} T{s.top_margin.cm:.1f} B{s.bottom_margin.cm:.1f}")

print("\n=== 正文块（按顺序：段落样式+文本 / 表格内容） ===")
tno = 0
for block in iter_block_items(doc):
    if isinstance(block, Paragraph):
        txt = block.text.strip()
        style = block.style.name if block.style else "?"
        if txt:
            print(f"[P|{style}] {txt}")
        elif style.lower().startswith("heading"):
            print(f"[P|{style}] (空)")
    else:
        tno += 1
        rows = len(block.rows); cols = len(block.columns)
        print(f"[TABLE {tno}] {rows}行 x {cols}列")
        for r in block.rows:
            cells = []
            seen = set()
            for c in r.cells:
                if id(c._tc) in seen:  # 合并单元格去重
                    continue
                seen.add(id(c._tc))
                cells.append(c.text.strip().replace("\n", "⏎"))
            print("  | " + " | ".join(cells))

print("\n=== 样式清单（文档内定义） ===")
for st in doc.styles:
    try:
        if st.type is not None and st.name:
            print(f"{st.style_id} | {st.name} | {st.type}")
    except Exception:
        pass
