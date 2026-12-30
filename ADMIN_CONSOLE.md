# پنل مدیریت سیدنا / Cidna Admin Console

## ساخت اپ مدیریت
پنل فقط در flavor «admin» است (شناسه‌ی `ir.hamedan.budgetmanagement.admin`) و در اپ عمومی کامپایل نمی‌شود. APK آن را منتشر نکنید.
```
./gradlew assembleAdminRelease    # یا در Android Studio: Build Variant = adminDebug
```

## جریان ورود
پس از لاگین، نقشِ برگشتی از سرور (`role`) بررسی می‌شود. اگر `admin` باشد، کاربر به مسیر جداگانه‌ی `AppRoute.AdminRoot` می‌رود (بدون هیچ‌کدام از صفحات بودجه/سینک). ادمین هرگز وارد `MainStructure` نمی‌شود و کاربر عادی هم نمی‌تواند وارد `AdminRoot` شود (گارد ناوبری در `MainActivity`).

## امنیت (سمت سرور، منبعِ حقیقت)
- هر درخواست `/api/v1/admin/*` علاوه بر claim داخل JWT، نقش را **از دیتابیس** دوباره می‌خواند (`RequireActiveAdmin`)؛ ادمین تنزل‌یافته یا حذف‌شده فوراً 403 می‌گیرد.
- تلاش غیرمجاز برای دسترسی به پنل در رویدادهای امنیتی ثبت می‌شود (`admin_access_denied`).
- ادمین نمی‌تواند خودش را حذف/تنزل/ابطال نشست کند و آخرین ادمین فعال هم قابل حذف یا تنزل نیست.
- حذف کاربر «حذف نرم» است (همان `isDeleted` برنامه)؛ Undo در اسنک‌بار همان بازیابی است. نشست‌ها فوراً باطل می‌شوند.
- هیچ فیلد رمز/کلید/hash به پنل نمی‌رسد (حتی از دیتابیس خوانده نمی‌شود). IPها ماسک می‌شوند. داده‌های سینک رمزنگاری‌شده‌اند و فقط حجم/تعداد نمایش داده می‌شود.
- پنل Rate-limit مخصوص خودش را دارد (۴ درخواست در ثانیه برای هر ادمین؛ مسیر قدیمی تغییر نقش هم محافظ «نقش خود» و «آخرین ادمین» دارد).

## آنلاین/آفلاین
هر درخواست احراز‌شده `lastSeenAt` دستگاه را (حداکثر هر ۴۵ ثانیه) به‌روز می‌کند. کاربری که در ۳ دقیقه‌ی اخیر دستگاهش دیده شده «آنلاین» است. برنامه‌ی باز هر ~۶۰ ثانیه با سرور تماس می‌گیرد.

## رویدادهای امنیتی
کالکشن جدید `security_events` (نگهداری ۹۰ روز): ورود موفق/ناموفق، قفل شدن حساب، ثبت‌نام، تغییر/بازنشانی رمز، حذف حساب، حذف دستگاه و همه‌ی اقدامات ادمین. نیازی به مهاجرت نیست؛ ایندکس‌ها هنگام بالا آمدن سرور ساخته می‌شوند.

## API
| متد | مسیر |
|---|---|
| GET | `/api/v1/admin/me` |
| GET | `/api/v1/admin/users?q=&role=&status=&presence=&sort=&limit=&offset=` |
| GET/PUT/DELETE | `/api/v1/admin/users/{id}` |
| POST | `/api/v1/admin/users/{id}/restore` · `/unlock` · `/revoke-sessions` |
| GET | `/api/v1/admin/events?severity=&type=&user_id=&days=` |
| GET | `/api/v1/admin/analytics?days=&tz=&severity=&type=&platform=&user_id=` |

## ساخت اولین ادمین
```
docker compose exec api /app/seed-admin --identifier +98912xxxxxxx --password '<حداقل ۱۲ کاراکتر>'
```

## دیباگ با USB در اندروید استودیو
۱. Build Variant = `adminDebug`، گوشی را با USB وصل کن و ▶ Run/Debug بزن (نیازی به APK نیست).
۲. بک‌اند محلی (`docker-compose.dev.yml`) روی پورت 8080 است. برای گوشی USB:
   `adb reverse tcp:8080 tcp:8080` و در `gradle.properties` (یا `~/.gradle/gradle.properties`):
   `debugBackendBaseUrl=http://127.0.0.1:8080/`
   (یا IP شبکه‌ی محلی کامپیوتر، مثل مقدار پیش‌فرض فعلی.)
