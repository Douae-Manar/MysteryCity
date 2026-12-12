// Rejoue la collection Postman Mystery City — REST seul (WS = scripts/test-ws.ps1)
const BASE = process.env.API_BASE || "http://localhost:8080/mystery-city";
let cookie = "";
let PASS = 0, FAIL = 0;
const results = [];

async function req(method, path, body, expect, nom) {
  const headers = { "Content-Type": "application/json" };
  if (cookie) headers["Cookie"] = cookie;
  let res;
  try {
    res = await fetch(BASE + path, {
      method, headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      redirect: "manual"
    });
  } catch (e) {
    FAIL++; results.push(`FAIL  ${nom}  réseau: ${e.message}`); return null;
  }
  const setC = res.headers.get("set-cookie");
  if (setC) cookie = setC.split(";")[0];
  const ok = expect.includes(res.status);
  if (ok) PASS++; else FAIL++;
  results.push(`${ok ? "PASS" : "FAIL"}  ${res.status}  ${nom}${ok ? "" : "  (attendu " + expect + ")"}`);
  const text = await res.text();
  let json = null;
  try { json = JSON.parse(text); } catch {}
  return { status: res.status, json, text };
}

const stamp = Date.now().toString(36);
const user = { username: "coll_" + stamp, email: `coll_${stamp}@test.local`, password: "Test1234!" };

// ---------- AUTH ----------
await req("GET", "/api/health", undefined, [200], "GET /health");
const reg = await req("POST", "/api/auth/register", user, [200, 201], "POST /register");
const uid = reg?.json?.id;
await req("POST", "/api/auth/login", { username: user.username, password: user.password }, [200], "POST /login");
await req("GET", "/api/me", undefined, [200], "GET /me");
await req("GET", "/api/auth/oauth/google", undefined, [302, 301, 307], "GET /oauth/google (redirect)");
await req("GET", "/api/auth/oauth/facebook", undefined, [404], "GET /oauth/facebook (404)");

// ---------- VILLE + LEADERBOARD + NOTIFS (auth requis) ----------
await req("GET", "/api/city", undefined, [200], "GET /city");
await req("GET", "/api/leaderboard?limit=10", undefined, [200], "GET /leaderboard");
await req("GET", "/api/leaderboard/rank", undefined, [200], "GET /leaderboard/rank");
await req("GET", "/api/leaderboard/around?count=5", undefined, [200], "GET /leaderboard/around");
await req("GET", "/api/notifications", undefined, [200], "GET /notifications");
await req("PUT", "/api/notifications/read-all", undefined, [204], "PUT /notifications/read-all");

// ---------- SOLO ----------
const chall = await req("GET", "/api/solo/challenges?location=BIBLIOTHEQUE&level=1", undefined, [200], "GET /solo/challenges");
const challengeId = Array.isArray(chall?.json) ? chall.json[0]?.id : chall?.json?.[0]?.id;
if (challengeId) {
  const qs = await req("GET", `/api/solo/challenges/${challengeId}/questions`, undefined, [200], "GET /challenges/{id}/questions");
  var questionId = Array.isArray(qs?.json) ? qs.json[0]?.id : null;
}
const quiz = await req("POST", "/api/solo/quiz/start?category=CULTURE", undefined, [200, 201], "POST /quiz/start");
const attemptId = quiz?.json?.attemptId;
await req("POST", "/api/solo/quiz/submit", { attemptId, answers: [{ questionId: questionId || 1, answer: "x" }] }, [200, 400, 404, 409], "POST /quiz/submit");
await req("POST", "/api/solo/memory/submit", { attempts: 12, timeSeconds: 95 }, [200, 201], "POST /memory/submit");
await req("POST", "/api/solo/enigme/submit", { attemptId, questionId: questionId || 1, answer: "42" }, [200, 400, 404, 409], "POST /enigme/submit");
await req("POST", "/api/solo/arena/start?category=CULTURE", undefined, [200, 201], "POST /arena/start");

