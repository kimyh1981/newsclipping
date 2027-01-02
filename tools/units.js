// 번역기에 넣기 전에 인도식 수·단위를 흔한 꼴로 바꾼다 (폰의 ArticleReader.plainUnits와 같은 규칙, tests/fixtures/units.json).
// 무료 번역기는 'quintal'을 '5분'으로, 'crore'를 열 배 틀리게 옮겼다 (2027-01-02 인도 기사)
'use strict';
const MULT = { lakh: 1e5, lac: 1e5, crore: 1e7, 'lakh crore': 1e12 };
const trim = (x) => String(Math.round(x * 100) / 100);
/** 큰 수를 영어로: 1.5 trillion, 50 billion, 2.5 million, 150,000 */
function amount(n) {
  for (const [u, w] of [[1e12, 'trillion'], [1e9, 'billion'], [1e6, 'million']]) if (n >= u) return `${trim(n / u)} ${w}`;
  return String(Math.round(n)).replace(/\B(?=(\d{3})+$)/g, ',');
}
const num = (s) => Number(s.replace(/,/g, ''));
const NUM = '(\\d[\\d,]*(?:\\.\\d+)?)';
function plainUnits(s) {
  return s
    .replace(/\b(Rs|Rp)\.\s?(?=\d)/g, '$1 ')
    .replace(new RegExp(`${NUM}[\\s-]*(lakh crore|lakhs?|lacs?|crores?)\\b`, 'gi'), (m, n, u) => amount(num(n) * MULT[u.toLowerCase().replace(/s$/, '')]))
    .replace(/(?<![\d,.])\d{1,2}(?:,\d{2})+,\d{3}(?![\d,])/g, (m) => amountPlain(num(m)))
    .replace(new RegExp(`${NUM}[\\s-]*quintals?\\b`, 'gi'), (m, n) => `${amountPlain(num(n) * 100)} kg`)
    .replace(/\s*\/\s?(?:quintal|qtl)\b/gi, ' per 100 kg').replace(/\b(?:per|an?)\s+(?:quintal|qtl)\b/gi, 'per 100 kg')
    .replace(/\b(Mr|Mrs|Ms|Dr|Prof|Gen|Sen|Rep|Gov|Smt|Shri|St)\.(?=\s[A-Z])/g, '$1')
    .replace(/\bNo\.\s?(?=\d)/g, 'No ')
    .replace(/\b(Inc|Ltd|Co|Corp)\.(?=,|\s[a-z])/g, '$1');
}
const amountPlain = (n) => String(Math.round(n)).replace(/\B(?=(\d{3})+$)/g, ',');
module.exports = { plainUnits };
