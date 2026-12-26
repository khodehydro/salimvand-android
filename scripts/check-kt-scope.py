#!/usr/bin/env python3
"""بررسی «ارجاع خارج از دامنه» در فایل‌های Kotlin — تحلیل نحوی بلوک‌ها.

خطای واقعی که این اسکریپت باید بگیرد (از کاربر):

    ProductsScreen.kt:303 Unresolved reference 'voiceMatch'

که از این جنس بود: متغیری داخل `remember { … }` تعریف شده و بیرون از آن استفاده
شده. کامپایل تک‌فایل در sandbox جواب نمی‌دهد (کلاس‌پَث Compose نیست و خطاهای
آبشاری خودشان خطای واقعی را می‌پوشانند)، پس دامنه را خودمان مدل می‌کنیم:

  • اعلان‌های «محلی» (val/var داخل بدنهٔ تابع یا لامبدا) فقط در همان بلوک معتبرند.
  • اعلان‌های سطح کلاس/فایل/پارامتر سازنده در همه‌جای فایل معتبرند (نادیده گرفته
    می‌شوند) — چون بلوک‌ها کلاس‌آگاه نیستند و وگرنه مثبت کاذب می‌سازند.
  • پارامترهای تابع/لامبدا/for/catch در همان بلوک معتبرند.
  • ارجاع با «.» (عضویت)، آرگومان نام‌دار (`f(x = 1)`) و ارجاع به تابعِ هم‌نام
    نادیده گرفته می‌شود.

استفاده: python3 scripts/check-kt-scope.py <file.kt> [<file2.kt> ...]
خروج ۱ در صورت یافتن خطا.
"""
import re
import sys

IDENT = r"[A-Za-z_]\w*"
# محل اعلان، مستقل از اینکه مقدار اولیه داشته باشد یا نه:
#   val x = …  |  var x: Int  |  val x by lazy { … }  |  val (a, b) = …
PROPERTY_DECL = re.compile(r"\b(val|var)\s+(" + IDENT + r"|\([^)]*\))")
FUNCTION_DECL = re.compile(r"\bfun\s+(?:[A-Za-z_][\w.<>?]*\.)?" + IDENT + r"\s*\(([^)]*)\)")
LAMBDA_HEAD = re.compile(r"\{\s*(" + IDENT + r"(?:\s*:\s*[^,->]+)?(?:\s*,\s*" + IDENT + r"(?:\s*:\s*[^,->]+)?)*)\s*->")
FOR_HEAD = re.compile(r"\bfor\s*\(\s*(" + IDENT + r")\b")
CATCH_HEAD = re.compile(r"\bcatch\s*\(\s*(" + IDENT + r")\s*:")
CLASS_HEAD = re.compile(r"\b(class|interface|object|enum\s+class|companion\s+object)\b[^\n]*$")
IMPLICIT = {"it", "this", "super"}
# کلمه‌های کلیدی که هرگز «ارجاع» نیستند
KEYWORDS = {
    "val", "var", "fun", "class", "object", "interface", "enum", "return", "if", "else",
    "for", "while", "when", "try", "catch", "finally", "throw", "in", "is", "as", "by",
    "import", "package", "private", "public", "internal", "protected", "override", "open",
    "data", "sealed", "abstract", "const", "lateinit", "suspend", "inline", "operator",
    "infix", "companion", "constructor", "init", "typealias", "where", "out", "vararg",
}


