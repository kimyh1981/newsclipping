// 표에 없는 외국 이름 읽기 (폰의 Foreign.java와 같은 규칙, tests/fixtures/hangulize.json으로 맞춘다). 2027-01-02
// 차례: 베트남 이름(성 + 음절) → 중국 이름(성 + 병음) → 영어 발음사전 → 두 낱말이 붙은 말·복수 → 병음 → 소리 나는 대로(인도·아랍·인도네시아 등)
'use strict';
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

let table;
/** 소리표: 낱말(소문자)·'v:베트남 음절'·'p:병음' → 한글 */
function get(key) {
  if (!table) {
    table = new Map();
    for (const l of zlib.gunzipSync(fs.readFileSync(path.join(__dirname, '..', '..', 'android', 'app', 'src', 'main', 'assets', 'foreign.bin'))).toString('utf8').split('\n')) {
      const t = l.indexOf('\t');
      if (t > 0) table.set(l.slice(0, t), l.slice(t + 1));
    }
  }
  return table.get(key);
}

const VI_SUR = new Set('nguyen tran pham hoang huynh phan vu vo dang bui do ho ngo duong ly dinh dao truong doan luong trinh le mai lam cao ha chu ta to thai quach luu vuong'.split(' '));
const ZH_SUR = new Set('wang li zhang liu chen yang huang zhao wu zhou xu sun ma zhu hu guo he lin gao luo zheng liang xie tang deng feng han cao zeng peng xiao cai pan tian dong yuan yu ye jiang du su wei cheng lu ding ren shen yao lei xi qin shi bai meng fan qiu hou xue yan duan gong'.split(' '));
/** 다른 나라 말과 겹치지 않는 성: 이름이 영어 사전에 있어도 중국 이름으로 (Wang Yi 왕이, Zhang Wei 장웨이) */
const ZH_SURE = new Set('wang zhang zhao zhou xu guo zheng xie xiao jiang cai qin qiu xue xi liu zhu cao liang'.split(' '));
/** 베트남어에만 쓰는 글자 */
const VI_ONLY = /[ăđơưĂĐƠƯ\u1ea0-\u1ef9]/;
const L = 'A-Za-zÀ-ÖØ-öø-ɏ\u1e00-\u1eff'; // ×÷는 글자가 아니다
const RUN = new RegExp(`(?<![${L}])[A-ZÀ-ÖØ-ÞĐĂƠƯ\u1ea0-\u1ef8][${L}]*(?: [A-ZÀ-ÖØ-ÞĐĂƠƯ\u1ea0-\u1ef8][${L}]*){1,4}(?![${L}])`, 'g');

/** 우리나라 사람 이름: Lee Jae-myung, Park Chan-ho */
const KOREAN = /(?<![A-Za-z])(Lee|Park)(?= [A-Z][a-z]+-[a-z]+)/g;

const low = (w) => w.toLowerCase();
/** 성조만 뗀다 (ă â đ ê ô ơ ư는 남긴다) */
const toneless = (w) => low(w).normalize('NFD').replace(/[\u0300\u0301\u0303\u0309\u0323]/g, '').normalize('NFC');
/** 모든 부호를 뗀다: Sébastien → Sebastien */
const plain = (w) => w.normalize('NFD').replace(/[\u0300-\u036f]/g, '').normalize('NFC').replace(/đ/g, 'd').replace(/Đ/g, 'D').replace(/ø/g, 'o').replace(/Ø/g, 'O').replace(/ł/g, 'l').replace(/Ł/g, 'L').replace(/ß/g, 'ss').replace(/æ/g, 'ae').replace(/œ/g, 'oe').replace(/ı/g, 'i');
const viWord = (w) => get(`v:${toneless(w)}`) || get(`v:${low(plain(w))}`);

/** 병음 음절로 통째로 나뉘면 한글로. marked: zh·x·q·끝 ng처럼 병음다운 음절이 있어야 한다 (Banga는 인도네시아 말) */
function pinyin(w, marked) {
  const s = low(w);
  const go = (at) => {
    if (at === s.length) return [];
    for (let n = Math.min(6, s.length - at); n > 0; n--) {
      const k = s.slice(at, at + n);
      if (at && /^[aeo]/.test(k) || !get(`p:${k}`)) continue;
      const rest = go(at + n);
      if (rest) return [k, ...rest];
    }
    return null;
  };
  const r = go(0);
  if (!r || marked && (r.length < 2 || !r.some((k) => /^(?:zh|x|q)|ng$|ao$|uo$|ian$|i[ue]$/.test(k)))) return null;
  return r.map((k) => get(`p:${k}`)).join('');
}

