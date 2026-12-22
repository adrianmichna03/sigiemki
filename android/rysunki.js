// Odręczne ikonki widgetu. Proste kształty z tego pliku zamienia na szkic i zapisuje jako res/drawable/i_*.xml.
// Uruchomienie po zmianie kształtu: npm i roughjs@4 (poza repozytorium), potem NODE_PATH=…/node_modules node android/rysunki.js
const fs = require('fs'), path = require('path');
const g = require('roughjs/bundled/rough.cjs.js').generator();
const promien = (x, y, a, r1, r2) => { const c = Math.cos(a * Math.PI / 180), s = Math.sin(a * Math.PI / 180); return ['linia', x + r1 * c, y + r1 * s, x + r2 * c, y + r2 * s]; };

// pole 32×32; „pelny” ma w środku kreskowanie, „kontur” tylko obrys
const KSZTALTY = {
  noc: [['pelny', 'M20.5 4.5 A12 12 0 1 0 28 20.5 A9.6 9.6 0 0 1 20.5 4.5 Z']],
  dzien: [['kolo', 16, 16, 12], ...[0, 45, 90, 135, 180, 225, 270, 315].map(a => promien(16, 16, a, 9.5, 13.5))],
  popoludnie: [['pelny', 'M8 22 A8 8 0 0 1 24 22 Z'], ['linia', 3.5, 22.5, 28.5, 22.5], ['linia', 8.5, 27, 23.5, 27], ...[200, 235, 270, 305, 340].map(a => promien(16, 22, a, 11.5, 15.5))],
  studia: [['pelny', 'M3.5 9 Q10 5.5 16 9.5 Q22 5.5 28.5 9 V25 Q22 21.5 16 25.5 Q10 21.5 3.5 25 Z'], ['linia', 16, 9.5, 16, 25]],
  egzamin: [['pelny', 'M7 3.5 H20 L25.5 9 V28.5 H7 Z'], ['kontur', 'M11 17.5 L15 22 L21.5 12.5']],
  zdrowie: [['pelny', 'M12.5 4.5 H19.5 V12.5 H27.5 V19.5 H19.5 V27.5 H12.5 V19.5 H4.5 V12.5 H12.5 Z']],
  wyjscie: [['pelny', 'M3.5 10 H28.5 V14 Q25.5 16 28.5 18.5 V23 H3.5 V18.5 Q6.5 16 3.5 14 Z'], ['linia', 20, 11, 20, 22]],
  wyjazd: [['pelny', 'M2.5 26.5 L12 8 L17.5 18 L21 12.5 L29.5 26.5 Z'], ['kontur', 'M22.3 7 A2.2 2.2 0 1 1 26.7 7 A2.2 2.2 0 1 1 22.3 7 Z']],
  urodziny: [['pelny', 'M5 17 H27 V27.5 H5 Z'], ['linia', 11, 17, 11, 11], ['linia', 16, 17, 16, 9.5], ['linia', 21, 17, 21, 11], ['linia', 11, 7, 11, 7.6], ['linia', 16, 5.5, 16, 6.1], ['linia', 21, 7, 21, 7.6]],
  razem: [['pelny', 'M16 27.5 C5 19.5 3 14.5 4.5 10 C6 5.5 12.5 4.5 16 10.5 C19.5 4.5 26 5.5 27.5 10 C29 14.5 27 19.5 16 27.5 Z']],
  inne: [['pelny', 'M16 3.5 L19.6 12 L28.5 12.7 L21.7 18.6 L23.9 27.5 L16 22.7 L8.1 27.5 L10.3 18.6 L3.5 12.7 L12.4 12 Z']]
};

for (const [nazwa, czesci] of Object.entries(KSZTALTY)) {
  const linie = czesci.flatMap(([typ, ...a], i) => {
    const o = { roughness: 0.75, bowing: 1.4, strokeWidth: 2.1, seed: 7 + i, fillStyle: 'hachure', hachureGap: 4.2, hachureAngle: -48 };
    if (typ === 'pelny' || typ === 'kolo') o.fill = 'x';
    const d = typ === 'linia' ? g.line(...a, o) : typ === 'kolo' ? g.circle(...a, o) : g.path(a[0], o);
    return g.toPaths(d).map(p => {
      const dane = p.d.replace(/-?\d+\.\d+/g, x => String(Math.round(x * 100) / 100)).trim();
      const kreski = p.stroke === 'x';
      return `    <path android:pathData="${dane}" android:strokeColor="#FF000000" android:strokeWidth="${kreski ? 1.5 : 2.1}"${kreski ? ' android:strokeAlpha="0.55"' : ''}\n        android:strokeLineCap="round" android:strokeLineJoin="round" />`;
    });
  });
  fs.writeFileSync(path.join(__dirname, 'res/drawable', `i_${nazwa}.xml`), `<?xml version="1.0" encoding="utf-8"?>
<!-- Z rysunki.js. Kolor nadaje widget. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="32dp" android:height="32dp" android:viewportWidth="32" android:viewportHeight="32">
${linie.join('\n')}
</vector>
`);
}
console.log(Object.keys(KSZTALTY).join(', '));
