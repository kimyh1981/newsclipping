const test = require('node:test');
const assert = require('node:assert/strict');
const { EDITIONS, collect, publish, archive, boosted, decode, googleUrl, earlierKeys, itemKeys, RETRY } = require('../tools/collect.js');
const brief = require('../js/brief.js');

const NOW = Date.parse('2026-10-05T21:00:00Z');
const item = (t, d = 'Mon, 05 Oct 2026 20:00:00 GMT') => `<item><title>${t}</title><link>https://x/${encodeURIComponent(t)}</link><pubDate>${d}</pubDate></item>`;
const feed = (...titles) => `<?xml version="1.0" encoding="UTF-8"?><rss><channel>${titles.map((t) => item(t)).join('')}</channel></rss>`;

test('EUC-KR RSS도 한글로 푼다', () => {
  const xml = '<?xml version="1.0" encoding="EUC-KR"?><rss><title>';
  const euc = Buffer.concat([Buffer.from(xml), Buffer.from([0xb3, 0xf3, 0xbe, 0xf7]), Buffer.from('</title></rss>')]); // 농업
  assert.match(decode(new Uint8Array(euc)), /<title>농업<\/title>/);
  assert.match(decode(new Uint8Array(Buffer.from('<rss>비료</rss>'))), /비료/);
});

test('언론사 RSS가 막히면 구글 뉴스로 대신하고, 섹션끼리 겹치는 기사는 한 번만 읽는다', async (t) => {
  const pages = {
    'https://paper.kr/rss': null, // 403
    [googleUrl('site:paper.kr')]: feed('국회, 예산안 처리 - 신문사'),
    'https://farm.kr/rss': feed('[포토] 들녘', '벼 수확 한창', '쌀값 반등'),
    [googleUrl('비료')]: feed('비료 가격 안정 대책', '국회, 예산안 처리'),
  };
  t.mock.method(globalThis, 'fetch', async (url) => {
    const body = pages[url];
    if (body === undefined) throw new Error('예상 못한 주소 ' + url);
    if (body === null) return new Response('forbidden', { status: 403 });
    return new Response(body, { headers: { 'content-type': 'application/rss+xml' } });
  });
  const config = { sections: [
    { id: 'papers', title: '주요 신문 헤드라인', perSourceLabel: true, limit: 5, sources: [{ id: 'paper', name: '신문사', url: 'https://paper.kr/rss', google: 'site:paper.kr', take: 2 }] },
    { id: 'farm', title: '농업 신문 헤드라인', perSourceLabel: true, limit: 5, sources: [{ id: 'farm', name: '농업신문', url: 'https://farm.kr/rss', take: 1 }] },
    { id: 'fertilizer', title: '비료 관련 뉴스', limit: 5, sources: [{ id: 'fert', name: '구글 뉴스', google: '비료', take: 5 }] },
  ] };
  const b = await collect(config, NOW);
  const sel = brief.select(b);
  assert.deepEqual(sel.map((s) => s.items.map((i) => i.title)), [['국회, 예산안 처리'], ['벼 수확 한창'], ['비료 가격 안정 대책']]);
  assert.equal(sel[0].items[0].source, '신문사');
  assert.ok(b.log.includes('신문사: RSS 실패 (HTTP 403)'));
  assert.ok(b.log.includes('신문사: 구글 1건'));
  assert.match(b.script, /^좋은 아침입니다\. 10월 6일 화요일, 출근길/);
  assert.match(b.script, /농업신문 소식입니다\.\n벼 수확 한창\./);
});

test('RSS가 시간 초과면 한 번 더 받고, 비료 섹션은 비료 기사만 남긴다', async (t) => {
  const { RETRY } = require('../tools/collect.js');
  const saved = RETRY.waits;
  RETRY.waits = [0];
  t.after(() => { RETRY.waits = saved; });
  let calls = 0;
  t.mock.method(globalThis, 'fetch', async () => {
    if (calls++ === 0) throw new TypeError('fetch failed', { cause: { code: 'UND_ERR_CONNECT_TIMEOUT' } });
    return new Response(feed('친환경농자재 생산 확대', 'K-푸드 페스타 개막', '요소비료 수급 안정'));
  });
  const config = { sections: [{ id: 'fertilizer', title: '비료 관련 뉴스', limit: 5, must: '비료|요소|농자재', sources: [{ id: 'newsfm', name: '영농자재신문', url: 'https://www.newsfm.kr/data/rss/news.xml', take: 2 }] }] };
  const b = await collect(config, NOW);
  assert.equal(calls, 2);
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title), ['친환경농자재 생산 확대', '요소비료 수급 안정']);
});

// 한국무역신문: 구글 뉴스 21건 중 18건이 사이트 첫 화면 제목 '한국무역신문, 주간무역'이었다 (2026-10-16)
test('같은 제목이 세 번 이상 나오면 기사가 아니라 사이트 화면으로 보고 뺀다', async (t) => {
  const home = '한국무역신문, 주간무역 - 한국무역신문';
  t.mock.method(globalThis, 'fetch', async () => new Response(feed(home, home, home, 'CPTPP 가입 안 해 수출품 경쟁력 하락 - 한국무역신문', home)));
  const config = { sections: [{ id: 'economy', title: '경제 신문 헤드라인', perSourceLabel: true, limit: 5, sources: [{ id: 'weeklytrade', name: '한국무역신문', google: 'site:weeklytrade.co.kr', take: 2 }] }] };
  const b = await collect(config, NOW);
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title), ['CPTPP 가입 안 해 수출품 경쟁력 하락']);
  assert.ok(b.log.includes('한국무역신문: 같은 제목이 반복된 4건(사이트 화면)을 뺌'));
});

test('하나도 못 가져오면 그 사실을 말해 준다', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => { throw new Error('offline'); });
  const b = await collect({ sections: [{ id: 'a', title: '가', limit: 3, sources: [{ id: 'a', name: '가', url: 'https://a' }] }] }, NOW);
  assert.match(b.script, /뉴스를 가져오지 못했습니다/);
});

test('베트남 섹션: 베트남판 구글 뉴스에서 찾아 제목을 우리말로 옮기고, 영상·엉뚱한 기사는 거른다', async (t) => {
  const q = googleUrl('site:dantri.com.vn phân bón', '3d', 'vi');
  assert.match(q, /hl=vi&gl=VN&ceid=VN:vi$/);
  const ko = { 'Giá phân bón tăng mạnh': '비료 가격 급등', 'Nông dân trúng mùa lúa': '농민들 벼 풍작' };
  let calls = 0;
  t.mock.method(globalThis, 'fetch', async (url) => {
    if (url === q) return new Response(feed('Giá phân bón tăng mạnh - Báo Dân trí', 'Video: Bão số 5 đổ bộ - Báo Dân trí', 'Nông dân trúng mùa lúa - Báo Dân trí', 'Bóng đá: đội tuyển thắng - Báo Dân trí'));
    if (url.startsWith('https://translate.googleapis.com/')) {
      const src = new URL(url).searchParams.get('q').split('\n');
      assert.equal(new URL(url).searchParams.get('sl'), 'vi');
      calls++;
      if (!src.every((t) => ko[t])) return new Response('busy', { status: 503 });
      // 구글 번역처럼 줄마다 조각으로 돌려준다
      return Response.json([src.map((t, i) => [ko[t] + (i < src.length - 1 ? '\n' : ''), t, null, null])]);
    }
    throw new Error('예상 못한 주소 ' + url);
  });
  const config = { sections: [{ id: 'vietnam', title: '베트남 농업과 비료 뉴스', lang: 'vi', limit: 5, hours: 72, must: 'phân bón|nông dân|lúa', sources: [{ id: 'dantri', name: '단찌', google: 'site:dantri.com.vn phân bón', when: '3d', take: 3 }] }] };
  const b = await collect(config, NOW);
  const items = brief.select(b)[0].items;
  assert.deepEqual(items.map((i) => i.title), ['비료 가격 급등', '농민들 벼 풍작']);
  assert.equal(items[0].original, 'Giá phân bón tăng mạnh');
  assert.equal(items[0].source, '단찌');
  assert.match(b.script, /끝으로|먼저/);
  assert.match(b.script, /비료 가격 급등\.\n농민들 벼 풍작\./);
  assert.doesNotMatch(b.script, /[ăâđêôơư]/i);
  assert.equal(calls, 1, '한 언론사의 제목은 한 번에 번역한다');
});

test('구글 번역이 429면 쉬었다가 다시 보내고, 기본 언론사부터 번역한다', async (t) => {
  const { RETRY } = require('../tools/collect.js');
  const saved = RETRY.waits;
  RETRY.waits = [0, 0];
  t.after(() => { RETRY.waits = saved; });
  const order = [];
  let busy = 1;
  t.mock.method(globalThis, 'fetch', async (url) => {
    if (!url.startsWith('https://translate.googleapis.com/')) return new Response(feed(url.includes('extra') ? 'Extra news' : 'Main news'));
    const q = new URL(url).searchParams.get('q');
    if (busy-- > 0) return new Response('', { status: 429 });
    order.push(q);
    return Response.json([[[`번역 ${q.toLowerCase()}`, q]]]); // 소문자: 번역 뒤 남은 영문 이름 고치기(한 번 더 번역)가 끼지 않게
  });
  const b = await collect({ sections: [{ id: 'w', title: '국제', lang: 'en', limit: 5, sources: [
    { id: 'x', name: '추가', url: 'https://extra', default: false },
    { id: 'm', name: '기본', url: 'https://main' },
  ] }] }, NOW);
  assert.deepEqual(order, ['Main news', 'Extra news']);
  assert.deepEqual(b.sections[0].sources.map((s) => s.items.map((i) => i.title)), [['번역 extra news'], ['번역 main news']]);
});

test('번역이 막히면 그 기사는 읽지 않고 기록만 남긴다', async (t) => {
  t.mock.method(globalThis, 'fetch', async (url) => url === 'https://vn' ? new Response(feed('Giá phân bón tăng mạnh')) : new Response('', { status: 503 }));
  const b = await collect({ sections: [{ id: 'vn', title: '베트남', lang: 'vi', limit: 3, sources: [{ id: 'vn', name: '가', url: 'https://vn' }] }] }, NOW);
  assert.equal(b.sections[0].sources[0].items.length, 0);
  assert.ok(b.log.some((l) => l.includes('번역 실패 (HTTP 503)')));
});

test('구글 번역이 계속 429면 그날은 건너뛰고 다른 번역기로 옮긴다', async (t) => {
  const { RETRY } = require('../tools/collect.js');
  const saved = RETRY.waits;
  RETRY.waits = [0];
  t.after(() => { RETRY.waits = saved; });
  const hits = { google: 0, dict: 0 };
  t.mock.method(globalThis, 'fetch', async (url) => {
    if (url.startsWith('https://translate.googleapis.com/')) { hits.google++; return new Response('', { status: 429 }); }
    if (url.startsWith('https://clients5.google.com/')) {
      hits.dict++;
      return Response.json([[`번역 ${new URL(url).searchParams.get('q').toLowerCase()}`, 'en']]);
    }
    return new Response(feed(url.includes('a') ? 'Alpha news' : 'Beta news'));
  });
  const b = await collect({ sections: [{ id: 'w', title: '국제', lang: 'en', limit: 5, sources: [
    { id: 'a', name: '가', url: 'https://a' },
    { id: 'b', name: '나', url: 'https://b', default: false },
  ] }] }, NOW);
  assert.deepEqual(b.sections[0].sources.map((s) => s.items.map((i) => i.title)), [['번역 alpha news'], ['번역 beta news']]);
  assert.equal(hits.google, 2, '429가 두 번 오면 그 뒤로는 구글 번역에 보내지 않는다');
  assert.equal(hits.dict, 2);
  assert.ok(b.log.includes('번역기: google-dict 2번 (429로 막힘: google)'), b.log.join('\n'));
});

test('언론사마다 기사를 따로 담고, 고른 언론사만으로 원고를 만든다 (같은 사건은 한 번만)', async (t) => {
  const pages = {
    'https://a/rss': feed('정부, 비료 가격 안정 대책 발표', '국회 예산안 처리'),
    'https://b/rss': feed('[속보] 정부 비료가격 안정대책 발표', '쌀값 반등', '벼 수확 한창'),
  };
  t.mock.method(globalThis, 'fetch', async (url) => new Response(pages[url] || feed()));
  const config = { sections: [
    { id: 'p', title: '주요 신문 헤드라인', perSourceLabel: true, limit: 5, sources: [{ id: 'a', name: '가신문', url: 'https://a/rss', take: 2 }] },
    { id: 'f', title: '농업 신문 헤드라인', perSourceLabel: true, limit: 5, sources: [{ id: 'b', name: '나신문', url: 'https://b/rss', take: 1, default: false }] },
  ] };
  const b = await collect(config, NOW);
  assert.equal(b.version, 2);
  assert.deepEqual(b.sections[1].sources[0].items.map((i) => i.title), ['[속보] 정부 비료가격 안정대책 발표', '쌀값 반등', '벼 수확 한창'], '언론사마다 take보다 넉넉히 모은다');
  assert.equal(b.sections[1].sources[0].items[0].group, b.sections[0].sources[0].items[0].group);
  assert.deepEqual(brief.defaults(b), ['a']);
  assert.doesNotMatch(b.script, /농업 신문/, '기본값에 없는 섹션은 원고에서 빠진다');
  const both = brief.select(b, ['a', 'b']);
  assert.deepEqual(both[1].items.map((i) => i.title), ['쌀값 반등'], '겹치는 기사는 건너뛰고 take건');
  const onlyB = brief.select(b, ['b']);
  assert.deepEqual(onlyB.map((s) => s.items.map((i) => i.title)), [['[속보] 정부 비료가격 안정대책 발표']]);
  assert.match(brief.script(b, ['b']), /^좋은 아침입니다\. 10월 6일 화요일, 출근길 뉴스 브리핑입니다\.\n\n먼저 농업 신문 헤드라인부터 전해 드립니다\.\n나신문 소식입니다\./);
  assert.match(brief.script(b, []), /뉴스를 가져오지 못했습니다/);
  assert.equal(brief.piece(b, 'b'), '나신문 소식입니다.\n정부 비료가격 안정대책 발표.\n', '아이폰 조각은 언론사 하나만, take건');
  assert.equal(brief.piece(b, 'a'), '가신문 소식입니다.\n정부, 비료 가격 안정 대책 발표.\n국회 예산안 처리.\n');
  assert.equal(brief.piece(b, 'zz'), '');
  assert.equal(brief.iosCode(b), 'open a close');
  assert.equal(brief.iosCode(b, ['b', 'a']), 'open a b close', '화면 순서대로');
});

test('feeds.json: 언론사 id가 모두 있고 겹치지 않으며, 외국 언론은 번역할 언어가 정해져 있다', () => {
  const cfg = JSON.parse(require('fs').readFileSync(require('path').join(__dirname, '..', 'feeds.json'), 'utf8'));
  const ids = cfg.sections.flatMap((s) => s.sources.map((x) => x.id));
  assert.ok(ids.every((id) => /^[a-z0-9-]+$/.test(id)), ids.join());
  assert.equal(new Set(ids).size, ids.length);
  for (const s of cfg.sections) for (const x of s.sources) {
    assert.ok(x.url || x.google, x.id);
    const lang = x.lang || s.lang || 'ko';
    assert.ok(['ko', 'en', 'vi', 'zh', 'ja', 'pt', 'ru', 'id', 'th'].includes(lang), x.id);
    assert.ok(EDITIONS[x.edition || lang], x.id); // 구글 뉴스 나라판이 있어야 한다
  }
  // 섹션 순서 (주인 확정 2026-11-23): 국내 주요 언론 → 국내 농업 언론 → 국내 농업 키워드 → 해외 농업 언론 → 주요 국가 농업 → 해외 농업 키워드 → 해외 주요 언론 → AI (앱이 맨 끝에 세계 비료시장 주간 브리핑)
  assert.deepEqual(cfg.sections.map((s) => s.id), ['papers', 'farm', 'farm-keywords', 'global-agri', 'fert-world', 'agri-keywords', 'world', 'ai']);
});

// 안드로이드 앱(BriefTest.java)도 같은 파일로 같은 원고가 나오는지 확인한다
test('원고 규칙 고정: tests/fixtures의 브리핑으로 기본값·고른 언론사 원고가 기대한 그대로 나온다', () => {
  const fs = require('fs');
  const dir = require('path').join(__dirname, 'fixtures');
  const b = JSON.parse(fs.readFileSync(`${dir}/briefing.json`, 'utf8'));
  for (const [name, sel] of [['default', null], ['b-c-d', ['b', 'c', 'd']], ['none', []]]) {
    const want = `${dir}/script-${name}.txt`;
    if (process.env.UPDATE_FIXTURES) fs.writeFileSync(want, brief.script(b, sel));
    assert.equal(brief.script(b, sel), fs.readFileSync(want, 'utf8'), name);
  }
});

test('전날 원고에 나온 기사(같은 링크나 제목)는 빼고 그다음 기사로 채운다', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => new Response(feed('어제 1면 기사', '오늘 새 기사', '또 다른 새 기사')));
  const config = { sections: [{ id: 'a', title: '가', perSourceLabel: true, limit: 5, sources: [{ id: 'a', name: '가', url: 'https://a', take: 2 }] }] };
  const yesterday = { generatedAt: '2026-10-04T21:00:00Z', sections: [{ sources: [{ items: [{ title: '어제 1면 기사!', link: 'https://other' }] }] }] };
  const earlier = earlierKeys(yesterday, NOW);
  assert.deepEqual(Object.keys(earlier), ['20261005']);
  const b = await collect(config, NOW, '', { earlier });
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title), ['오늘 새 기사', '또 다른 새 기사']);
  assert.ok(b.log.includes('전날과 겹친 기사 1건을 빼고 다음 기사로 채움'));
  assert.deepEqual(b.earlier, earlier); // 다음 날로 넘겨준다
});

test('같은 판을 다시 모을 때 막힌 언론사만 먼젓번 기사로 채운다', async (t) => {
  const config = { sections: [{ id: 'f', title: '농업', perSourceLabel: true, limit: 5, sources: [
    { id: 'a', name: '가', url: 'https://a', take: 2 }, { id: 'b', name: '나', url: 'https://b', take: 2 },
    { id: 'c', name: '다', url: 'https://c', take: 2 }, { id: 'd', name: '라', url: 'https://d', lang: 'en', take: 2 }] }] };
  const serve = (pages) => t.mock.method(globalThis, 'fetch', async (url) => {
    const u = new URL(url);
    if (pages[u.host] === undefined) return new Response('busy', { status: 429 }); // 번역기도 막힘
    return pages[u.host] === null ? new Response('busy', { status: 503 }) : new Response(pages[u.host]);
  });
  const waits = RETRY.waits;
  RETRY.waits = [];
  t.after(() => { RETRY.waits = waits; });
  const src = (id, title) => ({ id, name: id, items: [{ title, spoken: title, link: `https://${id}/1`, body: '본문' }] });
  const live = { generatedAt: new Date(NOW - 3600e3).toISOString(), edition: 'morning', sections: [{ id: 'f', sources: [src('a', '먼젓번 가 기사'), src('b', '먼젓번 나 기사'), src('c', '먼젓번 다 기사'), src('d', '먼젓번 옮긴 기사')] }] };
  serve({ a: feed('새로 받은 가 기사'), b: null, c: feed(), d: feed('Fertilizer prices rise') });
  const titles = (b) => b.sections[0].sources.map((x) => x.items.map((i) => i.title).join());
  const b = await collect(config, NOW, '', { live });
  assert.deepEqual(titles(b), ['새로 받은 가 기사', '먼젓번 나 기사', '', '먼젓번 옮긴 기사']); // 받은 곳은 새것, 기사가 없는 곳은 빈 채로
  assert.ok(b.log.includes('막힌 언론사 2곳은 같은 판의 먼젓번 기사 2건을 그대로 씀'));
  assert.ok(!JSON.stringify(b).includes('본문'));
  assert.ok(b.sections[0].sources.every((x) => !('blocked' in x)));
  // 어제 원고나 다른 판(오후판)의 기사는 쓰지 않는다
  for (const other of [{ ...live, generatedAt: new Date(NOW - 86400e3).toISOString() }, { ...live, edition: 'evening' }, null]) {
    assert.deepEqual(titles(await collect(config, NOW, '', { live: other })), ['새로 받은 가 기사', '', '', '']);
  }
});

test('지난 원고 넘겨받기: 같은 날 다시 배포하면 그날 것은 빼고, 최근 이틀만 남긴다', () => {
  const sameDay = { generatedAt: '2026-10-05T20:00:00Z', earlier: { 20261003: ['t:a'], 20261004: ['t:b'], 20261005: ['t:c'] }, sections: [{ sources: [{ items: [{ title: '오늘 것', link: 'l' }] }] }] };
  assert.deepEqual(earlierKeys(sameDay, NOW), { 20261004: ['t:b'], 20261005: ['t:c'] });
  const prevDay = { generatedAt: '2026-10-05T00:30:00Z', earlier: { 20261004: ['t:b'] }, sections: [{ sources: [{ items: [{ title: 'Hello', original: 'Hello!', link: 'x' }] }] }] };
  assert.deepEqual(earlierKeys(prevDay, NOW), { 20261004: ['t:b'], 20261005: ['l:x', 't:hello'] });
  assert.deepEqual(earlierKeys(null, NOW), {});
  // 오후 원고: 그날 아침 원고의 기사도 뺀다 (<날짜>am). 다음 날 아침에는 전날 아침·오후 것을 모두 뺀다
  const noon = Date.parse('2026-10-05T07:30:00Z'); // 서울 10월 5일 오후 4시 30분
  const morning = { generatedAt: '2026-10-04T20:40:00Z', earlier: { 20261004: ['t:b'] }, sections: [{ sources: [{ items: [{ title: '아침 것', link: 'm' }] }] }] };
  assert.deepEqual(earlierKeys(morning, noon), { 20261004: ['t:b'], '20261005am': ['l:m', 't:아침것'] });
  const evening = { generatedAt: '2026-10-05T08:00:00Z', edition: 'evening', earlier: { 20261004: ['t:b'], '20261005am': ['t:m'] }, sections: [{ sources: [{ items: [{ title: '저녁 것', link: 'e' }] }] }] };
  assert.deepEqual(earlierKeys(evening, noon), { 20261004: ['t:b'], '20261005am': ['t:m'] });
  assert.deepEqual(earlierKeys(evening, Date.parse('2026-10-05T20:40:00Z')), { 20261004: ['t:b'], 20261005: ['l:e', 't:저녁것'], '20261005am': ['t:m'] });
  assert.deepEqual(itemKeys({}), []);
});

test('농업 섹션: 비료·탄소중립·벼·과수 키워드 기사를 언론사 안에서 앞으로 (앞 키워드일수록 먼저, 나머지는 원래 순서)', async (t) => {
  const config = JSON.parse(require('fs').readFileSync(require('path').join(__dirname, '..', 'feeds.json'), 'utf8'));
  const farm = config.sections.find((s) => s.id === 'farm');
  const patterns = farm.boost.map((p) => new RegExp(p, 'i'));
  const titles = ['농협 조합장 선거', '쌀값 하락에 농가 시름', '미생물 비료 신제품 출시', '한우 수급 점검', '탄소중립 농업 확대'];
  assert.deepEqual(boosted(patterns, titles.map((title) => ({ title }))).map((i) => i.title),
    ['미생물 비료 신제품 출시', '탄소중립 농업 확대', '쌀값 하락에 농가 시름', '농협 조합장 선거', '한우 수급 점검']);
  t.mock.method(globalThis, 'fetch', async () => new Response(feed('농협 조합장 선거', '한우 수급 점검', '과수 냉해 대책')));
  const b = await collect({ sections: [{ id: 'farm', title: '농업', boost: farm.boost, limit: 5, sources: [{ id: 'a', name: '가', url: 'https://a', take: 2 }] }] }, NOW);
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title).slice(0, 2), ['과수 냉해 대책', '농협 조합장 선거']);
});

test('지난 원고 보관: 오늘 것과 사이트에 있던 지난 날짜를 합쳐 최근 7일만 archive/에 남긴다', async () => {
  const fs = require('fs');
  const path = require('path');
  const out = fs.mkdtempSync(path.join(require('os').tmpdir(), 'arch-'));
  const site = 'https://kimyh1981.github.io/newsclipping/archive/';
  const old = Object.fromEntries(['20260926', '20260927', '20260928', '20260929', '20260930', '20261001', '20261002', '20261003', '20261004']
    .map((d) => [d, { dateLabel: d, generatedAt: 'x', sections: [] }]));
  const files = { [`${site}index.json`]: JSON.stringify({ days: Object.keys(old).map((ymd) => ({ ymd })) }) };
  for (const [d, b] of Object.entries(old)) files[`${site}${d}.json`] = JSON.stringify(b);
  delete files[`${site}20261003.json`]; // 받지 못한 날은 건너뛴다
  const getText = async (url) => { if (!(url in files)) throw new Error('404'); return files[url]; };
  const live = { generatedAt: '2026-10-04T22:00:00Z', dateLabel: '10월 5일', sections: [], audio: {}, earlier: {} }; // 서울 10월 5일
  const b = { generatedAt: '2026-10-05T21:00:00Z', dateLabel: '10월 6일', sections: [], audio: { ids: [] }, earlier: { x: [] } };
  const list = await archive(out, b, live, NOW, getText);
  assert.deepEqual(list.map((d) => d.ymd), ['20261006', '20261005', '20261004', '20261002', '20261001', '20260930', '20260929']);
  const saved = JSON.parse(fs.readFileSync(path.join(out, 'archive', '20261006.json'), 'utf8'));
  assert.equal(saved.audio, undefined); // 녹음·겹침 열쇠는 보관하지 않는다
  assert.equal(saved.earlier, undefined);
  assert.equal(JSON.parse(fs.readFileSync(path.join(out, 'archive', 'index.json'), 'utf8')).days[0].label, '10월 6일');
  assert.ok(!fs.existsSync(path.join(out, 'archive', '20260928.json')));
});

test('지난 원고 보관: 예전 원고에 든 기사 본문(summary·body·say)은 모두 지우고 다시 올린다', async () => {
  const fs = require('fs');
  const path = require('path');
  const out = fs.mkdtempSync(path.join(require('os').tmpdir(), 'arch-'));
  const site = 'https://kimyh1981.github.io/newsclipping/archive/';
  const withBody = (d) => ({ dateLabel: d, generatedAt: 'x', sections: [{ id: 's', sources: [{ id: 'a', items: [
    { title: '옛 기사', link: 'https://a/1', source: '가', group: 'g0', summary: '요약 문장.', body: '본문 문장.', say: ['본문 문장.'], bodyElsewhere: true },
  ] }] }] });
  const files = { [`${site}index.json`]: JSON.stringify({ days: [{ ymd: '20261004' }] }), [`${site}20261004.json`]: JSON.stringify(withBody('10월 4일')) };
  const getText = async (url) => { if (!(url in files)) throw new Error('404'); return files[url]; };
  const live = { ...withBody('10월 5일'), generatedAt: '2026-10-04T22:00:00Z', audio: {} };
  const b = { ...withBody('10월 6일'), generatedAt: '2026-10-05T21:00:00Z' };
  const list = await archive(out, b, live, NOW, getText);
  assert.deepEqual(list.map((d) => d.ymd), ['20261006', '20261005', '20261004']);
  for (const d of ['20261006', '20261005', '20261004']) {
    const text = fs.readFileSync(path.join(out, 'archive', `${d}.json`), 'utf8');
    assert.doesNotMatch(text, /요약 문장|본문 문장|"summary"|"body"|"say"|bodyElsewhere/, d);
    assert.deepEqual(JSON.parse(text).sections[0].sources[0].items[0], { title: '옛 기사', link: 'https://a/1', source: '가', group: 'g0' });
  }
  assert.ok(b.sections[0].sources[0].items[0].summary, '오늘 원고 객체 자체는 건드리지 않는다');
});

test('고른 언론사가 섹션 한도보다 많아도 언론사마다 한 건씩은 나온다 (돌아가며 고름)', () => {
  const it = (t) => ({ title: t, spoken: t, group: t });
  const src = (id, ...titles) => ({ id, name: id, take: 3, default: true, items: titles.map(it) });
  const b = { generatedAt: '2026-10-12T00:00:00Z', sections: [{ id: 'f', title: '농업', limit: 3, sources: [src('a', 'a1', 'a2', 'a3'), src('b', 'b1', 'b2'), src('c'), src('d', 'd1'), src('e', 'e1', 'e2')] }] };
  assert.deepEqual(brief.select(b, ['a', 'b', 'c', 'd', 'e'])[0].items.map((x) => x.title), ['a1', 'a2', 'b1', 'd1', 'e1'], '기사 있는 언론사 넷 모두, 언론사 순서대로 (한도는 고른 언론사 수만큼)');
  assert.deepEqual(brief.select(b, ['a', 'b'])[0].items.map((x) => x.title), ['a1', 'a2', 'b1'], '한도 안에서 앞 언론사가 한 건 더');
});


test('홍보성 기사(행사·대회·기부)는 원고에서 아예 빠진다', async (t) => {
  t.mock.method(globalThis, 'fetch', async () => new Response(feed('농협 파크골프 대회 열려', '쌀값 반등', '지역 축제 성황', '비료값 안정')));
  const config = { sections: [{ id: 'f', title: '농업 신문 헤드라인', limit: 5, promo: ['축제|대회|기부'], sources: [{ id: 'a', name: '가신문', url: 'https://a/rss', take: 4 }] }] };
  const b = await collect(config, NOW);
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title), ['쌀값 반등', '비료값 안정']);
});

test('국가별 비료 섹션: 같은 말을 쓰는 다른 나라판(edition)에서 찾고, latest면 최신 기사부터', async (t) => {
  assert.match(googleUrl('urea', '2d', 'IN'), /hl=en-IN&gl=IN&ceid=IN:en$/);
  assert.match(googleUrl('ureia', '2d', 'BR'), /gl=BR&ceid=BR:pt-419$/);
  const q = googleUrl('비료값', '2d', 'ko');
  const old = item('비료값 오른다', 'Mon, 05 Oct 2026 08:00:00 GMT');
  const fresh = item('비료값 내린다', 'Mon, 05 Oct 2026 20:00:00 GMT');
  t.mock.method(globalThis, 'fetch', async (url) => {
    if (url !== q) throw new Error('예상 못한 주소 ' + url);
    return new Response(`<rss><channel>${old}${fresh}</channel></rss>`, { headers: { 'content-type': 'application/rss+xml' } });
  });
  const b = await collect({ sections: [{ id: 'fert-world', title: '국가별 비료 시장 뉴스', limit: 5, latest: true, sources: [{ id: 'fw-kr', name: '한국', google: '비료값', when: '2d', take: 2, mix: true }] }] }, NOW);
  assert.deepEqual(b.sections[0].sources[0].items.map((it) => it.title), ['비료값 내린다', '비료값 오른다']);
});

test('서버는 기사 본문을 받지 않는다: 제목·언론사·원래 기사 주소만 남기고, 구글 뉴스 주소는 원래 기사 주소로 바꾼다', async (t) => {
  const g = (id, title) => `<item><title>${title} - 가신문</title><link>https://news.google.com/rss/articles/${id}?oc=5</link><pubDate>Mon, 05 Oct 2026 20:00:00 GMT</pubDate></item>`;
  const q = googleUrl('비료');
  t.mock.method(globalThis, 'fetch', async (url, init) => {
    if (url === 'https://a/rss') return new Response(feed('쌀값 반등 소식', '벼 수확 한창'));
    if (url === q) return new Response(`<rss><channel>${g('CBMiONE', '비료 가격 안정 대책')}${g('CBMiTWO', '요소비료 수입 확대')}</channel></rss>`);
    if (url === 'https://news.google.com/_/DotsSplashUi/data/batchexecute') {
      const id = decodeURIComponent(init.body).match(/\\"(CBMi\w+)\\"/)[1];
      return new Response(`)]}'\n\n${JSON.stringify([['wrb.fr', 'Fbv4je', JSON.stringify(['garturlres', `https://farm.kr/${id}`, 1])]])}`);
    }
    throw new Error('예상 못한 주소 ' + url);
  });
  const pages = [];
  const getPage = async (url) => { pages.push(url); return '<div data-n-a-sg="S" data-n-a-ts="1"></div><article><p>본문은 받아도 쓰지 않는다</p></article>'; };
  const b = await collect({ sections: [
    { id: 'farm', title: '농업', limit: 5, sources: [{ id: 'a', name: '가', url: 'https://a/rss', take: 2 }] },
    { id: 'fert', title: '비료', limit: 5, sources: [{ id: 'f', name: '비료 검색', google: '비료', take: 2 }] },
  ] }, NOW, '', { linkLimit: 50, getPage });
  const items = b.sections.flatMap((s) => s.sources.flatMap((x) => x.items));
  for (const it of items) for (const k of ['summary', 'body', 'say', 'bodyElsewhere']) assert.ok(!(k in it), `${k}가 남음: ${it.title}`);
  assert.doesNotMatch(JSON.stringify(b), /본문은 받아도/);
  assert.deepEqual(b.sections[1].sources[0].items.map((i) => i.link), ['https://farm.kr/CBMiONE', 'https://farm.kr/CBMiTWO']);
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.link), ['https://x/' + encodeURIComponent('쌀값 반등 소식'), 'https://x/' + encodeURIComponent('벼 수확 한창')]);
  assert.ok(pages.every((u) => u.startsWith('https://news.google.com/rss/articles/')), '구글 뉴스 기사만 요청한다');
  assert.equal(pages.length, 2);
  assert.ok(b.log.includes('원래 기사 주소: 구글 뉴스 기사 2건 중 2건'));
});

test('오후 원고(서울 낮 12시 이후): 네이버 언론사는 많이 본 뉴스로, 섹션 이름·인사도 저녁으로', async (t) => {
  const pm = Date.parse('2026-10-06T07:30:00Z'); // 서울 10월 6일 오후 4시 30분
  const ranking = '<title>한겨레 :: 네이버뉴스</title><ul class="press_ranking_list"><li><a href="https://n.news.naver.com/article/028/1"><strong class="list_title">오후에 가장 많이 본 기사입니다</strong></a></li></ul>';
  const seen = [];
  t.mock.method(globalThis, 'fetch', async (url) => { seen.push(url); return new Response(ranking); });
  const b = await collect({ sections: [{ id: 'papers', title: '주요 신문 헤드라인', limit: 3, sources: [{ id: 'hani', name: '한겨레', naver: '028', front: true }] }] }, pm);
  assert.equal(b.edition, 'evening');
  assert.ok(seen.includes('https://media.naver.com/press/028/ranking?type=popular'));
  assert.equal(b.sections[0].title, '주요 신문 많이 본 뉴스');
  assert.deepEqual(b.sections[0].sources[0].items.map((i) => i.title), ['오후에 가장 많이 본 기사입니다']);
  assert.match(b.script, /^안녕하세요\. 10월 6일 화요일 저녁, 퇴근길 뉴스 브리핑입니다\.\n/);
  assert.match(b.script, /지금까지 10월 6일 화요일 저녁 뉴스였습니다\./);
});

// 번역한 제목에 남은 영문 이름은 이름만 한 번 더 번역기로 (2026-11-09: 'No. 4 Notre Dame이 … Miami를')
test('번역 뒤 남은 영문 이름은 한글 소리로, 사전이 읽는 말·한글이 아닌 답은 그대로', async () => {
  const { leftoverNames, applyNames, nameSounds } = require('../tools/collect.js');
  const titles = ['미국, No. 4 Notre Dame이 No. 1 Miami를 31-24로 꺾었습니다.', 'Google과 OpenAI, 그리고 Barry Fisher'];
  assert.deepEqual(leftoverNames(titles), ['Barry Fisher', 'Notre Dame', 'Miami']); // No·Google·OpenAI는 사전이 읽는다
  // 'My name is …' 틀: 배리 피셔·노터데임은 소리로, Miami는 영문으로 돌아온다 → 이름째 다시 보내면 '마이애미'
  const fake = async (text) => text.split('\n').map((line) => {
    const m = line.match(/^My name is (.+)\.$/);
    if (m) return `내 이름은 ${{ 'Barry Fisher': '배리 피셔', 'Notre Dame': '노터데임', Miami: 'Miami' }[m[1]]}입니다.`;
    return { Miami: '마이애미' }[line] || line;
  }).join('\n');
  const out = await nameSounds(titles, 'en', fake);
  assert.equal(out[0], '미국, No. 4 노터데임이 No. 1 마이애미를 31-24로 꺾었습니다.');
  assert.equal(out[1], 'Google과 OpenAI, 그리고 배리 피셔');
  // 이름째 보냈더니 뜻으로 옮긴 답('아파요')은 쓰지 않는다
  const meaning = async (text) => text.split('\n').map((line) => (line.startsWith('My name is') ? '내 이름은 Jalen Hurts입니다.' : '잘렌 아파요')).join('\n');
  assert.deepEqual(await nameSounds(['Jalen Hurts와 재계약'], 'en', meaning), ['Jalen Hurts와 재계약']);
  assert.equal(applyNames('Mia와 Miami', new Map([['Mia', '미아']])), '미아와 Miami'); // 낱말 경계에서만
  assert.deepEqual(await nameSounds(['이름 없음'], 'en', async () => { throw new Error('x'); }), ['이름 없음']);
});

// 2027-01-01: 읽는 규칙을 바꾼 배포에서 녹음만 16분. 제한 시간에 끊기면 원고 없이 사이트가 올라갈 뻔했다
test('녹음이 도중에 끊겨도 원고·지난 원고는 이미 저장돼 있고, 제품 공부 원문은 파일에 없다', async (t) => {
  const fs = require('fs');
  const path = require('path');
  const os = require('os');
  t.mock.method(globalThis, 'fetch', async () => new Response(feed('쌀값 오름')));
  const out = fs.mkdtempSync(path.join(os.tmpdir(), 'publish-'));
  const b = { ...(await collect({ sections: [{ id: 'a', title: '가', limit: 3, sources: [{ id: 'a', name: '가', url: 'https://a' }] }] }, NOW)), lessonsEnc: 'LOCKED' };
  const read = (f) => fs.readFileSync(path.join(out, f), 'utf8');
  const getText = async () => { throw new Error('없음'); };
  const killed = publish(out, b, null, NOW, getText, async () => {
    for (const f of ['briefing.json', 'briefing.txt', 'latest.json', 'archive/index.json', 'ios/open.txt']) assert.ok(fs.existsSync(path.join(out, f)), f);
    const saved = JSON.parse(read('briefing.json'));
    assert.equal(saved.generatedAt, b.generatedAt);
    assert.equal(saved.audio, null);
    assert.equal(saved.lessonsEnc, 'LOCKED');
    throw new Error('끊김');
  });
  await assert.rejects(killed, /끊김/);
  assert.equal(JSON.parse(read('briefing.json')).generatedAt, b.generatedAt);
  // 끝까지 가면 녹음 목록이 더해진다
  const kept = await publish(out, b, null, NOW, getText, async () => ({ voice: 'v', base: 'audio/', ids: ['a'] }));
  assert.deepEqual(JSON.parse(read('briefing.json')).audio.ids, ['a']);
  assert.equal(kept.length, 1);
  assert.ok(!fs.existsSync(path.join(out, 'briefing.tmp')));
  await assert.rejects(publish(out, { ...b, lessons: { product: {} } }, null, NOW, getText, async () => null), /원문은 올리지 않는다/);
});
