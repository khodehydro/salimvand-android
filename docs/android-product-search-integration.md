# اتصال اندروید — جست‌وجوی هوشمند محصولات

این سند جمع‌بندی پیاده‌سازی سمت اندروید برای قرارداد
`docs/android-product-search-guide.md` (بخش‌های ۳ و ۴ و ۷) است تا رفتار
اپ و پنل قابل تطبیق باشد.

## چه چیزی سیم‌کشی شده است

| مسیر | استفاده در اپ | فایل |
| --- | --- | --- |
| `GET /mobile/products/search` | سرچ تایپ‌به‌تایپ تب محصولات با debounce ۳۰۰ms و صفحه‌بندی | `data/remote/ApiService.kt` → `mobileProductSearch` |
| `GET /mobile/products/barcode/{barcode}` | جست‌وجو با بارکد (اسکن و شیت بارکد)؛ اول در سطر جست‌وجوی بارکد | `data/remote/ApiService.kt` → `mobileProductByBarcode` |
| `GET /inventory/barcode/{barcode}` | فقط fallback برای بک‌اند‌های قدیمی (404/405 روی مسیر جدید) یا بارکدهایی که جست‌وجوی موبایل نمی‌بیند | `data/SyncRepository.kt` → `lookupBarcode` |
| `GET /inventory/items?q=…` | دیگر از سرچ UI فراخوانی نمی‌شود؛ فقط snapshot کامل همگام‌سازی | `data/SyncRepository.kt` → `fetchInventoryItems` |

## رفتار کلاینت

- **Debounce:** ۳۰۰ms در `AppState.searchMobileProducts` (سقف نرخ ۳۰۰ درخواست
  در دقیقه سرور با هر کلیدواژه‌ای به‌قدر کافی فاصله می‌گیرد). عبارت پیش از
  ارسال با `normalizeDigits` نرمال و به ۱۰۰ کاراکتر محدود می‌شود.
- **صفحه‌بندی:** `pageSize=24`؛ رسیدن اسکرول به انتهای فهرست، صفحهٔ بعد را با
  `AppState.loadMoreMobileSearch` می‌گیرد (ردیف‌های قبلی حفظ می‌شوند و خطای
  صفحهٔ بعدی نتیجهٔ فعلی را پاک نمی‌کند).
- **ترتیب:** سرچ ساده `sort` را نمی‌فرستد تا relevance/newest-first سرور حفظ
  شود. بعد از Apply دیالوگ، snapshot صریح `sort` به `name`، `stock-desc`،
  `stock-asc`، `price-desc` یا `price-asc` تبدیل می‌شود. سرور قبل از pagination
  روی همهٔ نتایج مرتب می‌کند؛ اندروید روی صفحات بارگذاری‌شده دوباره مرتب نمی‌کند.
- **فیلتر dialog:** موجودی (`all/low/out`)، مکان (`locationId`)، برند
  (`brandId`)، دسته، نام-only (`nameQuery`) و بازهٔ قیمت ارسال می‌شود. قیمت
  ورودی دیالوگ تومان است و به رشتهٔ ریال (`×10`) تبدیل می‌شود. انتخاب‌های
  سرور با شناسه هستند؛ گزینه‌های demo/قدیمی فقط در fallback محلی می‌مانند.
  `q` خالی هم با فیلترها از سرور صفحهٔ اول می‌گیرد.
- **آفلاین/خطا:** صفحهٔ اول ناموفق → نتیجه از کش Room با همان قرارداد توکنی
  سرور فیلتر می‌شود (`data/search/FaSearch.kt`، آینهٔ `normalizeFa`) و یک برچسب
  «از کش محلی» با پیام خطا دیده می‌شود. غلط یک‌حرفی و مترادف‌ها فقط سمت سرور
  حل می‌شوند؛ آفلاین تطابق لفظی توکنی است. اگر `nameFilter` فقط علامت باشد و
  توکن نداشته باشد، fallback محلی نتیجهٔ خالی می‌دهد، مثل `nameQuery` سرور.
