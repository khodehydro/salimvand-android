# تحویل به Agent بک‌اند — تکمیل قرارداد Android ↔ Salimvand

**تاریخ بررسی:** ۲۰۲۶-۰۹-۱۷
**شاخهٔ بررسی‌شده:** `khodehydro/salimvand:arena/01a06c42-salimvand` در commit `0ab735f`

اپ Android اکنون به قراردادهای قابل‌اجرا پایبند شده است (Login/Refresh، Bootstrap/Pull، صف پایدار، `operationId` ثابت، فاکتور و پرداخت، و عملیات موجودی). با این حال، برای اینکه «ایجاد/ویرایش محصول با برند، بارکد، قیمت، قفسه و موجودی اولیه» واقعاً **دوطرفه** باشد، اصلاح Backend زیر لازم است. بدون آن، Android نباید این فیلدهای Inventory را در `product.create` و `product.update` موفق اعلام کند.

## مواردی که همین Android اصلاح کرده است

- Multipart آپلود عکس اکنون با part صحیح `file` برای `FileInterceptor('file')` در `MediaController` ارسال می‌شود؛ `alt` نیز نام محصول است.
- همهٔ درخواست‌های خصوصی، از جمله multipart، حداکثر یک Refresh و یک Retry دارند. Refreshهای هم‌زمان با mutex سریال شده‌اند تا token rotation درخواست دیگر را خراب نکند.
- خطای HTTP در `operations/status` و `conflicts` نیز اکنون `ApiException` واقعی می‌شود.
- Draft و Command فاکتور / محصول در یک تراکنش Room ثبت می‌شوند؛ Crash یا اجرای سریع Worker نمی‌تواند پاسخ applied را پیش از ثبت `operationId` گم کند.
- در بازیابی عملیات `sending`، نتیجهٔ `status=applied` روی Draft و شناسهٔ محصول نیز اعمال می‌شود.
- Refresh موجودی فایل تصویر محلیِ در انتظار upload را پاک نمی‌کند؛ placeholder تضاد محلی نیز پس از رسیدن Conflict واقعی سرور حذف می‌شود.
- تاریخ چک از رقم فارسی/عربی به `YYYY-MM-DD` ASCII نرمال می‌شود و با تاریخ `Asia/Tehran` مستقل از Locale گوشی بررسی می‌گردد.

## ۱. مانع اصلی: Product و Inventory باید اتمیک شوند

### وضعیت فعلی

در `CatalogAdminService.create` فقط فیلدهای Catalog ذخیره می‌شوند و یک `InventoryItem` خنثی با قیمت و موجودی صفر می‌سازد. بنابراین payloadهای قبلی Android مانند `barcode`، `buyPrice`، `sellPrice`، `initialStock`، `locationId` و `minStock` بی‌صدا نادیده گرفته می‌شدند. `CatalogAdminService.update` هم فیلدهای Inventory را نادیده می‌گیرد.

هرچند endpointهای مستقیم `POST /inventory/items` و `PATCH /inventory/items/:id` وجود دارند، راه‌حل workflow آفلاین نیستند: اولی بعد از ساخته‌شدن line خنثیِ بدون برند با duplicate برخورد می‌کند، دومی barcode/brand را به‌روزرسانی نمی‌کند، و هیچ‌یک operationId Sync و تراکنش یکپارچه با product.create ندارند.

نتیجهٔ فعلی: محصول ظاهراً ساخته می‌شود، اما در سرور برند/بارکد/قیمت/قفسه/موجودی واردشدهٔ اپ ثبت نمی‌شوند. این یک نقص داده‌ای است، نه صرفاً UI.

### قرارداد پیشنهادی برای `product.create`

در `SyncService.applyOperation` یک payload صریح و معتبر اضافه شود:

```json
{
  "operationId": "android-…-op-000123",
  "deviceId": "android-…",
  "type": "product.create",
  "payload": {
    "name": "لنت ترمز جلو پژو ۲۰۶",
    "categoryId": "uuid",
    "partNumber": "LP-206F",
    "description": "…",
    "status": "active",
    "inventory": {
      "brandId": "uuid-or-null",
      "barcode": "626…",
      "purchasePrice": "1850000",
      "salePrice": "2450000",
      "minStock": 3,
      "locationId": "uuid-or-null",
      "initialQuantity": 10
    }
  }
}
```

الزامات پیاده‌سازی:

1. `categoryId` و UUIDهای اختیاری را اعتبارسنجی کنید و فقط `brandId` واقعی را بپذیرید؛ نام آزاد برند نباید به دادهٔ متناقض تبدیل شود.
2. Product، دقیقاً یک InventoryItem و در صورت `initialQuantity > 0` یک `InventoryTransaction(type=initial)` در **یک تراکنش** ساخته شوند.
3. `initialQuantity` هرگز با overwrite مستقیم quantity خارج از ledger ثبت نشود.
4. `operationId` باید همهٔ این سه اثر را idempotent کند؛ retry نباید محصول یا ledger دوم بسازد.
5. پاسخ `result` باید حداقل `product.id`، `inventoryItem.id`، قیمت‌ها، barcode و quantity نهایی را برگرداند تا Android local draft را دقیق جایگزین کند.
6. از ساخت InventoryItem خنثی اضافه خودداری کنید.

### ویرایش Inventory

یکی از این دو قرارداد را رسمی کنید (اولی تمیزتر است):

