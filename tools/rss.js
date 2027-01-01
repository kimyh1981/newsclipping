/*
 * RSS·Atom 읽기와 아침 브리핑 원고 만들기. 네트워크 없이 동작하는 순수 함수만 둔다 (테스트 대상).
 */

const brief = require('../js/brief.js');

const ENTITIES = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: ' ', middot: '·', hellip: '…', lsquo: '‘', rsquo: '’', ldquo: '“', rdquo: '”' };

function decodeEntities(s) {
  return s.replace(/&(#x[0-9a-f]+|#\d+|[a-z]+);/gi, (m, e) => {
    if (e[0] === '#') {
      const n = e[1] === 'x' || e[1] === 'X' ? parseInt(e.slice(2), 16) : parseInt(e.slice(1), 10);
      return Number.isFinite(n) ? String.fromCodePoint(n) : m;
    }
    return ENTITIES[e.toLowerCase()] ?? m;
  });
}

// 태그 안 텍스트: CDATA를 풀고, 엔티티를 풀고, 남은 HTML 태그를 지운다
function text(raw) {
  if (raw == null) return '';
  let s = raw.replace(/<!\[CDATA\[([\s\S]*?)\]\]>/g, '$1');
  s = decodeEntities(s);
  s = s.replace(/<[^>]+>/g, ' ');
  return decodeEntities(s).replace(/\s+/g, ' ').trim();
}

function tag(block, name) {
  const m = block.match(new RegExp(`<${name}(?:\\s[^>]*)?>([\\s\\S]*?)</${name}>`, 'i'));
  return m ? m[1] : null;
}

// RSS 2.0의 <item>과 Atom의 <entry>를 모두 읽는다
function parseFeed(xml) {
  const items = [];
  const blocks = xml.match(/<item[\s>][\s\S]*?<\/item>/gi) || xml.match(/<entry[\s>][\s\S]*?<\/entry>/gi) || [];
  for (const b of blocks) {
    const title = text(tag(b, 'title'));
    if (!title) continue;
    let link = text(tag(b, 'link'));
    if (!link) {
      const href = b.match(/<link[^>]*href="([^"]+)"/i);
      if (href) link = decodeEntities(href[1]);
    }
    const when = text(tag(b, 'pubDate') || tag(b, 'published') || tag(b, 'updated') || tag(b, 'dc:date'));
    // '2026-10-15 19:14:55'처럼 시간대가 없으면 한국 시간 (서버는 UTC라 그대로 읽으면 9시간 늦어진다)
    const local = /^\d{4}-\d{2}-\d{2}[ T]\d{2}:\d{2}(:\d{2})?$/.test(when) ? when.replace(' ', 'T') + '+09:00' : when;
    const t = when ? Date.parse(local) : NaN;
    items.push({
      title,
      link,
      source: text(tag(b, 'source')),
      publishedAt: Number.isFinite(t) ? new Date(t).toISOString() : null,
    });
  }
  return items;
}

// 사진·영상·부고·인사 같은 기사는 귀로 들어도 소용이 없다
const SKIP = /\[(포토|사진|영상|그래픽|카드뉴스|부고|인사|게시판|운세|오늘의 운세|만평|TV|동영상)\]|^(부고|인사|게시판|오늘의 운세)\b|포토뉴스|\[포토\]/;

// 일본어판·영문판 기사(한글이 거의 없는 제목)도 뺀다. 번역할 외국어 섹션(lang)은 한글 검사 대신 영상·사진 기사만 거른다
const SKIP_FOREIGN = /^\s*(video|clip|ảnh|infographic|emagazine|podcast)\b|\[(video|clip|ảnh|infographic)\]|рубрика\s*«/i; // рубрика «…»: 러시아 언론사의 분류 목록 화면

// 검색 결과에 섞여 드는 광고·도박 글 (2026-10-12 '…핑카지노'가 농업 섹션에 들어옴)
const SPAM = /카지노|바카라|토토사이트|슬롯사이트|먹튀|홀덤|casino|baccarat/i;

