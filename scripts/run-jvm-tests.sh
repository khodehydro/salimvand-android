#!/usr/bin/env bash
# اجرای تست‌های JVM (بدون شبیه‌ساز و بدون Gradle) در محیط‌های بدون دسترسی به
# Maven Central. پیش‌نیازها:
#   - JDK 17  (pip install --user --break-system-packages jdk4py==17.0.9.2)
#   - kotlinc (npm pack kotlin-compiler و extract در /tmp/kotlinc)
#   - kotlinx-serialization-json-jvm + core (از wheel «kotlin-jupyter-kernel»
#     روی PyPI قابل استخراج است) و zxing-core-3.5.3.jar در /tmp/testlibs
# در محیط عادی توسعه همان `./gradlew testDebugUnitTest` کافی است؛ این اسکریپت
# فقط برای sandbox/CI بدون اینترنت آزاد است.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/app/src/main/java/com/hydro/salimvand"
TESTS="$ROOT/app/src/test/java/com/hydro/salimvand"
KOTLINC="${KOTLINC:-/tmp/kotlinc/bin/kotlinc}"
LIBS="${TESTLIBS:-/tmp/testlibs}"
OUT="$(mktemp -d)"
CP="$LIBS/kotlinx-serialization-json-jvm-1.9.0.jar:$LIBS/kotlinx-serialization-core-jvm-1.9.0.jar:$LIBS/zxing-core-3.5.3.jar"
# تست‌های کوروتینی pagination از همین compiler distribution استفاده می‌کنند.
COROUTINES_JAR="${COROUTINES_JAR:-$(dirname "$KOTLINC")/../lib/kotlinx-coroutines-core-jvm.jar}"
if [ -f "$COROUTINES_JAR" ]; then
  CP="$CP:$COROUTINES_JAR"
fi

mkdir -p "$OUT/stubs/org/junit" "$OUT/stubs/androidx/room" "$OUT/runner"

# استاب‌های سبک junit/room — فقط برای کامپایل سورس‌های خالص JVM
cat > "$OUT/stubs/org/junit/Junit.kt" <<'EOF'
package org.junit
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class Test
object Assert {
    @JvmStatic fun assertEquals(expected: Any?, actual: Any?) {
        if (expected != actual) throw AssertionError("expected=<$expected> actual=<$actual>")
    }
    @JvmStatic fun assertEquals(message: String, expected: Any?, actual: Any?) {
        if (expected != actual) throw AssertionError("$message: expected=<$expected> actual=<$actual>")
    }
    @JvmStatic fun assertTrue(condition: Boolean) { if (!condition) throw AssertionError("expected true") }
    @JvmStatic fun assertTrue(message: String, condition: Boolean) { if (!condition) throw AssertionError(message) }
    @JvmStatic fun assertFalse(condition: Boolean) { if (condition) throw AssertionError("expected false") }
    @JvmStatic fun assertNull(obj: Any?) { if (obj != null) throw AssertionError("expected null, was <$obj>") }
    @JvmStatic fun assertNotNull(obj: Any?) { if (obj == null) throw AssertionError("expected non-null") }
}
EOF
cat > "$OUT/stubs/androidx/room/Room.kt" <<'EOF'
package androidx.room
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class Entity(val tableName: String = "", val indices: Array<Index> = [], val primaryKeys: Array<String> = [])
@Target()
@Retention(AnnotationRetention.BINARY)
annotation class Index(val value: Array<String> = [], val unique: Boolean = false)
@Target(AnnotationTarget.FIELD, AnnotationTarget.PROPERTY, AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.BINARY)
annotation class PrimaryKey(val autoGenerate: Boolean = false)
EOF
cat > "$OUT/runner/Runner.kt" <<'EOF'
import java.lang.reflect.InvocationTargetException
import org.junit.Test
fun main(args: Array<String>) {
    var passed = 0; var failed = 0
    val failures = mutableListOf<String>()
    for (className in args) {
        val cls = Class.forName(className)
        for (m in cls.declaredMethods.sortedBy { it.name }) {
            if (m.getAnnotation(Test::class.java) == null) continue
            val label = "${cls.simpleName}.${m.name}"
            try { m.invoke(cls.getDeclaredConstructor().newInstance()); println("PASS  $label"); passed++ }
            catch (e: InvocationTargetException) {
                val cause = e.cause ?: e
                println("FAIL  $label -> ${cause.javaClass.simpleName}: ${cause.message}")
                failures.add(label); failed++
            }
        }
    }
    println(); println("========== $passed passed, $failed failed ==========")
    if (failed > 0) { failures.forEach { println("  x $it") }; kotlin.system.exitProcess(1) }
}
EOF

