#!/usr/bin/env python3
"""بررسی import کامپوننت‌ها — گاردِ خطای «Unresolved reference» در بیلد دستگاه.

دستهٔ خطایی که یک بار گریبان پروژه را گرفت: فایل صحنه کامپوننت را فراخوانی می‌کرد
(AppSearchField) اما import آن را نداشت؛ گاردهای نحوی sandbox نوع‌محور نیستند و
این را نمی‌گرفتند. این اسکریپت:

  ۱. همهٔ نمادهای عمومیِ سطح‌بالای پکیج `ui/components` (توابع/کلاس‌ها/شیءها و
     val/varهای سطح‌بالای غیر خصوصی) را جمع می‌کند.
  ۲. در بقیهٔ فایل‌های main دنبال ارجاع بدون import می‌گردد. حالت‌های مجاز:
       • import صریح: import com.hydro.salimvand.ui.components.Name
       • star-import: import com.hydro.salimvand.ui.components.*
       • استفادهٔ کاملاً صریح: com.hydro.salimvand.ui.components.Name(…)
  ۳. اگر نام از پکیج دیگری import شده باشد (خط import با .Name تمام می‌شود) هم
     نادیده گرفته می‌شود — ارجاع از همان‌جا تأمین می‌شود.

استفاده: python3 scripts/check-kt-component-imports.py
خروج ۱ در صورت یافتن خطا.
"""
import importlib.util
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
COMPONENTS_DIR = os.path.join(
    ROOT, "app", "src", "main", "java", "com", "hydro", "salimvand", "ui", "components"
)
COMPONENTS_PACKAGE = "com.hydro.salimvand.ui.components"

IDENT = r"[A-Za-z_]\w*"

_spec = importlib.util.spec_from_file_location(
    "ckts", os.path.join(os.path.dirname(os.path.abspath(__file__)), "check-kt-scope.py")
)
ckts = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(ckts)
strip = ckts.strip_comments_and_strings


def public_top_level_names(path: str) -> set:
    """نام‌های عمومیِ اعلام‌شده در سطح فایل/کلاس (نه داخل توابع) — importable ها."""
    code = strip(open(path, encoding="utf-8").read())
    blocks = ckts.build_blocks(code)
    names = set()

    def inside_constructor_parens(offset: int) -> bool:
        """آفست داخل پرانتزِ بازِ کانستراکتور/سرآیند باشد؟ (پراپرتی‌های val کانستراکتور
        مثل data class NavItem(val tab, val label) — importable نیستند، از طریق نمونه
        خوانده می‌شوند)"""
        block = ckts.innermost(blocks, offset)
        start = block.open if block is not None else 0
        depth = 0
        for char in code[start:offset]:
            if char == "(":
                depth += 1
            elif char == ")":
                depth -= 1
        return depth > 0

    def visible(start: int, decl: str) -> bool:
        """اعلام در سطح کلاس/فایل باشد و private هم نباشد."""
        if not ckts.is_class_level(code, start, blocks):
            return False
        head = code[max(0, start - 40):start + len(decl) + 1]
        return not re.search(r"private\s+(?:[A-Za-z]+\s+)*" + decl + r"\s*$", head)

    for match in re.finditer(r"\bfun\s+(?:[A-Za-z_][\w.<>?]*\.)?(" + IDENT + r")\s*\(", code):
        if visible(match.start(), "fun"):
            names.add(match.group(1))
    for match in re.finditer(
        r"\b(?:(?:data|sealed|abstract|enum|open|value|annotation)\s+)*(?:class|interface|object)\s+(" + IDENT + r")\b",
        code,
    ):
        if visible(match.start(), ""):
            names.add(match.group(1))
    for match in re.finditer(r"\b(val|var)\s+(" + IDENT + r")", code):
        if not visible(match.start(), match.group(1)):
            continue
        if inside_constructor_parens(match.start()):
            continue  # پراپرتی کانستراکتور — از طریق نمونه خوانده می‌شود نه import
        names.add(match.group(2))
    return {name for name in names if not name.startswith("_")}


def imported_names(raw_lines) -> dict:
    """نگاشت «نام import شده → مسیر کامل» به‌همراه فهرست star-importها."""
    imported = {}
    star = []
    for line in raw_lines:
        line = line.strip()
        if not line.startswith("import "):
            continue
        target = line[len("import "):].strip()
        if target.endswith(".*"):
            star.append(target[:-2])
        else:
            imported[target.split(".")[-1]] = target
    return imported, star


def main() -> int:
    if not os.path.isdir(COMPONENTS_DIR):
        print("پوشهٔ ui/components پیدا نشد؛ بررسی رد شد.")
        return 0
    symbols: set = set()
    for folder, _, files in os.walk(COMPONENTS_DIR):
        for name in files:
            if name.endswith(".kt"):
                symbols |= public_top_level_names(os.path.join(folder, name))
    if not symbols:
        print("  ok")
        return 0

    problems = []
    for folder, subdirs, files in os.walk(os.path.join(ROOT, "app", "src")):
        subdirs[:] = [d for d in subdirs if d not in ("components",)]
        if os.path.realpath(folder) == os.path.realpath(COMPONENTS_DIR):
            subdirs[:] = []
            continue
        if "/test/" in folder.replace(os.path.sep, "/") or "/androidTest/" in folder.replace(os.path.sep, "/"):
            continue
        for name in files:
            if not name.endswith(".kt"):
                continue
            path = os.path.join(folder, name)
            raw = open(path, encoding="utf-8").read()
            imported, star = imported_names(raw.split("\n"))
            if any(prefix == COMPONENTS_PACKAGE for prefix in star):
                continue  # star-import از خود پکیج: پوشش کامل
            own = public_top_level_names(path)
            stripped = strip(raw)
            # خطوط import از متن کد حذف می‌شوند تا خودِ import ارجاع حساب نشود
            stripped = "\n".join(
                line for line in stripped.split("\n") if not line.strip().startswith("import ")
            )
            for symbol in sorted(symbols):
                if symbol in own:
                    continue
                match = re.search(r"(?<![\w.])" + symbol + r"\b", stripped)
                if not match:
                    continue
                if symbol in imported:
                    continue  # از هر پکیجی که باشد resolve می‌شود
                line_no = raw.count("\n", 0, match.start()) + 1
                problems.append((path, line_no, symbol))

    if problems:
        for path, line_no, symbol in problems:
            print(f"  x {path}:{line_no}: «{symbol}» از ui/components بدون import استفاده شده است.")
        return 1
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
