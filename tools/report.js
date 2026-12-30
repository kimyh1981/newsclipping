/**
 * 세계 비료시장 주간 브리핑 (2026-11-20 주인 결정: 앱 정식판에 넣는다).
 * 주인 PC의 예약 작업(Claude)이 매주 월요일 새벽 원고를 쓰고 사내 코드로 잠가, 저장소의 fert-report 가지에 report.enc.json으로 올린다.
 * 수집기는 그것을 받아 원고(briefing.json)에 잠긴 채 싣고, 정식판 앱만 사내 코드로 풀어 해외 뉴스 앞에서 읽는다.
 * 꼴: { date: 'YYYY-MM-DD'(월요일), box: lessons-crypt의 잠긴 꼴 } — 원고 내용은 잠겨 있고 날짜만 보인다.
 *
 * 올리기 (주인 PC): node tools/report.js upload <원고 json> --code-file _keys/lesson-code.txt
 *   이번 주 원고와 함께 지난 브리핑 모음(reports.enc.json)에도 더한다. 모음은 앱이 이 가지에서 바로 읽는다.
 *   원고 json 꼴: { title, date, segments: [{ name, text }], facts?: [...] } (facts는 올리지 않는다)
 *
 * 매일 농업 브리핑 (시범, 주인 결정 2026-12-30): 농업 기사 제목들을 우리 말로 요약한 한 편. 같은 가지의 daily.enc.json에 잠가 올리고,
 * 수집기가 그날 아침판에만 싣는다(dailyEnc). 앱은 이것이 있으면 농업 제목 대신 읽고, 없으면 제목을 읽는다.
 *   올리기: node tools/report.js daily <원고 json> --code-file _keys/lesson-code.txt   (모음에는 넣지 않는다)
 */
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const lock = require('./lessons-crypt.js');

const REPO = 'kimyh1981/newsclipping';
const BRANCH = 'fert-report';
const FILE = 'report.enc.json';
const ARCHIVE = 'reports.enc.json'; // 지난 브리핑 모음: { count, latest, box }, 풀면 { reports: [새것부터] } (2026-12-30)
const URL = `https://raw.githubusercontent.com/${REPO}/${BRANCH}/${FILE}`;
const DAILY = 'daily.enc.json';
const DAILY_URL = `https://raw.githubusercontent.com/${REPO}/${BRANCH}/${DAILY}`;
const FRESH_DAYS = 6; // 월요일 원고를 그 주 일요일까지 싣는다 (앱은 한 주에 한 번만 읽는다)

/** 서울 날짜 YYYY-MM-DD */
function seoulDate(now) {
  return new Date(now + 9 * 3600e3).toISOString().slice(0, 10);
}

/** 이번 주 원고인가: 날짜가 오늘(서울) 이전이고 days일 안 (매일 브리핑은 0 = 오늘 것만) */
function fresh(report, now, within = FRESH_DAYS) {
  if (!report || !/^\d{4}-\d{2}-\d{2}$/.test(report.date || '') || !report.box || !report.box.data) return false;
  const days = (Date.parse(seoulDate(now)) - Date.parse(report.date)) / 864e5;
  return days >= 0 && days <= within;
}

/** fert-report 가지의 잠긴 원고를 받아, 이번 주 것이면 돌려준다 (없거나 오래됐으면 null) */
async function fetchReport(get, now, log = []) {
  try {
    const r = JSON.parse(await get(URL));
    if (fresh(r, now)) { log.push(`비료시장 주간 브리핑: ${r.date}분 실음`); return { date: r.date, box: r.box }; }
    log.push(`비료시장 주간 브리핑: ${r.date || '날짜 없음'}분이라 싣지 않음`);
  } catch (err) {
    log.push(`비료시장 주간 브리핑 없음 (${err.status || err.message})`);
  }
  return null;
}

/** 오늘 쓴 농업 브리핑을 받아 온다 (없거나 오늘 것이 아니면 null: 앱은 농업 제목을 읽는다) */
async function fetchDaily(get, now, log = []) {
  try {
    const r = JSON.parse(await get(DAILY_URL));
    if (fresh(r, now, 0)) { log.push(`농업 브리핑: ${r.date}분 실음`); return { date: r.date, box: r.box }; }
    log.push(`농업 브리핑: ${r.date || '날짜 없음'}분이라 싣지 않음 (제목으로 읽는다)`);
  } catch (err) {
    log.push(`농업 브리핑 없음 (${err.status || err.message})`);
  }
  return null;
}

/** 원고에서 앱에 보일 것만. 근거 표(facts)와 메모는 싣지 않는다 */
function plainOf(doc) {
  const plain = { title: doc.title, date: doc.date, segments: (doc.segments || []).map((s) => ({ name: s.name, text: s.text })) };
  if (!/^\d{4}-\d{2}-\d{2}$/.test(plain.date || '') || !plain.segments.length) throw new Error('원고에 date와 segments가 있어야 합니다');
  return plain;
}

/** 원고 json → 올릴 꼴 (잠금) */
function sealReport(doc, code, opts) {
  const plain = plainOf(doc);
  return { date: plain.date, box: lock.seal(plain, code, opts) };
}

