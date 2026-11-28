# -*- coding: utf-8 -*-
import config as C
from engine.ui import *
from engine.layout import page
from engine.shots import shot, play_note
import content.faq as FAQ

def tile(icon, h, p, cls=""):
    return f"<article class='tile {cls}'>{ico(icon)}<h3>{h}</h3><p>{p}</p></article>"

def flow(L):
    t = T(L)
    return f"""<div class='flow' role='img' aria-label='{e(t("داده‌ها روی گوشی خوانا هستند، با AES-256-GCM قفل می‌شوند و روی سرور فقط به‌صورت رمزشده و نامفهوم ذخیره می‌شوند","Your data is readable on your phone, locked with AES-256-GCM, and stored on the server only as unreadable ciphertext"))}'>
<div class='node plain'><b>{t('روی گوشی شما','On your phone')}</b><small>{t('تراکنش‌ها، بودجه‌ها، قلک‌ها','Transactions, budgets, piggy banks')}</small><small>{t('خوانا — فقط برای شما','Readable — only to you')}</small></div>
<div class='lock'>{svg('lock')}<code>AES-256-GCM</code></div>
<div class='node'><b>{t('روی سرور','On the server')}</b><small>{t('فقط داده‌ی رمزشده؛ برای ما هم نامفهوم','Ciphertext only — unreadable even to us')}</small><div class='cipher' aria-hidden='true' data-final='q7Zx9fA3…Lm0WpK2='>q7Zx9fA3…Lm0WpK2=</div></div></div>"""


# ── new sections ───────────────────────────────────────────────────────
def hero_stack(L):
    t = T(L)
    return f"""<div class='stage2'><div class='stack'>
{shot(L,'home2','l',sizes='(max-width:520px) 24vw, 210px')}{shot(L,'analysis1','r',sizes='(max-width:520px) 24vw, 210px')}{shot(L,'home1','c',eager=True,sizes='(max-width:520px) 56vw, 270px')}
<span class='tag p1'>{svg('wallet')}{t('ترازتان، یک نگاه','Your balance at a glance')}</span>
<span class='tag p2'>{svg('target')}{t('یک قلک برای هر هدف','A piggy bank per goal')}</span>
<span class='tag p3'>{svg('pie')}{t('سقف خرج برای هر دسته','A limit for every category')}</span></div>
<p class='sample-note'>{t('تصویرها واقعی‌اند، از خود برنامه (داده‌ها نمونه‌اند). با تم سایت هماهنگ می‌شوند.','Real screenshots from the app (sample data). They follow the site’s theme.')}</p></div>"""

def facts(L):
    t = T(L)
    items = [
      ("<b data-count='600000'>600,000</b>", t("تکرار PBKDF2 برای ساختن کلید از گذرواژهٔ شما","PBKDF2 iterations to derive your key from your password")),
      ("<b><code>AES-256</code></b>", t("رمزنگاری هر رکورد پیش از ارسال، روی خود گوشی","Every record encrypted on the phone before upload")),
      ("<b data-count='0'>0</b>", t("تبلیغ، ردیاب یا ابزار تحلیل رفتار شخص ثالث","Ads, trackers or third-party analytics")),
      ("<b data-count='8'>8</b>", t("حداقل نسخهٔ اندروید؛ سبک و آفلاین، چه مهمان چه با حساب","Minimum Android version; light and offline, guest or account")),
    ]
    return "<div class='facts'>" + "".join(f"<div class='fact glass rv'>{b}<span>{s}</span></div>" for b, s in items) + "</div>"