# بررسی خطاهای معنایی که کامپایلر مستقل (بدون کلاس‌پَث Compose) نمی‌بیند:
# «val» نمی‌تواند «private set» داشته باشد — این خطا یک بار از دست بررسی رد شد.
echo "— بررسی الگوهای خطادار Kotlin…"
python3 - "$ROOT" <<'GUARD'
import re, pathlib, sys
root = pathlib.Path(sys.argv[1])
bad = []
for path in root.glob("app/src/**/*.kt"):
    lines = path.read_text(encoding="utf-8").split("\n")
    for i, line in enumerate(lines):
        if re.match(r'^\s*val\s+\w+', line) and "=" in line:
            j = i + 1
            while j < len(lines) and (lines[j].strip().startswith("//") or lines[j].strip() == ""):
                j += 1
            if j < len(lines) and lines[j].strip() == "private set":
                bad.append(f"{path.relative_to(root)}:{i+1}")
if bad:
    print("  x val با private set (کامپایل نمی‌شود):")
    for item in bad:
        print("    -", item)
    sys.exit(1)
print("  ok")
GUARD

# بررسی «مقایسهٔ عددی روی مقدار غیرعددی»: وابستگیِ نوعِ بازگشتی؛ این خطا یک بار
# از دست بررسی رد شد (val count = refreshShelves()  و بعد if (count > 0)).
if [ -x "$ROOT/scripts/check-kt-returns.py" ]; then
  echo "— بررسی نوع بازگشتی و مقایسه‌ها…"
  python3 "$ROOT/scripts/check-kt-returns.py" "$ROOT/app/src" || exit 1
fi

# بررسی «تصادم امضای JVM» بین پراپرتی‌ها و توابع set*/get*/is* — این خطا فقط با
# کامپایل کامل Gradle دیده می‌شد (AppState: geminiTranscriptConsentGranted).
echo "— بررسی تصادم امضای JVM پراپرتی‌ها و توابع…"
python3 "$ROOT/scripts/check-kt-jvm-clashes.py" \
  $(find "$ROOT/app/src" -name '*.kt') || exit 1

# بررسی «ارجاع خارج از دامنه»: دستهٔ خطایی که با کامپایل مستقل فایل‌های Compose
# دیده نمی‌شود (مثل استفاده از متغیری که داخل بلوک remember تعریف شده). فقط فایل‌های
# حاوی تغییرات بررسی می‌شوند تا اجرای تست‌ها کند نشود.
if command -v git >/dev/null 2>&1 && [ -x "$ROOT/scripts/check-kt-scope.py" ]; then
  CHANGED_KT="$(cd "$ROOT" && { git diff --name-only; git ls-files -o --exclude-standard; } 2>/dev/null | { grep '\.kt$' || true; } | sort -u | sed "s|^|$ROOT/|")"
  if [ -n "$CHANGED_KT" ]; then
    echo "— بررسی دامنهٔ متغیر در فایل‌های تغییریافته…"
    python3 "$ROOT/scripts/check-kt-scope.py" $CHANGED_KT || exit 1
  fi
fi

# بررسی «فراخوانی کامپوننت بدون import» — همان خطای Unresolved reference که فقط
# بیلد دستگاه نشان می‌داد (AppSearchField)؛ ارزان است و کل main را می‌پوشاند.
if [ -x "$ROOT/scripts/check-kt-component-imports.py" ]; then
  echo "— بررسی import کامپوننت‌ها…"
  python3 "$ROOT/scripts/check-kt-component-imports.py" || exit 1
fi

echo "— کامپایل سورس‌های اصلی…"
"$KOTLINC" -nowarn -cp "$CP" -d "$OUT/main" \
  "$OUT/stubs/org/junit/Junit.kt" "$OUT/stubs/androidx/room/Room.kt" \
  "$SRC/util/Format.kt" "$SRC/util/Jalali.kt" "$SRC/util/AppTextScale.kt" "$SRC/data/Models.kt" "$SRC/data/CartRules.kt" "$SRC/data/LocationOrder.kt" "$SRC/data/ReferenceCreateRules.kt" "$SRC/data/ShelfTargets.kt" "$SRC/data/SyncConcurrency.kt" "$SRC/data/SyncRecovery.kt" "$SRC/data/InventorySnapshot.kt" "$SRC/data/SyncMetrics.kt" "$SRC/data/local/SyncEntities.kt" "$SRC/data/local/InventorySupplierSummary.kt" "$SRC/data/CategoryCreateRules.kt" \
  "$SRC/data/remote/ApiConfig.kt" "$SRC/data/remote/ApiError.kt" "$SRC/data/remote/AckCursorPolicy.kt" "$SRC/data/remote/JsonPick.kt" \
  "$SRC/data/remote/CursorPagination.kt" "$SRC/data/remote/SyncDtos.kt" \
  "$SRC/data/remote/InvoicePublicLinkMapper.kt" "$SRC/data/remote/InventoryDtos.kt" "$SRC/data/remote/InventoryItemMapper.kt" \
  "$SRC/data/remote/MobileSearchDtos.kt" "$SRC/data/remote/MobileProductSearchCriteria.kt" \
  "$SRC/data/remote/OperationPayloads.kt" "$SRC/data/remote/EntityMapper.kt" \
  "$SRC/data/search/FaSearch.kt" \
  "$SRC/data/voice/VoiceOrder.kt" "$SRC/data/voice/VoiceProductMatcher.kt" "$SRC/data/voice/VoiceSearchQuery.kt" \
  "$SRC/data/barcode/BarcodeReader.kt" "$SRC/data/barcode/BarcodeCodes.kt" "$SRC/data/barcode/BarcodeCartRules.kt"

