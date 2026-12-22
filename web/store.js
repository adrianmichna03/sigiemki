/* Wspólny zapis w Firebase: logowanie, wydarzenia i historia na żywo, praca bez internetu. */
import { initializeApp } from 'https://www.gstatic.com/firebasejs/13.5.1/firebase-app.js';
import { getAuth, onAuthStateChanged, signInWithEmailAndPassword, sendPasswordResetEmail, signOut } from 'https://www.gstatic.com/firebasejs/13.5.1/firebase-auth.js';
import { initializeFirestore, persistentLocalCache, persistentMultipleTabManager, collection, doc, getDoc, setDoc, onSnapshot, query, orderBy, limit, writeBatch, disableNetwork, enableNetwork } from 'https://www.gstatic.com/firebasejs/13.5.1/firebase-firestore.js';
import { firebaseConfig } from './config.js';

const fb = initializeApp(firebaseConfig), auth = getAuth(fb);
const db = initializeFirestore(fb, { localCache: persistentLocalCache({ tabManager: persistentMultipleTabManager() }) });
const app = document.querySelector('#app'), phone = window.SigiemkiAndroid;
const local = (k, v) => { try { if (v === undefined) return localStorage.getItem(k); localStorage.setItem(k, v); } catch (e) { return null; } };
let stops = [];

const ERR = { 'auth/invalid-credential': 'Zły e-mail albo hasło.', 'auth/invalid-email': 'Sprawdź adres e-mail.', 'auth/too-many-requests': 'Za dużo prób. Odczekaj kilka minut.', 'auth/network-request-failed': 'Brak internetu.', 'auth/user-disabled': 'To konto jest wyłączone.' };
const login = () => {
  Sigiemki.stop();
  app.innerHTML = `<form id="login"><h1>Sigiemki</h1><p class="dim">Zaloguj się raz, telefon to zapamięta.</p>
<label class="pole">E-mail<input id="l-mail" type="email" autocomplete="username" required></label>
<label class="pole">Hasło<input id="l-pass" type="password" autocomplete="current-password" required></label>
<p id="l-err" class="blad" role="alert" hidden></p><button class="wiel">Zaloguj się</button><button type="button" class="lnk" id="l-reset">Nie pamiętam hasła</button></form>`;
  const $ = s => app.querySelector(s), say = t => { $('#l-err').textContent = t; $('#l-err').hidden = false; };
  $('#login').onsubmit = async e => { e.preventDefault(); const b = $('.wiel'); b.disabled = true; try { await signInWithEmailAndPassword(auth, $('#l-mail').value.trim(), $('#l-pass').value); } catch (x) { say(ERR[x.code] || 'Nie udało się zalogować. Spróbuj ponownie.'); b.disabled = false; } };
  $('#l-reset').onclick = async () => { const m = $('#l-mail').value.trim(); if (!m) return say('Najpierw wpisz swój e-mail.'); try { await sendPasswordResetEmail(auth, m); say('Jeśli to konto istnieje, wysłaliśmy na nie link do zmiany hasła.'); } catch (x) { say(ERR[x.code] || 'Nie udało się wysłać wiadomości.'); } };
};
const ask = uid => new Promise(done => {
  app.innerHTML = '<div id="login"><h1>Kim jesteś?</h1><p class="dim">Pytamy tylko przy pierwszym logowaniu.</p><button class="seg adi" aria-pressed="true" data-kto="adi">Adi</button><button class="seg san" aria-pressed="true" data-kto="san">Sandra</button><p id="l-err" class="blad" role="alert" hidden></p></div>';
  app.querySelectorAll('[data-kto]').forEach(b => { b.onclick = async () => { try { await setDoc(doc(db, 'osoby', uid), { kto: b.dataset.kto }); done(b.dataset.kto); } catch (e) { const p = app.querySelector('#l-err'); p.textContent = 'To konto nie ma dostępu do kalendarza albo brakuje internetu.'; p.hidden = false; } }; });
});
const who = async uid => {
  const known = local('sig-kto-' + uid);
  if (known) return known;
  let kto; try { const s = await getDoc(doc(db, 'osoby', uid)); kto = s.exists() && s.data().kto; } catch (e) { }
  kto = kto || await ask(uid); local('sig-kto-' + uid, kto); return kto;
};

onAuthStateChanged(auth, async user => {
  stops.forEach(f => f()); stops = [];
  if (!user) { if (phone) phone.clear(); return login(); }
  Sigiemki.stop(); app.innerHTML = '<p class="dim">Wczytuję kalendarz…</p>';
  const me = await who(user.uid);
  if (auth.currentUser !== user) return;
  let started = false;
  const s = {
    me, list: [], log: [], apk: 0,
    async commit(ops, log) {
      const b = writeBatch(db);
      for (const o of ops) o.op === 'del' ? b.delete(doc(db, 'wydarzenia', o.id)) : b.set(doc(db, 'wydarzenia', o.ev.id), o.ev);
      b.set(doc(db, 'historia', log.id), log);
      const sent = b.commit(); let late = false;
      sent.catch(e => { console.error(e); if (late) Sigiemki.toast('Ostatnia zmiana nie została zapisana. Spróbuj ponownie.'); });
      // bez internetu Firebase zapisuje u siebie i wysyła później, więc nie czekamy bez końca
      await Promise.race([sent, new Promise(r => setTimeout(r, 800))]); late = true;
    },
    out: () => signOut(auth)
  };
  const fail = e => { console.error(e); if (!started) app.innerHTML = '<div id="login"><h1>Sigiemki</h1><p>To konto nie ma dostępu do kalendarza.</p><button class="wiel" id="l-out">Wyloguj</button></div>'; const b = document.querySelector('#l-out'); if (b) b.onclick = () => signOut(auth); };
  stops.push(onSnapshot(collection(db, 'wydarzenia'), q => {
    s.list = q.docs.map(d => ({ ...d.data(), id: d.id }));
    if (phone) phone.save(JSON.stringify({ apiKey: firebaseConfig.apiKey, projectId: firebaseConfig.projectId, refreshToken: user.refreshToken, events: s.list }));
    if (started) Sigiemki.update(); else { started = true; Sigiemki.start(s); if (window.pendingDay) { openDay(window.pendingDay); window.pendingDay = null; } }
  }, fail));
  stops.push(onSnapshot(query(collection(db, 'historia'), orderBy('at', 'desc'), limit(100)), q => { s.log = q.docs.map(d => ({ ...d.data(), id: d.id })); if (started) Sigiemki.update(); }, () => { }));
  if (phone && phone.version) fetch('wersja.json', { cache: 'no-store' }).then(r => r.json()).then(v => { if (v.apk > phone.version()) { s.apk = v.apk; if (started) Sigiemki.update(); } }).catch(() => { });
});
/* Po dłuższym czasie w tle telefon zrywa połączenie. Po powrocie łączymy się od nowa, żeby zmiany drugiej osoby były od razu. */
let hiddenAt = 0;
document.addEventListener('visibilitychange', () => {
  if (document.hidden) { hiddenAt = Date.now(); return; }
  if (auth.currentUser && hiddenAt && Date.now() - hiddenAt > 30000) disableNetwork(db).then(() => enableNetwork(db)).catch(e => console.error(e));
});
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => { });
