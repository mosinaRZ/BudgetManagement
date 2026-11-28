# -*- coding: utf-8 -*-
import re
import config as C
from engine.ui import *
from engine.layout import page
from engine.shots import shot, pp_widget
from content.guides_a import GUIDES_A
from content.guides_b import GUIDES_B

_ALL = GUIDES_A + GUIDES_B
BY = {g["slug"]: g for g in _ALL}

# سازگار با build.py و seo.llms: slug, fa title, en title, fa desc, en desc, icon, category, published
GUIDES = [(g["slug"], g["title"][0], g["title"][1], g["desc"][0], g["desc"][1], g["icon"], g["cat"], g["pub"]) for g in _ALL]

CATS = [("start", "شروع", "Getting started"), ("app", "کار با برنامه", "Using the app"),
        ("safe", "امنیت و داده", "Security & data"), ("money", "اصول مالی", "Money basics")]
LEVEL = {"easy": ("ساده", "Easy"), "mid": ("متوسط", "Intermediate")}
PATH = ["install-and-play-protect", "getting-started", "app-tour", "add-transaction", "spending-limits", "piggy-banks"]
PATH_SHORT = {"install-and-play-protect": ("نصب", "Install"), "getting-started": ("شروع", "Start"), "app-tour": ("آشنایی", "Tour"),
              "add-transaction": ("اولین ثبت", "First entry"), "spending-limits": ("سقف هزینه", "Limits"), "piggy-banks": ("قلک", "Piggy bank")}

def _links(L, s):
    s = re.sub(r"<a g='([\w-]+)'>", lambda m: f"<a href='{href(L, 'guides/' + m.group(1))}'>", s)
    s = re.sub(r"<a p='([\w-]*)'>", lambda m: f"<a href='{href(L, '' if m.group(1) == 'home' else m.group(1))}'>", s)
    return s

def _strip(s): return re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", s)).strip()

def _meta(L, g, full=False):
    t = T(L); n = (lambda x: fad(x) if L == "fa" else str(x))
    lv = LEVEL[g["level"]]
    cat = next(c for c in CATS if c[0] == g["cat"])
    tags = [("clock", f"{n(g['minutes'])} {t('دقیقه','min')}"), ("bars", t(*lv))]
    if full: tags.append(("tag", t(cat[1], cat[2])))
    return "".join(f"<span class='gtag'>{svg(i,14)}{x}</span>" for i, x in tags)

def card(L, g):
    t = T(L)
    txt = " ".join([g["title"][0], g["title"][1], g["desc"][0], g["desc"][1]])
    return (f"<a class='gcard glass' href='{href(L,'guides/'+g['slug'])}' data-cat='{g['cat']}' data-text='{e(txt)}'>{ico(g['icon'])}"
            f"<h3>{t(*g['title'])}</h3><p>{t(*g['desc'])}</p><span class='gmeta'>{_meta(L,g,True)}</span></a>")

def cards(L, cat=None, exclude=None, limit=None):
    gs = [g for g in _ALL if (cat is None or g["cat"] == cat) and g["slug"] != exclude][:limit]
    return "".join(card(L, g) for g in gs)