def strip_comments_and_strings(text: str) -> str:
    """حذف کامنت‌ها/رشته‌ها با نگه‌داشتن ساختار خطوط (برای شمارهٔ خط درست)."""
    out, index, length = [], 0, len(text)
    while index < length:
        char = text[index]
        nxt = text[index + 1] if index + 1 < length else ""
        if char == "/" and nxt == "/":
            while index < length and text[index] != "\n":
                index += 1
            continue
        if char == "/" and nxt == "*":
            index += 2
            while index < length and not (text[index] == "*" and index + 1 < length and text[index + 1] == "/"):
                out.append("\n" if text[index] == "\n" else " ")
                index += 1
            index += 2
            out.append("  ")
            continue
        if text.startswith('"""', index):
            index += 3
            out.append("   ")
            while index < length and not text.startswith('"""', index):
                out.append("\n" if text[index] == "\n" else " ")
                index += 1
            index += 3
            out.append("   ")
            continue
        if char == '"':
            # متنِ رشته حذف می‌شود، ولی درج‌های «$var» و «${ … }» کد Kotlin‌اند و
            # باید بمانند تا دامنهٔ متغیرِ استفاده‌شده در رشته هم بررسی شود.
            out.append(" ")
            index += 1
            while index < length:
                if text[index] == "\\":
                    out.append("  ")
                    index += 2
                    continue
                if text[index] == '"':
                    out.append(" ")
                    index += 1
                    break
                if text[index] == "$" and index + 1 < length:
                    following = text[index + 1]
                    if following == "{":
                        depth, cursor = 1, index + 2
                        while cursor < length and depth > 0:
                            if text[cursor] == "{":
                                depth += 1
                            elif text[cursor] == "}":
                                depth -= 1
                            cursor += 1
                        inner = text[index + 2:cursor - 1]
                        out.append("${" + strip_comments_and_strings(inner) + "}")
                        index = cursor
                        continue
                    if re.match(IDENT, following):
                        name_match = re.match(IDENT, text[index + 1:])
                        out.append("$" + name_match.group(0))
                        index += 1 + len(name_match.group(0))
                        continue
                out.append("\n" if text[index] == "\n" else " ")
                index += 1
            continue
        if char == "'":
            char_literal = re.match(r"'(\\.|[^'\\])'", text[index:])
            if char_literal:
                out.append(" " * len(char_literal.group(0)))
                index += len(char_literal.group(0))
                continue
        if char == "`":
            # نام پشتیبان‌شدهٔ (backtick) تابع/تست، شناسه است نه ارجاع متغیر
            closing = text.find("`", index + 1)
            if closing > index:
                out.append(" " * (closing - index + 1))
                index = closing + 1
                continue
        out.append(char)
        index += 1
    return "".join(out)


class Block:
    __slots__ = ("open", "close", "params", "kind")

    def __init__(self, open_offset: int, kind: str):
        self.open = open_offset
        self.close = 10 ** 12
        self.params: set = set()
        self.kind = kind

    def contains(self, offset: int) -> bool:
        return self.open <= offset <= self.close


def head_text(code: str, opening: int) -> str:
    """متن سرآیند بلوکی که با `{` در این آفست باز می‌شود (تقریبی و کافی)."""
    start = max(code.rfind("}", 0, opening), code.rfind("{", 0, opening),
                code.rfind(";", 0, opening), code.rfind("\n\n", 0, opening))
    return code[start + 1:opening]


def classify(head: str) -> str:
    if CLASS_HEAD.search(head.strip()) or re.search(r"\)\s*:\s*[^=]*$", head.strip()) and CLASS_HEAD.search(head):
        return "class"
    if FUNCTION_DECL.search(head):
        return "fun"
    if "->" in head:
        return "lambda"
    if re.search(r"\b(if|else|for|while|try|catch|finally|when|do)\b", head):
        return "control"
    # آرگومان لامبدایی مثل remember(keys) { … } یا run { … }
    if re.search(r"[\w)\]]\s*\([^()]*\)?\s*$", head) or re.search(r"[A-Za-z_]\w*\s*$", head.strip()):
        return "lambda"
    return "other"


def function_param_spans(code: str):
    """فهرست پارامترهای هر `fun` با توازن پرانتز (پیش‌فرض‌های تودرتو)."""
    spans = []
    for match in re.finditer(r"\bfun\s+(?:[A-Za-z_][\w.<>?]*\.)?(?:`[^`]*`|" + IDENT + r")\s*\(", code):
        start = match.end()  # بعد از پرانتز باز
        depth = 1
        index = start
        while index < len(code) and depth > 0:
            char = code[index]
            if char == "(":
                depth += 1
            elif char == ")":
                depth -= 1
            index += 1
        spans.append(code[start:index - 1])
    return spans