- **پیشنهادی:** نوع Sync جدید `inventory.update_metadata` با `itemId`، `purchasePrice`، `salePrice`، `minStock`، `locationId` و در صورت نیاز `barcode/brandId`؛ با idempotency و audit.
- یا `product.update` با زیرشیء `inventory` و `itemId`، ولی همچنان با اعتبارسنجی صریح و تراکنش اتمی.

`quantity` همچنان فقط با `inventory.receive` یا `inventory.adjust` تغییر کند. پس از انتشار قرارداد، Android باید payload و فرم مربوط را در یک تغییر کوچک فعال کند.

## ۲. Pull فعلی فقط invalidation metadata دارد

`writeAudit` در حال حاضر `SyncChange` را تنها با `entityType/entityId/action` ایجاد می‌کند و `payload` خالی است. در نتیجه `GET /sync/pull` نمی‌تواند یک تغییر مستقل پنل وب را برای Android بازسازی کند، مخصوصاً delete، category/location/customer و metadata محصول.

لطفاً یکی از این راه‌ها را انجام دهید:

1. **پیشنهادی:** برای `product`، `inventory`، `invoice`، `customer`، `brand`، `category` و `location`، payload کوچک اما کامل و بدون secret در `SyncChange` ذخیره کنید. برای delete، `action: "deleted"` و شناسه بفرستید.
2. یا یک endpoint snapshot/versioned با ETag برای همهٔ entityها بدهید و Pull را صراحتاً به invalidation-only تبدیل و مستند کنید.

Cursor و payload باید در همان تراکنش domain mutation/audit نوشته شوند. Android cursor را فقط بعد از اعمال تراکنشی جلو می‌برد.

## ۳. Conflict resolution فعلی قابل retry نیست

در `SyncService.resolveConflict`، Conflict resolved می‌شود اما `SyncOperation` اصلی به `failed` تغییر می‌کند. اگر Android همان `operationId` را برای تصمیم `retry` به pending برگرداند، `POST /sync/operations` پاسخ duplicate با وضعیت `failed` می‌دهد؛ یعنی retry هرگز اجرا نمی‌شود.

لطفاً قرارداد را مشخص و enforce کنید:

- decision فقط یکی از `retry | reject | accept_server_state | create_new_draft` باشد؛ مقدار دلخواه قبول نشود.
- برای `retry` یا operation اصلی را به وضعیت قابل اجرا برگردانید **یا** یک «عملیات rebase شده» با operationId تازه را در پاسخ برگردانید. مسیر دوم باید صریحاً یک Command جدید پس از تصمیم کاربر محسوب شود، نه retry شبکه‌ای.
- برای `accept_server_state` snapshot نهایی را برگردانید تا cache Android بدون LWW اشتباه تازه شود.
- برای `create_new_draft` راهنمای draft معتبر را در result بدهید.

تا قرارداد جدید منتشر نشده، Android Conflict را فقط بعد از پاسخ موفق سرور حل‌شده نشان می‌دهد و دکمهٔ «تکرار مستقیم» را پنهان کرده است؛ اپراتور می‌تواند وضعیت سرور را بپذیرد، رد کند، یا برای فاکتور پیش‌نویس تازه بسازد.

## ۴. موارد تکمیلی برای بررسی Agent بک‌اند

1. ترتیب routeهای `InvoiceController` را با e2e واقعی بررسی کنید: `@Get(':id')` پیش از `@Get('customers')` و `@Get('options')` آمده است. تضمین کنید `/invoices/customers` و `/invoices/options` به route پارامتری نروند.
2. `customer.create` در `SYNC_OPERATION_TYPES` پشتیبانی می‌شود، اما در بخشی از docs رسمی فهرست نشده است. کاتالوگ API را یک‌دست کنید.
3. برای همهٔ responseهای Sync، schema ثابت منتشر کنید: `{ ok, data: { operationId, status, result, duplicate } }`. `result` نباید برای createهای مهم مبهم یا null باشد.
4. برای `POST /media/products/:id/upload` تست integration با multipart key `file` نگه دارید.
5. `POST /sync/operations/recover` اکنون برای همهٔ roleهای مجاز Sync قابل فراخوانی است و `recoverPending()` عملیات pending همهٔ کاربران را بررسی/اجرا می‌کند. Android آن را فراخوانی نمی‌کند؛ endpoint را internal/admin-only کنید یا آن را به `userId` درخواست‌کننده محدود کنید.
6. بعد از تغییر schema/contract، migration، تست idempotency، تست دو دستگاه و deploy را روی همان شاخه اجرا کنید؛ Android فقط باید به نسخهٔ Deploy‌شده وصل شود.

## تست پذیرش پیشنهادی پس از deploy

1. محصول با همهٔ فیلدها و تصویر در Android بسازید؛ شبکه را وسط کار قطع و وصل کنید؛ یک Product، یک InventoryItem، یک ledger initial و یک عکس باید ساخته شود.
2. یک محصول را از پنل وب تغییر دهید و Android دیگر فقط با Pull به وضعیت درست برسد؛ delete نرم نیز باید از cache حذف شود.
3. `invoice.create` را در لحظهٔ پاسخ قطع کنید؛ `operations/status` باید همان شناسه/شمارهٔ رسمی را برگرداند و Draft Android applied شود.
4. یک conflict واقعی موجودی بسازید و چهار decision را بررسی کنید؛ retry نباید duplicate failed باشد.
5. دو درخواست 401 هم‌زمان (polling و upload) بدهید؛ فقط یک refresh token باید مصرف شود.
