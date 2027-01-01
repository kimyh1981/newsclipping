/*
 * 원고 줄을 신경망 음성으로 미리 녹음해 둔다. 녹음하는 곳(engine)은 둘 중 하나:
 *  - edge (기본, 무료·키 없음): MS 엣지 '소리 내어 읽기' 음성(edge-tts, tools/edge_tts_batch.py). 비공식이라 막히면 그날은 폰 음성
 *  - google: 구글 클라우드 Text-to-Speech(Chirp 3 HD), 저장소 비밀값 GOOGLE_TTS_KEY가 있을 때 (카드 등록 필요)
 * 앱은 원고 줄마다 그 글자 그대로 녹음된 파일이 있으면 그 파일을, 없으면 폰 음성으로 읽는다.
 *  - 파일 이름은 줄 글자의 SHA-1 앞 16자리 (앱 Brief.audioId와 같은 규칙)
 *  - 하루 글자 수 한도(TTS_DAILY_CHARS) 안에서 인사·연결 말 → 헤드라인 → 제품 공부 순으로 녹음한다 (기사 본문은 녹음하지 않는다)
 *  - 지난 실행에서 녹음한 파일(캐시)은 다시 녹음하지 않는다: 하루 두 번 배포해도 새 기사만 돈이 든다
 * TTS_ENGINE=off면 아무것도 하지 않는다.
 */
const { spawnSync } = require('child_process');
const os = require('os');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const brief = require('../js/brief.js');

const pron = require('../js/pron.js');
const VOICE = 'ko-KR-Chirp3-HD-Aoede';
// 다국어 신경망 음성: 우리말은 자연스럽게, 기사 속 영어는 미국식 영어 발음으로, 다른 나라 말은 그 나라 말로 읽는다
// (주인 요청 2026-10-14: 유튜브 AI 음성처럼 자연스럽게, 영어는 미국식으로). 이 음성이 막히면 인준 음성으로 다시 녹음한다
const EDGE_VOICE = 'ko-KR-HyunsuMultilingualNeural';
const EDGE_FALLBACK = 'ko-KR-InJoonNeural'; // 차분한 남성 뉴스 톤 (주인이 고름, 2026-10-14)
const multilingual = (v) => /Multilingual/.test(v);
const EN_VOICE = 'en-US-AndrewNeural'; // 농업영어의 영어 줄 (edge만, 배우는 사람에게 맞게 조금 천천히)
const EN_RATE = '-10%';
const ENDPOINT = 'https://texttospeech.googleapis.com/v1/text:synthesize';

// 녹음 뒤 다듬기(ffmpeg): 차 스피커에서 'ㅅ' 소리가 날카롭지 않게 고음을 낮추고 목소리 몸통을 조금 올린 뒤 스테레오로.
// 녹음은 한쪽 채널(모노)이라 폰에서 효과를 걸면 왼쪽 스피커로만 나오는 차가 있었다 (2026-10-08). 바꾸면 SHAPE를 올린다
const SHAPE = 's1';
const SHAPE_FILTER = 'equalizer=f=250:t=o:w=1.3:g=2,highshelf=f=2500:g=-4.5,highshelf=f=9000:g=-4.5';

function shape(file) {
  const tmp = `${file}.shape.mp3`;
  const r = spawnSync('ffmpeg', ['-y', '-loglevel', 'error', '-i', file, '-af', SHAPE_FILTER, '-ac', '2', '-ar', '24000', '-b:a', '64k', tmp], { timeout: 30e3 });
  if (r.status === 0 && fs.existsSync(tmp) && fs.statSync(tmp).size > 0) { fs.renameSync(tmp, file); return true; }
  fs.rmSync(tmp, { force: true });
  return false;
}

const audioId = (text) => crypto.createHash('sha1').update(text.trim(), 'utf8').digest('hex').slice(0, 16);