def hub(L):
    t = T(L); n = (lambda x: fad(x) if L == "fa" else str(x))
    path = "".join(f"<li><a class='glass' href='{href(L,'guides/'+s)}'><b>{t(*PATH_SHORT[s])}</b><small>{t(*BY[s]['title'])}</small></a></li>" for s in PATH)
    chips = f"<button type='button' data-cat='all' aria-pressed='true'>{t('همه','All')} · {n(len(_ALL))}</button>" + "".join(
        f"<button type='button' data-cat='{c}' aria-pressed='false'>{t(a,b)}</button>" for c, a, b in CATS)
    groups = "".join(
        f"<div data-group><h2 class='group-title'>{t(a,b)}</h2><div class='gcards'>{cards(L,c)}</div></div>" for c, a, b in CATS)
    ph = e(t("جستجو: مثلاً سقف هزینه، قلک، Play Protect…", "Search: e.g. spending limit, piggy bank, Play Protect…"))
    inner = f"""<section class='sec tight'><div class='wrap' data-hub>
<label class='gh-search glass'>{svg('search',20)}<span class='sr'>{t('جستجو در آموزش‌ها','Search the guides')}</span><input type='search' placeholder='{ph}' autocomplete='off'></label>
<div class='chipbar' role='group' aria-label='{e(t("دسته‌بندی آموزش‌ها","Guide categories"))}'>{chips}</div>
<h2 class='group-title'>{t('مسیر پیشنهادی برای تازه‌واردها','A suggested path for newcomers')}</h2>
<ol class='path'>{path}</ol>
{groups}
<div class='gh-empty glass' hidden>{t('آموزشی با این عبارت پیدا نشد. عبارت ساده‌تری امتحان کنید یا از ','Nothing matched. Try a simpler phrase, or ask ')}<a href='{href(L,'contact')}'>{t('پشتیبانی','support')}</a>{t(' بپرسید.','.')}</div>
</div></section>"""
    sch = [{"@type": "CollectionPage", "url": url(L, "guides"), "name": t("آموزش‌ها", "Guides"),
            "hasPart": [{"@type": "Article", "headline": t(g["title"][0], g["title"][1]), "url": url(L, "guides/" + g["slug"])} for g in _ALL]}]
    from engine.doc import simple_page
    return simple_page(L, "guides", t("آموزش‌های سیدنا", "Cidna guides"),
        t("آموزش قدم‌به‌قدم و تصویری کار با سیدنا و اصول مدیریت مالی شخصی: نصب، ثبت تراکنش، سقف هزینه، قلک، بدهی، آمار، آفلاین و امنیت.",
          "Illustrated, step-by-step Cidna tutorials and personal-finance basics: install, recording, spending limits, piggy banks, debts, stats, offline and security."),
        t("آموزش‌هایی با تصویر واقعی از خود برنامه، مرحله‌به‌مرحله و قابل‌جستجو.", "Illustrated with real screenshots of the app — step by step and searchable."),
        inner, crumbs=[(t("آموزش‌ها", "Guides"), "guides")], schema=sch,
        keywords=t("آموزش سیدنا, آموزش ثبت هزینه, بودجه بندی شخصی, قلک پس انداز, سقف هزینه, Play Protect", "Cidna tutorial, expense tracking, budgeting, savings goals, spending limits, Play Protect"))

def _diagram(L):
    t = T(L)
    return (f"<div class='g-diagram'><div class='nd glass'><b>{t('روی گوشی شما','On your phone')}</b><small>{t('خوانا و رمزگذاری‌شده (SQLCipher)','Readable, encrypted at rest (SQLCipher)')}</small></div>"
            f"<div class='ar'>{svg('arrow',26)}</div><div class='nd glass'><b>{t('قفل AES-256-GCM','AES-256-GCM lock')}</b><small>{t('پیش از ارسال، روی گوشی','Before upload, on the phone')}</small></div>"
            f"<div class='ar'>{svg('arrow',26)}</div><div class='nd glass'><b>{t('روی سرور','On the server')}</b><small>{t('فقط داده‌ی رمزشده','Ciphertext only')}</small></div></div>")

def _note(L, kind, txt):
    t = T(L)
    ic = "alert" if kind == "warn" else "bulb"
    lab = (("حواستان باشد", "Careful") if kind == "warn" else ("نکته", "Tip"))
    return f"<div class='gnote {kind}'>{svg(ic,22)}<p><b>{t(*lab)}:</b> {_links(L, t(*txt))}</p></div>"

def _step(L, g, i, s):
    t = T(L); n = (lambda x: fad(x) if L == "fa" else str(x))
    body = _links(L, t(*s["body"]))
    notes = (_note(L, "tip", s["tip"]) if s.get("tip") else "") + (_note(L, "warn", s["warn"]) if s.get("warn") else "")
    fig = ""
    if s.get("shot"):
        fig = f"<figure class='gshot'>{shot(L, s['shot'], sizes='(max-width:700px) 60vw, 210px')}<figcaption>{t(*s['cap'])}</figcaption></figure>"
    cls = "gstep g-box glass" + (" has-shot" if fig else "")
    return (f"<section class='{cls}' id='{s['id']}'><div><div class='head'><span class='no'>{n(i)}</span><h3>{t(*s['title'])}</h3></div>"
            f"{body}{notes}</div>{fig}</section>")

