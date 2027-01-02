const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const names = require('../tools/names.js');
const polite = require('../tools/polite.js');
const rss = require('../tools/rss.js');
const table = require('../data/names.json');

// 지명·인명은 그 나라 사람이 부르는 소리로 (주인 2026-12-31)
test('이름표: 소리는 한글로만, 잘못된 꼴과 바른 소리가 같지 않다', () => {
  for (const [lang, rows] of Object.entries(table)) {
    if (lang[0] === '_') continue;
    for (const r of rows) {
      const [forms, right, wrong] = r.split('=');
      assert.ok(forms && /^[가-힣 ]+$/.test(right), `${lang}: ${r}`);
      for (const w of (wrong || '').split('|')) assert.notEqual(w, right, r);
    }
  }
});

test('번역기가 뒤섞은 이름을 원문을 보고 바로잡는다', () => {
  const fix = (spoken, original, lang) => names.fix(spoken, original, lang).spoken;
  assert.equal(fix('기아라이(지아 라이) 성 부주석은', 'Phó Chủ tịch tỉnh Gia Lai yêu cầu', 'vi'), '잘라이 성 부주석은');
  assert.equal(fix('람동이 커피 산업의', 'Lâm Đồng làm gì', 'vi'), '럼동이 커피 산업의');
  assert.equal(fix('탄호아의 농업 모델', 'Mô hình ở Thanh Hóa', 'vi'), '타인호아의 농업 모델');
  assert.equal(fix('호치민시 순환도로', 'Vành đai TP HCM', 'vi'), '호찌민시 순환도로');
  assert.equal(fix('운남 농업 대학은', '云南农业大学', 'zh'), '윈난 농업 대학은');
  assert.equal(fix('산동성 더저우', '山东德州', 'zh'), '산둥성 더저우');
  assert.equal(fix('황하강 닝샤(寧夏) 구간', '黄河宁夏段', 'zh'), '황허강 닝샤 구간');
  assert.equal(fix('다카시 정권에서 두 명째', '高市政権で2人目', 'ja'), '다카이치 정권에서 두 명째');
  assert.equal(fix('농수성 지역 계획', '農水省 地域計画', 'ja'), '농림수산성 지역 계획');
  assert.equal(fix('Guadalajara는 비가 온다', 'Guadalajara lluvia', 'es'), '과달라하라는 비가 온다');
  // 바꾸면 안 되는 것: 원문에 그 이름이 없을 때, 나라 이름
  assert.equal(fix('운남 농업', 'agriculture', 'en'), '운남 농업');
  assert.equal(fix('중국 가공센터 오픈', 'Trung Quốc mở trung tâm', 'vi'), '중국 가공센터 오픈');
});

test('표에 없는 이름은 나라별 표기법 규칙으로 읽고 확인 필요로 남긴다', () => {
  const r = names.fix('팜낫브엉 씨의 회사는', 'Công ty của ông Phạm Nhật Vượng', 'vi');
  assert.equal(r.spoken, '팜녓브엉 씨의 회사는');
  assert.deepEqual(r.unsure, ['Phạm Nhật Vượng→팜녓브엉']);
  // 외래어 표기법 용례
  for (const [w, say] of [['Nguyên', '응우옌'], ['Thanh Hoá', '타인호아'], ['Hồ Chí Minh', '호찌민'], ['Đồng Khánh', '동카인'], ['Nha Trang', '냐짱'], ['Hạ Long', '할롱'], ['Quốc', '꾸옥'], ['Quyên', '꾸옌'], ['Quang', '꽝'], ['Trần', '쩐']]) assert.equal(names.vi(w), say, w);
  for (const [w, say] of [['Sichuan', '쓰촨'], ['Xinjiang', '신장'], ['Shenzhen', '선전'], ['Guangxi', '광시'], ['Yangzhou', '양저우'], ['Qingdao', '칭다오'], ['Jiangsu', '장쑤']]) assert.equal(names.pinyin(w), say, w);
  assert.equal(names.pinyin('Meaning'), null); // 영어 낱말은 병음이 아니다
  for (const [w, say] of [['Guadalajara', '과달라하라'], ['Zaragoza', '사라고사'], ['Medellín', '메데인']]) assert.equal(names.spanish(w), say, w);
  for (const [w, say] of [['Paulo', '파울루'], ['Curitiba', '쿠리치바'], ['Maranhão', '마라냥']]) assert.equal(names.portuguese(w), say, w);
  for (const [w, say] of [['Surabaya', '수라바야'], ['Bandung', '반둥'], ['Palembang', '팔렘방'], ['Rahmat', '라맛']]) assert.equal(names.indonesian(w), say, w);
});

test('제목의 한자 약칭·날짜 이름·화살표', () => {
  for (const [title, say] of [['美中 무역휴전', '미중 무역휴전'], ['韓·日 정상', '한일 정상'], ['對中 칩 통제', '대중국 칩 통제'], ['희토류 쥔 中…', '희토류 쥔 중국'], ['曺탄핵 역풍', '조탄핵 역풍'], ['中企의 현실', '중소기업의 현실'],
    ['金값 최고치', '금값 최고치'], ['5·18 묘지', '5·18 묘지'], ['9/11 테러', '9/11 테러'], ['당첨번호 9·10·15', '당첨번호 9, 10, 15'], ['수출 ↓3%', '수출 3% 하락'], ['주식↑달러↓채권', '주식 상승 달러 하락 채권'], ['€350/톤 돌파', '€350/톤 돌파'], ['월/화 드라마', '월, 화 드라마'], ['탈(脫)오라클', '탈오라클']]) assert.equal(rss.spoken(title), say, title);
});

test('전체 듣기 본문을 말하듯: ArticleReader.polite·splitLong과 같은 기대값', () => {
  const cases = JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures', 'polite.json'), 'utf8'));
  for (const [s, want] of cases) assert.deepEqual(polite.spoken(s), want, s);
});

test('번역 전 인도식 수·단위 바꾸기: ArticleReader.plainUnits와 같은 기대값', () => {
  const { plainUnits } = require('../tools/units.js');
  for (const [s, want] of JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures', 'units.json'), 'utf8'))) assert.equal(plainUnits(s), want, s);
});

test('표에 없는 외국 이름 읽기: F1Text.hangulize와 같은 기대값', () => {
  const { hangulize } = require('../tools/f1bench/hangulize.js');
  for (const [s, want] of JSON.parse(fs.readFileSync(path.join(__dirname, 'fixtures', 'hangulize.json'), 'utf8'))) assert.equal(hangulize(s), want, s);
});
