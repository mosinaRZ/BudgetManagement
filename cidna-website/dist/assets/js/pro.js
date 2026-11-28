/* Cidna — pro layer behaviour. Progressive enhancement: every section reads fine without this file.
   CSP-safe: no inline code/styles; dynamic values via CSSOM (style.setProperty). */
(function () {
  'use strict';
  var doc = document, root = doc.documentElement;
  var L = root.lang === 'en' ? 'en' : 'fa';
  var rtl = doc.dir === 'rtl' || root.dir === 'rtl';
  var reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  var fine = matchMedia('(hover:hover) and (pointer:fine)').matches;
  var nf = new Intl.NumberFormat(L === 'fa' ? 'fa-IR' : 'en-US');
  var $ = function (s, r) { return (r || doc).querySelector(s); };
  var $$ = function (s, r) { return Array.prototype.slice.call((r || doc).querySelectorAll(s)); };
  var T = function (fa, en) { return L === 'fa' ? fa : en; };

  /* ── light that follows the pointer on the new glass surfaces ─────────── */
  if (fine) {
    $$('.glass,.rimmed,.gcard,.path a,.g-next a').forEach(function (el) {
      el.addEventListener('pointermove', function (e) {
        var r = el.getBoundingClientRect();
        el.style.setProperty('--mx', (e.clientX - r.left) + 'px'); el.style.setProperty('--my', (e.clientY - r.top) + 'px');
      });
      el.addEventListener('pointerleave', function () { el.style.removeProperty('--mx'); el.style.removeProperty('--my'); });
    });
  }

  /* ── hero stack: layered parallax ─────────────────────────────────────── */
  var stack = $('.stack');
  if (stack && fine && !reduce) {
    var box = stack.parentNode;
    box.addEventListener('pointermove', function (e) {
      var r = box.getBoundingClientRect();
      stack.style.setProperty('--px', (((e.clientX - r.left) / r.width - .5) * 2).toFixed(3));
      stack.style.setProperty('--py', (((e.clientY - r.top) / r.height - .5) * 2).toFixed(3));
    });
    box.addEventListener('pointerleave', function () { stack.style.setProperty('--px', 0); stack.style.setProperty('--py', 0); });
  }

  /* ── count-up numbers ─────────────────────────────────────────────────── */
  var counters = $$('[data-count]');
  function run(el) {
    var to = parseFloat(el.getAttribute('data-count')), suf = el.getAttribute('data-suffix') || '';
    if (reduce || !to) { el.textContent = nf.format(to) + suf; return; }
    var t0 = performance.now(), D = 1400;
    (function tick(now) {
      var k = Math.min(1, (now - t0) / D), e = 1 - Math.pow(1 - k, 4);
      el.textContent = nf.format(Math.round(to * e)) + suf;
      if (k < 1) requestAnimationFrame(tick);
    })(t0);
  }
  if (counters.length) {
    if ('IntersectionObserver' in window) {
      var co = new IntersectionObserver(function (es) {
        es.forEach(function (e) { if (e.isIntersecting) { co.unobserve(e.target); run(e.target); } });
      }, { threshold: .6 });
      counters.forEach(function (c) { co.observe(c); });
    } else counters.forEach(run);
  }

  /* ── scroll story: the sticky phone follows the step in the middle ────── */
  var story = $('.story');
  if (story && 'IntersectionObserver' in window) {
    var steps = $$('.step', story), layers = $$('.layer', story), dots = $$('.story-dots i', story), cur = -1;
    var setStep = function (i) {
      if (i === cur) return; cur = i;
      steps.forEach(function (s, k) { s.classList.toggle('on', k === i); });
      layers.forEach(function (l, k) { l.classList.toggle('on', k === i); });
      dots.forEach(function (d, k) { d.classList.toggle('on', k === i); });
    };
    setStep(0);
    var so = new IntersectionObserver(function (es) {
      es.forEach(function (e) { if (e.isIntersecting) setStep(steps.indexOf(e.target)); });
    }, { rootMargin: '-42% 0px -42% 0px', threshold: 0 });
    steps.forEach(function (s) { so.observe(s); });
    steps.forEach(function (s, i) { s.addEventListener('pointerenter', function () { if (fine) setStep(i); }); });
  }

  /* ── guides hub: search + category filter ─────────────────────────────── */
  var hub = $('[data-hub]');
  if (hub) {
    var q = $('input[type=search]', hub), cards = $$('.gcard', hub), chips = $$('.chipbar button', hub), empty = $('.gh-empty', hub), cat = 'all';
    var norm = function (s) { return (s || '').toLowerCase().replace(/ي/g, 'ی').replace(/ك/g, 'ک').replace(/[\u200c\u200f]/g, ' '); };
    function filter() {
      var term = norm(q.value).trim(), n = 0;
      cards.forEach(function (c) {
        var ok = (cat === 'all' || c.getAttribute('data-cat') === cat) && (!term || norm(c.getAttribute('data-text')).indexOf(term) > -1);
        c.hidden = !ok; if (ok) n++;
      });
      $$('[data-group]', hub).forEach(function (g) { g.hidden = !$$('.gcard', g).some(function (c) { return !c.hidden; }); });
      if (empty) empty.hidden = n > 0;
    }
    q.addEventListener('input', filter);
    chips.forEach(function (b) {
      b.addEventListener('click', function () {
        cat = b.getAttribute('data-cat');
        chips.forEach(function (x) { x.setAttribute('aria-pressed', x === b ? 'true' : 'false'); });
        filter();
      });
    });
    filter();
  }

  /* ── guide page: table-of-contents scroll-spy ─────────────────────────── */
  var gm = $('.g-main');
  if (gm && 'IntersectionObserver' in window) {
    var sections = $$('.g-box[id]', gm), links = $$('.g-toc a');
    if (sections.length) {
      var spy = new IntersectionObserver(function (es) {
        es.forEach(function (e) {
          if (!e.isIntersecting) return;
          links.forEach(function (a) { a.classList.toggle('on', a.getAttribute('href') === '#' + e.target.id); });
        });
      }, { rootMargin: '-30% 0px -60% 0px' });
      sections.forEach(function (s) { spy.observe(s); });
    }
  }

  /* ── Play Protect illustrated walkthrough ─────────────────────────────── */
  var pp = $('.pp');
  if (pp) {
    var btns = $$('.pp-steps button', pp), states = $$('.pp-state', pp), at = 0, timer = null, touched = false;
    function show(i) {
      at = i;
      btns.forEach(function (b, k) { if (k === i) b.setAttribute('aria-current', 'step'); else b.removeAttribute('aria-current'); });
      states.forEach(function (s, k) { s.hidden = k !== i; });
    }
    btns.forEach(function (b, i) { b.addEventListener('click', function () { touched = true; clearInterval(timer); show(i); }); });
    show(0);
    if (!reduce && 'IntersectionObserver' in window) {
      new IntersectionObserver(function (es, o) {
        es.forEach(function (e) {
          if (e.isIntersecting && !touched) { timer = setInterval(function () { if (touched) return clearInterval(timer); show((at + 1) % states.length); }, 3800); }
          else clearInterval(timer);
        });
      }, { threshold: .5 }).observe(pp);
    }
  }
})();
