#!/usr/bin/env python3
"""بررسی «ارجاع خارج از دامنه» در فایل‌های Kotlin.

زمینه: خطای واقعی کاربر «ProductsScreen.kt:303 Unresolved reference 'voiceMatch'» از
این جنس بود که متغیری داخل بلوک `remember { }` ساخته شده بود و بیرون از آن استفاده
می‌شد. کامپایل کامل فایل‌های Compose در sandbox ممکن نیست (کلاس‌پَث Compose/Room
موجود نیست) و کامپایل تک‌فایل خطاهای آبشاری زیادی می‌سازد. راه‌حل: فایل جاری و
نسخهٔ همان فایل در HEAD کامپایل می‌شوند و فقط نام‌هایی گزارش می‌شوند که **تازه**
اضافه شده‌اند (نویز مشترک دو طرف حذف می‌شود).

استفاده: python3 scripts/check-kt-scope.py <file.kt> [<file2.kt> ...]
خروج ۱ در صورت یافتن خطای تازه.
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

# پارامترهای تابع/لامبدا/destructuring ارجاعشان خطای دامنه نیست.
PARAM_DECL = re.compile(r"[A-Za-z_]\w*\s*:\s*[A-Za-z_][\w<>, ?.]*\s*[,)=]")
LAMBDA_PARAM = re.compile(r"\{\s*([A-Za-z_]\w*(?:\s*,\s*[A-Za-z_]\w*)*)\s*(?::[^->]*)?->")
DESTRUCTURE = re.compile(r"\(\s*([A-Za-z_]\w*(?:\s*,\s*[A-Za-z_]\w*)+)\s*\)\s*=")
FUNCTION_PARAMS = re.compile(r"\bfun\s+(?:[A-Za-z_][\w.<>?]*\.)?[A-Za-z_]\w*\s*\(([^)]*)\)")

UNRESOLVED = re.compile(r"unresolved reference '([^']+)'\.")
UNRESOLVED_PLAIN = re.compile(r"unresolved reference '([^']+)'")
# «on receiver of type …» نویزِ عضوگیری روی نوع Any است، نه متغیر خارج از دامنه.
MEMBER_ACCESS = re.compile(r"unresolved reference '[^']+' on receiver of type")

# برای فایل‌های تازه (بدون نسخهٔ پایه) از این حد به بعد نویز آبشاری فرض می‌شود.
NOISE_LIMIT = 8


def declared_names(text: str) -> set:
    """نام‌هایی که خود فایل به‌صورت val/var یا fun تعریف کرده است."""
    names = set()
    for match in DECLARATION.finditer(text):
        for group in match.groups():
            if group:
                names.add(group)
    return names


def parameter_names(text: str) -> set:
    """نام پارامترهای تابع/لامبدا/destructuring."""
    names = set()
    for match in FUNCTION_PARAMS.finditer(text):
        for chunk in match.group(1).split(","):
            head = re.split(r"[:=]", chunk, 1)[0].strip().strip("()")
            if re.fullmatch(r"[A-Za-z_]\w*", head):
                names.add(head)
    for match in LAMBDA_PARAM.finditer(text):
        names |= {n.strip() for n in match.group(1).split(",") if re.fullmatch(r"[A-Za-z_]\w*", n.strip())}
    for match in DESTRUCTURE.finditer(text):
        names |= {n.strip() for n in match.group(1).split(",") if re.fullmatch(r"[A-Za-z_]\w*", n.strip())}
    for match in PARAM_DECL.finditer(text):
        names.add(match.group(0).split(":", 1)[0].strip())
    return names


ERROR_HEAD = re.compile(r"^\s*\S+\.kt:(\d+):(\d+): error: (.*)$")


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
    lines = (result.stdout + result.stderr).splitlines()
    found = set()
    for index, line in enumerate(lines):
        head = ERROR_HEAD.match(line)
        if not head or MEMBER_ACCESS.search(head.group(3)):
            continue
        name_match = UNRESOLVED.search(head.group(3)) or UNRESOLVED_PLAIN.search(head.group(3))
        if not name_match:
            continue
        name = name_match.group(1)
        # خروجی کامپایلر: سرآیند خطا، بعد خط سورس، بعد کارت
        source = lines[index + 1] if index + 1 < len(lines) else ""
        column = int(head.group(2)) - 1
        window = source[column:column + len(name) + 3]
        before = source[:column].rstrip()
        if before.endswith("."):
            continue  # عضوگیری روی نمونه (x.name)
        if re.match(re.escape(name) + r"\s*=(?!=)", window) and (
            before.endswith("(") or before.endswith(",")
        ):
            continue  # آرگومان نام‌دار: Foo(total = …)
        found.add(name)
    return found


def git_head_version(path: str):
    """نسخهٔ فایل در HEAD (برای حذف نویز مشترک) یا None اگر فایل تازه باشد."""
    relative = os.path.relpath(os.path.abspath(path), os.getcwd())
    result = subprocess.run(
        ["git", "show", f"HEAD:{relative}"], capture_output=True, text=True
    )
    if result.returncode != 0 or not result.stdout:
        return None
    return result.stdout


def main() -> int:
    files = [f for f in sys.argv[1:] if f.endswith(".kt")]
    if not files:
        print("فایلی برای بررسی داده نشد.")
        return 0
    problems = []
    checked = 0
    for path in files:
        if not os.path.exists(path):
            continue
        text = open(path, encoding="utf-8").read()
        own = declared_names(text) - parameter_names(text)
        current = {name for name in compiled_unresolved(path) if name in own}

        baseline = git_head_version(path)
        if baseline is not None:
            temporary = "/tmp/kt-scope-baseline-" + os.path.basename(path)
            open(temporary, "w", encoding="utf-8").write(baseline)
            previous = {name for name in compiled_unresolved(temporary) if name in own}
            suspects = sorted(current - previous)
        else:
            suspects = sorted(current)
            if len(suspects) > NOISE_LIMIT:
                print(f"  ~ {path}: {len(suspects)} نام مشکوک (فایل تازه و پرنویز؛ بررسی دستی لازم است)")
                continue

        checked += 1
        for name in suspects:
            problems.append(f"{path}: ارجاع به «{name}» خارج از دامنه‌اش")

    if problems:
        print("  x خطای دامنهٔ متغیر:")
        for item in problems:
            print("    -", item)
        return 1
    if checked == 0:
        print("  ok (فایلی برای داوری نبود)")
        return 0
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