STORY = [  # shot, icon, fa title, en title, fa text, en text, [fa bullets], [en bullets], guide slug
 ("addTransaction","wallet","ثبت تراکنش، قدم‌به‌قدم","Recording, one step at a time",
  "هر ثبت یک مسیر کوتاه و روشن است؛ نوار بالای صفحه نشان می‌دهد کجای کار هستید و در پایان یک مرور «همه‌چی درسته؟» می‌بینید.",
  "Every entry is a short, clear path. The bar on top shows where you are, and the last screen asks “Is everything right?” before saving.",
  ["نوع، عنوان (دستی یا صوتی)، مبلغ، دسته‌بندی، تاریخ و یادداشت","برای ذخیره، دکمه را بکشید؛ جلوی ثبت اتفاقی را می‌گیرد"],
  ["Type, title (typed or spoken), amount, category, date and note","Swipe to save — it prevents accidental entries"], "add-transaction"),
 ("transactionList","chart","تاریخچهٔ مرتب و قابل جستجو","A tidy history you can search",
  "همهٔ تراکنش‌ها در یک فهرست روشن؛ بر اساس روز، هفته، ماه یا کل ببینید و با نوار جستجو (حتی با صدا) سریع پیدا کنید.",
  "Every transaction in one clear list — view by day, week, month or all time, and find any entry fast with the search bar (even by voice).",
  ["زبانه‌های روزانه، هفتگی، ماهانه و کل","جستجو در فهرست و دکمهٔ فیلتر"],
  ["Daily, weekly, monthly and all-time tabs","Search the list and a filter button"], "manage-transactions"),
 ("limitList","pie","برای هر دسته یک سقف","A ceiling for every category",
  "برای دسته‌ای مثل «خوراکی و رستوران» سقف و بازه تعیین کنید؛ سیدنا سقف روزانه را محاسبه می‌کند و نوار پیشرفت نشان می‌دهد چقدر مصرف کرده‌اید.",
  "Set a ceiling and a period for a category such as food and dining; Cidna works out the daily cap and a progress bar shows how much is used.",
  ["بازهٔ زمانی و مدت، با سقف روزانه‌ی محاسبه‌شده","کلید روشن/خاموش برای هر محدودیت"],
  ["A date range and duration, with a calculated daily cap","An on/off switch for each limit"], "spending-limits"),
 ("goalList","target","قلک برای هر هدف","A piggy bank per goal",
  "هدف‌هایتان را از هم جدا نگه دارید: «خرید گوشی»، «خودرو»، «سفر». هر قلک پیشرفت و واریز ماهانهٔ خودش را دارد.",
  "Keep your goals apart: “new phone”, “car”, “trip”. Each piggy bank has its own progress and monthly deposit.",
  ["واریز و برداشت دستی، یا واریز ماهانهٔ زمان‌بندی‌شده","مجموع پس‌انداز و هدف کلی بالای صفحه"],
  ["Manual deposits and withdrawals, or a scheduled monthly deposit","Total saved and overall target at the top"], "piggy-banks"),
 ("debtList","swap","بدهی و طلب، بی‌دلخوری","Debts and receivables, without the awkwardness",
  "طرف حساب، مبلغ کل، پرداخت‌شده، باقی‌مانده و مهلت تسویه؛ همه یک‌جا. اقساط و پرداخت‌های جزئی هم پشتیبانی می‌شود.",
  "The other person, total, paid, remaining and due date — all in one place, with support for installments and partial payments.",
  ["برچسب «طلب از» یا «بدهی به» برای هر مورد","گزینهٔ ثبت مبلغ در موجودی حساب"],
  ["A “owed by” or “owed to” label on every item","An option to reflect the amount in your balance"], "debts-in-app"),
 ("analysis2","chart","ببینید پول کجا می‌رود","See where your money goes",
  "شاخص‌های مالی، روند موجودی، مقایسهٔ زمانی هزینه‌ها و تفکیک هر دسته، همه با نمودار و بازهٔ زمانی انتخابی شما.",
  "Financial indicators, balance trend, a time comparison and a per-category breakdown — all charted over the period you pick.",
  ["نمودار حلقه‌ای سهم هر دسته","فهرست سنگین‌ترین هزینه‌ها"],
  ["A donut chart of each category’s share","A list of your heaviest expenses"], "read-analytics"),
 ("categoryList","tag","دسته‌بندی‌های خودتان","Categories your way",
  "دسته‌های آمادهٔ هزینه و درآمد برای شروع سریع، و دسته‌های شخصی با آیکونی که خودتان از یک کرهٔ آیکون‌ها انتخاب می‌کنید.",
  "Ready-made expense and income categories to start fast, plus personal ones with an icon you pick from a sphere of icons.",
  ["زبانه‌های جدا برای هزینه‌ها و درآمدها","ویرایش و حذف دسته‌های شخصی"],
  ["Separate tabs for expenses and income","Edit and delete your personal categories"], "manage-categories"),
]