// 앱이 읽을 수 있는 줄을 중요한 순서대로: [글자, 묶음, 영어 줄이면 true] (묶음별로 한도를 나눠 쓴다)
function wanted(b) {
  const date = b.dateLabel;
  const out = [];
  const add = (text, kind, en = false) => { if (text && text.trim()) out.push([text.trim(), kind, en]); };
  // 앱은 듣는 시각에 따라 아침(출근길)·저녁(퇴근길) 인사를 고른다: 둘 다 녹음해 둔다
  const evening = b.edition === 'evening';
  add(brief.opening(date, evening), 'fixed');
  add(brief.closing(date, evening), 'fixed');
  add(brief.opening(date, !evening), 'fixed');
  add(brief.closing(date, !evening), 'fixed');
  add(brief.EMPTY, 'fixed');
  // 다음 날 서버 실행이 늦거나 빠지면 앱이 이 원고를 다음 날 날짜로 읽는다: 그 인사·맺음말도 녹음해 둔다
  const next = brief.koreanDate(Date.parse(b.generatedAt) + 24 * 3600e3);
  for (const e of [false, true]) { add(brief.opening(next, e), 'fixed'); add(brief.closing(next, e), 'fixed'); }
  add(brief.STALE, 'fixed');
  add(brief.noNews(date, false), 'fixed');
  add(brief.noNews(date, true), 'fixed');
  for (const sec of b.sections) {
    add(brief.intro(sec.title, 0, 3), 'fixed'); // 먼저 ~부터 전해 드립니다.
    add(brief.intro(sec.title, 1, 3), 'fixed'); // 다음은 ~입니다.
    add(brief.intro(sec.title, 2, 4), 'fixed'); // 이어서 ~입니다.
    add(brief.intro(sec.title, 2, 3), 'fixed'); // 끝으로 ~입니다.
  }
  const items = b.sections.flatMap((sec) => sec.sources.flatMap((src) => src.items.map((it) => ({ sec, src, it }))));
  for (const { sec, it } of items) if (sec.perSourceLabel) add(`${it.source} 소식입니다.`, 'fixed');
  for (const { it } of items) add(brief.sentence(it.spoken), 'headline');
  // 기사 본문은 녹음하지 않는다: 서버는 본문을 받지 않고, 앱이 들을 때 원래 기사에서 받아 폰 음성으로 읽는다 (저작권, 2026-10-18)
  // 제품 공부: 회차마다 기기가 고르므로 모든 회를 녹음해 둔다 (한 번 녹음하면 캐시로 계속 쓴다)
  // product는 1기 기초, product2는 2기. 1기의 소개는 2기가 있으면 두 가지다: 새 앱(basicIntro)과 2기를 모르는 예전 앱(lessonIntro)
  const course = (name) => (b.lessons && b.lessons[name] && b.lessons[name].episodes) || [];
  const second = course('product2');
  for (const ep of [...second, ...course('product')]) {
    add(brief.lessonIntro(ep.n, ep.title), 'lesson');
    for (const line of ep.lines) add(line, 'lesson');
  }
  if (second.length) for (const ep of course('product')) add(brief.basicIntro(ep.n, ep.title), 'lesson');
  // 농업영어: 영어 줄은 영어 목소리로, 한국어 풀이 줄은 같은 한국어 목소리로
  for (const ep of course('english')) {
    for (const line of ep.lines) add(line.en || line.ko, 'lesson', !!line.en);
  }
  const seen = new Set();
  return out.filter(([t]) => (seen.has(t) ? false : seen.add(t)));
}

async function synthesize(text, key, voice) {
  const res = await fetch(`${ENDPOINT}?key=${encodeURIComponent(key)}`, {
    method: 'POST',
    headers: { 'content-type': 'application/json' },
    body: JSON.stringify({ input: { text }, voice: { languageCode: 'ko-KR', name: voice }, audioConfig: { audioEncoding: 'MP3', sampleRateHertz: 24000 } }),
    signal: AbortSignal.timeout(30e3),
  });
  if (!res.ok) {
    const msg = ((await res.json().catch(() => null))?.error?.status) || '';
    const err = new Error(`HTTP ${res.status}${msg ? ' ' + msg : ''}`);
    err.status = res.status;
    throw err;
  }
  const data = await res.json();
  if (!data.audioContent) throw new Error('음성 없음');
  return Buffer.from(data.audioContent, 'base64');
}

const BATCH_MS = 12 * 60e3; // 한 번에 녹음하는 시간
const TOTAL_MS = 16 * 60e3; // 녹음 전체: 배포 단계의 22분(pages.yml) 안에 끝나게. 남은 줄은 폰 음성이 읽고 다음 배포 때 이어서 녹음한다
// edge-tts로 여러 줄을 한 번에 녹음: { id: null(성공) | 오류 }. 파이썬이나 edge-tts가 없으면 예외
function edgeBatch(jobs, voice, ms = BATCH_MS, rate = '+0%') {
  const tmp = path.join(fs.mkdtempSync(path.join(os.tmpdir(), 'edge-')), 'jobs.json');
  fs.writeFileSync(tmp, JSON.stringify(jobs));
  const r = spawnSync('python3', [path.join(__dirname, 'edge_tts_batch.py'), tmp, voice, rate], { encoding: 'utf8', maxBuffer: 16 << 20, timeout: ms });
  if (r.error?.code === 'ETIMEDOUT') return {}; // 시간이 다 되면 그때까지 끝난 파일만 쓴다
  if (r.status !== 0) throw new Error((r.stderr || r.error?.message || `종료 코드 ${r.status}`).trim().split('\n').pop());
  return JSON.parse(r.stdout);
}

