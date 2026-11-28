# -*- coding: utf-8 -*-
"""نمایش اسکرین‌شات‌های واقعی اپ داخل قاب گوشی؛ نسخهٔ تیره/روشن با تم سایت هماهنگ می‌شود (بدون inline style — سازگار با CSP)."""
from engine.ui import e, T, svg

W, H = 720, 1467          # ابعاد فایل‌های اصلی (نسبت ۱۰۸۰×۲۲۰۰)
WS, HS = 420, 856

def _alt(L, name):
    return ALT[name][0 if L == "fa" else 1]

ALT = {
 "home1":("صفحهٔ اصلی سیدنا: تراز کل حساب، قلک‌های پس‌انداز و محدودیت‌های خرج‌کرد","Cidna home: total balance, savings piggy banks and spending limits"),
 "home2":("صفحهٔ اصلی سیدنا: بدهی‌ها و طلب‌ها","Cidna home: debts and receivables"),
 "home3":("صفحهٔ اصلی سیدنا: آخرین تراکنش‌ها","Cidna home: latest transactions"),
 "addTransaction":("مرحلهٔ تأیید ثبت تراکنش با دکمهٔ کشیدن برای ذخیره","Transaction confirmation step with swipe-to-save"),
 "transactionList":("فهرست تراکنش‌ها با زبانه‌های روزانه، هفتگی، ماهانه و کل و نوار جستجو","Transaction list with daily, weekly, monthly and all tabs and a search bar"),
 "limit-checkPoint":("مرحلهٔ تأیید ساخت سقف هزینه برای دستهٔ پوشاک","Confirmation step for a clothing spending limit"),
 "limitList":("فهرست محدودیت‌های بودجه با کلید روشن/خاموش و نوار پیشرفت","Spending-limit list with on/off switches and progress bars"),
 "goal-checkPoint":("مرحلهٔ تأیید ساخت قلک برای خرید گوشی","Confirmation step for a phone-purchase piggy bank"),
 "goalList":("مدیریت قلک‌ها با مجموع پس‌انداز و پیشرفت هر هدف","Piggy-bank manager with total saved and progress per goal"),
 "debt-checkPoint":("مرحلهٔ تأیید ثبت بدهی اقساطی","Confirmation step for an installment debt"),
 "debtList":("فهرست بدهی‌ها و بستانکاری‌ها با باقی‌مانده و مهلت تسویه","Debts and receivables list with remaining amount and due date"),
 "analysis1":("آنالیز مالی: شاخص‌های مالی و روند موجودی کل","Analytics: financial indicators and total-balance trend"),
 "analysis2":("آنالیز مالی: مقایسهٔ زمانی و تفکیک هزینه‌ها","Analytics: time comparison and spending breakdown"),
 "categoryList":("مدیریت دسته‌بندی‌ها با زبانهٔ هزینه‌ها و درآمدها","Category manager with expense and income tabs"),
 "categoryIconChoosing":("انتخاب آیکون برای دسته‌بندی در یک کره‌ی چرخان از آیکون‌ها","Choosing a category icon from a sphere of icons"),
}

def img(L, name, theme, eager=False, sizes="(max-width:520px) 70vw, 360px"):
    a = e(_alt(L, name))
    src = f"/assets/img/app/{name}-{theme}.webp"; sm = f"/assets/img/app/{name}-{theme}-sm.webp"
    ld = "eager" if eager else "lazy"
    pr = " fetchpriority='high'" if eager else ""
    return (f"<img class='s{theme[0]}' src='{src}' srcset='{sm} {WS}w, {src} {W}w' sizes='{sizes}' width='{W}' height='{H}' alt='{a}' "
            f"loading='{ld}' decoding='async'{pr}>")

def shot(L, name, cls="", eager=False, sizes="(max-width:520px) 70vw, 360px"):
    """قاب گوشی با دو تصویر (تیره/روشن)؛ CSS فقط یکی را نشان می‌دهد و تصویر پنهان بارگیری نمی‌شود."""
    return f"<span class='dev {cls}'>{img(L,name,'dark',eager,sizes)}{img(L,name,'light',eager,sizes)}</span>"

