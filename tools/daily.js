/**
 * 매일 농업 브리핑 (시범, 주인 결정 2026-12-30): 농업 기사 제목들을 우리 말로 요약한 한 편. 앱은 농업 제목 대신 이것을 읽는다.
 *
 * 평일 새벽 클로드 클라우드 예약 작업이 daily/GUIDE.md를 따라 쓴다 (주인 PC는 새벽에 꺼져 있다):
 *   node tools/daily.js titles            오늘 아침판이 올라왔는지 기다렸다가 농업 기사 제목을 보여 준다
 *   node tools/daily.js check <원고>      약효 표현·제목 베끼기·제목에 없는 숫자·길이를 본다
 *   node tools/daily.js push <원고>       검사하고 잠가서 claude/daily-brief 가지에 올린다 → daily.yml이 사이트를 다시 만든다
 *
 *   node tools/daily.js publish <briefing.json>   (pages.yml) 아침판이면 농업 제목들을 farm-titles 가지에 놓는다
 *
 * 잠그기: 클라우드에는 사내 코드를 두지 않는다. 공개 열쇠(daily/public.pem)로 잠그기만 하고, 여는 열쇠는 사내 코드로 잠가 둔 것
 * (daily/private.enc.json)이라 LESSON_CODE를 가진 수집기만 연다. 수집기는 다시 검사한 뒤 사내 코드로 잠가 dailyEnc로 싣는다.
 * 사내 코드를 바꾸면(퇴사자) 열쇠도 새로: node tools/daily.js keys --code-file _keys/lesson-code.txt
 */
const crypto = require('crypto');
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');
const lock = require('./lessons-crypt.js');
const pron = require('../js/pron.js');
const { seoulDate } = require('./report.js');

const BRANCH = 'claude/daily-brief'; // 클라우드 작업은 claude/ 로 시작하는 가지에만 올릴 수 있다
const FILE = 'daily.enc.json';
const TITLES = 'farm-titles'; // 새벽 수집이 농업 제목을 놓아 두는 가지: 클라우드에서는 뉴스 사이트(github.io)가 막혀 있고 깃허브만 열려 있다
const URL = `https://raw.githubusercontent.com/kimyh1981/newsclipping/refs/heads/${BRANCH}/${FILE}`;
const DIR = path.join(__dirname, '..', 'daily');
const PUBLIC = path.join(DIR, 'public.pem'), PRIVATE = path.join(DIR, 'private.enc.json');

const TITLE = '오늘의 농업 브리핑';
const NAMES = ['오늘의 한 줄', '국내', '비료와 자재', '해외'];
const SECTIONS = ['farm', 'farm-keywords', 'global-agri', 'fert-world', 'agri-keywords']; // Brief.FARM_SECTIONS와 같은 섹션
const BANNED = /방제|살균|살충|치료|특효|구제|박멸|예방|내병성|면역/;
const MIN = 250, MAX = 700, COPY = 12;

/** 잠그기만 되는 열쇠로 잠근다: 글은 AES-256-GCM, 그 열쇠는 RSA-OAEP */
function seal(obj, publicPem) {
  const key = crypto.randomBytes(32), iv = crypto.randomBytes(12);
  const c = crypto.createCipheriv('aes-256-gcm', key, iv);
  const data = Buffer.concat([c.update(JSON.stringify(obj), 'utf8'), c.final(), c.getAuthTag()]);
  const wrapped = crypto.publicEncrypt({ key: publicPem, oaepHash: 'sha256' }, key);
  return { v: 1, key: wrapped.toString('base64'), iv: iv.toString('base64'), data: data.toString('base64') };
}

function open(box, privatePem) {
  const key = crypto.privateDecrypt({ key: privatePem, oaepHash: 'sha256' }, Buffer.from(box.key, 'base64'));
  const all = Buffer.from(box.data, 'base64'), d = crypto.createDecipheriv('aes-256-gcm', key, Buffer.from(box.iv, 'base64'));
  d.setAuthTag(all.subarray(all.length - 16));
  return JSON.parse(Buffer.concat([d.update(all.subarray(0, all.length - 16)), d.final()]).toString('utf8'));
}

const farmItems = (b) => b.sections.filter((s) => SECTIONS.includes(s.id)).flatMap((s) => s.sources.flatMap((x) => x.items.map((it) => ({ section: s.title, name: it.source || x.name, title: it.title, original: it.original || '' }))));

const bare = (s) => s.replace(/[^가-힣0-9A-Za-z]/g, '');
const numbers = (s) => (s.replace(/(\d),(?=\d{3})/g, '$1').match(/\d+(?:\.\d+)?/g) || []);