// out 폴더에 audio/<id>.mp3를 만들고, 녹음된 줄의 id 목록을 돌려준다 (briefing.json의 audio.ids)
async function record(b, opts) {
  const { out, key = '', cache, log, run, synth = synthesize, batch = edgeBatch } = opts;
  const engine = opts.engine || (key ? 'google' : 'off');
  if (engine === 'off' || (engine === 'google' && !key)) return null;
  const voice = opts.voice || (engine === 'edge' ? EDGE_VOICE : VOICE);
  const budget = opts.budget || (engine === 'edge' ? 250000 : 25000); // edge는 돈이 들지 않지만 배포 시간을 넘기지 않게
  const end = Date.now() + (opts.totalMs || TOTAL_MS);
  const dir = path.join(out, 'audio');
  fs.mkdirSync(dir, { recursive: true });
  if (cache) fs.mkdirSync(cache, { recursive: true });
  const ids = [];
  let spent = 0;
  let fresh = 0;
  let stop = '';
  const todo = [];
  const keep = new Set();
  for (const [text, kind, en] of wanted(b)) {
    if (en && engine !== 'edge') continue; // 영어 목소리는 edge에만 있다: 없으면 앱이 폰 영어 음성으로 읽는다
    const id = audioId(text);
    const name = en ? `${EN_VOICE}-${SHAPE}-${id}.mp3` : `${voice}-p${pron.VERSION}-${SHAPE}-${id}.mp3`; // 읽는 규칙을 바꾸면 다시 녹음 (영어 줄은 규칙을 안 거친다)
    const cached = cache && path.join(cache, name);
    keep.add(name);
    if (cached && fs.existsSync(cached)) {
      fs.copyFileSync(cached, path.join(dir, `${id}.mp3`));
      ids.push(id);
      continue;
    }
    if (spent + text.length > budget) { if (kind === 'fixed' || kind === 'headline') stop = '한도'; continue; }
    spent += text.length;
    todo.push(en
      ? { id, text, file: path.join(dir, `${id}.mp3`), cached, voice: EN_VOICE, rate: EN_RATE }
      : { id, text: pron.say(text, { english: multilingual(voice) }), orig: text, file: path.join(dir, `${id}.mp3`), cached }); // 이름은 쓴 글로, 녹음은 들리는 대로
  }
  let unshaped = 0;
  const done = (job) => {
    if (!shape(job.file)) unshaped++;
    if (job.cached) fs.copyFileSync(job.file, job.cached);
    ids.push(job.id);
    fresh++;
  };
  if (engine === 'edge' && todo.length) {
    try {
      const res = batch(todo.map(({ id, text, file, voice: v, rate }) => ({ id, text, file, ...(v ? { voice: v, rate } : {}) })), voice);
      const errors = [];
      const failed = [];
      const ok = (job) => fs.existsSync(job.file) && fs.statSync(job.file).size > 0;
      for (const job of todo) {
        if (ok(job) && !res[job.id]) done(job);
        else { fs.rmSync(job.file, { force: true }); failed.push(job); }
      }
      // 다국어 음성으로 못 한 줄은 인준 음성(우리말 읽기 규칙)으로 다시: 다음 날 다국어 음성으로 다시 해 보도록 캐시에는 넣지 않는다
      const retry = multilingual(voice) ? failed.filter((j) => !j.voice) : [];
      const left = Math.min(BATCH_MS, end - Date.now());
      const res2 = retry.length && left > 10e3 ? batch(retry.map(({ id, orig, file }) => ({ id, text: pron.say(orig), file })), EDGE_FALLBACK, left) : {};
      let fellBack = 0;
      for (const job of failed) {
        if (retry.includes(job) && ok(job) && !res2[job.id]) { done({ ...job, cached: null }); fellBack++; continue; }
        fs.rmSync(job.file, { force: true });
        errors.push(res2[job.id] || res[job.id] || '시간 초과');
      }
      if (fellBack) log.push(`다국어 음성으로 못 한 ${fellBack}줄은 인준 음성으로 녹음`);
      if (errors.length) log.push(`음성 녹음 실패 ${errors.length}줄 (예: ${errors[0]})`);
      for (const f of fs.readdirSync(dir)) if (f.endsWith('.part')) fs.rmSync(path.join(dir, f), { force: true }); // 받다 만 파일은 올리지 않는다
    } catch (err) {
      log.push(`음성 녹음(edge)을 못 함: ${err.message}`);
    }
  } else if (engine === 'google') {
    await Promise.all(todo.map((job) => run(async () => {
      if (stop === '키') return;
      try {
        fs.writeFileSync(job.file, await synth(job.text, key, voice));
        done(job);
      } catch (err) {
        if (err.status === 400 || err.status === 401 || err.status === 403) {
          if (stop !== '키') log.push(`음성 녹음: 키나 설정 문제로 멈춤 (${err.message})`);
          stop = '키';
        } else log.push(`음성 녹음 실패 (${err.message}): ${job.text.slice(0, 20)}`);
      }
    })));
  }
  // 캐시에는 오늘 쓰는 파일만 남긴다 (어제 기사 녹음은 지운다)
  if (cache) {
    for (const f of fs.readdirSync(cache)) if (!keep.has(f)) fs.rmSync(path.join(cache, f), { force: true });
  }
  if (unshaped) log.push(`녹음 다듬기(ffmpeg)를 못 한 줄 ${unshaped}개: 모노 그대로`);
  log.push(`음성 녹음(${engine} ${voice}): ${ids.length}줄 (새로 ${fresh}줄, ${spent}자)${stop === '한도' ? ' · 한도에 걸려 일부는 폰 음성' : ''}`);
  return ids.length ? { voice, base: 'audio/', ids: ids.sort() } : null;
}

module.exports = { record, wanted, audioId, synthesize, edgeBatch, shape, VOICE, EDGE_VOICE, EDGE_FALLBACK, EN_VOICE };
