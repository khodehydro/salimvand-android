#!/usr/bin/env python3
"""بررسی «مقایسهٔ عددی روی مقدار غیرعددی» در فایل‌های Kotlin.

زمینه: وقتی نوع بازگشتی یک تابع عوض می‌شود (مثلاً `Int` → `ShelfSyncReport`)،
جای فراخوانی ممکن است هنوز مقایسهٔ عددی داشته باشد:

    val count = try { refreshShelves() } catch (...) { return }
    if (count > 0) ...          // ← Unresolved reference 'compareTo'

کامپایل کامل در sandbox ممکن نیست، پس این تحلیل متنی انجام می‌شود: نوع بازگشتی
توابع جمع می‌شود، مقدارهای گرفته‌شده از آن‌ها ردیابی می‌شوند و اگر با `<`, `>`,
`<=`, `>=` مقایسه شوند، گزارش می‌شود.

استفاده: python3 scripts/check-kt-returns.py [dir ...]   (پیش‌فرض: app/src)
"""
import os
import re
import sys

FUNCTION = re.compile(
    r"\bfun\s+(?:[A-Za-z_][\w.<>?]*\.)?([A-Za-z_]\w*)\s*\(([^)]*)\)\s*(?::\s*([^\n={]+?))?\s*(?:=|\{|\n)"
)
ASSIGNMENT = re.compile(r"\b(?:val|var)\s+([A-Za-z_]\w*)\s*(?::[^=\n]+)?=")
COMPARISON = re.compile(r"[^\w.]([A-Za-z_]\w*)\s*(?:>=|<=|>|<)\s*[^\w=]")
CALL = re.compile(r"\b([A-Za-z_]\w*)\s*\(")

NUMERIC = {
    "Int", "Long", "Short", "Byte", "Double", "Float", "Number",
    "UInt", "ULong", "UShort", "UByte", "BigDecimal", "BigInteger",
    "Duration", "Int?", "Long?", "Double?", "Float?", "Short?", "Byte?",
}

SKIP_NAMES = {"if", "while", "for", "when", "return", "assert", "check", "require"}

# پنجره‌ای که در آن فراخوانی تابع و بعدش مقایسه دنبال می‌شود
CALL_WINDOW = 6
COMPARISON_WINDOW = 25


def return_types(text: str) -> dict:
    types = {}
    for match in FUNCTION.finditer(text):
        name, _, returned = match.group(1), match.group(2), match.group(3)
        if returned:
            types[name] = returned.strip()
    return types


def base_type(raw: str) -> str:
    value = raw.strip().rstrip("?").split("<")[0].strip()
    return value.split(".")[-1]


CLASS_DECL = re.compile(r"\b(?:data\s+)?class\s+([A-Za-z_]\w*)")
OBJECT_DECL = re.compile(r"\bobject\s+([A-Za-z_]\w*)")
INTERFACE_DECL = re.compile(r"\binterface\s+([A-Za-z_]\w*)")
ENUM_DECL = re.compile(r"\benum\s+class\s+([A-Za-z_]\w*)")


def project_types(texts) -> set:
    """نوع‌هایی که خودِ پروژه ساخته است (انواع JDK مثل String مفروضِ Comparable‌اند)."""
    names = set()
    for text in texts:
        names |= set(CLASS_DECL.findall(text))
        names |= set(OBJECT_DECL.findall(text))
        names |= set(INTERFACE_DECL.findall(text))
        names -= set(ENUM_DECL.findall(text))  # enum با < و > مقایسه‌شدنی است
    return names


def problems_in(path: str, declared: set):
    text = open(path, encoding="utf-8").read()
    own = project_types([text])
    types = return_types(text)
    if not types:
        return []
    lines = text.split("\n")
    found = []
    for index, line in enumerate(lines):
        stripped = line.strip()
        # فقط val: varها معمولاً شمارنده‌اند و مقدارشان عوض می‌شود
        if not stripped.startswith("val "):
            continue
        for assignment in ASSIGNMENT.finditer(line):
            name = assignment.group(1)
            tail = line[assignment.end():].strip()
            if tail.startswith("try {"):
                # val x = try { fn() } catch … → فراخوانی در دو خط بعد
                window_lines = lines[index + 1:index + 3]
            else:
                window_lines = [tail]
            called = {call.group(1) for text_line in window_lines for call in CALL.finditer(text_line)}
            risky = {
                fn for fn in called
                if fn in types
                and base_type(types[fn]) not in NUMERIC
                and base_type(types[fn]) not in {"Unit", "Boolean"}
                # فقط نوع‌های خودِ پروژه؛ String/LocalDate و مانند آن‌ها Comparable‌اند
                and base_type(types[fn]) in (declared | own)
            }
            if not risky:
                continue
            for offset in range(index, min(index + COMPARISON_WINDOW, len(lines))):
                if ASSIGNMENT.search(lines[offset]) and offset != index:
                    break  # مقدار بازتعریف شده؛ ادامهٔ ردیابی بی‌معنی است
                for comparison in COMPARISON.finditer(lines[offset]):
                    if comparison.group(1) != name:
                        continue
                    blamed = sorted(risky)[0]
                    found.append((offset + 1, name, blamed, types[blamed], lines[offset].strip()))
                    break
    return found


def main() -> int:
    targets = sys.argv[1:] or ["app/src"]
    files = []
    for target in targets:
        if os.path.isdir(target):
            for root, _, names in os.walk(target):
                files.extend(os.path.join(root, n) for n in names if n.endswith(".kt"))
        elif target.endswith(".kt"):
            files.append(target)
    declared = project_types(open(path, encoding="utf-8").read() for path in files)
    total = 0
    for path in sorted(files):
        for line_number, name, function, returned, source in problems_in(path, declared):
            total += 1
            print(f"  x {path}:{line_number}: «{name}» از `{function}(): {returned}` آمده ولی با عدد مقایسه شده — {source}")
    if total:
        return 1
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
