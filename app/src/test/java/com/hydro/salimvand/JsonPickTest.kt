package com.hydro.salimvand

import com.hydro.salimvand.data.remote.JsonPick
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** تست استخراج منعطف مقادیر از پاسخ سرور */
class JsonPickTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `text اولین کلید موجود را برمی‌گرداند`() {
        val obj = buildJsonObject {
            put("title", "لنت ترمز")
            put("name", "نام دیگر")
        }
        // ترتیب اولویت با «نام‌های داده‌شده» است نه ترتیب کلیدها در JSON
        assertEquals("نام دیگر", JsonPick.text(obj, "name", "title"))
        assertEquals("لنت ترمز", JsonPick.text(obj, "title", "name"))
        assertEquals("نام دیگر", JsonPick.text(obj, "missing", "name"))
        assertNull(JsonPick.text(obj, "missing"))
    }

    @Test
    fun `text به بزرگی حروف حساس نیست`() {
        val obj = buildJsonObject { put("ProductName", "فیلتر روغن") }
        assertEquals("فیلتر روغن", JsonPick.text(obj, "productname"))
    }

    @Test
    fun `text از شیء تو در تو نام را استخراج می‌کند`() {
        val obj = buildJsonObject {
            put("brand", buildJsonObject { put("name", "الیگ") })
        }
        assertEquals("الیگ", JsonPick.text(obj, "brand"))
    }

    @Test
    fun `number ارقام فارسی و جداکننده را می‌پذیرد`() {
        val obj = buildJsonObject {
            put("price", "۲٬۴۵۰٬۰۰۰")
            put("count", 12)
        }
        assertEquals(2450000L, JsonPick.number(obj, "price"))
        assertEquals(12, JsonPick.count(obj, "count"))
    }

    @Test
    fun `rows آرایه مستقیم و تو در تو را پیدا می‌کند`() {
        val direct = json.parseToJsonElement("""[{"id":"1"},{"id":"2"}]""")
        assertEquals(2, JsonPick.rows(direct).size)

        val nested = json.parseToJsonElement("""{"ok":true,"data":{"items":[{"id":"1"}]}}""")
        val data = (nested as JsonObject)["data"]!!
        assertEquals(1, JsonPick.rows(data).size)

        val empty: List<*> = JsonPick.rows(JsonArray(emptyList()))
        assertEquals(0, empty.size)
    }

    @Test
    fun `toLong اعشار را به عدد صحیح تبدیل می‌کند`() {
        assertEquals(1500L, JsonPick.toLong("1500.75"))
        assertEquals(-20L, JsonPick.toLong("-20"))
        assertEquals(9_007_199_254_740_993L, JsonPick.toLong("9007199254740993"))
        assertNull(JsonPick.toLong("نامعتبر"))
        assertNull(JsonPick.toLong(null))
    }
}
