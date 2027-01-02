// 전체 듣기 본문을 말하듯 (주인 2026-12-31): '~했다' → '~했습니다', 긴 문장은 '했으며·했고'에서 나눈다.
// ArticleReader.polite·splitLong(자바)과 같은 규칙: tests/fixtures/polite.json으로 맞춘다. 내용은 바꾸지 않는다
const LAST = ' ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ';
const code = (c) => c.charCodeAt(0) - 0xac00;
const coda = (c) => (code(c) >= 0 && code(c) < 11172 ? LAST[code(c) % 28] : null);
const setCoda = (c, k) => String.fromCharCode(0xac00 + code(c) - (code(c) % 28) + LAST.indexOf(k));
// '다'로 끝나도 서술어가 아닌 말
const NOT_VERB = /(?:캐나다|바다|르완다|우간다|그레나다|보다|마다|모두 다|아마다|람다|소다|판다|^다|\s다)$/;

/** '…다'로 끝난 말 하나를 존댓말로. 바꿀 수 없으면 null */
function verb(w) {
  if (!/[가-힣]다$/.test(w) || /니다$/.test(w) && coda(w[w.length - 3] || ' ') === 'ㅂ' || NOT_VERB.test(w)) return null;
  const head = w.slice(0, -2), c = w[w.length - 2], k = coda(c);
  if (c === '는' && head) return `${head}습니다`; // 먹는다 → 먹습니다
  if (c === '니' && /아$/.test(head)) return `${head}닙니다`;
  if (c === '째' || c === '해') return `${head}${c}입니다`; // 2년째다, 30년이 되는 해다
  if (k === 'ㄴ' || k === ' ' || k === 'ㄹ') return `${head}${setCoda(c, 'ㅂ')}니다`; // 한다 합니다, 크다 큽니다, 길다 깁니다, 것이다 것입니다
  return `${head}${c}습니다`; // 했다 했습니다, 많다 많습니다
}

/** 문장 끝만 존댓말로 ('…다."'처럼 남의 말을 옮긴 것은 그대로) */
function polite(s) {
  const m = /^(.*[가-힣]다)([.!?]*)$/s.exec(s);
  if (!m) return s;
  const v = verb(m[1]);
  return v ? v + m[2] : s;
}

const LONG = 80, PART = 25;
/** 긴 문장을 '…했으며, …' '…했고, …'에서 나눈다: 가운데에 가장 가까운 곳. 큰따옴표 안에서는 나누지 않는다 */
function splitLong(s) {
  if (s.length < LONG) return [s];
  let best = null;
  for (const m of s.matchAll(/([가-힣])(으며|고|지만),? /g)) {
    if (coda(m[1]) !== 'ㅆ' || (m[2] === '고' && /^(?:있|없|말|밝|전|덧|강|설|했|주|보|해)/.test(s.slice(m.index + m[0].length)))) continue;
    const left = m.index + 1, right = s.length - m.index - m[0].length;
    if (left < PART || right < PART || (s.slice(0, left).match(/["“”]/g) || []).length % 2) continue;
    const off = Math.abs(left - s.length / 2);
    if (!best || off < best.off) best = { off, left, next: m.index + m[0].length, but: m[2] === '지만' };
  }
  if (!best) return [s];
  return [...splitLong(`${s.slice(0, best.left)}다.`), ...splitLong((best.but ? '하지만 ' : '') + s.slice(best.next))];
}

/** 본문 문장 하나 → 읽을 문장들 */
const spoken = (s) => splitLong(s).map(polite);
module.exports = { polite, splitLong, spoken };