- **کش نتیجهٔ جست‌وجو:** فقط صفحهٔ اول با `insertProductsIfAbsent` به کش اضافه
  می‌شود — ردیف‌های موجودِ همگام‌شده از `/inventory/items` بازنویسی نمی‌شوند تا
  اطلاعات قفسه/سبد/تأمین‌کننده از بین نرود؛ ولی محصولاتی که هنوز در کش نیستند
  قابل باز کردن جزئیات و ثبت موجودی می‌شوند. برای نمایش قلم مرتبط،
  `matchedItems[0]` و در صورت خالی بودن `items[0]` استفاده می‌شود.
- **بارکد:** بارکد ناشناخته در مسیر جدید خطا نیست (`data:null`)؛ کلاینت در
  همان حالت یک‌بار مسیر قدیمی را هم امتحان می‌کند و در نهایت «پیدا نشد» نشان
  می‌دهد. ارقام فارسی/عربی را سرور نرمال می‌کند و کلاینت هم واریانت‌های
  رایج کد را با `BarcodeCodes.variants` امتحان می‌کند.
- **نشست:** همهٔ فراخوانی‌ها زیر `withAccountTransition` هستند تا پاسخ دیرهنگام
  بعد از خروج/تعویض حساب در UI بنشیند؛ 401 با همان مکانیزم یک‌بار refresh و
  یک‌بار retry حل می‌شود.

## قرارداد فیلتر کامل روی همهٔ نتایج

اندروید از همان `GET /mobile/products/search` و پارامترهای قدیمی
`q/page/pageSize/inStock/categoryId/brandId/status` استفاده می‌کند و پارامترهای
اختیاری جدید را هم می‌فرستد:

- `stock=all|low|out` و `locationId` (UUID مکان از bootstrap)؛
- `nameQuery` جدا از `q`، `minPrice` و `maxPrice` به‌صورت رشتهٔ ریال؛
- `sort=server|name|stock-desc|stock-asc|price-desc|price-asc`؛ پیش‌فرض کلاینت
  `null` است و پارامتر ارسال نمی‌شود تا relevance سرور حفظ شود. گزینهٔ `name`
  فقط پس از Apply دیالوگ به‌صورت صریح `name` فرستاده می‌شود.

فیلترها قبل از pagination و `meta.total/totalPages` روی سرور اعمال می‌شوند.
پاسخ additive است: `matchedItems` و `locationId/basketId/location/basket` روی
اقلام، بدون تغییر schema Room خوانده می‌شوند. overload قدیمی ApiService هنوز
بدون پارامترهای جدید کار می‌کند تا کلاینت‌های قدیمی و مسیر legacy بدون تغییر
بمانند.

اگر انتخابی فقط نام/کد محلی داشته باشد یا سرور در دسترس نباشد، request ناقص
به سرور فرستاده نمی‌شود و fallback محلی با همان فیلترها ادامه می‌یابد. در
مسیر سرور موفق، `meta.total` مرجع تعداد است، نه تعداد صفحات بارگذاری‌شده.

## تست‌های JVM

- `FaSearchTest` — قرارداد نرمال‌سازی و تطبیق توکنی آفلاین (ارقام، عربی/فارسی،
  نیم‌فاصله، اعراب، استقلال از ترتیب کلمات).
- `MobileSearchMapperTest` — نگاشت ردیف جست‌وجو به کش (مبالغ رشتهٔ ریال، تصویر
  اصلی، thumb مشتق‌شده، fallback قیمت، وضعیت hidden)، decoding فیلدهای additive
  و انتخاب `matchedItems` همراه مکان/سبد.
- `MobileProductSearchCriteriaTest` — mapping همهٔ stock/sort، تبدیل تومان به
  ریال بدون floating-point، پارامترهای کامل و snapshot ثابت pagination.

اجرای sandbox این تست‌ها با `scripts/run-jvm-tests.sh` انجام می‌شود؛ در محیط
Android normal هم `./gradlew testDebugUnitTest` همان مجموعه را پوشش می‌دهد.
