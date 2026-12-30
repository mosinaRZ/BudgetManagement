# استقرار کامل بک‌اند روی یک VPS

یک VPS (Ubuntu 22.04/24.04، حداقل ۲ گیگ RAM) + یک دامنه کافی است. همه چیز با Docker Compose بالا می‌آید و **Redis لازم نیست**:

```
اینترنت ──443──▶ Caddy (HTTPS خودکار) ──▶ API (Go) ──▶ MongoDB (replica set تک‌نودی)
                                                         └──▶ بکاپ روزانه (mongodump)
```

فقط پورت‌های ۸۰ و ۴۴۳ (Caddy) از بیرون باز هستند؛ API و MongoDB فقط داخل شبکه Docker در دسترس‌اند.

## راه‌اندازی

1. رکورد DNS دامنه (مثلاً `api.example.com`) را روی IP سرور بگذارید.
2. Docker را نصب کنید و فایروال را ببندید:
   ```bash
   curl -fsSL https://get.docker.com | sh
   ufw allow OpenSSH && ufw allow 80,443/tcp && ufw allow 443/udp && ufw enable
   ```
3. پروژه را روی سرور بگذارید و تنظیمات را بسازید:
   ```bash
   cd cidna/backend/deployments
   cp .env.production.example .env
   nano .env        # همه مقادیر را عوض کنید (secretها: openssl rand -hex 32 / 48)
   ```
4. اجرا:
   ```bash
   docker compose up -d --build
   docker compose ps
   curl https://api.example.com/health
   ```
5. ساخت ادمین اولیه (فقط وقتی هنوز هیچ ادمینی وجود ندارد؛ رمز را در تاریخچه shell ذخیره نکنید و پس از اجرا امن نگه دارید):
   ```bash
   docker compose exec api /app/seed-admin --identifier you@example.com --password 'یک-رمز-حداقل-۱۲-کاراکتری'
   ```
6. آدرس `https://api.example.com` را در تنظیمات release اپ اندروید قرار دهید.

## نکات مهم

- در `ENV=prod` ارسال OTP واقعی (`SMS_WEBHOOK_URL`) اجباری است و `JWT_SECRET` باید حداقل ۶۴ کاراکتر باشد.
- رمز MongoDB داخل URI قرار می‌گیرد؛ از رمز hex (`openssl rand -hex 32`) استفاده کنید.
- محدودسازی نرخ درخواست‌ها در حافظه فرایند API نگه‌داری می‌شود (یک نمونه API)؛ با ری‌استارت ریست می‌شود.
- keyfile مربوط به replica set در اولین اجرا داخل volume ساخته می‌شود؛ نیازی به ساخت یا کپی دستی نیست.

## بکاپ و بازیابی

بکاپ‌ها هر ۲۴ ساعت **رمزنگاری‌شده** (age) ساخته و علاوه بر `deployments/backups/` به مقصدی **بیرون از سرور** (rclone) کپی می‌شوند. سرور فقط کلید عمومی را دارد.

راه‌اندازی (یک بار):

```sh
# روی رایانه‌ی خودتان، نه روی سرور
age-keygen -pq=false -o cidna-backup-key.txt   # در age قدیمی‌تر از 1.3 بدون -pq=false؛ کلید عمومی باید با age1 (نه age1pq1) شروع شود. کلید خصوصی: دو نسخه‌ی امن نگه دارید؛ گم شود بکاپ‌ها باز نمی‌شوند
age-keygen -y cidna-backup-key.txt      # کلید عمومی age1...
# روی سرور، در backend/deployments
mkdir -p rclone backups
docker compose run --rm --entrypoint rclone backup config --config /config/rclone/rclone.conf
```

در `.env`:

```sh
BACKUP_AGE_RECIPIENT=age1...
BACKUP_REMOTE=offsite:cidna-backups
```

سپس `docker compose up -d --build`. بدون این دو متغیر سرویس بکاپ عمداً اجرا نمی‌شود. یک بکاپ فوری: `docker compose run --rm -e BACKUP_ONCE=true backup`. بکاپ‌های **بدون رمز قدیمی** (`*.archive.gz`) را پس از اطمینان از بکاپ جدید حذف کنید؛ پاک‌سازی خودکار به آن‌ها دست نمی‌زند.

بازیابی (فایل `.age` را از مقصد دریافت کنید و روی دستگاهی که کلید خصوصی دارد اجرا کنید):

```sh
MONGO_URI='mongodb://...' ./restore.sh cidna-YYYYMMDDTHHMMSSZ.archive.gz.age cidna-backup-key.txt --drop
```

تست کامل بکاپ و بازیابی روی یک MongoDB **یک‌بارمصرف**: `MONGO_URI='mongodb://127.0.0.1:27017/?replicaSet=rs0' ./test-restore.sh`

## به‌روزرسانی

```bash
git pull && docker compose up -d --build
```

## ارتقای MongoDB از ۷ به ۸ (یک بار، برای سرور فعلی)

ایمیج‌ها از `mongo:7` (پایان پشتیبانی) به `8.0.40` رفته‌اند. داده حفظ می‌شود، اما MongoDB 8.0 فقط داده‌ای را باز می‌کند که `featureCompatibilityVersion` آن `7.0` باشد. **پیش از** `up` با فایل‌های جدید، با استک فعلی:

```sh
cd backend/deployments
# ۱) بکاپ دستی و کپی آن به خارج از سرور
docker compose exec -T mongo sh -c 'mongodump --username "$MONGO_INITDB_ROOT_USERNAME" --password "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin --archive --gzip' > before-mongo8.archive.gz
# ۲) باید 7.0 چاپ شود
docker compose exec mongo sh -c 'mongosh --quiet -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin --eval "db.adminCommand({getParameter:1,featureCompatibilityVersion:1}).featureCompatibilityVersion"'
# اگر 7.0 نبود:
#   db.adminCommand({setFeatureCompatibilityVersion:"7.0", confirm:true})
# ۳) ارتقا
docker compose up -d --build
```

پس از چند روز کار بدون مشکل:

```sh
docker compose exec mongo sh -c 'mongosh --quiet -u "$MONGO_INITDB_ROOT_USERNAME" -p "$MONGO_INITDB_ROOT_PASSWORD" --authenticationDatabase admin --eval "db.adminCommand({setFeatureCompatibilityVersion:\"8.0\", confirm:true})"'
```

تا پیش از این دستور برگشت به 7.0 ساده‌تر است؛ پس از آن برای برگشت از بکاپ استفاده کنید.

## توسعه محلی

```bash
cp ../.env.example .env
docker compose -f docker-compose.dev.yml up --build -d   # API روی http://localhost:8080
```

## حذف حساب و پاکسازی نهایی

حذف حساب «نرم» است: کاربر از برنامه (`تنظیمات ← امنیت ← حذف حساب کاربری`) حساب را حذف می‌کند و `isDeleted=true` می‌شود؛ همه نشست‌ها فوراً باطل می‌شوند. تا ۳۰ روز با ورود و انتخاب «بازیابی حساب» برمی‌گردد. بعد از آن باید داده‌ها برای همیشه پاک شوند (الزام گوگل‌پلی). یک cron روزانه بگذارید:

```bash
# crontab -e   (هر شب ساعت ۳)
0 3 * * * cd /path/to/cidna/backend/deployments && docker compose exec -T api /app/purge-deleted --older-than-days 30
# پیش‌نمایش بدون حذف:
docker compose exec api /app/purge-deleted --older-than-days 30 --dry-run
```

تا قبل از پاکسازی، ثبت‌نام دوباره با همان شماره خطای Conflict می‌دهد (کاربر باید حساب را بازیابی کند).

## صفحه‌های لازم برای گوگل‌پلی

صفحه‌های حقوقی روی وب‌سایت رسمی (`https://cidna.ir`) منتشر می‌شوند و آدرس‌های قدیمی بک‌اند با ریدایرکت دائمی (301) به همان صفحه‌ها می‌روند؛ بنابراین هر دو آدرس زیر معتبرند (در Play Console آدرس وب‌سایت را وارد کنید، مثلاً `https://cidna.ir/privacy/`):

- `https://api.example.com/privacy-policy` ← حریم خصوصی (فیلد Privacy policy در Play Console)
- `https://api.example.com/account-deletion` ← حذف حساب (فیلد Delete account URL در بخش Data safety)
- `https://api.example.com/terms` ← قوانین و مقررات (در اپ هم از فرم ثبت‌نام و تنظیمات لینک شده است)
- `https://api.example.com/licenses` ← مجوزهای متن‌باز

با هر تغییر در متن‌ها، ثابت‌های `legalVersion` و تاریخ‌ها را در `legal_handler.go` به‌روز کنید.

متن‌ها پیش‌نویس‌اند؛ قبل از انتشار با شرایط حقوقی خودتان تطبیق دهید.

## اجبار به‌روزرسانی اپ اندروید (Forced update)

نسخه‌های قدیمی‌تر از `APP_MIN_VERSION` پشت یک شیت غیرقابل‌بسته‌ی «به‌روزرسانی» می‌مانند و API هم به آن‌ها `426 Upgrade Required` می‌دهد.

1. ابتدا نسخه‌ی جدید را در **همه‌ی فروشگاه‌هایی که اپ در آن‌ها هست** (فعلاً بازار؛ مایکت بعد از انتشار) منتشر کنید و مطمئن شوید قابل نصب است.
2. در فایل `.env` مقدار `APP_LATEST_VERSION` را به نسخه‌ی جدید و `APP_MIN_VERSION` را به کمترین نسخه‌ی مجاز تغییر دهید (مثلاً `1.1.2`). `APP_MIN_VERSION` نباید از `APP_LATEST_VERSION` بزرگ‌تر باشد؛ سرور در این حالت بالا نمی‌آید.
3. سرویس را بازسازی کنید: `docker compose up -d api`.
4. بررسی: `curl https://api.example.com/app-config` باید `minVersion` و `latestVersion` و لینک فروشگاه‌ها را برگرداند. تا وقتی `APP_UPDATE_URL_MYKET` خالی است، کلید `myket` در پاسخ نمی‌آید.

نکته: فقط نسخه‌هایی که اپشان هدر `X-App-Version` می‌فرستد (از ۱.۲.۰ به بعد) را سرور با 426 رد می‌کند؛ نسخه‌های قدیمی‌تر هدر ندارند و فقط با شیت داخل خود اپ مسدود می‌شوند (که آن هم از نسخه‌ای که این کد را دارد به بعد کار می‌کند).