function skip(title, lang = 'ko') {
  if (SPAM.test(title)) return true;
  if (lang !== 'ko') return SKIP_FOREIGN.test(title);
  if (/[\u3040-\u30ff]/.test(title)) return true;
  // 날짜·숫자를 빼고 우리말이 네 글자도 안 되면 제목이 아니다 ('4월 1일, 4월 31일.' 같은 것)
  const hangul = (title.replace(/\d+\s*(년|월|일|시|분|호|면)/g, '').match(/[가-힣]/g) || []).length;
  return hangul < 4 || SKIP.test(title);
}

// 구글 뉴스 제목 끝의 " - 언론사"를 떼어 낸다
function splitGoogleSource(title, source) {
  if (source && title.endsWith(' - ' + source)) return title.slice(0, -(source.length + 3)).trim();
  return title.replace(/ - [^-]{1,20}$/, '').trim();
}

// 구글 검색이 아닌 모음 피드도 제목 끝에 언론사 이름을 붙인다: '…로 뚝 - 머니투데이'를 그대로 읽었다 (2026-11-26).
// 언론사 이름꼴(…투데이·일보·신문·뉴스·경제·방송·미디어·타임스·데일리·TV·닷컴)일 때만 뗀다: '다시보기 - 2026년 11월 26일'은 그대로
// 띄어 쓰지 않은 꼴과 '섹션ㅣ언론사' 꼴도: '직접 요구-사회ᅵ한국일보' (2026-11-27)
const OUTLET_TAIL = /\s*[-–—|ᅵㅣ丨｜]\s*(?:[가-힣]{1,4}\s*[|ᅵㅣ丨｜]\s*)?[^-–—|ᅵㅣ丨｜]{1,14}(?:투데이|일보|신문|뉴스|경제|방송|미디어|타임스|데일리|TV|닷컴|저널|포스트)$/;
function stripOutletTail(title) {
  return title.replace(OUTLET_TAIL, '').trim();
}

// 제목에 흔한 한자 약칭: 음성이 '날 일'처럼 읽지 않게 우리말로 바꾼다
const HANJA = [['與野', '여야'], ['秋', '추'], ['尹', '윤'], ['李', '이'], ['文', '문'], ['朴', '박'], ['日', '일본'], ['美', '미국'], ['中', '중국'], ['北', '북한'], ['韓', '한국'], ['英', '영국'], ['獨', '독일'], ['佛', '프랑스'], ['露', '러시아'], ['印', '인도'], ['濠', '호주'], ['與', '여당'], ['野', '야당'], ['靑', '청와대'], ['檢', '검찰'], ['軍', '군'], ['銀', '은행'], ['株', '주식'], ['百', '백화점'], ['女', '여성'], ['男', '남성'], ['前', '전'], ['現', '현'], ['新', '신'], ['故', '고'], ['弗', '달러'], ['來', '래'], ['兆', '조'], ['億', '억'], ['比', '비'], ['對', '대'], ['稅', '세'], ['車', '차'], ['證', '증권'], ['社', '사'], ['黨', '당'], ['號', '호'],
  ['曺', '조'], ['曹', '조'], ['趙', '조'], ['鄭', '정'], ['崔', '최'], ['張', '장'], ['姜', '강'], ['吳', '오'], ['宋', '송'], ['洪', '홍'], ['安', '안'], ['黃', '황'], ['伊', '이탈리아'], ['加', '캐나다'], ['泰', '태국'], ['臺', '대만'],
  ['發', '발'], ['月', '월'], ['公', '공'], ['像', '상'], ['反', '반'], ['脫', '탈'], ['親', '친'], ['大', '대'], ['詩', '시'], ['協', '협회'], ['戰', '전'], ['企', '기업'], ['外', '외'], ['法', '법'], ['農', '농'], ['市', '시'], ['道', '도'], ['民', '민'], ['官', '관'], ['學', '학'],
  ['高', '고'], ['低', '저'], ['最', '최'], ['無', '무'], ['有', '유'], ['超', '초'], ['逆', '역'], ['非', '비'], ['假', '가'], ['眞', '진'], ['生', '생'], ['死', '사'], ['强', '강'], ['弱', '약'], ['重', '중'], ['老', '노'], ['電', '전기']];