// ---------- ATTEMPTS ----------
if (challengeId) {
  const att = await req("POST", `/api/attempts?challengeId=${challengeId}`, undefined, [200, 201], "POST /attempts");
  const attId = att?.json?.id;
  await req("GET", "/api/attempts/me", undefined, [200], "GET /attempts/me");
  if (attId) {
    await req("GET", `/api/attempts/${attId}`, undefined, [200], "GET /attempts/{id}");
    await req("POST", `/api/attempts/${attId}/answers`, { questionId: questionId || 1, userAnswer: "x" }, [200, 400, 404], "POST /attempts/{id}/answers");
    await req("POST", `/api/attempts/${attId}/complete`, undefined, [200, 204, 400, 409], "POST /attempts/{id}/complete");
  }
}

// ---------- ROOMS ( lobby ) ----------
const room = await req("POST", "/api/rooms", { game: "ESCAPE_ROOM", maxPlayers: 4, fillWithBots: true }, [200, 201], "POST /rooms (Escape)");
const code = room?.json?.code;
if (code) {
  await req("GET", `/api/rooms/${code}`, undefined, [200], "GET /rooms/{code}");
  await req("GET", `/api/rooms/${code}/etat`, undefined, [200], "GET /rooms/{code}/etat");
  await req("POST", `/api/rooms/${code}/ready`, { ready: true }, [200, 204, 400], "POST /rooms/{code}/ready");
  await req("PUT", `/api/rooms/${code}/settings`, { maxPlayers: 4, fillWithBots: true }, [200, 204, 400], "PUT /rooms/{code}/settings");
  await req("POST", `/api/rooms/${code}/start`, undefined, [200, 201, 400, 403, 409], "POST /rooms/{code}/start");
  await req("POST", `/api/rooms/${code}/leave`, undefined, [200, 204], "POST /rooms/{code}/leave");
}
const roomT = await req("POST", "/api/rooms", { game: "TRAITOR", maxPlayers: 6, fillWithBots: true }, [200, 201], "POST /rooms (Traître+IA)");
const codeT = roomT?.json?.code;
if (codeT) {
  await req("POST", `/api/rooms/${codeT}/start`, undefined, [200, 201, 400, 403, 409], "POST /rooms/{code}/start (Traître)");
  await req("GET", `/api/rooms/${codeT}/etat`, undefined, [200], "GET /etat Traître");
}
await req("POST", "/api/rooms/ai", { game: "ESCAPE_ROOM", totalPlayers: 4 }, [200, 201, 400], "POST /rooms/ai");

// erreurs join
await req("POST", "/api/rooms/ZZZZZZ/join", undefined, [404], "POST /join code inexistant → 404");

// ---------- SETTINGS / FEEDBACK / ACCOUNT ----------
await req("GET", "/api/settings", undefined, [200], "GET /settings");
await req("PUT", "/api/settings", { lightMode: true }, [200, 204], "PUT /settings");
await req("POST", "/api/feedback", { sessionId: 1, rating: 4, commentaire: "test" }, [200, 201, 400, 403, 404, 409], "POST /feedback");
await req("GET", "/api/feedback/mine", undefined, [200], "GET /feedback/mine");

// ---------- ADMIN (USER → 403 attendu) ----------
for (const p of ["/api/admin/users", "/api/admin/regles", "/api/admin/enigmes", "/api/admin/questions", "/api/admin/feedbacks", "/api/admin/stats"]) {
  await req("GET", p, undefined, [403], `GET ${p} (USER→403)`);
}

// ---------- LOGOUT ----------
await req("POST", "/api/auth/logout", undefined, [204, 200], "POST /logout");
await req("GET", "/api/city", undefined, [401], "GET /city après logout → 401");

console.log(results.join("\n"));
console.log(`\n===== ${PASS} PASS / ${FAIL} FAIL =====`);
process.exit(FAIL > 0 ? 1 : 0);
