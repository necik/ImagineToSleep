// Language choice, texts, download link and the starry sky.
(function () {
  'use strict';
  var REPO = 'necik/ImagineToSleep';
  var LANGS = Object.keys(I18N);
  var select = document.getElementById('lang');
  var release = null;

  function stored(key, value) {
    try {
      if (value === undefined) return localStorage.getItem(key);
      localStorage.setItem(key, value);
    } catch (e) { return null; }
  }

  // The Czech domain usinator.cz shows Czech, as if ?lang=cs were in the address.
  var CZECH_DOMAIN = /(^|\.)usinator\.cz$/i.test(location.hostname);

  // Czech and Slovak live on usinator.cz, the other languages on imaginetosleep.pages.dev. A language asked for
  // on the other domain (by ?lang= or the picker) is shown on its own one. Only on the production addresses,
  // so that preview deployments (xxx.imaginetosleep.pages.dev) and local copies stay testable in every language.
  var PRODUCTION = CZECH_DOMAIN || location.hostname === 'imaginetosleep.pages.dev';
  function bare(host) { return host.replace(/^www\./, ''); }
  function elsewhere(lang) {
    return PRODUCTION && bare(new URL(LANG_URLS[lang]).hostname) !== bare(location.hostname);
  }
  // The language stays in the address there, otherwise the browser language could win (e.g. English on pages.dev).
  function addressOf(lang) {
    var url = new URL(LANG_URLS[lang]);
    if (lang !== 'cs') url.searchParams.set('lang', lang);
    return url.href;
  }
  var asked = new URLSearchParams(location.search).get('lang');
  if (asked && I18N[asked] && elsewhere(asked)) {
    location.replace(addressOf(asked));
    return;
  }
  // Without ?lang= the language comes from an earlier choice or the browser: Czech or Slovak on pages.dev go to usinator.cz.
  if (!asked && elsewhere(detect())) {
    location.replace(addressOf(detect()));
    return;
  }

  // Cloudflare Web Analytics for imaginetosleep.pages.dev. Only there: usinator.cz gets its own script from the
  // Cloudflare proxy, and two scripts on one page disable each other. For the same reason Web Analytics has to stay
  // off in the Pages project (it adds its script on both domains). Placed after the redirects above, so a visitor
  // sent to the other domain is counted only there.
  if (location.hostname === 'imaginetosleep.pages.dev') {
    var beacon = document.createElement('script');
    beacon.type = 'module';
    beacon.src = 'https://static.cloudflareinsights.com/beacon.min.js';
    beacon.setAttribute('data-cf-beacon', '{"token": "b06653bab274436b8a16c531461f25c5"}');
    document.head.appendChild(beacon);
  }

  // ?lang=xx, then the visitor's earlier choice, then the browser languages, then English.
  function detect() {
    var q = new URLSearchParams(location.search).get('lang');
    if (q && I18N[q]) return q;
    if (CZECH_DOMAIN) return 'cs';
    var s = stored('lang');
    if (s && I18N[s]) return s;
    var list = navigator.languages || [navigator.language || 'en'];
    for (var i = 0; i < list.length; i++) {
      var code = String(list[i]).toLowerCase().split('-')[0];
      if (I18N[code]) return code;
    }
    return 'en';
  }

  function meta() {
    var t = I18N[current];
    var el = document.getElementById('dl-meta');
    if (!release) { el.textContent = t.dl_meta_plain; return; }
    var mb = (release.size / 1048576).toFixed(1);
    if (current !== 'en') mb = mb.replace('.', ',');
    el.textContent = t.dl_meta.replace('{v}', release.version).replace('{mb}', mb);
  }

  var current;
  function apply(lang) {
    current = lang;
    var t = I18N[lang];
    document.documentElement.lang = lang;
    document.title = t.title;
    document.querySelector('meta[name="description"]').content = t.description;
    // The address search engines should use for this language (the same as in the hreflang links).
    var canonical = document.querySelector('link[rel="canonical"]');
    if (!canonical) {
      canonical = document.createElement('link');
      canonical.rel = 'canonical';
      document.head.appendChild(canonical);
    }
    canonical.href = LANG_URLS[lang];
    document.querySelectorAll('[data-i18n]').forEach(function (el) {
      var v = t[el.getAttribute('data-i18n')];
      if (v !== undefined) el.innerHTML = v;
    });
    document.querySelectorAll('[data-i18n-alt]').forEach(function (el) {
      el.alt = t[el.getAttribute('data-i18n-alt')];
    });
    document.getElementById('shot-home').src = 'img/home-' + lang + '.png';
    document.getElementById('shot-playing').src = 'img/playing-' + lang + '.png';
    select.value = lang;
    select.setAttribute('aria-label', t.language);
    meta();
  }

  LANGS.sort(function (a, b) { return LANG_NAMES[a].localeCompare(LANG_NAMES[b]); }).forEach(function (code) {
    var o = document.createElement('option');
    o.value = code;
    o.textContent = LANG_NAMES[code];
    select.appendChild(o);
  });
  select.addEventListener('change', function () {
    if (elsewhere(select.value)) {
      location.href = addressOf(select.value);
      return;
    }
    stored('lang', select.value);
    apply(select.value);
    // The address shows the language, so a copied link opens the page in the same language.
    var url = new URL(location.href);
    if (CZECH_DOMAIN && select.value === 'cs') url.searchParams.delete('lang');
    else url.searchParams.set('lang', select.value);
    history.replaceState(null, '', url);
  });
  apply(detect());

  // Point the button straight at the APK of the latest release (the releases page is the fallback).
  function useRelease(r) {
    release = r;
    document.getElementById('download').href = r.url;
    meta();
  }
  var cached = null;
  try { cached = JSON.parse(sessionStorage.getItem('release')); } catch (e) { }
  if (cached && cached.url) {
    useRelease(cached);
  } else if (window.fetch) {
    fetch('https://api.github.com/repos/' + REPO + '/releases/latest')
      .then(function (r) { return r.ok ? r.json() : Promise.reject(r.status); })
      .then(function (data) {
        var apk = (data.assets || []).filter(function (a) { return /\.apk$/i.test(a.name); })[0];
        if (!apk) return;
        var r = { url: apk.browser_download_url, size: apk.size, version: String(data.tag_name).replace(/^v/, '') };
        try { sessionStorage.setItem('release', JSON.stringify(r)); } catch (e) { }
        useRelease(r);
      })
      .catch(function () { });
  }

  // Stars like in the app: small white dots in the upper part of the sky.
  var canvas = document.getElementById('stars');
  var stars = [];
  for (var i = 0; i < 120; i++) {
    stars.push({ x: Math.random(), y: Math.pow(Math.random(), 1.6), r: 0.4 + Math.random() * 1.1, a: 0.12 + Math.random() * 0.5 });
  }
  function draw() {
    var dpr = window.devicePixelRatio || 1;
    var w = window.innerWidth, h = window.innerHeight;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    var c = canvas.getContext('2d');
    c.scale(dpr, dpr);
    stars.forEach(function (s) {
      c.globalAlpha = s.a * (1 - s.y * 0.6);
      c.beginPath();
      c.arc(s.x * w, s.y * h * 0.9, s.r, 0, Math.PI * 2);
      c.fillStyle = '#fff';
      c.fill();
    });
  }
  draw();
  window.addEventListener('resize', draw);
})();