// 나라 약칭이 이어지면 한 글자씩: 美中 미중, 韓美日 한미일, 對中 대중, 訪美 방미 (미국중국으로 읽었다, 2026-12-31)
const SHORT = { 韓: '한', 美: '미', 日: '일', 中: '중', 北: '북', 露: '러', 英: '영', 佛: '불', 獨: '독', 印: '인', 對: '대', 訪: '방', 駐: '주', 反: '반', 親: '친' };
/** 한자 약칭을 우리말로 */
function hanja(s) {
  s = s.replace(/(\d)(日|月|中|億|兆|號)/g, (m, d, h) => d + { 日: '일', 月: '월', 中: '중', 億: '억', 兆: '조', 號: '호' }[h]);
  s = s.replace(/中企/g, '중소기업').replace(/([對脫])中/g, (m, c) => (c === '對' ? '대중국' : '탈중국')) // 대중(大衆)으로 들린다
    .replace(/(?<=[韓美日中北露英佛獨印])\s?·\s?(?=[韓美日中北露英佛獨印])/g, ''); // 美·中 → 미중
  s = s.replace(/[韓美日中北露英佛獨印對訪駐反親]{2,}/g, (m) => [...m].map((c) => SHORT[c]).join(''));
  s = s.replace(/(?<=[가-힣]\s?)(?<!(?:한|는|은|인|쥔|된|운|린|던|간|온|킨|낸|른|친|진|든|준|본)\s?)中(?=\s*(?:…|$))/g, '중'); // 수사 中 → 수사 중. '희토류 쥔 中…'은 중국
  s = s.replace(/金(?=[가-힣])/g, '금').replace(/金/g, '김'); // 金값 금값, 金 "…" 김 (정치인 성)
  for (const [h, k] of HANJA) s = s.split(h).join(k);
  return s;
}

// 큰따옴표로 옮긴 말 앞뒤에서 잠깐 쉰다: 北 "韓 자작극" 발뺌 → 북한, 한국 자작극, 발뺌.
// 뒤에 조사가 붙으면('…'라고) 뒤는 붙여 읽는다. 짧은 강조 낱말과 작은따옴표는 그냥 지운다
function quotes(s) {
  s = s.replace(/["“]([^"“”]{1,200})["”](?=([가-힣]?))/g, (m, inner, next) => {
    if (!/[다라요것까야죠나며고]$|,/.test(inner.trim()) && inner.trim().length < 10) return inner; // "통상 협력"처럼 짧은 낱말은 강조라 그냥 읽는다
    return `, ${inner}${next ? '' : ', '}`;
  });
  return s.replace(/[‘’"'`“”]/g, '');
}

// 소리 내어 읽기 좋게 다듬는다: 말머리, (종합), 따옴표, 말줄임표, 기호
function spoken(title) {
  let s = hanja(title.replace(/(?<=[가-힣])\([\u4e00-\u9fff]+\)/g, '').replace(/[\u200b-\u200f\u2060\ufeff\u00ad]/g, '').replace(/[ㆍᆞ‧⋅・･∙•]/g, '·').normalize('NFKC')); // 호환용 한자(U+F900대)·전각 문자를 보통 글자로
  s = s.replace(/\[[^\]]{1,12}\]|【[^】]{1,12}】|<[^>]{1,12}>|〈[^〉]{1,12}〉/g, ' ');
  s = s.replace(/\((종합|종합\d*보|\d+보|속보|단독|상보|영상|사진|포토|인터뷰|르포|일문일답)[^)]{0,6}\)/g, ' ');
  s = s.replace(/^\s*(속보|단독)\s*[:|]?\s*/, ' ');
  s = quotes(s);
  s = s.replace(/\s+:\s+|(?<=[가-힣])\s*:\s+/g, ', '); // '두리안 수확 : 규모' → 쉼
  s = s.replace(/…|⋯|\.{2,}|[—―]{2,}/g, ', ');
  s = s.replace(/(?<![\d·])\d{1,3}(?:\s?·\s?\d{1,3}){2,}(?!\d)/g, (m) => m.replace(/\s?·\s?/g, ', ')); // 9·10·15·21, 11·8·7세는 하나씩
  // ↓3% → 3% 하락: 숫자에 붙은 화살표는 숫자 뒤에서 (2026-12-31)
  s = s.replace(/(?<![\d%])([↑↓])(\d[\d,.]*\s?(?:%p|%|[조억만천]*(?:원|달러|톤|명|포인트)?))/g, (m, a, n) => ` ${n.trim()} ${a === '↑' ? '상승' : '하락'} `);
  s = s.replace(/↑/g, ' 상승 ').replace(/↓/g, ' 하락 ').replace(/[→⇒]/g, ', ');
  // 가운뎃점: 한 글자끼리는 붙여 읽고(한·미 → 한미), 낱말 사이는 쉼표처럼 잠깐 쉰다(비료·농약 → 비료, 농약)
  s = s.replace(/(^|[^가-힣·])[가-힣](?:\s*·\s*[가-힣])+(?![가-힣])/g, (m) => m.replace(/\s*·\s*/g, '')).replace(/\s*·\s*/g, (m, at, all) => (/\d$/.test(all.slice(0, at)) && /^\d/.test(all.slice(at + m.length)) ? '·' : ', ')) // 9·11, 20·30대는 읽기 규칙에 맡긴다
    .replace(/[|│]/g, ', ').replace(/\/(?!(?<=\d\/)\d|(?<=(?:\d|원|달러|유로|동|위안|엔|파운드|루피아|루피|헤알|바트|VND|USD|EUR|IDR)\/)(?:톤|t\b|kg|㎏|킬로|리터|L\b|ha\b|헥타르|배럴|부셸))/g, ', ').replace(/(\d)\s*~\s*(?=\d)/g, '$1에서 ').replace(/~/g, ', ');
  s = s.replace(/\s*,(?:\s*,)*\s*(?!\d)/g, ', ').replace(/\s+/g, ' ').replace(/^[\s,]+|[\s,]+$/g, '');
  return s;
}