def param_names(raw: str) -> set:
    names = set()
    for chunk in raw.split(","):
        head = re.split(r"[:=]", chunk, 1)[0].strip().strip("()")
        # پارامتر vararg: «vararg bytes: Int» — کلیدواژهٔ vararg از نام جدا می‌شود
        head = re.sub(r"^vararg\s+", "", head or "")
        if re.fullmatch(IDENT, head or ""):
            names.add(head)
    return names


def collect_params(code: str) -> set:
    """همهٔ نام‌های پارامتر تابع/لامبدا/for/catch در فایل (دامنهٔ محافظه‌کارانه)."""
    names = set()
    for raw in function_param_spans(code):
        names |= param_names(raw)
    for match in LAMBDA_HEAD.finditer(code):
        names |= param_names(match.group(1))
    for match in FOR_HEAD.finditer(code):
        names.add(match.group(1))
    for match in CATCH_HEAD.finditer(code):
        names.add(match.group(1))
    # destructure کردن در لامبدا/for: «… forEachIndexed { i, (customer, debt) -> »
    # و «for ((shelf, basket) in pairs)» — نام‌های داخل پرانتز هم پارامترند.
    for match in re.finditer(r"\(([^()]+)\)\s*->", code):
        names |= param_names(match.group(1))
    for match in re.finditer(r"\bfor\s*\(\s*\(([^()]+)\)", code):
        names |= param_names(match.group(1))
    return names


def build_blocks(code: str, global_params: set = None):
    blocks = []
    stack = []
    for match in re.finditer(r"[{}]", code):
        if match.group(0) == "{":
            head = head_text(code, match.start())
            kind = classify(head)
            block = Block(match.start(), kind)
            for head_match in FUNCTION_DECL.finditer(head):
                block.params |= param_names(head_match.group(1))
            for head_match in LAMBDA_HEAD.finditer(head):
                block.params |= param_names(head_match.group(1))
            for head_match in FOR_HEAD.finditer(head):
                block.params.add(head_match.group(1))
            for head_match in CATCH_HEAD.finditer(head):
                block.params.add(head_match.group(1))
            stack.append(block)
            blocks.append(block)
        elif stack:
            stack.pop().close = match.start()
    return blocks


def innermost(blocks, offset: int):
    candidate = None
    for block in blocks:
        if block.contains(offset) and (candidate is None or block.open >= candidate.open):
            candidate = block
    return candidate


def enclosing(blocks, offset: int):
    return [b for b in blocks if b.contains(offset)]


def is_class_level(code: str, offset: int, blocks) -> bool:
    """اعلان در بدنهٔ کلاس/فایل یا پارامتر سازنده؟ (در همه‌جای فایل معتبر)"""
    block = innermost(blocks, offset)
    if block is None or block.kind == "class":
        return True
    # پارامتر سازنده: داخل پرانتزِ سرآیند کلاس
    head = head_text(code, block.open)
    if CLASS_HEAD.search(head.strip()) and "(" in head:
        return True
    return False


def class_level_names(code: str, blocks) -> set:
    """نام‌هایی که در سطح کلاس/فایل یا پارامتر سازنده‌اند.

    ارجاع به این‌ها در هر جای فایل معتبر است (گیرندهٔ ضمنی `this` در توابع
    افزونه‌ای مثل `fun ProductDto.toEntity() = ProductEntity(id = id)` که از نظر
    نحوی از متغیر محلی قابل تفکیک نیست).
    """
    names = set()
    for match in PROPERTY_DECL.finditer(code):
        if not is_class_level(code, match.start(), blocks):
            continue
        raw = match.group(2)
        parts = raw.strip("()").split(",") if raw.startswith("(") else [raw]
        names |= {part.strip() for part in parts if re.fullmatch(IDENT, part.strip() or "")}
    return names