def article(L, g_row):
    t = T(L)
    g = BY[g_row[0]]; slug = g["slug"]
    title = t(*g["title"]); steps = g["steps"]
    toc_items = [("tldr", t("خلاصه", "In short"))] + ([("need", t("پیش‌نیاز", "You’ll need"))] if g.get("need") else []) \
        + ([("play-protect", t("پیام Play Protect", "Play Protect"))] if g.get("pp") else []) \
        + [(s["id"], t(*s["title"])) for s in steps] + ([("faq", t("پرسش‌های پرتکرار", "FAQ"))] if g.get("faq") else [])
    toc = "".join(f"<a href='#{i}'>{x}</a>" for i, x in toc_items)
    side = (f"<aside class='g-side'><nav class='g-toc glass' aria-label='{e(t('فهرست مطالب','Table of contents'))}'><b>{t('در این آموزش','In this guide')}</b>{toc}</nav></aside>")
    tldr = f"<section class='g-box glass tldr' id='tldr'><h2>{svg('bulb',24)}{t('خلاصه','In short')}</h2><p>{_links(L, t(*g['tldr']))}</p></section>"
    need = ""
    if g.get("need"):
        need = (f"<section class='g-box glass need' id='need'><h2>{t('پیش‌نیاز','You’ll need')}</h2><ul>"
                + "".join(f"<li>{svg('check')}<span>{t(a,b)}</span></li>" for a, b in g["need"]) + "</ul></section>")
    pp = ""
    if g.get("pp"):
        pp = f"<section class='g-box glass' id='play-protect'><h2>{t('راهنمای تصویری پیام Play Protect','Illustrated Play Protect walkthrough')}</h2>{pp_widget(L)}</section>"
    diag = f"<section class='g-box glass'>{_diagram(L)}</section>" if g.get("diagram") else ""
    steps_html = "".join(_step(L, g, i, s) for i, s in enumerate(steps, 1))
    faq = ""
    faqs = [(_links(L, t(*q)), _links(L, t(*a))) for q, a in g.get("faq", [])]
    if faqs:
        faq = f"<section class='g-box glass g-faq' id='faq'><h2>{t('پرسش‌های پرتکرار','Frequently asked questions')}</h2>{faq_html(faqs)}</section>"
    nxt = ""
    if g.get("next"):
        nxt = "<nav class='g-next'>" + "".join(
            f"<a class='glass' href='{href(L,'guides/'+s)}'><small>{t('بعدی را بخوانید','Read next')}</small><b>{t(*BY[s]['title'])}</b></a>" for s in g["next"]) + "</nav>"
    main = f"<div class='g-main' data-guide='{slug}'>{tldr}{need}{pp}{diag}{steps_html}{faq}{nxt}</div>"
    upd = fad(C.TODAY) if L == "fa" else C.TODAY
    hero = (f"<section class='page-hero g-hero'><div class='wrap'>{{{{CRUMBS}}}}<h1>{title}</h1><p class='lead'>{t(*g['desc'])}</p>"
            f"<div class='gmeta'>{_meta(L,g,True)}<span class='gtag'>{svg('refresh',14)}{t('آخرین بازبینی','Updated')}: {upd}</span></div></div></section>")
    rel = f"<section class='sec'><div class='wrap'><h2 class='group-title'>{t('بیشتر بخوانید','Keep reading')}</h2><div class='gcards'>{cards(L, g['cat'], exclude=slug, limit=3)}</div></div></section>"
    body = f"{hero}<div class='wrap g-layout'>{side}{main}</div>{rel}"
    dsc = t(g["desc"][0] + " — راهنمای تصویری سیدنا، اپ مدیریت مالی شخصی.", g["desc"][1] + " — an illustrated Cidna guide.")
    imgs = [f"{C.DOMAIN}/assets/img/app/{s['shot']}-dark.webp" for s in steps if s.get("shot")] or [f"{C.DOMAIN}/assets/img/og-cover-{L}.png"]
    art = {"@type": "Article", "headline": title, "description": t(*g["desc"]), "inLanguage": L, "datePublished": g["pub"], "dateModified": C.TODAY,
           "mainEntityOfPage": url(L, "guides/" + slug), "author": {"@id": C.DOMAIN + "/#org"}, "publisher": {"@id": C.DOMAIN + "/#org"}, "image": imgs}
    how = {"@type": "HowTo", "name": title, "description": t(*g["desc"]), "inLanguage": L, "totalTime": f"PT{g['minutes']}M",
           "step": [{"@type": "HowToStep", "name": t(*s["title"]), "text": _strip(t(*s["body"])), "url": url(L, "guides/" + slug) + "#" + s["id"]} for s in steps]}
    schema = [art, how] + ([faq_schema(faqs)] if faqs else [])
    cr = [(t("خانه", "Home"), url(L, "")), (t("آموزش‌ها", "Guides"), url(L, "guides")), (title, url(L, "guides/" + slug))]
    return page(L, "guides/" + slug, title, dsc, body, schema, crumbs=cr, og_type="article", published=g["pub"], nav_slug="guides",
                keywords=t(g["title"][0] + ", آموزش سیدنا", g["title"][1] + ", Cidna guide"))
