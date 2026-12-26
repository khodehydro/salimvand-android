#!/usr/bin/env python3
"""بررسی import کامپوننت‌ها — گاردِ خطای «Unresolved reference» در بیلد دستگاه.

دستهٔ خطایی که دو بار گریبان پروژه را گرفت:
  ۱. فایل صحنه کامپوننت را فراخوانی می‌کرد (AppSearchField) اما import آن را نداشت.
  ۲. فایلِ خودِ پوشهٔ components (Dashboard.kt) نمادِ ui/theme را استفاده می‌کرد
     (LocalAppColors) بدون import — گارد قبلی فایل‌های داخل پوشه را کلاً رد می‌کرد.

اسکریپت برای هر یک از پکیج‌های داخلی (ui/components و ui/theme):

  ۱. نمادهای عمومیِ سطح‌بالای آن پکیج را جمع می‌کند.
  ۲. در همهٔ فایل‌های main دنبال ارجاع بدون import می‌گردد؛ به‌جز فایل‌های همان
     پکیج (در Kotlin ارجاعِ هم‌پکیجی بدون import مجاز است).
  ۳. حالت‌های مجاز برای بقیهٔ فایل‌ها:
       • import صریح: import com.hydro.salimvand.ui.theme.LocalAppColors
       • star-import: import com.hydro.salimvand.ui.theme.*
       • استفادهٔ کاملاً صریح: com.hydro.salimvand.ui.theme.LocalAppColors
  ۴. اگر نام از پکیج دیگری import شده باشد (خط import با .Name تمام می‌شود) هم
     نادیده گرفته می‌شود — ارجاع از همان‌جا تأمین می‌شود.

استفاده: python3 scripts/check-kt-component-imports.py
خروج ۱ در صورت یافتن خطا.
"""
import importlib.util
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN_DIR = os.path.join(ROOT, "app", "src", "main", "java", "com", "hydro", "salimvand")

# پکیج‌های داخلی که ارجاع به نمادهایشان باید import داشته باشد
PACKAGES = {
    "com.hydro.salimvand.ui.components": os.path.join(MAIN_DIR, "ui", "components"),
    "com.hydro.salimvand.ui.theme": os.path.join(MAIN_DIR, "ui", "theme"),
}

IDENT = r"[A-Za-z_]\w*"

# نام‌هایی که هرگز «نماد پکیج» حساب نمی‌شوند — تایپ‌های پایهٔ Kotlin که در
# امضاها همه‌جا می‌آیند (و اتفاقاً در Motion.kt هم پراپرتی‌ای به نام Float هست)
STDLIB_TYPE_NAMES = {
    "Float", "Int", "Long", "Double", "Boolean", "Char", "Byte", "Short",
    "String", "Unit", "Any", "Nothing", "Number", "Comparable", "Enum",
}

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
        """پراپرتی‌های کانستراکتور مثل data class NavItem(val tab) importable نیستند."""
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
    for match in re.finditer(r"\b(val|var)\s+(?:(?P<recv>" + IDENT + r")\s*\.\s*)?(?P<name>" + IDENT + r")\b", code):
        # اکستنشن پراپرتی: val Receiver.name — نمادِ importable خودِ name است نه ریسیور
        if not visible(match.start(), match.group("name")):
            continue
        if inside_constructor_parens(match.start()):
            continue  # پراپرتی کانستراکتور — از طریق نمونه خوانده می‌شود نه import
        names.add(match.group("name"))
    return {
        name for name in names
        if not name.startswith("_") and name not in STDLIB_TYPE_NAMES
    }


def imported_names(raw_lines):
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


def collect_package_symbols() -> dict:
    symbols = {}
    for package, pkg_dir in PACKAGES.items():
        found = set()
        for folder, _, files in os.walk(pkg_dir):
            for name in files:
                if name.endswith(".kt"):
                    found |= public_top_level_names(os.path.join(folder, name))
        symbols[package] = found
    return symbols


def main() -> int:
    if not os.path.isdir(MAIN_DIR):
        print("پوشهٔ main پیدا نشد؛ بررسی رد شد.")
        return 0
    package_symbols = collect_package_symbols()
    package_symbols = {pkg: names for pkg, names in package_symbols.items() if names}
    if not package_symbols:
        print("  ok")
        return 0

    problems = []
    for folder, _, files in os.walk(os.path.join(ROOT, "app", "src")):
        rel = os.path.realpath(folder)
        if "/test/" in rel.replace(os.path.sep, "/") or "/androidTest/" in rel.replace(os.path.sep, "/"):
            continue
        # پکیجِ خودِ فایل: ارجاع بدون import مجاز است
        skip_packages = set()
        for package, pkg_dir in PACKAGES.items():
            if rel == os.path.realpath(pkg_dir) or rel.startswith(os.path.realpath(pkg_dir) + os.path.sep):
                skip_packages.add(package)
        for name in files:
            if not name.endswith(".kt"):
                continue
            path = os.path.join(folder, name)
            raw = open(path, encoding="utf-8").read()
            imported, star = imported_names(raw.split("\n"))
            own = public_top_level_names(path)
            stripped = strip(raw)
            # خطوط import از متن کد حذف می‌شوند تا خودِ import ارجاع حساب نشود
            stripped = "\n".join(
                line for line in stripped.split("\n") if not line.strip().startswith("import ")
            )
            for package, symbols in package_symbols.items():
                if package in skip_packages:
                    continue  # هم‌پکیجی: بدون import هم resolve می‌شود
                if any(prefix == package for prefix in star):
                    continue  # star-import از خود پکیج: پوشش کامل
                for symbol in sorted(symbols):
                    if symbol in own:
                        continue
                    match = re.search(r"(?<![\w.])" + symbol + r"\b", stripped)
                    if not match:
                        continue
                    if symbol in imported:
                        continue  # از هر پکیجی که باشد resolve می‌شود
                    line_no = raw.count("\n", 0, match.start()) + 1
                    problems.append((path, line_no, symbol, package))

    if problems:
        for path, line_no, symbol, package in problems:
            print(f"  x {path}:{line_no}: «{symbol}» از {package} بدون import استفاده شده است.")
        return 1
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