/** 잇단 첫 대문자 낱말 속의 베트남·중국 사람 이름을 한 덩이 한글로 */
function people(text) {
  return text.replace(KOREAN, (m, sur) => (sur === 'Lee' ? '이' : '박')).replace(RUN, (m) => {
    const w = m.split(' '), out = [];
    for (let i = 0; i < w.length; i++) {
      const sur = low(plain(w[i]));
      let n = i + 1;
      if (VI_SUR.has(sur)) {
        while (n < w.length && viWord(w[n])) n++;
        const part = w.slice(i, n);
        if (n - i >= 2 && viWord(w[i]) && (n - i >= 3 || part.some((x) => VI_ONLY.test(x)) || part.some((x) => !get(low(plain(x)))))) { out.push(part.map(viWord).join('')); i = n - 1; continue; }
      }
      if (ZH_SUR.has(sur) && i + 1 < w.length && (ZH_SURE.has(sur) || !get(low(w[i + 1])))) {
        const given = pinyin(w[i + 1], false);
        if (given) { out.push(get(`p:${sur}`) + given); i++; continue; }
      }
      out.push(w[i]);
    }
    if (out.length > 1 && /^St$/.test(out[out.length - 1])) out[out.length - 1] = 'Street'; // Rollins St
    return out.join(' ');
  });
}

const ENGLISH = /(?:ck|ght|[ts]ion|oo[a-z]|ee[a-z]|ea[a-z]|ough|th|sh|ley|ton|son|ford|ham|ing|ers?|field|burg|land|ware|tech|[^aeiou]e|[^aeiou]y|ows?|ews?|ss|ct|ft|ts|ps|ds|ism|ist|ment|ness|ble|ic|ics)$|^(?:wh|kn|wr|mc|th|str|scr|spr)|ph|ck|wh|[bcdfgkpst]{3}/;

/** 영어 발음사전 → 복수 → 붙여 쓴 두 낱말 → 병음. 모르면 null (그다음은 철자 규칙) */
function known(w) {
  const s = low(w);
  let r = get(s);
  if (r || s.length < 4) return r || null;
  if (/[^s]s$/.test(s) && (r = get(s.slice(0, -1)))) return r + '스';
  for (let n = s.length - 4; n >= 4; n--) { const a = get(s.slice(0, n)), b = get(s.slice(n)); if (a && b) return a + b; } // Lovecraft 러브크래프트
  return /^[A-Z]/.test(w) ? pinyin(s, true) : null;
}

/** 영어 철자로 보이지 않는 이름: 소리 나는 대로 (Surabaya 수라바야, Rajasthan 라자스탄) */
const isRoman = (w) => (/^[A-Z]/.test(w) || /kh|dh|bh|jh|aa/.test(w)) && w.length >= 3 && /[aeiou]/i.test(w) && !ENGLISH.test(low(w));

const PAIRS = [['tsch', ['CH']], ['sch', ['SH']], ['ch', ['CH']], ['sh', ['SH']], ['th', ['t']], ['kh', ['k']], ['gh', ['g']], ['bh', ['b']], ['dh', ['d']], ['jh', ['j']], ['zh', ['j']], ['qu', ['k', 'w']], ['x', ['k', 's']],
  ['aa', ['V:ㅏL']], ['ee', ['V:ㅣL']], ['oo', ['V:ㅜL']], ['ou', ['V:ㅜL']], ['ai', ['V:ㅏL', 'V:ㅣL']], ['ei', ['V:ㅔL', 'V:ㅣL']], ['au', ['V:ㅏL', 'V:ㅜL']]];
const VOW = { a: 'ㅏ', e: 'ㅔ', i: 'ㅣ', o: 'ㅗ', u: 'ㅜ' };
/** 소리 조각으로 (hangulize.js의 assemble이 한글로 모은다) */
function roman(w) {
  const s = low(w), out = [], v = (c) => c !== undefined && 'aeiou'.includes(c);
  for (let i = 0; i < s.length;) {
    const c = s[i], nx = s[i + 1];
    if (c === 'n' && nx === 'g') { out.push('NG'); if (v(s[i + 2])) out.push('g'); i += 2; continue; }
    const p = PAIRS.find(([g]) => s.startsWith(g, i));
    if (p) { out.push(...p[1]); i += p[0].length; continue; }
    if (VOW[c]) { out.push(`V:${VOW[c]}L`); i++; continue; }
    if (c === nx) { i++; continue; } // 겹자음은 하나로
    if (c === 'c') out.push(/[eiy]/.test(nx || '') ? 's' : 'k');
    else if (c === 'q') out.push('k');
    else if (c === 'y') out.push(v(nx) ? 'y' : 'V:ㅣL');
    else if (c === 'w') out.push(v(nx) ? 'w' : 'V:ㅜL');
    else if (c !== 'h' || v(nx)) out.push(c);
    i++;
  }
  return out;
}

module.exports = { get, people, known, isRoman, roman, plain, viWord, VI_ONLY, L };