def story(L):
    t = T(L); n = (lambda i: fad(i) if L == "fa" else str(i))
    layers = "".join(f"<div class='layer'>{shot(L, s[0], sizes='300px')}</div>" for s in STORY)
    dots = "".join("<i></i>" for _ in STORY)
    steps = ""
    for i, (sh, ic, tf, te, pf, pe, bf, be, g) in enumerate(STORY, 1):
        lis = "".join(f"<li>{svg('check')}<span>{t(a,b)}</span></li>" for a, b in zip(bf, be))
        steps += (f"<article class='step glass'><span class='num'>{n(i)}</span><h3>{t(tf,te)}</h3><p>{t(pf,pe)}</p><ul>{lis}</ul>"
                  f"<a class='go' href='{href(L,'guides/'+g)}'>{t('آموزش قدم‌به‌قدم ←','Step-by-step guide →')}</a>"
                  f"<div class='step-shot'>{shot(L, sh, 'sm', sizes='220px')}</div></article>")
    return (f"<div class='story'><div class='story-stage'><div class='story-phone' aria-hidden='true'>{layers}</div><div class='story-dots' aria-hidden='true'>{dots}</div></div>"
            f"<div class='steps'>{steps}</div></div>")

def compare(L):
    t = T(L)
    Y = f"<span class='yes'>{svg('check')}</span>"
    N = f"<span class='no'>{svg('x')}</span>"
    M = lambda a, b: f"<span class='mid'>{t(a,b)}</span>"
    YT = lambda a, b: f"{Y}<br><span class='mid'>{t(a,b)}</span>"
    NT = lambda a, b: f"{N}<br><span class='mid'>{t(a,b)}</span>"
    rows = [
      (t("رابط کاربری","User interface"), YT("شیشه‌ای و مدرن، تیره و روشن","Modern glass look, light and dark"), M("جدول‌های خشک","Plain grids"), M("کاغذ و خودکار","Pen and paper"), NT("اغلب ساده و کم‌جذابیت","Often plain and uninspiring")),
      (t("هزینه","Price"), YT("رایگان و بدون تبلیغ","Free, no ads"), M("رایگان یا پولی، بسته به سرویس","Free or paid, depends on the service"), M("هزینهٔ کاغذ","Cost of paper"), NT("اغلب اشتراک یا خرید پولی","Often a paid subscription or purchase")),
      (t("رابط فارسی و تاریخ جلالی","Persian UI and Jalali dates"), Y, M("باید تنظیم کنید","Set up by hand"), M("دستی","By hand"), M("اغلب انگلیسی‌محور","Often English-first")),
      (t("ورود صوتی تراکنش","Voice entry"), Y, N, N, M("بسته به برنامه","Depends on the app")),
      (t("سقف هزینه با نوار پیشرفت","Spending limits with progress"), Y, M("با فرمول‌نویسی","With formulas"), N, M("اغلب فقط در نسخهٔ پولی","Often paid-tier only")),
      (t("بدهی، اقساط و سررسید","Debts, installments and due dates"), Y, M("دستی","By hand"), M("بدون یادآور","No reminders"), M("اغلب فقط در نسخهٔ پولی","Often paid-tier only")),
      (t("نمودار و تحلیل خودکار","Automatic charts and analytics"), Y, M("با ساخت دستی","Built by hand"), N, M("اغلب فقط در نسخهٔ پولی","Often paid-tier only")),
      (t("همگام‌سازی رمزنگاری‌شده بین گوشی‌ها","Encrypted sync between phones"), Y, M("وابسته به سرویس ابری","Depends on the cloud service"), N, M("بسته به برنامه","Depends on the app")),
      (t("کار بدون اینترنت","Works without internet"), YT("حالت مهمان از همان ابتدا؛ با حساب پس از اولین ورود","Guest mode from the start; with an account after first sign-in"), M("بسته به برنامه","Depends on the app"), Y, M("بسته به برنامه","Depends on the app")),
    ]
    head_ = (f"<tr><th></th><th class='us'>{t('سیدنا','Cidna')}</th><th>{t('صفحه‌گسترده (اکسل/شیتس)','Spreadsheet (Excel/Sheets)')}</th>"
             f"<th>{t('دفترچهٔ کاغذی','Paper notebook')}</th><th>{t('سایر برنامه‌های مدیریت مالی','Other finance apps')}</th></tr>")
    body = "".join(f"<tr><td>{r[0]}</td><td class='us'>{r[1]}</td><td>{r[2]}</td><td>{r[3]}</td><td>{r[4]}</td></tr>" for r in rows)
    note = f"<p class='cmp-note'>{t('ستون «سایر برنامه‌ها» یک جمع‌بندی کلی است و دربارهٔ همهٔ برنامه‌ها صدق نمی‌کند؛ هر برنامه را با نیاز خودتان بسنجید.','The “Other finance apps” column is a general summary and doesn’t describe every app — judge each one against your own needs.')}</p>"
    return f"<div class='cmp-wrap glass rv'><table class='cmp'><thead>{head_}</thead><tbody>{body}</tbody></table></div>{note}"