// '전체 듣기'로 읽을 본문을 소리 내어 읽기 좋게: 한자 약칭, 기자 이름 머리말, 괄호 속 덧붙임(영문 약어·한자·'얼굴'),
// 따옴표, 말줄임표, 물결표, 가운뎃점. 문장 단위로 나눠 돌려준다 (앱이 문장마다 자막을 띄우고, 녹음도 문장마다 한다)
function speechSentences(text) {
  if (!text) return [];
  let s = text.normalize('NFKC');
  s = s.replace(/\s*(?:[가-힣]{3}\s+){0,2}[가-힣]{2,4}\s*(?:기자|특파원|객원기자)\s*=\s*/g, '. ').replace(/([.?!])\s*\.(?=\s|$)/g, '$1'); // 부제 … 홍길동 기자 = 본문 → 부제. 본문
  s = s.replace(/\(\s*[^()]{1,20}\s*\)/g, (m) => (/[가-힣]{2,}\s*[=:]|\d{4}/.test(m) ? m : '')); // 비무장지대(DMZ) → 비무장지대
  s = hanja(s);
  s = s.replace(/[\u4e00-\u9fff]+/g, ''); // 남은 한자는 읽지 않는다
  s = quotes(s);
  s = s.replace(/…|\.{3,}/g, ', ').replace(/(\d)\s*~\s*(?=\d)/g, '$1에서 ').replace(/~/g, ', ');
  s = s.replace(/(^|[^가-힣·])[가-힣](?:\s*·\s*[가-힣])+(?![가-힣])/g, (m) => m.replace(/\s*·\s*/g, '')).replace(/\s*·\s*(?!\d)/g, (m, at, all) => (/\d$/.test(all.slice(0, at)) ? m : ', ')); // 5·18, 10·15 대책은 읽기 규칙에 맡긴다
  s = s.replace(/\s*,(?:\s*,)*\s*(?!\d)/g, ', ').replace(/\s+/g, ' ');
  s = s.replace(/(\d)\.(?=\d)/g, '$1\u2024'); // 3.5%·2026.10.13 의 점에서 문장을 자르지 않는다
  const out = (s.match(/[^.?!。]+(?:[.?!。]+|$)/g) || [])
    .map((x) => x.replace(/\u2024/g, '.').replace(/^[\s,]+|[\s,]+$/g, '').replace(/,\s*([.?!])$/, '$1'))
    .filter((x) => /[가-힣a-zA-Z0-9]{2}/.test(x))
    .map((x) => (/[.?!]$/.test(x) ? x : `${x}.`));
  return out;
}

function normalize(title) {
  return spoken(title).replace(/[^\p{L}\p{N}]/gu, '').toLowerCase();
}

function bigrams(s) {
  const out = new Set();
  for (let i = 0; i < s.length - 1; i++) out.add(s.slice(i, i + 2));
  return out;
}

