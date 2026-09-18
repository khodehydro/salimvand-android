package com.hydro.salimvand.data

/**
 * دادهٔ نمونه برای اجرای رابط کاربری.
 * در فاز بعد این لیست با داده‌های Bootstrap سرور (GET /api/v1/sync/bootstrap)
 * و کش Room جایگزین می‌شود.
 */
object DemoData {

    val categories = listOf(
        Category("all", "همه", CategoryIcon.ALL),
        Category("brake", "لنت و ترمز", CategoryIcon.BRAKE),
        Category("filter", "فیلترها", CategoryIcon.FILTER),
        Category("oil", "روغن و سیالات", CategoryIcon.OIL),
        Category("battery", "باتری", CategoryIcon.BATTERY),
        Category("belt", "تسمه", CategoryIcon.BELT),
        Category("suspension", "جلوبندی", CategoryIcon.SUSPENSION),
        Category("electrical", "برقی", CategoryIcon.ELECTRICAL),
        Category("body", "بدنه", CategoryIcon.BODY)
    )

    val shelves = listOf(
        Shelf("A-01"), Shelf("A-02"), Shelf("A-06"),
        Shelf("B-04"), Shelf("B-05"), Shelf("B-06"),
        Shelf("C-02"), Shelf("C-03"), Shelf("C-08"),
        Shelf("D-01"), Shelf("D-02"),
        Shelf("E-03"), Shelf("E-04"),
        Shelf("F-01"), Shelf("G-02"), Shelf("G-05")
    )

    val customers = listOf(
        Customer("walkin", "مشتری نقدی", balance = 0, isWalkIn = true),
        Customer("c-1", "اصغر سلیم‌وند", "۰۹۱۲۳۴۵۶۷۸۹", balance = 0),
        Customer("c-2", "تعمیرگاه سعید", "۰۲۱۴۴۵۵۶۶۷۷", balance = 1_250_000),
        Customer("c-3", "رضا کریمی", "۰۹۳۵۱۲۳۴۵۶۷", balance = 0),
        Customer("c-4", "محمدرضا احمدی", "۰۹۱۹۸۷۶۵۴۳۲", balance = 480_000)
    )

