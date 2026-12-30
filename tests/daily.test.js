const test = require('node:test');
const assert = require('node:assert');
const crypto = require('crypto');
const fs = require('fs');
const daily = require('../tools/daily.js');
const lock = require('../tools/lessons-crypt.js');

// 매일 농업 브리핑: 클라우드는 잠그기만 하고, 사내 코드를 가진 수집기만 열어 오늘 것만 싣는다 (2026-12-30)
const titles = ['수확기 산지쌀값 20kg 5만7,614원…지난해 수준', '대동, 회생절차 신청에 정부 긴급 대응반 구성', 'India rules out urea price hike'];
const text = (s) => `${s} `.repeat(Math.ceil(80 / (s.length + 1))).trim();
const doc = (over = {}) => ({
  title: daily.TITLE, date: '2026-12-31',
  segments: [
    { name: '오늘의 한 줄', text: text('한 줄로 말씀드리면, 쌀값은 큰 변화가 없습니다.') },
    { name: '국내', text: text('국내입니다. 산지 쌀값은 20킬로그램에 5만 7,614원입니다.') },
    { name: '해외', text: text('해외입니다. 인도 정부는 요소값을 올리지 않겠다고 했습니다.') },
  ],
  ...over,
});

test('원고 검사: 제대로 쓴 것은 통과하고, 베낀 제목·지어낸 숫자·약효 표현·영문·꼭지 순서는 걸린다', () => {
  assert.deepEqual(daily.problems(doc(), titles), []);
  const withText = (t) => { const d = doc(); d.segments[1].text += ` ${t}`; return daily.problems(d, titles).join('\n'); };
  assert.match(withText('대동 회생절차 신청에 정부 긴급 대응반 구성'), /그대로 옮긴/);
  assert.match(withText('가격은 38퍼센트 올랐습니다.'), /제목에 없는 숫자: 38/);
  assert.match(withText('병을 예방합니다.'), /약효/);
  assert.match(withText('자세한 것은 Qwzx 입니다.'), /영문/);
  const swapped = doc(); swapped.segments.reverse();
  assert.match(daily.problems(swapped, titles).join('\n'), /순서/);
  assert.match(daily.problems(doc({ segments: doc().segments.slice(0, 1) }), titles).join('\n'), /길이/);
  assert.ok(daily.problems({}, titles).length);
});

test('공개 열쇠로 잠근 것은 여는 열쇠로만 풀리고, 저장소의 열쇠 짝은 사내 코드 없이는 열리지 않는다', () => {
  const k = crypto.generateKeyPairSync('rsa', { modulusLength: 2048, publicKeyEncoding: { type: 'spki', format: 'pem' }, privateKeyEncoding: { type: 'pkcs8', format: 'pem' } });
  const box = daily.seal(doc(), k.publicKey);
  assert.deepEqual(daily.open(box, k.privateKey), doc());
  assert.ok(!JSON.stringify(box).includes('쌀값'));
  box.data = box.data.replace(/^./, (c) => (c === 'A' ? 'B' : 'A'));
  assert.throws(() => daily.open(box, k.privateKey)); // 손댄 것
  assert.match(fs.readFileSync(daily.PUBLIC, 'utf8'), /^-----BEGIN PUBLIC KEY/);
  const priv = fs.readFileSync(daily.PRIVATE, 'utf8');
  assert.ok(!/PRIVATE KEY/.test(priv));
  assert.throws(() => lock.open(JSON.parse(priv), 'test-code'));
});

test('수집기는 오늘 것만 싣고, 못 받거나 못 풀면 까닭만 적고 비워 둔다 (앱은 제목을 읽는다)', async () => {
  const now = Date.parse('2026-12-31T05:10:00+09:00');
  const file = JSON.stringify({ date: '2026-12-31', box: daily.seal(doc(), fs.readFileSync(daily.PUBLIC, 'utf8')) });
  const run = async (get, at, code) => { const log = []; return [await daily.fetchDaily(get, at, code, log), log.join('\n')]; };
  let [got, log] = await run(async () => { throw Object.assign(new Error('x'), { status: 404 }); }, now, 'test-code');
  assert.equal(got, null); assert.match(log, /404/);
  [got, log] = await run(async () => file, now + 864e5, 'test-code');
  assert.equal(got, null); assert.match(log, /2026-12-31분/);
  [got, log] = await run(async () => file, now, '');
  assert.equal(got, null); assert.match(log, /LESSON_CODE/);
  [got, log] = await run(async () => file, now, 'wrong-code');
  assert.equal(got, null); assert.match(log, /풀지 못함/);
  assert.ok(!log.includes('쌀값'), '공개 기록에 원고가 남으면 안 된다');
});