def play_note(L, compact=False):
    """یادداشت Google Play Protect — هر جا که دکمهٔ دانلود مستقیم هست."""
    from engine.ui import href
    t = T(L)
    fa = ("اگر هنگام نصب فایل مستقیم، <b>Google Play Protect</b> هشدار داد نترسید؛ چون برنامه هنوز کاربر زیادی ندارد، این پیام برای برنامه‌های کم‌شناخته نمایش داده می‌شود. "
          "«جزئیات بیشتر / More details» و بعد «<span class='ltr'>Install anyway</span>» را بزنید.")
    en = ("If <b>Google Play Protect</b> warns you while installing the direct file, don’t worry — it shows this for apps that don’t have many users yet. "
          "Tap “More details”, then “Install anyway”.")
    link = f"<a href='{href(L,'download')}#play-protect'>{t('راهنمای تصویری','Illustrated steps')}</a>"
    return f"<p class='pp-note'>{svg('shield',18)}<span>{t(fa,en)} {link}</span></p>"


def pp_widget(L):
    """راهنمای تصویری Play Protect: سه حالت از یک پنجرهٔ نمونه (ساده‌شده؛ عکس واقعی صفحهٔ گوگل نیست)."""
    from engine.ui import svg
    t = T(L)
    steps = [
      (t("پیام را ببینید","See the message"), t("اگر Play Protect پیامی نشان داد نگران نشوید؛ روی «جزئیات بیشتر / More details» بزنید.","If Play Protect shows a message, don’t worry — tap “More details”.")),
      (t("نصب را ادامه دهید","Continue the install"), t("حالا «به هر حال نصب کن / Install anyway» را بزنید.","Now tap “Install anyway”.")),
      (t("تمام!","Done!"), t("برنامه نصب می‌شود؛ «باز کردن / Open» را بزنید و از سیدنا لذت ببرید.","The app installs — tap “Open” and enjoy Cidna.")),
    ]
    lis = "".join(f"<li><button type='button'><span class='pt'><b>{a}</b><span>{b}</span></span></button></li>" for a, b in steps)
    d1 = (f"<div class='pp-dialog'><div class='ic'>{svg('shield',24)}</div><h4>App not commonly downloaded</h4>"
          "<p>Play Protect hasn’t seen this app much yet, so it can’t say more about it.</p>"
          "<div class='pp-btns'><span class='pp-btn hl'>More details</span><span class='pp-btn'>OK</span></div></div>")
    d2 = (f"<div class='pp-dialog'><div class='ic'>{svg('alert',24)}</div><h4>Unrecognised app</h4>"
          "<p>This app isn’t commonly downloaded. You can still install it if you trust where it came from.</p>"
          "<div class='pp-btns'><span class='pp-btn hl'>Install anyway</span><span class='pp-btn'>OK</span></div></div>")
    d3 = (f"<div class='pp-dialog'><div class='ic'>{svg('tick',24)}</div><h4>App installed</h4>"
          "<p>Cidna is ready on your phone.</p>"
          "<div class='pp-btns'><span class='pp-btn'>Done</span><span class='pp-btn hl'>Open</span></div></div>")
    states = f"<div class='pp-state'>{d1}</div><div class='pp-state' hidden>{d2}</div><div class='pp-state' hidden>{d3}</div>"
    note = t("تصویر نمونه و ساده‌شده است، نه عکس واقعی صفحهٔ گوگل؛ متن و ظاهر دقیق پیام بسته به نسخهٔ اندروید و برند گوشی فرق می‌کند.",
             "A simplified illustration, not a real Google screenshot; the exact wording and look vary with your Android version and phone brand.")
    return (f"<div class='pp glass' role='group' aria-label='{e(t('راهنمای تصویری پیام Play Protect','Play Protect walkthrough'))}'>"
            f"<ol class='pp-steps'>{lis}</ol><div class='pp-stage' aria-live='polite'>{states}</div></div><p class='pp-illus'>{note}</p>")
