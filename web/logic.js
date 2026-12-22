/* Obliczenia kalendarza, bez ekranu i bez bazy. Testy: test/logic.test.js
   Wydarzenie: d data, h początek, e koniec (puste = brak), t nazwa, w kto (adi/san/raz),
   dk ostatni dzień wyjazdu (wtedy h = godzina wyjazdu, e = godzina powrotu),
   k rodzaj, z z kim na zmianie, p miejsce, n notatka, o czy odliczać, r przypomnienie w minutach (-1 = bez, 11520 = tydzień i dzień wcześniej) */
const L = (() => {
  const pad = n => String(n).padStart(2, '0');
  const iso = x => x.getFullYear() + '-' + pad(x.getMonth() + 1) + '-' + pad(x.getDate());
  const date = s => { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d); };
  const add = (s, n) => { const x = date(s); x.setDate(x.getDate() + n); return iso(x); };
  const dow = s => (date(s).getDay() + 6) % 7; // 0 = poniedziałek
  const monday = s => add(s, -dow(s));
  const diff = (a, b) => Math.round((date(b) - date(a)) / 864e5);
  const month = (m, n) => { const [y, k] = m.split('-').map(Number); const x = new Date(y, k - 1 + n, 1); return x.getFullYear() + '-' + pad(x.getMonth() + 1); };
  const min = t => { const [h, m] = t.split(':').map(Number); return h * 60 + m; };
  const hm = m => { m = ((m % 1440) + 1440) % 1440; return Math.floor(m / 60) + ':' + pad(m % 60); };
  const plural = (n, a, b, c) => n === 1 ? a : n % 10 >= 2 && n % 10 <= 4 && !(n % 100 >= 12 && n % 100 <= 14) ? b : c;

  /* przedział w minutach od północy dnia wydarzenia; nocka kończy się po 1440; bez końca = godzina */
  const last = ev => ev.k === 'wyjazd' && ev.dk > ev.d ? ev.dk : ev.d;
  const covers = (ev, d) => ev.d <= d && d <= last(ev);
  const span = ev => {
    if (!ev.h || ev.k === 'wyjazd') return null;
    const a = min(ev.h), e = ev.e ? min(ev.e) : a + 60;
    return [a, e <= a ? e + 1440 : e];
  };
  const hours = ev => ev.h && ev.e ? (span(ev)[1] - span(ev)[0]) / 60 : 0;
  const shift = ev => { const a = ev.h ? min(ev.h) : 0; return a >= 1080 ? 'nocka' : a < 720 ? 'dniówka' : 'popołudnie'; };
  const order = (a, b) => a.d.localeCompare(b.d) || (a.h || '').localeCompare(b.h || '') || a.t.localeCompare(b.t);

  /* wszystko, co zajmuje dany dzień, łącznie z nocką z poprzedniego dnia; minuty od północy tego dnia */
  const dayItems = (list, d) => {
    const prev = add(d, -1), out = [];
    for (const ev of list) {
      if (ev.k === 'wyjazd') { if (covers(ev, d)) out.push({ ev, a: null, b: null }); continue; }
      const s = span(ev);
      if (ev.d === d) out.push({ ev, a: s && s[0], b: s && s[1] });
      else if (ev.d === prev && s && s[1] > 1440) out.push({ ev, a: 0, b: s[1] - 1440, from: s[0] - 1440 });
    }
    return out.sort((x, y) => (x.a ?? -1) - (y.a ?? -1));
  };

  /* wspólny wolny czas: tylko sobota i niedziela, 8–22, okna od 2 godzin; po nocce Sandra śpi do 14 */
  const FROM = 480, TO = 1320, LEAST = 120, SLEEP = 840;
  const free = (list, d) => {
    if (dow(d) < 5) return null;
    const busy = [];
    for (const { ev, a, b, from } of dayItems(list, d)) {
      if (ev.k === 'wyjazd') { busy.push([ev.d === d && ev.h ? min(ev.h) : 0, last(ev) === d && ev.e ? min(ev.e) : 1440]); continue; }
      if (a === null) continue;
      const slept = from !== undefined && ev.w === 'san' && ev.k === 'praca' && b > 180;
      busy.push([a, slept ? Math.max(b, SLEEP) : b]);
    }
    busy.sort((x, y) => x[0] - y[0]);
    const out = []; let at = FROM;
    for (const [a, b] of busy) { if (Math.min(a, TO) - at >= LEAST) out.push([at, Math.min(a, TO)]); at = Math.max(at, b); }
    if (TO - at >= LEAST) out.push([at, TO]);
    return out;
  };

  /* godziny Sandry: cała zmiana należy do miesiąca, w którym się zaczęła; przepracowana, gdy się skończyła */
  const work = (list, m, now) => {
    const s = list.filter(x => x.w === 'san' && x.k === 'praca' && x.d.startsWith(m) && x.h && x.e).sort(order)
      .map(ev => { const end = date(ev.d); end.setMinutes(span(ev)[1]); return { ev, h: hours(ev), type: shift(ev), done: end <= now }; });
    const sum = f => s.filter(f).reduce((n, x) => n + x.h, 0);
    return { list: s, total: sum(() => 1), done: sum(x => x.done), left: sum(x => !x.done), by: t => ({ n: s.filter(x => x.type === t).length, h: sum(x => x.type === t) }) };
  };

  /* grafik z tekstu: „2 20-8 Jan K.” w każdym wierszu */
  const parseShifts = (text, m) => {
    const [y, mm] = m.split('-').map(Number), last = new Date(y, mm, 0).getDate(), ok = [], bad = [];
    const T = s => { const [h, k = '0'] = s.split(/[:.]/); return +h <= 24 && +k < 60 ? pad(+h % 24) + ':' + pad(+k) : null; };
    text.split(/\r?\n/).forEach((line, i) => {
      if (!line.trim()) return;
      const r = line.trim().match(/^(\d{1,2})(?:\.\d{1,2}(?:\.\d{2,4})?)?\s*[,;:]?\s+(\d{1,2}(?:[:.]\d{2})?)\s*[-–—]\s*(\d{1,2}(?:[:.]\d{2})?)\s*[,;]?\s*(.*)$/);
      const h = r && T(r[2]), e = r && T(r[3]), d = r && +r[1];
      if (!r || !h || !e || h === e || d < 1 || d > last) { bad.push(i + 1); return; }
      ok.push({ d: m + '-' + pad(d), h, e, z: r[4].split(/[,;]/).map(x => x.trim()).filter(Boolean) });
    });
    return { ok, bad };
  };
  return { pad, iso, date, add, dow, monday, diff, month, min, hm, plural, span, hours, shift, order, last, covers, dayItems, free, work, parseShifts };
})();
if (typeof module !== 'undefined') module.exports = L;