def local_declarations(code: str, blocks):
    """val/varهای محلی (داخل تابع/لامبدا/کنترل) با بلوکشان."""
    found = []
    spans = []
    for match in PROPERTY_DECL.finditer(code):
        kind, name = match.group(1), match.group(2)
        spans.append(match.span())
        if is_class_level(code, match.start(), blocks):
            continue
        block = innermost(blocks, match.start())
        names = ([n.strip() for n in name.strip("()").split(",")]
                 if name.startswith("(") else [name])
        for item in names:
            if re.fullmatch(IDENT, item or ""):
                found.append((item, match.start(), block))
    return found, spans


def references(code: str, names, decl_spans, blocks):
    """ارجاع‌های بی‌نقطه و بی‌آرگومان‌نام‌دار به نام‌های محلی."""
    found = []
    for name in names:
        for match in re.finditer(r"(?<![\w.])" + re.escape(name) + r"\b(?!\s*[:(])", code):
            start = match.start()
            if any(a <= start < b for a, b in decl_spans):
                continue  # خودِ اعلان
            after = code[match.end():]
            # آرگومان نام‌دار در فراخوانی چندخطی: f(  a,\n  name = …)  → پیش از نام
            # یک «,» یا «(» است، حتی اگر در خط قبل باشد.
            prefix = code[:start].rstrip()
            if re.match(r"\s*=(?!=)", after) and prefix[-1:] in {",", "("}:
                continue
            found.append((name, start))
    return found


def project_class_names(root: str = None) -> set:
    """نام ویژگی‌های سطح‌کلاس در کل پروژه.

    ارجاع به این نام‌ها از هر فایلی معتبر است (ویژگی کلاس که در فایل دیگری تعریف
    شده و در توابع افزونه‌ای با `this` ضمنی خوانده می‌شود). بدون این استثنا،
    گزارش‌های کاذب انبوه می‌شود.
    """
    import os
    root = root or os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "app", "src")
    if not os.path.isdir(root):
        return set()
    names = set()
    for folder, _, files in os.walk(root):
        for name in files:
            if not name.endswith(".kt"):
                continue
            try:
                code = strip_comments_and_strings(open(os.path.join(folder, name), encoding="utf-8").read())
            except OSError:
                continue
            names |= class_level_names(code, build_blocks(code))
    return names


def check(path: str, exempt: set = None):
    code = strip_comments_and_strings(open(path, encoding="utf-8").read())
    blocks = build_blocks(code)
    declarations, spans = local_declarations(code, blocks)
    names = ({name for name, _, _ in declarations}
             - IMPLICIT - KEYWORDS - collect_params(code)
             - class_level_names(code, blocks) - (exempt or set()))
    # نام‌هایی که در فایل به‌عنوان پارامتر لامبدا/تابع هم می‌آیند
    param_names_all = set()
    for block in blocks:
        param_names_all |= block.params
    problems = []
    for name, offset in references(code, names, spans, blocks):
        chain = enclosing(blocks, offset)
        if any(name in block.params for block in chain):
            continue  # پارامتر همان بلوک است
        if any(
            declared == name and (block is None or block.contains(offset))
            for declared, decl_offset, block in declarations
            if decl_offset <= offset
        ):
            continue
        line = code.count("\n", 0, offset) + 1
        problems.append((name, line))
    return problems


def main() -> int:
    files = [f for f in sys.argv[1:] if f.endswith(".kt")]
    if not files:
        print("فایلی برای بررسی داده نشد.")
        return 0
    total = 0
    exempt = project_class_names()
    for path in files:
        import os
        if not os.path.exists(path):
            continue
        for name, line in check(path, exempt):
            total += 1
            print(f"  x {path}:{line}: «{name}» خارج از دامنهٔ تعریفش استفاده شده است.")
    if total:
        return 1
    print("  ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
