const BASE = (process.env.API_BASE || "http://localhost:8080/mystery-city") + "/api";
let cookie = '';
async function call(method, path, body) {
  const r = await fetch(BASE + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(cookie ? { Cookie: cookie } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });
  const sc = r.headers.get('set-cookie');
  if (sc) cookie = sc.split(';')[0];
  return { status: r.status, body: await r.text() };
}
const stamp = Date.now();
const user = { username: 'all_' + stamp, email: `all_${stamp}@test.local`, password: 'Test1234!' };
await call('POST', '/auth/register', user);
await call('POST', '/auth/login', { username: user.username, password: user.password });

// 1. Quiz IA
const q = JSON.parse((await call('POST', '/solo/quiz/start?category=PROGRAMMATION')).body);
console.log('quiz IA ids:', q.questions.map(x => x.id).slice(0, 3).join(','), '...');

// 2. Memory IA
const mp = await call('GET', '/solo/memory/plateau');
console.log('memory:', mp.status, JSON.parse(mp.body).theme);

// 3. Enigmes IA
const chs = JSON.parse((await call('GET', '/solo/challenges?location=LABORATOIRE')).body);
const en = chs.find(c => c.type === 'ENIGME' || c.challengeType === 'ENIGME');
if (en) {
  const eq = JSON.parse((await call('GET', `/solo/challenges/${en.id}/questions`)).body);
  console.log('enigmes IA ids:', (Array.isArray(eq)?eq:eq.questions).map(x => x.id).slice(0, 3).join(','), '...');
}

// 4. Feedback post-jeu (feedback après partie)
const fb = await call('POST', '/feedback', { type: 'game_end', gameType: 'QUIZ', rating: 5, comment: 'Super jeu IA !' });
console.log('feedback:', fb.status, fb.body.slice(0, 200));

// 5. Notifications
const notif = await call('GET', '/notifications');
console.log('notifications:', notif.status, notif.body.slice(0, 300));

// 6. Admin (doit être 403 pour USER)
const adm = await call('GET', '/admin/users');
console.log('admin users (USER):', adm.status);