// 같은 사건을 여러 신문이 비슷한 제목으로 냈으면 한 번만 읽는다
function similar(a, b) {
  const na = normalize(a);
  const nb = normalize(b);
  if (!na || !nb) return false;
  if (na === nb || na.includes(nb) || nb.includes(na)) return true;
  const A = bigrams(na);
  const B = bigrams(nb);
  let both = 0;
  for (const x of A) if (B.has(x)) both++;
  if (both / (A.size + B.size - both) >= 0.6) return true;
  // 제목이 달라도 같은 사건: 숫자가 든 낱말("14개사")과 다른 긴 낱말("농기자재")을 함께 공유하거나, 긴 낱말을 셋 이상 공유
  const ta = words(a);
  const tb = words(b);
  const shared = ta.filter((x) => tb.some((y) => x === y || (x.length >= 3 && y.includes(x)) || (y.length >= 3 && x.includes(y))));
  const digit = shared.filter((x) => /\d/.test(x) && x.length >= 2);
  const long = shared.filter((x) => !/\d/.test(x) && x.length >= 3);
  return (digit.length >= 1 && long.length >= 1) || long.length >= 2;
}

const PARTICLE = /(에서|으로|에게|까지|부터|이다|에|의|을|를|은|는|이|가|와|과|로|도)$/;

function words(title) {
  return spoken(title).toLowerCase().split(/[^\p{L}\p{N}]+/u).map((w) => (w.length > 2 ? w.replace(PARTICLE, '') : w)).filter((w) => w.length >= 2);
}

function fresh(item, now, hours = 36) {
  if (!item.publishedAt) return true;
  const t = Date.parse(item.publishedAt);
  return t <= now + 3600e3 && now - t <= hours * 3600e3;
}

// 출처별로 읽어 온 기사를 섹션 목록으로 고른다. seen은 섹션끼리 겹치는 기사를 거르는 데 쓴다
function pick(section, fetched, now, seen = []) {
  const items = [];
  const hours = section.hours || 36;
  const must = section.must ? new RegExp(section.must, 'i') : null; // 검색 결과에 섞여 든 엉뚱한 기사를 거른다
  const notSource = section.notSource ? new RegExp(section.notSource, 'i') : null;
  for (const { source, items: list } of fetched) {
    let taken = 0;
    const lang = source.lang || section.lang || 'ko';
    const need = source.must ? new RegExp(source.must, 'i') : must; // 출처마다 따로 줄 수도 있다
    for (const it of list) {
      if (taken >= (source.take || 3) || items.length >= section.limit) break;
      const title = stripOutletTail((it.viaGoogle ? splitGoogleSource(it.title, it.source) : it.title).normalize('NFC'));
      if (skip(title, lang) || !fresh(it, now, source.hours || hours) || !spoken(title) || (need && !need.test(title))) continue;
      // 지정 언론사(site:) 검색에 섞여 드는 사이트 화면: 언론사 이름뿐이거나 빈 제목 ('Farm Progress - Farm Progress')
      const bare = title.replace(/^[\s\-–—|:]+/, '');
      if (!bare || (it.source && bare.toLowerCase() === it.source.toLowerCase())) continue;
      // 여러 언론사 모음(구글 검색)에 섞여 든 곳 거르기 (주인 2026-11-23: 섹션에 맞는 언론사만).
      // domestic: 국내 섹션에는 이름에 한글이 없는 해외 매체를 넣지 않는다 (Vietnam.vn, IndexBox). notSource: 언론사가 아닌 곳(SNS·보도자료 사이트)
      const outlet = source.mix ? it.source || '' : '';
      if (outlet && section.domestic && !/[가-힣]/.test(outlet)) continue;
      if (outlet && notSource && notSource.test(outlet)) continue;
      if (seen.some((t) => similar(t, title))) continue;
      seen.push(title);
      items.push({ title, spoken: spoken(title), source: source.mix || source.name.startsWith('구글 뉴스') ? it.source || source.name : source.name, link: it.link, publishedAt: it.publishedAt });
      taken++;
    }
  }
  return items;
}

module.exports = { decodeEntities, text, parseFeed, skip, splitGoogleSource, spoken, speechSentences, quotes, similar, words, fresh, pick, koreanDate: brief.koreanDate, buildScript: brief.buildScript, sentence: brief.sentence };