/** 지난 브리핑 모음에 한 편을 넣는다: 같은 날짜면 바꾸고, 새것부터 늘어놓는다 */
function mergeArchive(reports, docs) {
  const by = new Map(reports.map((r) => [r.date, r]));
  for (const d of docs) by.set(d.date, plainOf(d));
  return [...by.values()].sort((a, b) => b.date.localeCompare(a.date));
}

function sealArchive(reports, code, opts) {
  return { count: reports.length, latest: reports[0].date, box: lock.seal({ reports }, code, opts) };
}

// 내용은 표준 입력으로 넘긴다: 윈도우 명령줄은 3만 2천 자까지라 모음이 들어가지 않는다
const gh = (args, input) => execFileSync('gh', args, { encoding: 'utf8', input, maxBuffer: 64 * 1024 * 1024, stdio: ['pipe', 'pipe', 'pipe'] }).trim();

/** 가지에 있는 파일 글. 파일이 없을 때만 null (다른 오류는 그대로 던진다: 못 읽었다고 모음을 새로 만들면 지난 것이 사라진다) */
function readFile(file) {
  try { return gh(['api', '-H', 'Accept: application/vnd.github.raw', `repos/${REPO}/contents/${file}?ref=${BRANCH}`]); } catch (err) {
    if (/HTTP 404/.test(String(err.stderr))) return null;
    throw err;
  }
}

function putFile(file, obj, message) {
  let sha;
  try { sha = gh(['api', `repos/${REPO}/contents/${file}?ref=${BRANCH}`, '--jq', '.sha']); } catch (err) {
    if (!/HTTP 404/.test(String(err.stderr))) throw err; // 404 = 처음 올림
  }
  const body = { message, content: Buffer.from(JSON.stringify(obj) + '\n').toString('base64'), branch: BRANCH, ...(sha ? { sha } : {}) };
  gh(['api', '-X', 'PUT', `repos/${REPO}/contents/${file}`, '--input', '-'], JSON.stringify(body));
}

/** gh(깃허브 명령줄)로 fert-report 가지에 올린다. 가지가 없으면 main에서 만든다 */
function upload(sealed, file = FILE, what = '비료시장 주간 브리핑') {
  try { gh(['api', `repos/${REPO}/git/ref/heads/${BRANCH}`]); } catch {
    const sha = gh(['api', `repos/${REPO}/git/ref/heads/main`, '--jq', '.object.sha']);
    gh(['api', '-X', 'POST', `repos/${REPO}/git/refs`, '-f', `ref=refs/heads/${BRANCH}`, '-f', `sha=${sha}`]);
  }
  putFile(file, sealed, `${what} ${sealed.date}분 (잠금)`);
  return `${BRANCH}/${file} (${sealed.date})`;
}

/** 지난 브리핑 모음에 더해 올린다 (앱 '비료시장 주간 브리핑 모음'이 읽는다) */
function uploadArchive(docs, code) {
  const old = readFile(ARCHIVE);
  let reports = [];
  if (old) {
    try { reports = lock.open(JSON.parse(old).box, code).reports; } catch {
      throw new Error(`${ARCHIVE}이 이 사내 코드로 풀리지 않습니다. 코드를 바꿨으면 가지의 ${ARCHIVE}을 지우고 archive 명령에 지난 원고를 모두 넣어 다시 만드세요`);
    }
  }
  const merged = mergeArchive(reports, docs);
  putFile(ARCHIVE, sealArchive(merged, code), `비료시장 주간 브리핑 모음 ${merged.length}편 (잠금)`);
  return `${BRANCH}/${ARCHIVE} (${merged.length}편, ${merged[merged.length - 1].date}~${merged[0].date})`;
}

if (require.main === module) {
  const [cmd, ...rest] = process.argv.slice(2);
  const i = rest.indexOf('--code-file');
  const files = i >= 0 ? rest.filter((_, k) => k !== i && k !== i + 1) : rest;
  if (!['upload', 'archive', 'daily'].includes(cmd) || !files.length || (cmd !== 'archive' && files.length > 1)) {
    console.log('사용: node tools/report.js upload <원고 json> --code-file _keys/lesson-code.txt\n      node tools/report.js archive <원고 json…> --code-file _keys/lesson-code.txt   (모음에만 더하기)\n      node tools/report.js daily <원고 json> --code-file _keys/lesson-code.txt   (매일 농업 브리핑)');
    process.exit(1);
  }
  const code = i >= 0 ? fs.readFileSync(path.resolve(rest[i + 1]), 'utf8').trim() : (process.env.LESSON_CODE || '').trim();
  const docs = files.map((f) => JSON.parse(fs.readFileSync(path.resolve(f), 'utf8')));
  if (cmd === 'daily') console.log('올림:', upload(sealReport(docs[0], code), DAILY, '매일 농업 브리핑'));
  if (cmd === 'upload') console.log('올림:', upload(sealReport(docs[0], code)));
  if (cmd !== 'daily') console.log('모음:', uploadArchive(docs, code));
}

module.exports = { URL, DAILY_URL, fresh, fetchReport, fetchDaily, sealReport, seoulDate, mergeArchive, sealArchive };
