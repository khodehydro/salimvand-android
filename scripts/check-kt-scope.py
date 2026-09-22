#!/usr/bin/env python3
"""بررسی «ارجاع خارج از دامنه» در فایل‌های Kotlin.

کامپایل کامل فایل‌های Compose در sandbox ممکن نیست (کلاس‌پَث Compose موجود نیست)،
پس هر فایل تنها کامپایل می‌شود و در میان خطاهای «unresolved reference» فقط نام‌هایی
گزارش می‌شوند که **در همان فایل تعریف شده‌اند**. چنین خطایی یعنی استفاده از یک متغیر
خارج از دامنه‌اش (مثل استفاده از متغیری که داخل بلوک remember ساخته شده) — نه نویزِ
کتابخانه‌های غایب (Compose/Coil/OkHttp/...) که همیشه حل‌نشده می‌مانند.

استفاده: python3 scripts/check-kt-scope.py <file.kt> [<file2.kt> ...]
"""
import os
import re
import subprocess
import sys

KOTLINC = os.environ.get("KOTLINC", "/tmp/kotlinc/bin/kotlinc")
ANDROID_JAR = os.environ.get("ANDROID_JAR", "/tmp/android-platforms/android-36/android.jar")
LIBS = os.environ.get("TESTLIBS", "/tmp/testlibs")

# فقط اعلان‌های «مقداردار» و توابع: پارامترها و گیرنده‌های extension (مثل
# fun DrawScope.x) نباید وارد شوند، وگرنه مثبت کاذب می‌سازند.
PROPERTY_DECL = re.compile(r"\b(?:val|var)\s+([A-Za-z_]\w*)\s*(?::[^=\n]*)?=")
FUNCTION_DECL = re.compile(r"\bfun\s+([A-Za-z_]\w*)\s*\(")
DECLARATION = re.compile(
    "(?:" + PROPERTY_DECL.pattern + ")|(?:" + FUNCTION_DECL.pattern + ")"
)
UNRESOLVED = re.compile(r"error: unresolved reference '([^']+)'")


def declared_names(text: str) -> set:
    names = set()
    for match in DECLARATION.finditer(text):
        for group in match.groups():
            if group:
                names.add(group)
    return names


def compiled_unresolved(path: str) -> set:
    classpath = ":".join(
        p for p in [
            ANDROID_JAR,
            os.path.join(LIBS, "zxing-core-3.5.3.jar"),
            os.path.join(LIBS, "kotlinx-serialization-json-jvm-1.9.0.jar"),
            os.path.join(LIBS, "kotlinx-serialization-core-jvm-1.9.0.jar"),
        ] if os.path.exists(p)
    )
    result = subprocess.run(
        [KOTLINC, "-nowarn", "-cp", classpath, "-d", "/tmp/kt-scope-out", path],
        capture_output=True, text=True,
    )
    return set(UNRESOLVED.findall(result.stdout + result.stderr))


def main() -> int:
    files = sys.argv[1:]
    if not files:
        print("فایلی برای بررسی داده نشد.")
        return 0
    problems = []
    for path in files:
        if not os.path.exists(path):
            continue
        text = open(path, encoding="utf-8").read()
        own = declared_names(text)
        for name in sorted(compiled_unresolved(path)):
            # فقط نام‌هایی که خود فایل تعریف کرده و در جای دیگری حل نشده‌اند
            if name in own:
                problems.append(f"{path}: ارجاع به «{name}» خارج از دامنه‌اش")
    if problems:
        print("  x خطای دامنهٔ متغیر:")
        for item in problems:
            print("    -", item)
        return 1
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