echo "— کامپایل تست‌ها…"
mkdir -p "$OUT/testsrc"
cp "$TESTS/SyncErrorRoutingTest.kt" "$TESTS/AckCursorPolicyTest.kt" "$TESTS/ApiErrorTest.kt" "$TESTS/FormatTest.kt" \
   "$TESTS/JalaliTest.kt" "$TESTS/JsonPickTest.kt" "$TESTS/VoiceParserTest.kt" "$TESTS/OperationPayloadsTest.kt" \
   "$TESTS/EntityMapperTest.kt" "$TESTS/BarcodeScanTest.kt" "$TESTS/ShelfTargetsTest.kt" "$TESTS/CartRulesTest.kt" \
   "$TESTS/LocationOrderTest.kt" "$TESTS/ReferenceCreateRulesTest.kt" "$TESTS/InvoicePublicLinkMapperTest.kt" \
   "$TESTS/FaSearchTest.kt" "$TESTS/MobileSearchMapperTest.kt" "$TESTS/MobileProductSearchCriteriaTest.kt" \
   "$TESTS/CursorPaginationTest.kt" "$TESTS/InventoryItemMapperTest.kt" "$TESTS/InventoryMapperParityTest.kt" "$TESTS/InventorySupplierSummaryTest.kt" "$TESTS/SyncConcurrencyTest.kt" "$TESTS/SyncRecoveryTest.kt" "$TESTS/SyncMetricsTest.kt" \
   "$TESTS/AppTextScaleTest.kt" "$TESTS/CategoryCreateRulesTest.kt" "$OUT/testsrc/"
sed 's/import org.junit.Assert.\*/import org.junit.Assert.assertEquals/' \
  "$TESTS/ExampleUnitTest.kt" > "$OUT/testsrc/ExampleUnitTest.kt"
"$KOTLINC" -nowarn -cp "$CP:$OUT/main" -d "$OUT/test" "$OUT/testsrc/"*.kt "$OUT/runner/Runner.kt"

echo "— اجرا…"
java -Dfile.encoding=UTF-8 \
  -cp "$CP:$OUT/main:$OUT/test:$(dirname "$KOTLINC")/../lib/kotlin-stdlib.jar" RunnerKt \
  com.hydro.salimvand.SyncErrorRoutingTest \
  com.hydro.salimvand.AckCursorPolicyTest \
  com.hydro.salimvand.ApiErrorTest \
  com.hydro.salimvand.FormatTest \
  com.hydro.salimvand.JalaliTest \
  com.hydro.salimvand.VoiceParserTest \
  com.hydro.salimvand.BarcodeScanTest \
  com.hydro.salimvand.ShelfTargetsTest \
  com.hydro.salimvand.LocationOrderTest \
  com.hydro.salimvand.ReferenceCreateRulesTest \
  com.hydro.salimvand.InvoicePublicLinkMapperTest \
  com.hydro.salimvand.CartRulesTest \
  com.hydro.salimvand.JsonPickTest \
  com.hydro.salimvand.OperationPayloadsTest \
  com.hydro.salimvand.EntityMapperTest \
  com.hydro.salimvand.FaSearchTest \
  com.hydro.salimvand.MobileSearchMapperTest \
  com.hydro.salimvand.MobileProductSearchCriteriaTest \
  com.hydro.salimvand.CursorPaginationTest \
  com.hydro.salimvand.InventoryItemMapperTest \
  com.hydro.salimvand.InventoryMapperParityTest \
  com.hydro.salimvand.InventorySupplierSummaryTest \
  com.hydro.salimvand.SyncConcurrencyTest \
  com.hydro.salimvand.SyncRecoveryTest \
  com.hydro.salimvand.SyncMetricsTest \
  com.hydro.salimvand.AppTextScaleTest \
  com.hydro.salimvand.CategoryCreateRulesTest \
  com.hydro.salimvand.ExampleUnitTest