/** 원고의 문제들 (없으면 빈 목록). titles: 그날 농업 기사 제목들 (원문 제목 포함) */
function problems(doc, titles) {
  const out = [];
  const segs = (doc && doc.segments) || [];
  if (!doc || doc.title !== TITLE) out.push(`title은 "${TITLE}"`);
  if (!doc || !/^\d{4}-\d{2}-\d{2}$/.test(doc.date || '')) out.push('date는 YYYY-MM-DD');
  if (!segs.length || !segs.every((s) => s && typeof s.text === 'string' && s.text.trim())) return [...out, 'segments에 name과 text가 있어야 한다'];
  const at = segs.map((s) => NAMES.indexOf(s.name));
  if (at[0] !== 0 || at.some((k, i) => k < 0 || (i > 0 && k <= at[i - 1]))) out.push(`꼭지는 ${NAMES.join(' / ')} 순서로 (소식 없는 꼭지는 빼도 된다)`);
  const text = segs.map((s) => s.text).join(' ');
  if (text.length < MIN || text.length > MAX) out.push(`길이 ${text.length}자: ${MIN}~${MAX}자여야 한다`);
  const banned = text.match(BANNED);
  if (banned) out.push(`약효로 들리는 말: ${banned[0]}`);
  const whole = bare(text), copied = new Set();
  for (const t of titles) {
    const q = bare(t);
    for (let i = 0; i + COPY <= q.length; i++) if (/[가-힣]{4}/.test(q.slice(i, i + COPY)) && whole.includes(q.slice(i, i + COPY))) { copied.add(q.slice(i, i + COPY)); break; }
  }
  if (copied.size) out.push(`제목을 그대로 옮긴 곳: ${[...copied].join(', ')}`);
  const known = new Set(numbers(titles.join(' ')));
  const made = numbers(text).filter((n) => !known.has(n));
  if (made.length) out.push(`제목에 없는 숫자: ${[...new Set(made)].join(', ')}`);
  const english = pron.say(text).match(/[A-Za-z]+/g);
  if (english) out.push(`한글로 옮길 영문: ${[...new Set(english)].join(', ')}`);
  return out;
}

/** 수집기: 오늘(서울) 쓴 브리핑을 받아 열고, 다시 검사하고, 사내 코드로 잠가 돌려준다. 하나라도 안 되면 null (앱은 농업 제목을 읽는다).
 *  기록은 공개되므로 원고 내용은 적지 않는다. briefing: 견줄 제목이 든 원고 (사이트 원고가 새로 모여 제목이 달라졌을 수 있어 약효 표현과 꼴만 막는다) */
async function fetchDaily(get, now, code, log = []) {
  const no = (why) => { log.push(`농업 브리핑 없음, 제목으로 읽음 (${why})`); return null; };
  let file;
  try { file = JSON.parse(await get(URL)); } catch (err) { return no(err.status || '받지 못함'); }
  const today = seoulDate(now);
  if (file.date !== today) return no(`${/^\d{4}-\d{2}-\d{2}$/.test(file.date || '') ? file.date : '날짜 없음'}분`);
  if (!code) return no('LESSON_CODE 없음');
  try {
    const doc = open(file.box, lock.open(JSON.parse(fs.readFileSync(PRIVATE, 'utf8')), code).pem);
    const bad = problems(doc, []).filter((p) => !p.startsWith('제목에 없는 숫자'));
    if (doc.date !== today || bad.length) return no(`검사에 걸림 ${bad.length}가지`);
    const plain = { title: doc.title, date: doc.date, segments: doc.segments.map((s) => ({ name: s.name, text: s.text.trim() })) };
    log.push(`농업 브리핑: ${today}분 실음`);
    return { date: today, box: lock.seal(plain, code) };
  } catch { return no('풀지 못함'); }
}

const git = (args, opts = {}) => execFileSync('git', args, { encoding: 'utf8', cwd: path.join(__dirname, '..'), maxBuffer: 64 * 1024 * 1024, stdio: ['pipe', 'pipe', 'pipe'], ...opts }).trim();

/** 새벽 수집이 깃허브에 놓아 둔 농업 제목들. 오늘 아침판이 올라올 때까지 기다린다 (한 번에 8분까지: 셸 명령이 10분에서 끊긴다) */
async function waitTitles(any, minutes = 8) {
  const until = Date.now() + minutes * 60e3;
  for (;;) {
    try {
      git(['fetch', '-q', '--depth=1', 'origin', `+refs/heads/${TITLES}`]);
      const t = JSON.parse(git(['show', 'FETCH_HEAD:titles.json']));
      if (any || seoulDate(Date.parse(t.generatedAt)) === seoulDate(Date.now())) return t;
    } catch (err) { console.error(`제목 목록을 못 받음: ${String(err.stderr || err.message).trim().split('\n').pop()}`); }
    if (any || Date.now() > until) return null;
    await new Promise((r) => setTimeout(r, 30e3));
  }
}

/** 작업 폴더와 다른 가지는 건드리지 않고, 파일 하나를 담은 기록을 만들어 그 가지에 올린다.
 *  늘 새 기록 하나로 갈아 끼운다 (날마다 쌓이지 않게). alone: 그 파일만. 아니면 지금 main에 그 파일을 더한 것 (가지에 daily.yml이 있어야 사이트가 다시 만들어진다) */
