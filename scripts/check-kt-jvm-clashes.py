#!/usr/bin/env python3
"""تشخیص تصادم امضای JVM بین پراپرتی‌های Kotlin و توابع set*/get*/is*.

الگوی خطا (یک بار در AppState رخ داد و فقط با کامپایل کامل Gradle دیده شد):
    var fooBar by mutableStateOf(...)      ← setter JVM: setFooBar(Z)V
    fun setFooBar(allowed: Boolean)        ← همان امضا → Platform declaration clash
سندباکس AppState را کامپایل نمی‌کند؛ این بررسی همان دستهٔ خطا را زودتر می‌بیند.
"""
import re
import sys
from pathlib import Path


def check(paths) -> int:
    failures = []
    for path in paths:
        text = Path(path).read_text(encoding="utf-8")
        props = {}
        for i, line in enumerate(text.split("\n"), start=1):
            m = re.match(r"\s*(?:var|val)\s+(\w+)", line)
            if m:
                props[m.group(1)] = i
        for i, line in enumerate(text.split("\n"), start=1):
            m = re.match(r"\s*fun\s+(?:set|get|is)(\w+)\(", line)
            if not m:
                continue
            for pname, pln in props.items():
                if pname.lower() == m.group(1).lower():
                    failures.append(
                        f"{path}:{i} fun هم‌امضا با setter/getter پراپرتی "
                        f"'{pname}' (خط {pln}) — نام تابع یا پراپرتی را عوض کنید"
                    )
    for item in failures:
        print("  -", item)
    return 1 if failures else 0


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("usage: check-kt-jvm-clashes.py <file.kt> [...]", file=sys.stderr)
        sys.exit(2)
    sys.exit(check(sys.argv[1:]))