def home(L):
    t = T(L); n = (lambda s: fad(s) if L == "fa" else s)
    faqs = [x for x in FAQ.items(L) if x[2]]
    chips = [("gift", t("رایگان و بدون تبلیغ","Free, no ads")), ("lock", t("رمزنگاری سرتاسری","End-to-end encrypted")), ("offline", t("آفلاین؛ حتی به‌عنوان مهمان","Offline — even as a guest"))]
    chips_html = "".join(f"<li>{svg(i,18)}{x}</li>" for i, x in chips)

    hero = f"""<section class='hero hero-pro'><div class='wrap hero-grid'>
<div>
<h1>{t('سیدنا؛ نسل جدید مدیر مالی شخصی','Cidna: the new generation of personal money managers')}</h1>
<p class='lead'>{t('درآمد، هزینه، بودجه، قلک و بدهی‌هایتان در یک اپ اندروید؛ به فارسی، با تقویم جلالی و تومان. کاملاً رایگان، با رمزنگاری سرتاسری، و بدون اینترنت هم کار می‌کند: به‌عنوان مهمان از همان لحظهٔ اول، و با حساب پس از اولین ورود.',
 'Income, spending, budgets, piggy banks and debts in one Android app — in Persian or English, with the Jalali calendar and Toman. Completely free, end-to-end encrypted, and it works offline — as a guest from the very first second, or with an account once you’ve signed in.')}</p>
<ul class='chips'>{chips_html}</ul>
{store_buttons(L)}
{play_note(L, True)}
</div>
{hero_stack(L)}
</div></section>"""

    factsec = section(facts(L), "tight")
    showcase = section(f"""{head(t('هر بخش را از نزدیک ببینید','See every part up close'),
  t('همین صفحه‌هایی که می‌بینید، تصویر واقعی خود برنامه‌اند. پایین بروید تا گوشی با هر بخش عوض شود.','These are real screenshots of the app itself. Scroll and the phone follows each part.'))}{story(L)}""", "", "tour")

    pledge = section(f"""{head(t('سه قولی که می‌توانیم نشانتان بدهیم','Three promises we can show you'),
  t('نه شعار؛ هر کدام در کد برنامه و در متن حریم خصوصی آمده است.','Not slogans — each one is in the app’s code and written into the privacy policy.'))}
<div class='pledge'>
<article class='panel big'>{ico('lock')}<h3>{t('رمزنگاری سرتاسری','End-to-end encryption')}</h3>
<p>{t('اطلاعات مالی شما پیش از ارسال، روی خود گوشی قفل می‌شود. کلید این قفل روی گوشی ساخته می‌شود و هرگز به‌صورت باز از آن خارج نمی‌شود؛ سرور فقط داده‌ی رمزشده نگه می‌دارد که نه ما می‌توانیم بخوانیم و نه کسی که به سرور نفوذ کند.',
 'Your financial records are locked on the phone before anything is uploaded. The key is created on your device and never leaves it in the clear; the server keeps only ciphertext that neither we nor anyone who breaks into the server can read.')}</p>
{flow(L)}
<p class='note'>{t('گذرواژه و کلید بازیابی هرگز به سرور فرستاده نمی‌شوند. چون امنیت به گذرواژه‌ی شما تکیه دارد، گذرواژه‌ی بلند و منحصربه‌فرد انتخاب کنید. ','Your password and recovery key are never sent to the server. Because the lock depends on your password, choose a long, unique one. ')}<a href='{href(L,'security')}'>{t('دامنه‌ی دقیق و محدودیت‌ها','Exact scope and limits')}</a></p></article>
<article class='panel'>{ico('gift')}<h3>{t('کاملاً رایگان','Completely free')}</h3>
<p>{t('بدون اشتراک، بدون خرید درون‌برنامه‌ای و بدون تبلیغ. حتی لازم نیست حساب بسازید؛ حالت مهمان از همان لحظه‌ی اول کار می‌کند. کد برنامه هم متن‌باز است.','No subscription, no in-app purchases, no ads. You don’t even need an account — guest mode works from the first second. The code is open source.')}</p></article>
<article class='panel'>{ico('offline')}<h3>{t('آفلاین هم کار می‌کند؛ مهمان یا با حساب','Works offline — as a guest or with an account')}</h3>
<p>{t('در حالت «ورود به‌عنوان مهمان» از همان لحظهٔ اول همه‌چیز روی خود گوشی است و اینترنت لازم نیست. اگر حساب بسازید، بعد از اولین ورود موفق هم ثبت تراکنش، بودجه، قلک، بدهی و آمار بدون اینترنت کار می‌کند و با اولین اتصال همگام می‌شود.','With “Continue as guest”, everything lives on your phone from the first second and no internet is needed. If you create an account, after the first successful sign-in recording, budgets, piggy banks, debts and analytics also work with no connection, and sync when you’re back online.')}</p></article>
</div>""", "")

    feats = section(f"""{head(t('هرچه برای مدیریت پولتان لازم است','Everything you need to manage your money'),
  t('از ثبت یک خرج ساده تا هدف‌گذاری برای پس‌انداز؛ سریع، فارسی و خصوصی.','From logging a coffee to saving for a goal — fast, Persian-first and private.'))}
<div class='bento'>
{tile('user',t('شروع بدون حساب','Start without an account'),t('حالت مهمان با رمز یا اثر انگشت. بعداً اطلاعات را به حساب جدید منتقل کنید یا از صفر شروع کنید.','Guest mode with a passcode or fingerprint. Later, move your data into a new account or start fresh.'),'w3 accent')}
{tile('mic',t('ثبت سریع','Fast entry'),t('میان‌بر ثبت سریع، ورود صوتی و مرور تراکنش‌ها؛ هزینه‌ی روزانه شود کار ۳۰ ثانیه‌ای.','Quick-add shortcut, voice entry and a clear transaction history — logging takes seconds.'),'w3')}
{tile('target',t('قلک‌های پس‌انداز','Savings piggy banks'),t('برای هر هدف یک قلک بسازید، واریز و برداشت کنید و واریز ماهانه زمان‌بندی کنید.','One piggy bank per goal, with deposits, withdrawals and scheduled monthly deposits.'))}
{tile('pie',t('سقف هزینه','Spending limits'),t('برای هر دسته سقف تعیین کنید و با نوار پیشرفت و هشدار، از آن عبور نکنید.','Set a limit per category and stay under it with progress bars and alerts.'))}
{tile('swap',t('بدهی و طلب','Debts & receivables'),t('طرف حساب، پرداخت‌های جزئی، سررسید و یادآور؛ دیگر لای چت‌ها گم نمی‌شوند.','Counterparties, partial payments, due dates and reminders — no more debts lost in chats.'))}
{tile('cal',t('جلالی، تومان، راست‌به‌چپ','Jalali, Toman, true RTL'),t('تاریخ جلالی یا میلادی، مبلغ به تومان یا ریال، و رابط فارسی و انگلیسی؛ بومی، نه ترجمه‌شده.','Jalali or Gregorian dates, Toman or Rial amounts, Persian and English UI — native, not an afterthought.'))}
{tile('file',t('خروجی و اشتراک','Export & share'),t('خروجی PDF و Excel و کارت تصویری تراکنش که با زبان و واحد پول برنامه هماهنگ است.','PDF and Excel export, plus shareable transaction cards that follow the app’s language and currency.'))}
{tile('finger',t('قفل و دستگاه‌ها','Lock & devices'),t('قفل برنامه، ورود زیستی، فهرست دستگاه‌ها با خروج از راه دور و اعلان ورود جدید.','App lock, biometric sign-in, a device list with remote sign-out and new-device alerts.'))}
</div><p class='more'><a class='btn btn-ghost' href='{href(L,'features')}'>{t('همه‌ی امکانات','All features')}</a></p>""", "")

    journey = section(f"""{head(t('از اولین لمس تا چند گوشی','From first tap to several phones'))}
<ol class='journey'>
<li><b>{t('امتحان کنید','Try it')}</b><span>{t('با «ورود به‌عنوان مهمان» شروع کنید؛ شماره موبایل و ثبت‌نام لازم نیست و همه‌چیز آفلاین روی گوشی است.','Tap “Continue as guest” — no phone number or sign-up, and everything stays offline on your phone.')}</span></li>
<li><b>{t('حساب بسازید','Create an account')}</b><span>{t('با شماره موبایل و کد پیامکی. بعد از اولین ورود موفق آفلاین هم کار می‌کند؛ حالت مهمان از همان ابتدا آفلاین است.','With your phone number and an SMS code. After the first successful sign-in it works offline too; guest mode is offline from the start.')}</span></li>
<li><b>{t('تصمیم بگیرید','Decide')}</b><span>{t('اگر اطلاعات مهمان دارید، بپرسیم: به حساب جدید منتقل شود یا از صفر شروع کنید؟','If you have guest data, we ask once: move it to the new account, or start fresh?')}</span></li>
<li><b>{t('کلید بازیابی را نگه دارید','Keep your recovery key')}</b><span>{t('فقط یک‌بار نشان داده می‌شود و تنها راه بازگشت، اگر گذرواژه را فراموش کنید.','Shown once — your only way back if you forget the password.')}</span></li>
<li><b>{t('چنددستگاهی شوید','Go multi-device')}</b><span>{t('روی گوشی دیگر وارد شوید و با هر ورود از دستگاه جدید اعلان بگیرید.','Sign in on another phone and get an alert for every new device.')}</span></li>
</ol>""", "")

    scope = section(f"""{head(t('صادقانه: رمزنگاری ما چه چیزهایی را پوشش می‌دهد؟','Honestly: what does our encryption cover?'),
  t('ما فقط چیزی را ادعا می‌کنیم که بتوانیم نشان بدهیم؛ به همین دلیل از «دانش صفر» حرف نمی‌زنیم.','We only claim what we can show — which is why we don’t say “zero-knowledge”.'))}
<div class='scope'>
<article class='panel yes'><h3>{t('رمزنگاری سرتاسری می‌شود','End-to-end encrypted')}</h3><ul>
<li>{svg('check')}<span>{t('تراکنش‌ها و دسته‌بندی‌ها','Transactions and categories')}</span></li>
<li>{svg('check')}<span>{t('بودجه‌ها و سقف‌های هزینه','Budgets and spending limits')}</span></li>
<li>{svg('check')}<span>{t('بدهی‌ها، طلب‌ها و اهداف پس‌انداز','Debts, receivables and savings goals')}</span></li>
<li>{svg('check')}<span>{t('پایگاه‌داده‌ی روی گوشی هم رمزگذاری‌شده است (SQLCipher)','The on-device database is encrypted too (SQLCipher)')}</span></li></ul></article>
<article class='panel no'><h3>{t('خارج از این پوشش است','Not covered by it')}</h3><ul>
<li>{svg('info')}<span>{t('شماره موبایل و مشخصات نمایه — برای کار کردن سرویس لازم‌اند','Phone number and profile fields — the service needs them to work')}</span></li>
<li>{svg('info')}<span>{t('فهرست دستگاه‌ها، زمان و حجم ترافیک همگام‌سازی','Device list, timing and size of sync traffic')}</span></li>
<li>{svg('info')}<span>{t('اگر هم گذرواژه و هم کلید بازیابی را گم کنید، داده‌ی همگام‌شده قابل بازیابی نیست','If you lose both password and recovery key, synced data can’t be recovered')}</span></li></ul></article>
</div><p class='more'><a href='{href(L,'security')}'>{t('مدل امنیتی کامل را بخوانید','Read the full security model')}</a></p>""", "")

    cmp = section(f"""{head(t('سیدنا در برابر روش‌های همیشگی','Cidna versus the usual ways'),
  t('مقایسه‌ای صریح؛ دفترچه و اکسل هم برای خیلی‌ها خوب کار می‌کنند، ولی بیشتر برنامه‌های مالی دیگر اشتراک پولی می‌خواهند و ظاهر جذابی ندارند.','A frank comparison — a notebook or a spreadsheet works well for plenty of people, but most other finance apps want a paid subscription and don’t look half as good.'))}{compare(L)}""", "")
    dl = section(f"""<div class='band glass'><div><h2>{t('سیدنا را همین حالا بگیرید','Get Cidna now')}</h2>
<p>{t('برای اندروید ۸ و بالاتر؛ رایگان و بدون تبلیغ.','For Android 8 and up — free and ad-free.')}</p>{play_note(L, True)}</div>{store_buttons(L)}</div>""", "")

    faq = section(f"""{head(t('پرسش‌های پرتکرار','Frequently asked questions'))}{faq_html(faqs)}
<p class='more'><a href='{href(L,'faq')}'>{t('همه‌ی پرسش‌ها','All questions')}</a></p>""", "")

    body = hero + factsec + showcase + pledge + feats + cmp + journey + scope + dl + faq

    app = {"@type":["SoftwareApplication","MobileApplication"],"@id":C.DOMAIN+"/#app","name":"Cidna","alternateName":"سیدنا","applicationCategory":"FinanceApplication",
      "operatingSystem":f"Android {C.MIN_ANDROID}+","softwareVersion":C.APP_VERSION,"inLanguage":["fa","en"],"url":C.DOMAIN+"/","publisher":{"@id":C.DOMAIN+"/#org"},
      "isAccessibleForFree":True,"offers":{"@type":"Offer","price":"0","priceCurrency":"IRR"},
      "license":"https://www.gnu.org/licenses/agpl-3.0.html","screenshot":[C.DOMAIN+"/assets/img/app/"+n+"-dark.webp" for n in ("home1","addTransaction","limitList","goalList","debtList","analysis2")],"image":C.DOMAIN+"/assets/img/og-cover-"+L+".png",
      "description":t("اپلیکیشن رایگان مدیریت مالی شخصی برای اندروید با رمزنگاری سرتاسری، تقویم جلالی، تومان/ریال و امکان استفاده آفلاین (حالت مهمان یا پس از ورود).","Free personal finance app for Android with end-to-end encryption, Jalali calendar, Toman/Rial and offline use (guest mode or after sign-in)."),
      "featureList":["Income and expense tracking","Budgets per category","Savings goals","Debts and receivables","Jalali and Gregorian calendars","Toman and Rial","PDF and XLSX export","Guest mode","End-to-end encrypted sync","Offline use (guest mode or after sign-in)","Light and dark theme"]}
    dl_urls = [(C.DOMAIN + s["url"]) if s["url"].startswith("/") else s["url"] for s in C.STORES if s["url"]]
    if dl_urls: app["downloadUrl"] = dl_urls[0]
    return page(L, "", t("سیدنا؛ اپ مدیریت مالی شخصی رایگان با رمزنگاری سرتاسری","Cidna — free personal finance app with end-to-end encryption"),
        t("سیدنا اپلیکیشن رایگان مدیریت مالی شخصی برای اندروید: ثبت هزینه، بودجه، قلک و بدهی با تقویم جلالی و تومان؛ رمزنگاری سرتاسری و کار آفلاین، حتی در حالت مهمان.",
          "Cidna is a free Android personal finance app: track spending, budgets, piggy banks and debts with Jalali dates and Toman — end-to-end encrypted and usable offline, even as a guest."),
        body, schema=[app, faq_schema(faqs)],
        keywords=t("مدیریت مالی شخصی, اپلیکیشن مدیریت هزینه, ثبت هزینه روزانه, بودجه بندی, قلک پس انداز, برنامه حسابداری شخصی اندروید, رمزنگاری سرتاسری",
                   "personal finance app, expense tracker Android, budget app, savings goals, Persian finance app, Jalali calendar, end-to-end encrypted"))
