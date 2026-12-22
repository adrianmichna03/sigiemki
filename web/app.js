/* Ekrany Sigiemek. Dane daje „store” (store.js: Firebase, albo wersja próbna w przeglądarce):
   { me, list, log, commit(ops, wpis), out?(), demo?{switch(), reset()} }, a po każdej zmianie woła Sigiemki.update(). */
const Sigiemki = (() => {
const $ = s => document.querySelector(s), app = $('#app'), nav = $('#nav'), toastEl = $('#toast');
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const LS = (k, v) => { try { if (v === undefined) return JSON.parse(localStorage.getItem('sig-' + k)); localStorage.setItem('sig-' + k, JSON.stringify(v)); } catch (e) { return null; } };
const DN = ['pon', 'wt', 'śr', 'czw', 'pt', 'sob', 'nd'], DNF = ['poniedziałek', 'wtorek', 'środa', 'czwartek', 'piątek', 'sobota', 'niedziela'];
const MG = ['stycznia', 'lutego', 'marca', 'kwietnia', 'maja', 'czerwca', 'lipca', 'sierpnia', 'września', 'października', 'listopada', 'grudnia'], MM = ['styczeń', 'luty', 'marzec', 'kwiecień', 'maj', 'czerwiec', 'lipiec', 'sierpień', 'wrzesień', 'październik', 'listopad', 'grudzień'];
const WHO = { adi: 'Adi', san: 'Sandra', raz: 'Razem' }, KIND = { praca: 'Praca', studia: 'Studia', egzamin: 'Egzamin', zdrowie: 'Zdrowie', wyjscie: 'Wyjście', wyjazd: 'Wyjazd', urodziny: 'Urodziny', inne: 'Inne' };
const REM = [[-1, 'bez przypomnienia'], [15, '15 minut wcześniej'], [60, 'godzinę wcześniej'], [120, '2 godziny wcześniej'], [1440, 'dzień wcześniej'], [11520, 'tydzień i dzień wcześniej']];
const IC = {
  egzamin: '<path d="M6 3h9l4 4v14H6z"/><path d="M9 14l2.5 2.5L16 11.5"/>', wyjazd: '<rect x="4" y="8" width="16" height="12" rx="2.5"/><path d="M9 8V4h6v4M9 12v4M15 12v4"/>',
  praca: '<rect x="3" y="8" width="18" height="12" rx="2.5"/><path d="M9 8V5h6v3M3 13h18"/>', studia: '<path d="M2 9l10-5 10 5-10 5z"/><path d="M6 11.5V17c3.5 2.5 8.5 2.5 12 0v-5.5"/>',
  zdrowie: '<path d="M12 20S4 15 4 9.5A4.3 4.3 0 0 1 12 7a4.3 4.3 0 0 1 8 2.5C20 15 12 20 12 20z"/>', wyjscie: '<path d="M9 18V6l10-2v12"/><circle cx="6.5" cy="18" r="2.5"/><circle cx="16.5" cy="16" r="2.5"/>',
  urodziny: '<path d="M4 20v-7h16v7zM12 13V9M12 6.5V5"/><path d="M4 16.5c2.7 2 5.3-2 8 0s5.3-2 8 0"/>', inne: '<circle cx="6" cy="12" r="1.2"/><circle cx="12" cy="12" r="1.2"/><circle cx="18" cy="12" r="1.2"/>',
  l: '<path d="M15 5l-7 7 7 7"/>', r: '<path d="M9 5l7 7-7 7"/>', x: '<path d="M6 6l12 12M18 6L6 18"/>', plus: '<path d="M12 5v14M5 12h14"/>',
  hist: '<path d="M4 12a8 8 0 1 0 2.5-5.8L4 8.5"/><path d="M4 4v4.5h4.5M12 8v4.5l3 1.8"/>', ust: '<path d="M4 7h9M18 7h2M4 17h2M11 17h9"/><circle cx="15.5" cy="7" r="2.5"/><circle cx="8.5" cy="17" r="2.5"/>',
  nocka: '<path d="M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z"/>', 'dniówka': '<circle cx="12" cy="12" r="4.5"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"/>', 'popołudnie': '<path d="M3 18h18M6.5 18a5.5 5.5 0 0 1 11 0M12 6v3M4.5 10.5l2 1.5M19.5 10.5l-2 1.5"/>'
};
const svg = (n, s = 19, w = 2) => `<svg aria-hidden="true" width="${s}" height="${s}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round">${IC[n]}</svg>`;
const ik = (n, s) => `<span class="ik">${svg(n, s)}</span>`;

let store = null, today = L.iso(new Date()), R = { v: 'lista' }, F = null, far = 60, wkWho = LS('tydzien') || 'adi', hrView = 'k', hrSel = null, imp = { text: '', m: '' }, toastT;
const seen = LS('widziane') || Date.now();
const mot = matchMedia('(prefers-color-scheme: dark)');
const theme = () => { const t = LS('motyw') || 'auto', v = t !== 'auto' ? t : document.documentElement.dataset.theme || (mot.matches ? 'dark' : 'light'); document.documentElement.dataset.mot = v; const m = $('meta[name=theme-color]'); if (m) m.content = v === 'dark' ? '#161A38' : '#EEF1FA'; if (window.SigiemkiAndroid && SigiemkiAndroid.theme) SigiemkiAndroid.theme(v === 'dark'); };
theme(); mot.addEventListener('change', theme); new MutationObserver(theme).observe(document.documentElement, { attributeFilter: ['data-theme'] });

/* opisy */
const dl = d => +d.slice(8), ml = d => MG[+d.slice(5, 7) - 1];
const long = d => `${dl(d)} ${ml(d)}`, full = d => `${DN[L.dow(d)]} ${long(d)}`;
const t0 = t => L.hm(L.min(t));
const days = ev => { const z = L.last(ev); return z === ev.d ? long(ev.d) : ev.d.slice(0, 7) === z.slice(0, 7) ? `${dl(ev.d)}–${long(z)}` : `${long(ev.d)} – ${long(z)}`; };
const range = ev => ev.k === 'wyjazd' ? [days(ev), ev.h && 'wyjazd ' + t0(ev.h), ev.e && 'powrót ' + t0(ev.e)].filter(Boolean).join(', ') : !ev.h ? 'cały dzień' : ev.e ? `${t0(ev.h)}–${t0(ev.e)}` : t0(ev.h);
const title = ev => ev.k === 'praca' ? `${WHO[ev.w]}, ${ev.h ? L.shift(ev) : 'praca'}` : ev.k === 'egzamin' && !/egzamin|zalicz|kolokw/i.test(ev.t) ? 'Egzamin: ' + ev.t : ev.t;
const sub = ev => [ev.k === 'praca' ? '' : WHO[ev.w], range(ev), ev.p, ev.z && ev.z.length ? 'z: ' + ev.z.join(', ') : ''].filter(Boolean).join(', ');
const isNew = ev => ev.by && ev.by !== store.me && ev.at > seen;
const wins = ws => ws.map(([a, b]) => b === 1320 ? `od ${L.hm(a)}` : `${L.hm(a)}–${L.hm(b)}`).join(' i ');
const hoursTxt = n => n % 1 ? `${Math.floor(n) ? Math.floor(n) + ' h ' : ''}${Math.round(n % 1 * 60)} min` : n + ' ' + L.plural(n, 'godzina', 'godziny', 'godzin');

/* części */
const head = (small, big, right = '', left = '') => `<header>${left}<div>${small ? `<p class="dim">${small}</p>` : ''}<h1${left ? ' style="font-size:27px"' : ''}>${big}</h1></div>${right}</header>`;
const okr = (a, icon, label, x = '') => `<button class="ok" id="b-${a}${x ? '-' + icon : ''}" data-a="${a}" ${x} aria-label="${label}">${svg(icon, 21, 2.2)}</button>`;
const close = () => okr('wstecz', 'x', 'Zamknij');
const dt = (d, m) => `<span class="dt${d === today ? ' dzis' : ''}">${d === today ? 'dziś' : DN[L.dow(d)]}<span class="num">${dl(d)}</span>${m ? ml(d).slice(0, 3) : ''}</span>`;
const card = (ev, extra = '') => `<span class="ev ${ev.w}${ev.k === 'egzamin' ? ' egz' : ''}">${ik(ev.k)}<span><strong>${esc(title(ev))}${ev.a ? '<span class="wazne">ważne</span>' : ''}${isNew(ev) ? '<span class="nowe">nowe</span>' : ''}</strong><small>${esc(sub(ev))}${extra}</small></span></span>`;
const legend = '<div class="kto"><span class="adi"><i class="kw"></i>Adi</span><span class="san"><i class="kw"></i>Sandra</span><span class="raz"><i class="kw"></i>razem</span></div>';
const seg = (a, v, on, txt, cls = 'ink') => `<button class="seg ${cls}" id="${a}-${v}" data-a="${a}" data-v="${v}" aria-pressed="${on}">${txt}</button>`;
const upcoming = () => store.list.filter(e => L.last(e) >= today).sort(L.order);

/* ekrany */
const V = {
  lista() {
    const by = {}; for (const e of [...store.list].sort(L.order)) (by[e.d] = by[e.d] || []).push(e);
    const nowM = new Date().getHours() * 60 + new Date().getMinutes();
    const night = L.dayItems(store.list, today).filter(x => x.from !== undefined && x.b > nowM);
    const away = store.list.filter(e => e.d < today && L.last(e) >= today); // wyjazd, który już trwa
    const trip = (d, w) => store.list.find(e => e.k === 'wyjazd' && e.w === w && L.covers(e, d));
    const count = upcoming().filter(e => e.o && e.d > today).slice(0, 4);
    const weekend = sat => {
      const days = [sat, L.add(sat, 1)].filter(d => d >= today);
      let sum = 0, both = false;
      const rows = days.map(d => {
        const f = L.free(store.list, d), n = f.reduce((s, [a, b]) => s + b - a, 0) / 60; sum += n;
        const joint = trip(d, 'raz'); if (joint) both = true;
        const busy = ['san', 'adi'].map(w => { const t = trip(d, w); if (t) return `${WHO[w]}: wyjazd, ${t.t}`; const x = L.dayItems(store.list, d).filter(i => i.ev.w === w && i.a !== null && ['praca', 'studia'].includes(i.ev.k)); if (!x.length) return ''; const k = x.every(i => i.ev.k === 'praca') ? 'praca' : x.some(i => i.ev.k === 'praca') ? 'praca i zajęcia' : 'zajęcia'; return `${WHO[w]}: ${k} ${L.hm(x[0].a)}–${L.hm(Math.max(...x.map(i => i.b)))}`; }).filter(Boolean).join(', ');
        const rest = (by[d] || []).filter(e => !['praca', 'studia'].includes(e.k) || !e.h);
        const txt = joint ? 'Razem na wyjeździe' : n === 14 ? 'Cały dzień razem' : n ? 'Razem ' + wins(f) : 'Bez wspólnego czasu';
        return `<button class="dz" data-a="dzien" data-d="${d}">${dt(d)}<span class="evs"><span class="ev ${n || joint ? 'raz' : ''}" ${n || joint ? '' : 'style="background:var(--bg)"'}>${n || joint ? ik(joint ? 'wyjazd' : 'zdrowie') : ''}<span><strong>${txt}</strong><small>${esc((joint && joint.t) || busy || (n === 14 ? 'oboje macie wolne' : ''))}</small></span></span>${rest.map(e => card(e)).join('')}</span></button>`;
      }).join('');
      const near = L.diff(today, sat) < 7;
      return `<section class="wk"><h2>${near ? 'Wasz weekend' : `Weekend ${dl(sat)}–${long(L.add(sat, 1))}`}: ${both ? 'razem na wyjeździe' : sum ? hoursTxt(sum) + ' razem' : 'mijacie się'}</h2>${rows}</section>`;
    };
    let h = '';
    for (let i = 0; i <= far; i++) {
      const d = L.add(today, i), w = L.dow(d);
      if (w >= 5) { if (w === 5 || i === 0) { const sat = w === 5 ? d : L.add(d, -1); if (i < 7 || [sat, L.add(sat, 1)].some(x => by[x] || ['adi', 'san', 'raz'].some(w => trip(x, w)))) h += weekend(sat); } if (i !== 0) continue; if (!night.length && !away.length) continue; }
      const ev = w >= 5 ? [] : by[d] || [], n = i === 0 ? night : [], aw = i === 0 ? away : [];
      if (!ev.length && !n.length && i) continue;
      const body = aw.map(e => card(e, ', trwa')).join('') + n.map(x => card(x.ev, `, trwa do ${L.hm(x.b)}`)).join('') + ev.map(e => card(e)).join('') || '<span class="ev pusto">nic w planach</span>';
      const row = `<button class="dz" data-a="dzien" data-d="${d}">${dt(d, d.slice(0, 7) !== today.slice(0, 7))}<span class="evs">${body}</span></button>`;
      h = w >= 5 ? row + h : h + row;
    }
    return head(DNF[L.dow(today)], long(today), okr('historia', 'hist', 'Historia zmian') + okr('ustawienia', 'ust', 'Ustawienia'))
      + (count.length ? `<button class="licz" data-a="odliczanie" aria-label="Odliczanie, wybierz wydarzenia">${count.map(e => { const n = L.diff(today, e.d); return `<span class="${e.w}"><b>${n} ${L.plural(n, 'dzień', 'dni', 'dni')}</b>${esc(title(e))}</span>`; }).join('')}</button>` : '')
      + `<main class="stos">${store.apk ? '<a class="wiel" style="display:grid;place-items:center;text-decoration:none" href="https://github.com/adrianmichna03/sigiemki/releases/latest/download/sigiemki.apk">Pobierz nową wersję aplikacji</a>' : ''}${h}<button class="lnk" data-a="dalej">Pokaż dalsze tygodnie</button></main>`;
  },
  tydzien() {
    const mon = R.d, sun = L.add(mon, 6), days = [...Array(7)].map((_, i) => L.add(mon, i));
    const line = e => `<li class="${e.w}">${ik(e.k, 15)}<span>${esc(e.k === 'praca' ? (e.h && L.shift(e) === 'nocka' ? `nocka od ${t0(e.h)}` : `praca ${range(e)}`) : e.k === 'wyjazd' ? 'wyjazd: ' + e.t : title(e) + (e.h ? ' ' + t0(e.h) : ''))}</span></li>`;
    const row = d => {
      const we = L.dow(d) > 4, ev = store.list.filter(e => L.covers(e, d) && !(we && e.k === 'studia' && e.w !== 'raz' && e.w !== wkWho)).sort(L.order), f = we ? L.free(store.list, d) : [];
      return `<button class="td" data-a="dzien" data-d="${d}">${dt(d)}<ul>${ev.map(line).join('') + (f.length ? `<li class="raz">${ik('zdrowie', 15)}<span>wolne razem ${f[0][0] === 480 && f[0][1] === 1320 ? 'cały dzień' : wins(f)}</span></li>` : '') || '<li class="dim">nic w planach</li>'}</ul></button>`;
    };
    const t = mon.slice(0, 7) === sun.slice(0, 7) ? `${dl(mon)}–${long(sun)}` : `${dl(mon)} ${ml(mon).slice(0, 3)} – ${dl(sun)} ${ml(sun).slice(0, 3)}`;
    return head(days.includes(today) ? 'ten tydzień' : mon.slice(0, 4), t, okr('krok', 'l', 'Poprzedni tydzień', 'data-n="-1"') + okr('krok', 'r', 'Następny tydzień', 'data-n="1"'))
      + `<main class="stos" style="gap:8px">${legend}${days.slice(0, 5).map(row).join('')}<div class="wybor" style="padding:4px 0 0 4px"><h2>Weekend, studia</h2>${seg('kto-tydz', 'adi', wkWho === 'adi', 'Adi', 'adi')}${seg('kto-tydz', 'san', wkWho === 'san', 'Sandra', 'san')}</div>${days.slice(5).map(row).join('')}${days.includes(today) ? '' : '<button class="lnk" data-a="tydzien">Wróć do tego tygodnia</button>'}</main>`;
  },
  miesiac() {
    const m = R.m, first = m + '-01', start = L.monday(first), n = L.diff(start, L.add(L.month(m, 1) + '-01', -1)) >= 35 ? 42 : L.diff(start, L.month(m, 1) + '-01') <= 28 ? 28 : 35;
    const by = {}, ex = {}; for (const e of store.list) { for (let d = e.d, i = 0; d <= L.last(e) && i < 120; d = L.add(d, 1), i++) (by[d] = by[d] || new Set()).add(e.w); if (e.k === 'egzamin') ex[e.d] = e.w; }
    const cells = [...Array(n)].map((_, i) => { const d = L.add(start, i), inn = d.startsWith(m), s = by[d]; return `<button class="kom${inn ? '' : ' poza'}${ex[d] ? ' egzd ' + ex[d] : ''}" data-a="dzien" data-d="${d}" aria-label="${long(d)}${ex[d] ? ', egzamin' : ''}, plan dnia"><em class="${d === today ? 'dzis' : ''}">${dl(d)}</em><i>${s ? ['adi', 'san', 'raz'].filter(w => s.has(w)).map(w => `<u class="${w}"></u>`).join('') : ''}</i></button>`; }).join('');
    const main = store.list.filter(e => e.d.slice(0, 7) <= m && L.last(e).slice(0, 7) >= m && !['praca', 'studia'].includes(e.k)).sort(L.order);
    return head(m.slice(0, 4), MM[+m.slice(5) - 1], okr('krok', 'l', 'Poprzedni miesiąc', 'data-n="-1"') + okr('krok', 'r', 'Następny miesiąc', 'data-n="1"'))
      + `<main><div class="g7 hd">${DN.map(x => `<span>${x}</span>`).join('')}</div><div class="g7">${cells}</div>${m === today.slice(0, 7) ? '' : '<button class="lnk" data-a="miesiac" style="width:100%">Wróć do bieżącego miesiąca</button>'}<h2 style="margin:18px 4px 10px">Poza pracą i zajęciami</h2><div class="stos" style="gap:10px">${main.map(e => `<button class="dz" data-a="dzien" data-d="${e.d}">${dt(e.d)}<span class="evs">${card(e)}</span></button>`).join('') || '<p class="dim" style="padding:0 4px">Nic dodatkowego w tym miesiącu.</p>'}</div></main>`;
  },
  dzien() {
    const d = R.d, all = L.dayItems(store.list, d), timed = all.filter(x => x.a !== null), whole = all.filter(x => x.a === null), f = L.free(store.list, d) || [], P = 52;
    const hit = (x, y) => x.a < y.b && y.a < x.b;
    const three = timed.some(x => x.ev.w === 'raz' && timed.some(y => y.ev.w !== 'raz' && hit(x, y)));
    const cols = three ? ['adi', 'raz', 'san'] : ['adi', 'san'], W = 100 / cols.length;
    const lanes = w => { // nakładające się wydarzenia jednej osoby obok siebie
      const xs = timed.filter(x => x.ev.w === w), out = []; let grp = [], end = -1;
      const flush = () => { const n = Math.max(0, ...grp.map(x => x.l + 1)); grp.forEach(x => out.push({ ...x, n })); grp = []; };
      for (const x of xs) { if (x.a >= end) flush(); let l = 0; while (grp.some(y => y.l === l && hit(x, y))) l++; grp.push({ ...x, l }); end = Math.max(end, x.b); }
      flush(); return out;
    };
    const box = (a, b, left, width) => `top:${a / 60 * P + 1}px;height:${Math.max((Math.min(b, 1440) - a) / 60 * P - 2, 24)}px;left:calc(${left}% + 1px);width:calc(${width}% - 3px)`;
    const blocks = ['adi', 'san', 'raz'].flatMap(w => lanes(w).map(x => {
      const i = cols.indexOf(w), wide = i < 0 ? 100 : W, l = i < 0 ? 0 : i * W, e = x.ev, small = x.b - x.a < 60;
      const time = x.from !== undefined ? `do ${L.hm(x.b)}` : range(e);
      return `<button class="bl ${w}${small ? ' m' : ''}" data-a="edytuj" data-id="${esc(e.id)}" style="${box(x.a, x.b, l + x.l * wide / x.n, wide / x.n)}"><b>${esc(e.k === 'praca' ? (e.h ? L.shift(e) : 'praca') : title(e))}</b> ${esc(small ? t0(e.h) : [time, e.p, e.z && e.z.length ? 'z: ' + e.z.join(', ') : ''].filter(Boolean).join(', '))}</button>`;
    })).join('');
    const now = new Date(), nm = now.getHours() * 60 + now.getMinutes();
    return '<div class="gora">' + head(d === today ? 'dziś, ' + DNF[L.dow(d)] : DNF[L.dow(d)], long(d), okr('krok', 'l', 'Poprzedni dzień', 'data-n="-1"') + okr('krok', 'r', 'Następny dzień', 'data-n="1"'), close()) + (whole.length ? `<div class="caly">${whole.map(x => `<button class="${x.ev.w}${x.ev.k === 'egzamin' ? ' egz' : ''}" data-a="edytuj" data-id="${esc(x.ev.id)}">${svg(x.ev.k, 17)}<span>${esc(x.ev.k === 'wyjazd' ? `Wyjazd: ${x.ev.t}, ${days(x.ev)}` : title(x.ev))}</span></button>`).join('')}</div>` : '') + `<div class="kol">${cols.map(w => `<span class="${w}"><i class="kw"></i>${WHO[w].replace('Razem', 'razem')}</span>`).join('')}</div></div>`
      + `<main>`
      + `<div class="os${three ? ' waskie' : ''}" id="os" data-cols="${cols}" style="height:${24 * P}px">${[...Array(25)].map((_, h) => `<hr style="top:${h * P}px"><span class="g" style="top:${h * P}px">${h}:00</span>`).join('')}`
      + f.map(([a, b]) => `<div class="bl wolne" style="${box(a, b, 0, 100)}"><b>Wolne razem</b>${L.hm(a)}–${L.hm(b)}</div>`).join('') + blocks + (d === today ? `<div class="teraz" style="top:${nm / 60 * P}px"></div>` : '')
      + '</div><p class="dim" style="padding:14px 4px 0">Dotknij pustej godziny, żeby dodać wydarzenie, albo wydarzenia, żeby je zmienić.</p></main>';
  },
  formularz() {
    const f = F, w = f.k === 'praca';
    const mates = [...new Set([...f.z, ...store.list.flatMap(e => e.z || []).reduce((m, z) => m.set(z, (m.get(z) || 0) + 1), new Map()).entries()].map(x => Array.isArray(x) ? x[0] : x))].slice(0, 12);
    return head('', f.id ? 'Zmień wydarzenie' : 'Nowe wydarzenie', close(), ' ')
      + `<form id="form" class="stos" novalidate><div class="s4">${Object.keys(KIND).map(k => seg('rodzaj', k, f.k === k, svg(k, 18) + KIND[k])).join('')}</div>
<div class="s3">${['adi', 'san', 'raz'].map(k => seg('osoba', k, f.w === k, WHO[k], k)).join('')}</div>
${w ? '' : `<label class="pole">${f.k === 'wyjazd' ? 'Dokąd' : f.k === 'egzamin' ? 'Przedmiot' : 'Co'}<input id="f-t" name="t" maxlength="80" autocomplete="off" placeholder="${f.k === 'urodziny' ? 'Np. urodziny mamy' : f.k === 'wyjazd' ? 'Np. Zakopane' : f.k === 'egzamin' ? 'Np. matematyka' : 'Np. kino, dentysta'}" value="${esc(f.t)}"></label>`}
${f.k === 'wyjazd' ? `<div class="s2"><label class="pole">Od dnia<input id="f-d" name="d" type="date" value="${esc(f.d)}"></label><label class="pole">Do dnia<input id="f-dk" name="dk" type="date" min="${esc(f.d)}" value="${esc(f.dk || f.d)}"></label><label class="pole">Wyjazd o<input id="f-h" name="h" type="time" value="${esc(f.h)}"></label><label class="pole">Powrót o<input id="f-e" name="e" type="time" value="${esc(f.e)}"></label></div>` : `<div class="czas"><label class="pole">Dzień<input id="f-d" name="d" type="date" value="${esc(f.d)}"></label><label class="pole">Od<input id="f-h" name="h" type="time" value="${esc(f.h)}"></label><label class="pole">Do<input id="f-e" name="e" type="time" value="${esc(f.e)}"></label></div>`}
${w ? `<div class="s3">${[['08:00', '20:00', 'dzień 8–20'], ['20:00', '08:00', 'noc 20–8'], ['14:00', '20:00', 'popoł. 14–20']].map(([a, b, n]) => seg('zmiana', a + '-' + b, f.h === a && f.e === b, n)).join('')}</div>
<div class="pole">Z kim na zmianie<div class="osoby" style="margin-top:6px">${mates.map((m, i) => `<button type="button" class="seg san" id="kim-${i}" data-a="kim" data-v="${esc(m)}" aria-pressed="${f.z.includes(m)}">${esc(m)}</button>`).join('')}<input id="f-kim" name="kim" aria-label="Dopisz osobę" placeholder="Dopisz osobę" maxlength="40" autocomplete="off"><button type="button" class="seg" data-a="kim-dodaj" id="kim-dodaj">Dodaj</button></div></div>` : `<label class="pole">Miejsce<input id="f-p" name="p" maxlength="80" autocomplete="off" placeholder="Opcjonalnie" value="${esc(f.p)}"></label>`}
<label class="pole">Notatka<input id="f-n" name="n" maxlength="300" autocomplete="off" placeholder="Opcjonalnie" value="${esc(f.n)}"></label>
<label class="pole">Przypomnienie u Adiego<select id="f-r" name="r">${REM.map(([v, t]) => `<option value="${v}"${+f.r === v ? ' selected' : ''}>${t}</option>`).join('')}</select></label>
<button type="button" class="wr" style="padding:0" role="switch" id="f-a" data-a="wazne-form" aria-checked="${!!f.a}"><span><b>Ważne</b><span class="dim">telefon Adiego zadzwoni jak budzik</span></span><span class="sw"></span></button>
<button type="button" class="wr" style="padding:0" role="switch" id="f-o" data-a="odlicz-form" aria-checked="${!!f.o}"><span><b>Odliczaj dni</b><span class="dim">pokaż na liście u góry</span></span><span class="sw"></span></button>
<p class="blad" id="blad" role="alert" hidden></p>
<button class="wiel" id="zapisz">Zapisz</button>${f.id ? '<button type="button" class="usun" data-a="usun">Usuń wydarzenie</button>' : ''}</form>`;
  },
  odliczanie() {
    const xs = upcoming().filter(e => e.d > today), a = xs.filter(e => e.o || !['praca', 'studia'].includes(e.k)), b = xs.filter(e => !a.includes(e)).slice(0, 40);
    const row = e => { const n = L.diff(today, e.d); return `<button class="wr" role="switch" id="o-${esc(e.id)}" aria-checked="${!!e.o}" data-a="odlicz" data-id="${esc(e.id)}"><span class="dni ${e.w}"><span class="num">${n}</span>${L.plural(n, 'dzień', 'dni', 'dni')}</span><span class="sr"><b>${esc(title(e))}</b><span class="dim">${full(e.d)}${e.h ? ', ' + t0(e.h) : ''}</span></span><span class="sw"></span></button>`; };
    return head('', 'Odliczanie', close(), ' ') + `<main class="stos"><p class="dim" style="padding:0 4px">Włącz to, co chcesz widzieć na liście u góry. Zmiana działa u Was obojga.</p>${a.length ? `<div class="box">${a.map(row).join('')}</div>` : ''}${b.length ? `<h2 style="padding:4px 4px 0">Praca i studia</h2><div class="box">${b.map(row).join('')}</div>` : ''}<button class="lnk" data-a="dodaj">Dodaj nowe wydarzenie</button></main>`;
  },
  historia() {
    const groups = {}; for (const x of [...store.log].sort((a, b) => b.at - a.at).slice(0, 100)) (groups[L.iso(new Date(x.at))] = groups[L.iso(new Date(x.at))] || []).push(x);
    const has = id => store.list.some(e => e.id === id);
    const row = x => {
      const back = x.a === 'imp' && !x.n.length; // cofnięte wgranie
      const san = x.by === 'san', ev = x.ev || x.old, verb = back ? (san ? 'cofnęła wgranie' : 'cofnął wgranie') : { add: 'dodał', edit: 'zmienił', del: san ? 'usunę' : 'usunął', imp: 'wgrał' }[x.a] + (san ? (x.a === 'del' ? 'ła' : 'a') : '');
      const clock = new Date(x.at).toLocaleTimeString('pl-PL', { hour: 'numeric', minute: '2-digit' });
      const what = x.a === 'imp' ? (x.m ? `grafik na ${MM[+x.m.slice(5) - 1]}` : 'wydarzenia') : ev.k === 'praca' ? `${L.shift(ev)}${ev.w === 'san' ? ' Sandry' : ''}` : ev.t;
      const det = x.a === 'imp' ? ((n, w) => `${n} ${L.plural(n, ...w)}`)((back ? x.o : x.n).length, x.m ? ['zmiana', 'zmiany', 'zmian'] : ['wydarzenie', 'wydarzenia', 'wydarzeń']) : x.a === 'edit' ? diffTxt(x.old, x.ev) : `${full(ev.d)}, ${range(ev)}`;
      const can = x.a === 'add' ? has(ev.id) : x.a === 'del' ? !has(ev.id) : x.a === 'edit' ? store.list.some(e => e.id === ev.id && e.ch === x.ev.ch) : back ? x.o.length && x.o.every(e => e.d && !has(e.id)) : x.n.some(e => has(e.id));
      return `<div class="wr ${x.by}"><span class="ik num" aria-hidden="true" style="flex:none">${WHO[x.by][0]}</span><span class="sr"><b>${WHO[x.by]} ${verb}: ${esc(what)}</b><span class="dim">${esc(det)}, o ${clock}</span></span>${can ? `<button class="maly" data-a="cofnij" data-id="${esc(x.id)}">${x.a === 'del' || back ? 'Przywróć' : 'Cofnij'}</button>` : ''}</div>`;
    };
    return head('', 'Historia zmian', close(), ' ') + `<main class="stos">${Object.entries(groups).map(([d, xs]) => `<section><h2 style="padding:0 4px 8px;font-size:19px">${d === today ? 'Dziś' : full(d)}</h2><div class="box">${xs.map(row).join('')}</div></section>`).join('') || '<p class="dim" style="padding:0 4px">Tu zobaczysz, kto, co i kiedy zmienił. Na razie nie ma żadnych zmian.</p>'}</main>`;
  },
  ustawienia() {
    const row = (a, t, u) => `<button class="wr" data-a="${a}" id="u-${a}"><span><b>${t}</b><span class="dim">${u}</span></span>${svg('r', 18, 2.2)}</button>`, t = LS('motyw') || 'auto';
    return head('', 'Ustawienia', close(), ' ') + `<main class="stos"><div class="box">${row('godziny', 'Godziny Sandry', 'suma i lista zmian w miesiącu') + row('historia', 'Historia zmian', 'kto, co i kiedy zmienił') + row('odliczanie', 'Odliczanie', 'wybór wydarzeń') + row('import', 'Importuj miesiąc', 'grafik z podglądem przed zapisem')}</div>
<section><h2 style="padding:0 4px 8px;font-size:19px">Motyw</h2><div class="s3">${seg('motyw', 'auto', t === 'auto', 'Jak telefon')}${seg('motyw', 'light', t === 'light', 'Dzień')}${seg('motyw', 'dark', t === 'dark', 'Nocka')}</div></section>
<section class="box"><div class="wr"><span><b>Jesteś jako ${WHO[store.me]}</b><span class="dim">${store.demo ? 'Wersja próbna: zapis tylko w tej przeglądarce' : 'Zmiany widzicie oboje od razu'}</span></span><button class="maly" data-a="${store.demo ? 'osoba-test' : 'wyloguj'}" id="konto">${store.demo ? 'Zmień na ' + (store.me === 'adi' ? 'Sandrę' : 'Adiego') : 'Wyloguj'}</button></div>${store.demo ? '<div class="wr"><span><b>Zacznij test od nowa</b><span class="dim">przywraca pierwotne wydarzenia</span></span><button class="maly" data-a="reset-test" id="reset">Przywróć</button></div>' : ''}</section></main>`;
  },
  godziny() {
    const m = R.m, w = L.work(store.list, m, new Date()), start = L.monday(m + '-01'), n = Math.ceil(L.diff(start, L.month(m, 1) + '-01') / 7) * 7;
    const row = x => `<span class="ik">${svg(x.type, 20)}</span><span><b>${DNF[L.dow(x.ev.d)]}, ${long(x.ev.d)}</b><small>${esc(`${x.type} ${range(x.ev)}${x.ev.z.length ? ', z: ' + x.ev.z.join(', ') : ''}`)}</small></span><span class="num">${String(x.h).replace('.', ',')} h</span>`;
    const li = xs => `<div class="box">${xs.map(x => `<button class="zm" data-a="edytuj" data-id="${esc(x.ev.id)}">${row(x)}</button>`).join('')}</div>`;
    const H = v => String(Math.round(v * 10) / 10).replace('.', ',') + ' h';
    if (!hrSel || !hrSel.startsWith(m)) hrSel = ((w.list.find(x => !x.done) || w.list[0] || { ev: { d: null } }).ev.d);
    const sel = w.list.filter(x => x.ev.d === hrSel);
    const cells = [...Array(n)].map((_, i) => { const d = L.add(start, i); if (!d.startsWith(m)) return '<span></span>'; const x = w.list.filter(z => z.ev.d === d), h = x.reduce((s, z) => s + z.h, 0); return `<button class="gk${x.length ? (x.every(z => z.done) ? ' po' : ' jest') : ''}" id="g-${d}" data-a="godz-dzien" data-d="${d}" aria-pressed="${d === hrSel}" aria-label="${long(d)}${h ? ', ' + H(h) : ''}">${dl(d)}${h ? `<small>${H(h)}</small>` : ''}</button>`; }).join('');
    const by = [['nocka', 'nocka', 'nocki', 'nocek'], ['dniówka', 'dniówka', 'dniówki', 'dniówek'], ['popołudnie', 'popołudnie', 'popołudnia', 'popołudni']].map(([t, ...f]) => ({ ...w.by(t), f })).filter(x => x.n).map(x => `<span><b>${x.n}</b> ${L.plural(x.n, ...x.f)}, ${H(x.h)}</span>`).join('');
    const cal = `<div><div class="pas" aria-hidden="true"><i style="width:${w.total ? w.done / w.total * 100 : 0}%"></i></div><div class="par" style="margin-top:6px"><b>${H(w.done)} za nią</b><span class="dim">${H(w.left)} przed nią</span></div></div>
<section class="box" style="border-radius:26px;padding:12px"><div class="g7 hd" style="margin-bottom:4px">${DN.map(x => `<span>${x}</span>`).join('')}</div><div class="g7">${cells}</div></section>
${sel.length ? li(sel) : hrSel ? `<p class="dim" style="padding:0 4px">${full(hrSel)}: bez pracy.</p>` : ''}${by ? `<div class="par dim" style="padding:0 4px">${by}</div>` : ''}`;
    const grp = (t, xs, s) => xs.length ? `<section><div class="par" style="padding:0 4px 7px;align-items:baseline"><h2 style="font-size:19px">${t}</h2><b class="dim">${H(s)}</b></div>${li(xs)}</section>` : '';
    return head('', 'Godziny Sandry', close(), ' ') + `<main class="stos"><div class="suma">${okr('krok', 'l', 'Poprzedni miesiąc', 'data-n="-1"')}<div><p class="num">${H(w.total)}</p><p class="dim" style="margin-top:4px">${MM[+m.slice(5) - 1]} ${m.slice(0, 4)}</p></div>${okr('krok', 'r', 'Następny miesiąc', 'data-n="1"')}</div>
<div class="s2">${seg('godz-widok', 'k', hrView === 'k', 'Kalendarz')}${seg('godz-widok', 'l', hrView === 'l', 'Lista')}</div>${!w.list.length ? '<p class="dim" style="padding:0 4px">W tym miesiącu nie ma jeszcze wpisanych zmian.</p>' : hrView === 'k' ? cal : grp('Przed nią', w.list.filter(x => !x.done), w.left) + grp('Już przepracowane', w.list.filter(x => x.done).reverse(), w.done)}</main>`;
  },
  import() {
    const r = L.parseShifts(imp.text, imp.m), old = store.list.filter(e => e.w === 'san' && e.k === 'praca' && e.d.startsWith(imp.m)), h = r.ok.reduce((s, x) => s + L.hours(x), 0);
    return head('', 'Importuj miesiąc', close(), ' ') + `<form id="form-imp" class="stos"><label class="pole">Miesiąc<input type="month" id="i-m" name="m" value="${imp.m}"></label>
<label class="pole">Zmiany Sandry, każda w nowym wierszu<textarea id="i-t" name="text" rows="8" placeholder="2 20-8 Jan K.&#10;5 8-20 Anna P., Ewa W.">${esc(imp.text)}</textarea></label><p class="dim" style="padding:0 4px">Dzień, godziny, z kim. Możesz też wysłać PDF do Claude, a on przygotuje ten tekst.</p>
<div id="podglad" class="stos">${impPreview(r, old, h)}</div></form>`;
  }
};
const impPreview = (r, old, h) => `${r.bad.length ? `<p class="blad" role="alert">Nie rozumiem ${r.bad.length === 1 ? 'wiersza' : 'wierszy'} ${r.bad.join(', ')}. Wzór: 2 20-8 Jan K.</p>` : ''}${r.ok.length ? `<section class="box">${r.ok.map(x => `<div class="zm"><span class="ik">${svg(L.shift(x), 20)}</span><span><b>${full(x.d)}</b><small>${range(x)}${x.z.length ? ', z: ' + esc(x.z.join(', ')) : ''}</small></span><span class="num">${String(L.hours(x)).replace('.', ',')} h</span></div>`).join('')}</section><p style="padding:0 4px">${r.ok.length} ${L.plural(r.ok.length, 'zmiana', 'zmiany', 'zmian')}, ${hoursTxt(h)}. ${old.length ? `Zastąpi ${old.length} ${L.plural(old.length, 'zmianę', 'zmiany', 'zmian')} Sandry z tego miesiąca. Reszta kalendarza się nie zmieni.` : 'W tym miesiącu nie ma jeszcze zmian.'}</p><button class="wiel" id="i-ok"${r.bad.length ? ' disabled style="opacity:.5"' : ''}>Zapisz grafik</button>` : ''}`;
const parseEvents = text => {
  try {
    const x = JSON.parse(text); if (!Array.isArray(x)) return null;
    const ok = x.filter(e => e && /^\d{4}-\d{2}-\d{2}$/.test(e.d) && typeof e.t === 'string' && WHO[e.w] && KIND[e.k]);
    return ok.length === x.length && ok.length && ok.length <= 400 ? ok.map(e => ({ id: String(e.id || uid()), d: e.d, dk: e.dk || '', h: e.h || '', e: e.e || '', t: e.t.slice(0, 80), w: e.w, k: e.k, z: Array.isArray(e.z) ? e.z.map(String) : [], p: String(e.p || ''), n: String(e.n || ''), o: !!e.o, a: !!e.a, r: Number.isFinite(e.r) ? e.r : 60 })) : null;
  } catch (e) { return null; }
};
const jsonPreview = xs => xs ? `<p style="padding:0 4px">${xs.length} ${L.plural(xs.length, 'wydarzenie', 'wydarzenia', 'wydarzeń')}, od ${long([...xs].sort(L.order)[0].d)} do ${long([...xs].sort(L.order).pop().d)}. Dopiszemy je do kalendarza, nic nie zostanie usunięte.</p><button class="wiel" id="i-ok">Zapisz wydarzenia</button>` : '<p class="blad" role="alert">Nie udało się odczytać tych danych.</p>';
const diffTxt = (a, b) => {
  const out = [];
  if (a.d !== b.d || L.last(a) !== L.last(b)) out.push(`${days(a)} na ${days(b)}`);
  if (a.h !== b.h || a.e !== b.e) out.push(`${range(a)} na ${range(b)}`);
  if (a.t !== b.t) out.push(`nazwa: ${a.t} na ${b.t}`);
  if (a.w !== b.w) out.push(`${WHO[a.w]} na ${WHO[b.w]}`);
  if ((a.z || []).join() !== (b.z || []).join()) out.push('z kim: ' + ((b.z || []).join(', ') || 'nikt'));
  if (!!a.o !== !!b.o) out.push(b.o ? 'włączone odliczanie' : 'wyłączone odliczanie');
  if (!!a.a !== !!b.a) out.push(b.a ? 'oznaczone jako ważne' : 'już nie ważne');
  if (!out.length) out.push('szczegóły');
  return `${full(b.d)}: ${out.join('; ')}`;
};

/* rysowanie i przechodzenie między ekranami */
const MAIN = ['lista', 'tydzien', 'miesiac'];
const render = () => {
  if (!store) return;
  const focus = document.activeElement && document.activeElement.id;
  app.innerHTML = V[R.v]();
  const showNav = !['formularz', 'import'].includes(R.v);
  nav.hidden = !showNav;
  const at = MAIN.includes(R.v) ? R.v : '';
  nav.innerHTML = [['lista', 'Lista'], ['tydzien', 'Tydzień'], ['miesiac', 'Miesiąc']].map(([v, t]) => `<button class="z" data-a="${v}"${at === v ? ' aria-current="page"' : ''}>${t}</button>`).join('') + `<button class="plus" data-a="dodaj" aria-label="Dodaj wydarzenie">${svg('plus', 26, 2.6)}</button>`;
  if (focus) { const el = document.getElementById(focus); if (el && el !== document.activeElement) el.focus({ preventScroll: true }); }
};
const place = () => {
  if (R.v !== 'dzien') return scrollTo(0, R.y || 0);
  const x = L.dayItems(store.list, R.d).filter(i => i.a !== null && i.from === undefined), a = x.length ? Math.min(...x.map(i => i.a)) : 480, os = $('#os');
  const from = R.d === today && !x.length ? new Date().getHours() * 60 : a;
  scrollTo(0, os.getBoundingClientRect().top + scrollY + Math.max(0, Math.min(from, 960) / 60 - 0.5) * 52 - $('.gora').offsetHeight);
};
const stack = []; // poprzednie ekrany; historia przeglądarki tylko pokazuje, ile ich jest
const remember = (f, n) => { try { history[f]({ n }, ''); return true; } catch (e) { return false; } };
const go = (r, replace) => {
  if (!replace) { R.y = scrollY; stack.push(R); remember('pushState', stack.length); }
  toastEl.hidden = true; R = r; render(); place();
};
const pop = n => { if (n >= stack.length) return; R = stack[n]; stack.length = n; if (R.v === 'formularz' && !F) R = { v: 'lista' }; render(); place(); };
const back = () => {
  if (!stack.length) { R = { v: 'lista' }; render(); return place(); }
  const n = stack.length - 1;
  try { if (history.state && history.state.n === stack.length) { history.back(); return setTimeout(() => pop(n), 250); } } catch (e) { }
  pop(n);
};
addEventListener('popstate', e => { if (store) pop(e.state && e.state.n || 0); });

const toast = (txt, undo) => { clearTimeout(toastT); toastEl.innerHTML = `<span>${esc(txt)}</span>${undo ? '<button>Cofnij</button>' : ''}`; toastEl.hidden = false; if (undo) toastEl.querySelector('button').onclick = () => { toastEl.hidden = true; undo(); }; toastT = setTimeout(() => { toastEl.hidden = true; }, 7000); };
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 8);
const commit = async (ops, log) => { try { await store.commit(ops, { id: uid(), at: Date.now(), by: store.me, ...log }); return true; } catch (e) { console.error(e); toast('Nie udało się zapisać. Sprawdź internet i spróbuj ponownie.'); return false; } };
const set = ev => ({ op: 'set', ev }), del = id => ({ op: 'del', id });
const clean = f => ({ id: f.id, d: f.d, dk: f.k === 'wyjazd' ? f.dk || f.d : '', h: f.h, e: f.h || f.k === 'wyjazd' ? f.e : '', t: f.k === 'praca' ? 'Praca' : f.t.trim().slice(0, 80), w: f.w, k: f.k, z: f.k === 'praca' ? f.z : [], p: f.k === 'praca' ? '' : f.p.trim(), n: f.n.trim(), o: !!f.o, a: !!f.a && +f.r >= 0, r: +f.r, by: f.by || store.me, at: f.at || Date.now(), ch: Date.now() });
const remove = async ev => { if (await commit([del(ev.id)], { a: 'del', ev: null, old: ev })) toast('Usunięto: ' + title(ev), () => commit([set({ ...ev, ch: Date.now() })], { a: 'add', ev, old: null })); };
const undo = async x => {
  const t = Date.now();
  if (x.a === 'add') return commit([del(x.ev.id)], { a: 'del', ev: null, old: x.ev });
  if (x.a === 'del') return commit([set({ ...x.old, ch: t })], { a: 'add', ev: { ...x.old, ch: t }, old: null });
  if (x.a === 'edit') return commit([set({ ...x.old, ch: t })], { a: 'edit', ev: { ...x.old, ch: t }, old: x.ev });
  const now = store.list.filter(e => x.n.some(i => i.id === e.id)); // pełna treść, żeby cofnięcie też dało się cofnąć
  return commit([...now.map(e => del(e.id)), ...x.o.map(set)], { a: 'imp', m: x.m, n: x.o, o: now });
};
const blank = (d, h = '', w) => { const e = h ? L.pad((+h.slice(0, 2) + 1) % 24) + h.slice(2) : ''; return { id: '', d, h, e, t: '', w: w || store.me, k: 'inne', z: [], p: '', n: '', o: false, r: 60 }; };
const openForm = f => { F = { ...f, z: [...(f.z || [])], p: f.p || '', n: f.n || '', r: f.r ?? 60 }; go({ v: 'formularz' }); };
const step = n => { const r = R.v === 'tydzien' ? { v: R.v, d: L.add(R.d, 7 * n) } : R.v === 'dzien' ? { v: R.v, d: L.add(R.d, n) } : { v: R.v, m: L.month(R.m, n) }; const y = scrollY; go(r, true); if (r.v !== 'dzien') scrollTo(0, y); };

const A = {
  lista: () => go({ v: 'lista' }), tydzien: () => go({ v: 'tydzien', d: L.monday(today) }), miesiac: () => go({ v: 'miesiac', m: today.slice(0, 7) }),
  historia: () => go({ v: 'historia' }), ustawienia: () => go({ v: 'ustawienia' }), odliczanie: () => go({ v: 'odliczanie' }), godziny: () => go({ v: 'godziny', m: today.slice(0, 7) }),
  import: () => { imp = { text: '', m: L.month(today.slice(0, 7), 1) }; go({ v: 'import' }); },
  dzien: b => go({ v: 'dzien', d: b.dataset.d }), wstecz: back, krok: b => step(+b.dataset.n), dalej: () => { far += 60; render(); },
  dodaj: () => openForm(blank(R.v === 'dzien' ? R.d : R.v === 'godziny' && hrSel ? hrSel : today)),
  edytuj: b => { const e = store.list.find(x => x.id === b.dataset.id); if (e) openForm(e); },
  'kto-tydz': b => { wkWho = b.dataset.v; LS('tydzien', wkWho); render(); }, 'godz-widok': b => { hrView = b.dataset.v; render(); }, 'godz-dzien': b => { hrSel = b.dataset.d; render(); },
  rodzaj: b => { F.k = b.dataset.v; if (F.k === 'praca' && !F.id && !F.touched) { F.w = 'san'; F.h = '20:00'; F.e = '08:00'; } if (F.k === 'egzamin' && !F.id) { F.o = true; F.r = 11520; if (F.w === 'raz') F.w = store.me; } if (F.k === 'wyjazd' && !F.id && !F.touched) { F.h = ''; F.e = ''; } if (F.k === 'urodziny' && !F.id) { F.h = ''; F.e = ''; } render(); },
  osoba: b => { F.w = b.dataset.v; render(); }, zmiana: b => { [F.h, F.e] = b.dataset.v.split('-'); render(); },
  kim: b => { const v = b.dataset.v; F.z = F.z.includes(v) ? F.z.filter(x => x !== v) : [...F.z, v]; render(); },
  'kim-dodaj': () => { const v = $('#f-kim').value.trim(); if (v && !F.z.includes(v)) F.z = [...F.z, v]; render(); },
  'wazne-form': () => { F.a = !F.a; if (F.a && +F.r < 0) F.r = 60; render(); },
  'odlicz-form': () => { F.o = !F.o; render(); },
  odlicz: b => { const e = store.list.find(x => x.id === b.dataset.id); if (!e) return; const n = { ...e, o: !e.o, ch: Date.now() }; commit([set(n)], { a: 'edit', ev: n, old: e }); },
  usun: async () => { const e = store.list.find(x => x.id === F.id); back(); if (e) remove(e); },
  cofnij: b => { const x = store.log.find(i => i.id === b.dataset.id); if (!x) return; if (x.a === 'imp' && x.n.length && !b.dataset.pewne) { b.dataset.pewne = 1; b.textContent = `Usunąć ${x.n.filter(e => store.list.some(i => i.id === e.id)).length}?`; return; } undo(x); },
  motyw: b => { LS('motyw', b.dataset.v); theme(); render(); },
  'osoba-test': () => store.demo.switch(), 'reset-test': () => { store.demo.reset(); toast('Przywrócono pierwotne wydarzenia.'); }, wyloguj: () => store.out()
};
document.addEventListener('click', e => {
  if (!store) return;
  const b = e.target.closest('[data-a]');
  if (b) { e.preventDefault(); return A[b.dataset.a](b); }
  const os = e.target.closest('#os');
  if (os) { const r = os.getBoundingClientRect(), cols = os.dataset.cols.split(','), h = Math.max(0, Math.min(23, Math.floor((e.clientY - r.top) / 52))); openForm(blank(R.d, L.pad(h) + ':00', cols[Math.max(0, Math.min(cols.length - 1, Math.floor((e.clientX - r.left) / r.width * cols.length)))])); }
});
app.addEventListener('input', e => {
  const el = e.target;
  if (R.v === 'formularz' && el.name && el.name !== 'kim') { F[el.name] = el.value; if (['h', 'e'].includes(el.name)) F.touched = 1; }
  if (R.v === 'import') { imp[el.name] = el.value; if (imp.text.trim()[0] === '[') { $('#podglad').innerHTML = jsonPreview(parseEvents(imp.text)); return; } if (!/^\d{4}-\d{2}$/.test(imp.m)) return; const r = L.parseShifts(imp.text, imp.m); $('#podglad').innerHTML = impPreview(r, store.list.filter(x => x.w === 'san' && x.k === 'praca' && x.d.startsWith(imp.m)), r.ok.reduce((s, x) => s + L.hours(x), 0)); }
});
app.addEventListener('keydown', e => { if (e.key === 'Enter' && e.target.id === 'f-kim') { e.preventDefault(); A['kim-dodaj'](); } });
app.addEventListener('submit', async e => {
  e.preventDefault();
  if (e.target.id === 'form') {
    const err = t => { const p = $('#blad'); p.textContent = t; p.hidden = false; };
    if ($('#f-kim') && $('#f-kim').value.trim()) F.z = [...new Set([...F.z, $('#f-kim').value.trim()])];
    if (!/^\d{4}-\d{2}-\d{2}$/.test(F.d)) return err('Wybierz dzień.');
    if (F.k !== 'praca' && !F.t.trim()) return err('Wpisz, co to za wydarzenie.');
    if (F.k === 'praca' && (!F.h || !F.e)) return err('Przy pracy podaj godzinę od i do, żeby policzyć godziny.');
    if (F.k === 'wyjazd' && (F.dk || F.d) < F.d) return err('Dzień powrotu nie może być przed dniem wyjazdu.');
    if (F.k === 'wyjazd' && (F.dk || F.d) === F.d && F.h && F.e && F.e <= F.h) return err('Powrót musi być po wyjeździe.');
    if (F.k !== 'wyjazd' && F.e && !F.h) return err('Podaj też godzinę rozpoczęcia.');
    if (F.k !== 'wyjazd' && F.h && F.h === F.e) return err('Godzina zakończenia musi być inna niż rozpoczęcia.');
    const old = F.id ? store.list.find(x => x.id === F.id) : null, ev = clean({ ...F, id: F.id || uid() });
    if (await commit([set(ev)], { a: old ? 'edit' : 'add', ev, old: old || null })) { back(); toast(old ? 'Zapisano zmiany.' : `Dodano: ${title(ev)}, ${full(ev.d)}`); }
  }
  if (e.target.id === 'form-imp' && imp.text.trim()[0] === '[') {
    const xs = parseEvents(imp.text), t = Date.now(); if (!xs) return;
    const n = xs.map(x => ({ ...x, by: store.me, at: t, ch: t })); if (await commit(n.map(set), { a: 'imp', m: '', n: n.map(x => ({ id: x.id })), o: [] })) { go({ v: 'lista' }, true); toast(`Zapisano ${n.length} ${L.plural(n.length, 'wydarzenie', 'wydarzenia', 'wydarzeń')}.`); }
    return;
  }
  if (e.target.id === 'form-imp') {
    const r = L.parseShifts(imp.text, imp.m); if (r.bad.length || !r.ok.length) return;
    const old = store.list.filter(x => x.w === 'san' && x.k === 'praca' && x.d.startsWith(imp.m)), t = Date.now();
    const n = r.ok.map(x => ({ id: uid(), t: 'Praca', w: 'san', k: 'praca', p: '', n: '', o: false, r: 60, by: store.me, at: t, ch: t, ...x }));
    if (await commit([...old.map(x => del(x.id)), ...n.map(set)], { a: 'imp', m: imp.m, n, o: old })) { const m = imp.m; go({ v: 'godziny', m }, true); toast(`Zapisano grafik: ${n.length} ${L.plural(n.length, 'zmiana', 'zmiany', 'zmian')}.`); }
  }
});
/* przesunięcie palcem zmienia dzień, tydzień albo miesiąc */
let tx = null;
app.addEventListener('touchstart', e => { tx = e.touches.length === 1 ? [e.touches[0].clientX, e.touches[0].clientY] : null; }, { passive: true });
app.addEventListener('touchend', e => { if (!tx || !['dzien', 'tydzien', 'miesiac', 'godziny'].includes(R.v)) return; const x = e.changedTouches[0].clientX - tx[0], y = e.changedTouches[0].clientY - tx[1]; tx = null; if (Math.abs(x) > 70 && Math.abs(x) > 2 * Math.abs(y)) step(x < 0 ? 1 : -1); }, { passive: true });
addEventListener('keydown', e => { if (!store || e.target.closest('input,textarea,select')) return; if (['dzien', 'tydzien', 'miesiac', 'godziny'].includes(R.v)) { if (e.key === 'ArrowLeft') step(-1); if (e.key === 'ArrowRight') step(1); } if (e.key === 'Escape' && !MAIN.includes(R.v)) back(); });
const tick = () => { const t = L.iso(new Date()); if (t !== today) { today = t; if (R.v !== 'formularz' && R.v !== 'import') render(); } };
setInterval(tick, 30000); document.addEventListener('visibilitychange', () => { if (document.hidden) LS('widziane', Date.now()); else tick(); }); addEventListener('pagehide', () => LS('widziane', Date.now()));
window.openDay = d => { if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return; if (store) go({ v: 'dzien', d }); else window.pendingDay = d; };
return {
  start(s) { store = s; stack.length = 0; remember('replaceState', 0); R = { v: 'lista' }; render(); },
  update() { if (store && R.v !== 'formularz' && R.v !== 'import') { const y = scrollY; render(); scrollTo(0, y); } },
  stop() { store = null; nav.hidden = true; toastEl.hidden = true; }, toast, esc,
  back() { if (!store || (!stack.length && R.v === 'lista')) return false; back(); return true; }
};
})();