    val products = listOf(
        Product(
            id = "p-1", name = "لنت ترمز جلو پژو ۲۰۶", code = "PRD-1001", partNumber = "LP-206F",
            barcode = "6260001000014", categoryId = "brake", brand = "الیگ", shelf = "A-01",
            buyPrice = 185_0000, sellPrice = 245_0000, stock = 24, minStock = 8
        ),
        Product(
            id = "p-2", name = "لنت ترمز عقب پراید", code = "PRD-1002", partNumber = "LP-PD-R",
            barcode = "6260001000021", categoryId = "brake", brand = "پارس لنت", shelf = "A-02",
            buyPrice = 120_0000, sellPrice = 165_0000, stock = 6, minStock = 10
        ),
        Product(
            id = "p-3", name = "دیسک ترمز جلو دنا", code = "PRD-1003", partNumber = "DS-DENA",
            barcode = "6260001000038", categoryId = "brake", brand = "ایساکو", shelf = "A-06",
            buyPrice = 520_0000, sellPrice = 630_0000, stock = 11, minStock = 5
        ),
        Product(
            id = "p-4", name = "فیلتر روغن پژو ۴۰۵", code = "PRD-1004", partNumber = "FO-405",
            barcode = "6260001000045", categoryId = "filter", brand = "سرکان", shelf = "B-04",
            buyPrice = 45_0000, sellPrice = 68_0000, stock = 60, minStock = 15
        ),
        Product(
            id = "p-5", name = "فیلتر هوا سمند", code = "PRD-1005", partNumber = "FA-SAM",
            barcode = "6260001000052", categoryId = "filter", brand = "سرکان", shelf = "B-05",
            buyPrice = 52_0000, sellPrice = 78_0000, stock = 3, minStock = 12
        ),
        Product(
            id = "p-6", name = "فیلتر کابین تیبا", code = "PRD-1006", partNumber = "FC-TIBA",
            barcode = "6260001000069", categoryId = "filter", brand = "پاکسان", shelf = "B-06",
            buyPrice = 38_0000, sellPrice = 59_0000, stock = 41, minStock = 10
        ),
        Product(
            id = "p-7", name = "روغن موتور ۱۰W۴۰ سوپر پایا", code = "PRD-1007", partNumber = "OIL-1040",
            barcode = "6260001000076", categoryId = "oil", brand = "بهران", shelf = "C-02",
            buyPrice = 320_0000, sellPrice = 395_0000, stock = 18, minStock = 6, unit = "لیتر"
        ),
        Product(
            id = "p-8", name = "روغن گیربکس ۷۵W۹۰", code = "PRD-1008", partNumber = "OG-7590",
            barcode = "6260001000083", categoryId = "oil", brand = "ایرانول", shelf = "C-03",
            buyPrice = 285_0000, sellPrice = 340_0000, stock = 9, minStock = 5, unit = "لیتر"
        ),
        Product(
            id = "p-9", name = "ضدیخ سبز یک لیتری", code = "PRD-1009", partNumber = "ANT-G1",
            barcode = "6260001000090", categoryId = "oil", brand = "کاسپین", shelf = "C-08",
            buyPrice = 62_0000, sellPrice = 85_0000, stock = 27, minStock = 8, unit = "لیتر"
        ),
        Product(
            id = "p-10", name = "باتری ۶۰ آمپر سپاهان", code = "PRD-1010", partNumber = "BAT-60",
            barcode = "6260001000106", categoryId = "battery", brand = "سپاهان باتری", shelf = "D-01",
            buyPrice = 1_450_0000, sellPrice = 1_720_0000, stock = 5, minStock = 4
        ),
        Product(
            id = "p-11", name = "باتری ۵۰ آمپر برنا", code = "PRD-1011", partNumber = "BAT-50",
            barcode = "6260001000113", categoryId = "battery", brand = "برنا", shelf = "D-02",
            buyPrice = 1_180_0000, sellPrice = 1_390_0000, stock = 0, minStock = 3
        ),
        Product(
            id = "p-12", name = "تسمه تایم پژو ۲۰۶", code = "PRD-1012", partNumber = "TB-206",
            barcode = "6260001000120", categoryId = "belt", brand = "گیتس", shelf = "E-03",
            buyPrice = 210_0000, sellPrice = 265_0000, stock = 14, minStock = 6
        ),
        Product(
            id = "p-13", name = "تسمه دینام پراید", code = "PRD-1013", partNumber = "DB-PD",
            barcode = "6260001000137", categoryId = "belt", brand = "باندو", shelf = "E-04",
            buyPrice = 95_0000, sellPrice = 135_0000, stock = 22, minStock = 8
        ),
        Product(
            id = "p-14", name = "کمک فنر جلو سمند", code = "PRD-1014", partNumber = "SH-SAM-F",
            barcode = "6260001000144", categoryId = "suspension", brand = "عظام", shelf = "F-01",
            buyPrice = 780_0000, sellPrice = 940_0000, stock = 7, minStock = 4
        ),
        Product(
            id = "p-15", name = "شمع موتور پایه بلند", code = "PRD-1015", partNumber = "SP-NGK-L",
            barcode = "6260001000151", categoryId = "electrical", brand = "NGK", shelf = "G-02",
            buyPrice = 87_0000, sellPrice = 118_0000, stock = 33, minStock = 10
        ),
        Product(
            id = "p-16", name = "لامپ هالوژن H7", code = "PRD-1016", partNumber = "LB-H7",
            barcode = "6260001000168", categoryId = "electrical", brand = "فیلیپس", shelf = "G-05",
            buyPrice = 64_0000, sellPrice = 92_0000, stock = 48, minStock = 12
        ),
        Product(
            id = "p-17", name = "آینه بغل راست تیبا", code = "PRD-1017", partNumber = "MR-TIBA",
            barcode = "6260001000175", categoryId = "body", brand = "کروز", shelf = "G-05",
            buyPrice = 240_0000, sellPrice = 295_0000, stock = 2, minStock = 4
        )
    )
}