function put(branch, file, obj, message, alone) {
  const env = { ...process.env, GIT_INDEX_FILE: path.join(fs.mkdtempSync(path.join(require('os').tmpdir(), 'daily-')), 'index') };
  for (const who of ['AUTHOR', 'COMMITTER']) { env[`GIT_${who}_NAME`] = 'Claude'; env[`GIT_${who}_EMAIL`] = 'noreply@anthropic.com'; }
  let base = '';
  if (!alone) {
    git(['fetch', '-q', 'origin', 'refs/heads/main']);
    base = git(['rev-parse', 'FETCH_HEAD']);
    git(['read-tree', base], { env });
  }
  const blob = git(['hash-object', '-w', '--stdin'], { input: JSON.stringify(obj) + '\n' });
  git(['update-index', '--add', '--cacheinfo', `100644,${blob},${file}`], { env });
  const commit = git(['commit-tree', git(['write-tree'], { env }), ...(base ? ['-p', base] : []), '-m', message], { env });
  git(['push', '-q', '--force', 'origin', `${commit}:refs/heads/${branch}`]);
  return `${branch} ${commit.slice(0, 7)}`;
}

async function main([cmd, ...args]) {
  const any = args.includes('--any'); // 시험할 때: 오늘 아침판이 아니어도
  const file = args.find((a) => !a.startsWith('--'));
  if (cmd === 'keys') {
    const code = fs.readFileSync(path.resolve(args[args.indexOf('--code-file') + 1]), 'utf8').trim();
    const k = crypto.generateKeyPairSync('rsa', { modulusLength: 3072, publicKeyEncoding: { type: 'spki', format: 'pem' }, privateKeyEncoding: { type: 'pkcs8', format: 'pem' } });
    fs.mkdirSync(DIR, { recursive: true });
    fs.writeFileSync(PUBLIC, k.publicKey);
    fs.writeFileSync(PRIVATE, JSON.stringify(lock.seal({ pem: k.privateKey }, code)) + '\n');
    console.log('열쇠를 새로 만들었습니다: daily/public.pem, daily/private.enc.json (사내 코드로 잠금)');
    return 0;
  }
  if (cmd === 'publish') {
    const b = JSON.parse(fs.readFileSync(path.resolve(file), 'utf8'));
    if (b.edition === 'evening') { console.log('오후판: 제목 목록을 놓지 않음'); return 0; }
    const items = farmItems(b);
    console.log(`농업 제목 ${items.length}건:`, put(TITLES, 'titles.json', { generatedAt: b.generatedAt, autoPlay: b.autoPlay, items }, `농업 제목 ${b.generatedAt}`, true));
    return 0;
  }
  if (!['titles', 'check', 'push'].includes(cmd) || (cmd !== 'titles' && !file)) {
    console.log('사용: node tools/daily.js titles | check <원고 json> | push <원고 json>');
    return 1;
  }
  const b = await waitTitles(any);
  if (!b) { console.log('아직: 오늘 아침판이 올라오지 않았습니다. 같은 명령을 다시 하세요.'); return 2; }
  if (!any && b.autoPlay && !b.autoPlay.play) { console.log(`쉬는 날: 오늘은 브리핑을 쓰지 않습니다 (${b.autoPlay.reason}).`); return 3; }
  const items = b.items, today = seoulDate(Date.now());
  if (cmd === 'titles') {
    console.log(`오늘 날짜: ${today} · 농업 기사 ${items.length}건 (모은 시각 ${b.generatedAt})`);
    let last = '';
    for (const it of items) {
      if (it.section !== last) console.log(`\n## ${last = it.section}`);
      console.log(`- ${it.title} (${it.name})${it.original ? ` ← ${it.original}` : ''}`);
    }
    return 0;
  }
  const doc = JSON.parse(fs.readFileSync(path.resolve(file), 'utf8'));
  const bad = problems(doc, items.flatMap((it) => [it.title, it.original]));
  if (doc.date !== today) bad.push(`date는 오늘(${today})이어야 한다`);
  if (bad.length) { console.log(`고칠 것 ${bad.length}가지:\n- ${bad.join('\n- ')}`); return 4; }
  console.log(`검사 통과: ${doc.segments.map((s) => `${s.name} ${s.text.length}자`).join(' · ')}`);
  if (cmd === 'push') console.log('올림:', put(BRANCH, FILE, { date: doc.date, box: seal(doc, fs.readFileSync(PUBLIC, 'utf8')) }, `농업 브리핑 ${doc.date}분 (잠금)`));
  return 0;
}

if (require.main === module) main(process.argv.slice(2)).then((rc) => process.exit(rc), (err) => { console.error(String(err.stderr || err.message)); process.exit(1); });

module.exports = { URL, TITLE, seal, open, problems, farmItems, fetchDaily, PUBLIC, PRIVATE };
