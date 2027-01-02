// 나라별 이름 읽기 (주인 2026-12-31): 번역기가 뒤섞어 옮긴 지명·인명을 그 나라 사람이 부르는 소리로 바로잡는다.
// 1) data/names.json 표에 있는 이름은 표대로 (원문 제목에 그 이름이 있을 때만 고친다)
// 2) 표에 없는 이름은 국립국어원 외래어 표기법 규칙으로 만들고, 기록에 '확인 필요'로 남긴다
const TABLE = require('../data/names.json');
const { word: EN } = require('./f1bench/hangulize.js');
const DICT = new Set(require('../data/pron-dict.json').words.map((x) => x[0]));
const PHRASES = [...DICT].filter((x) => x.includes(' ')); // John Deere처럼 두 낱말로 사전에 있는 이름

const ONSET = 'ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ', VOWEL = 'ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ', CODA = ' ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ';
const syl = (o, v, c = ' ') => String.fromCharCode(0xac00 + (ONSET.indexOf(o) * 21 + VOWEL.indexOf(v)) * 28 + CODA.indexOf(c));
const parts = (ch) => { const k = ch.charCodeAt(0) - 0xac00; return k < 0 || k > 11171 ? null : [ONSET[Math.floor(k / 588)], VOWEL[Math.floor((k % 588) / 28)], CODA[k % 28]]; };
const Y = { ㅏ: 'ㅑ', ㅓ: 'ㅕ', ㅗ: 'ㅛ', ㅜ: 'ㅠ', ㅔ: 'ㅖ', ㅐ: 'ㅒ', ㅣ: 'ㅣ', ㅡ: 'ㅠ' };
const W = { ㅏ: 'ㅘ', ㅓ: 'ㅝ', ㅔ: 'ㅞ', ㅣ: 'ㅟ', ㅐ: 'ㅙ', ㅗ: 'ㅝ' };
/** 앞 음절에 받침이 없으면 ㄹ을 덧붙인다: l은 모음 사이에서 ㄹㄹ (Hạ Long 할롱). r은 그대로 (Bà Rịa 바리어) */
const addL = (w) => { const p = w && parts(w[w.length - 1]); return p && p[2] === ' ' ? w.slice(0, -1) + syl(p[0], p[1], 'ㄹ') : w; };

// ---- 베트남어 (외래어 표기법 표 16, 제16절) ----
const VI_ON = [['ngh', '응'], ['ng', '응'], ['nh', 'NH'], ['ch', 'ㅉ'], ['gh', 'ㄱ'], ['kh', 'ㅋ'], ['ph', 'ㅍ'], ['th', 'ㅌ'], ['tr', 'ㅉ'], ['b', 'ㅂ'], ['c', 'ㄲ'], ['k', 'ㄲ'], ['q', 'ㄲ'], ['đ', 'ㄷ'], ['d', 'ㅈ'], ['g', 'ㄱ'], ['h', 'ㅎ'], ['l', 'ㄹ'],
  ['m', 'ㅁ'], ['n', 'ㄴ'], ['p', 'ㅃ'], ['r', 'ㄹ'], ['s', 'ㅅ'], ['t', 'ㄸ'], ['v', 'ㅂ'], ['x', 'ㅆ']];
const VI_END = { ch: 'ㄱ', nh: 'ㄴ', ng: 'ㅇ', c: 'ㄱ', k: 'ㄱ', m: 'ㅁ', n: 'ㄴ', p: 'ㅂ', t: 'ㅅ' };
const VI_V = { a: 'ㅏ', 'ă': 'ㅏ', 'â': 'ㅓ', e: 'ㅐ', 'ê': 'ㅔ', i: 'ㅣ', y: 'ㅣ', o: 'ㅗ', 'ô': 'ㅗ', 'ơ': 'ㅓ', u: 'ㅜ', 'ư': 'ㅡ' };
function viSyllable(raw) {
  let w = raw.normalize('NFD').replace(/[\u0300\u0301\u0303\u0309\u0323]/g, '').normalize('NFC').toLowerCase();
  let on = '';
  if (/^gi[aăâeoôơuư]/.test(w)) { on = 'ㅈ'; w = w.slice(2); } else if (/^gi/.test(w)) { on = 'ㅈ'; w = w.slice(1); } else {
    const hit = VI_ON.find(([k]) => w.startsWith(k));
    if (hit) { on = hit[1]; w = w.slice(hit[0].length); }
  }
  const m = /^([aăâeêioôơuưy]+)(ch|nh|ng|c|k|m|n|p|t)?$/.exec(w);
  if (!m) return null;
  let vs = m[1].replace(/yê/g, 'Y').replace(/i[êe]/g, 'iê');
  const v = [];
  for (let i = 0; i < vs.length; i++) {
    const two = vs.slice(i, i + 2);
    if (vs[i] === 'Y') v.push('ㅖ');
    else if (two === 'ia' && i + 2 === vs.length) { v.push('ㅣ', 'ㅓ'); i++; } else if ((two === 'ua' || two === 'ưa') && i + 2 === vs.length && raw[0].toLowerCase() !== 'q') { v.push(VI_V[two[0]], 'ㅓ'); i++; } else v.push(VI_V[vs[i]]);
  }
  if (raw[0].toLowerCase() === 'q' && v[0] === 'ㅜ' && v[1] === 'ㅏ') v.splice(0, 2, 'ㅘ');
  let pre = '';
  if (on === '응') { pre = '응'; on = 'ㅇ'; } else if (on === 'NH') { on = 'ㄴ'; v[0] = Y[v[0]] || v[0]; }
  let end = VI_END[m[2]] || ' ';
  if (m[2] === 'nh' && vs.endsWith('a')) { v.push('ㅣ'); } // anh 아인
  return pre + v.map((x, i) => syl(i ? 'ㅇ' : on || 'ㅇ', x, i === v.length - 1 ? end : ' ')).join('');
}
const VI_MARK = /[ăâđêôơưĂÂĐÊÔƠƯ\u0300-\u0323\u1ea0-\u1ef9àáãèéìíòóõùúýÀÁÃÈÉÌÍÒÓÕÙÚÝ]/;
function vi(name, joined = true) {
  const s = name.trim().split(/\s+/).map(viSyllable);
  if (s.includes(null)) return null;
  const raw = name.trim().split(/\s+/);
  return joined ? s.reduce((a, b, i) => (/^l/i.test(raw[i]) ? addL(a) : a) + b, '') : s.join(' ');
}

// ---- 중국어 병음 (표 5) ----
const PY_ON = [['zh', 'ㅈ'], ['ch', 'ㅊ'], ['sh', 'ㅅ'], ['b', 'ㅂ'], ['p', 'ㅍ'], ['m', 'ㅁ'], ['f', 'ㅍ'], ['d', 'ㄷ'], ['t', 'ㅌ'], ['n', 'ㄴ'], ['l', 'ㄹ'], ['g', 'ㄱ'], ['k', 'ㅋ'], ['h', 'ㅎ'], ['j', 'ㅈ'], ['q', 'ㅊ'], ['x', 'ㅅ'], ['r', 'ㄹ'], ['z', 'ㅉ'], ['c', 'ㅊ'], ['s', 'ㅆ']];
const PY_V = { a: 'ㅏ', o: 'ㅗ', e: 'ㅓ', i: 'ㅣ', u: 'ㅜ', 'ü': 'ㅟ', ai: 'ㅏㅣ', ei: 'ㅔㅣ', ao: 'ㅏㅗ', ou: 'ㅓㅜ', an: 'ㅏㄴ', en: 'ㅓㄴ', ang: 'ㅏㅇ', eng: 'ㅓㅇ', ong: 'ㅜㅇ', ia: 'ㅑ', ie: 'ㅖ', iao: 'ㅑㅗ', iu: 'ㅠ', ian: 'ㅖㄴ', in: 'ㅣㄴ', iang: 'ㅑㅇ', ing: 'ㅣㅇ', iong: 'ㅠㅇ',
  ua: 'ㅘ', uo: 'ㅝ', uai: 'ㅘㅣ', ui: 'ㅜㅣ', uan: 'ㅘㄴ', un: 'ㅜㄴ', uang: 'ㅘㅇ', 'üe': 'ㅞ', 'üan': 'ㅟㅏㄴ', 'ün': 'ㅟㄴ' };
const PY_ZERO = { yi: '이', wu: '우', yu: '위', ya: '야', yo: '요', ye: '예', yao: '야오', you: '유', yan: '옌', yin: '인', yang: '양', ying: '잉', yong: '융', wa: '와', wo: '워', wai: '와이', wei: '웨이', wan: '완', wen: '원', wang: '왕', weng: '웡', yue: '웨', yuan: '위안', yun: '윈', a: '아', ai: '아이', an: '안', ang: '앙', ao: '아오', e: '어', en: '언', er: '얼', ou: '어우' };
const PLAIN_Y = { ㅑ: 'ㅏ', ㅖ: 'ㅔ', ㅛ: 'ㅗ', ㅠ: 'ㅜ' };
const PY = { ...PY_ZERO };
for (const [on, o] of PY_ON) for (const [f, sound] of Object.entries(PY_V)) {
  if (/^[jqx]$/.test(on) && !/^[iü]/.test(f)) continue;
  if (/^(zh|ch|sh|r|z|c|s|b|p|m|f|g|k|h|d|t)$/.test(on) && /ü/.test(f)) continue;
  if (/^(zh|ch|sh|r|z|c|s|g|k|h|f)$/.test(on) && /^i./.test(f)) continue;
  const key = on + (/^[jqx]$/.test(on) ? f.replace('ü', 'u') : f);
  if (f === 'i' && /^(zh|ch|sh|r|z|c|s)$/.test(on)) { PY[key] = syl(o, 'ㅡ'); continue; }
  const v = [...sound], tail = v.length > 1 && !VOWEL.includes(v[v.length - 1]) ? v.pop() : ' ';
  if (/[ㅈㅉㅊ]/.test(o) && PLAIN_Y[v[0]]) v[0] = PLAIN_Y[v[0]];
  PY[key] = v.map((x, i) => syl(i ? 'ㅇ' : o, x, i === v.length - 1 ? tail : ' ')).join('');
}
/** 병음 낱말: 통째로 병음 음절로 나뉠 때만 (Meaning처럼 모음으로 시작하는 음절이 가운데 끼면 병음이 아니다) */
function pinyin(w) {
  const lw = w.toLowerCase();
  const go = (at) => {
    if (at === lw.length) return [];
    for (let n = Math.min(6, lw.length - at); n > 0; n--) {
      const k = lw.slice(at, at + n);
      if (!PY[k] || (at && /^[aeo]/.test(k))) continue;
      const rest = go(at + n);
      if (rest) return [PY[k], ...rest];
    }
    return null;
  };
  const r = go(0);
  return r && r.join('');
}

// ---- 스페인어·브라질 포르투갈어·인도네시아어: 철자 → 소리 조각 → 한글 ----
const V5 = { a: 'ㅏ', e: 'ㅔ', i: 'ㅣ', o: 'ㅗ', u: 'ㅜ' };
/** 소리 조각([자음, 모음] 또는 받침 후보)을 음절로. codas: 받침이 될 수 있는 자음 */
function join(ph, codas) {
  const out = [];
  for (let i = 0; i < ph.length; i++) {
    let p = ph[i];
    if (p === 'L') { // l: 모음 앞이면 ㄹㄹ, 아니면 받침 ㄹ
      p = 'ㄹ';
      const last = out[out.length - 1];
      if (last && last[2] === ' ' && ph[i + 1] && VOWEL.includes(ph[i + 1])) last[2] = 'ㄹ';
    }
    if (p === 'ㄴ' && /^[ㄱㅋ]/.test(ph[i + 1] || '')) p = 'NG'; // Maringá 마링가
    if (VOWEL.includes(p)) { out.push(['ㅇ', p, ' ']); continue; }
    if (p.endsWith('y') || p.endsWith('w')) { // 뒤 모음과 합친다: ñ+a 냐, gu+a 과
      const map = p.endsWith('y') ? Y : W, nx = ph[i + 1];
      if (nx && VOWEL.includes(nx)) { out.push([p[0], map[nx] || nx, ' ']); i++; } else out.push([p[0], p.endsWith('y') ? 'ㅣ' : 'ㅜ', ' ']);
      continue;
    }
    if (ph[i + 1] && VOWEL.includes(ph[i + 1])) { out.push([p === 'NG' ? 'ㅇ' : p, ph[i + 1], ' ']); i++; continue; }
    const last = out[out.length - 1];
    const coda = codas[ph[i] === 'L' ? 'L' : p];
    if (last && last[2] === ' ' && coda) last[2] = coda;
    else if (p !== 'ㅎ' && p !== 'NG') out.push([p, 'ㅡ', ' ']);
  }
  return out.map((x) => syl(...x)).join('');
}
const bare = (w) => w.toLowerCase().normalize('NFD').replace(/[\u0300\u0301\u0302\u0308]/g, '').normalize('NFC');
function spanish(w) {
  let s = w.toLowerCase().replace(/ü/g, 'W').normalize('NFD').replace(/n\u0303/g, 'ñ').replace(/[\u0300-\u036f]/g, '').normalize('NFC');
  const ph = [];
  for (let i = 0; i < s.length;) {
    const c = s[i], two = s.slice(i, i + 2), nx = s[i + 1] || '';
    if (two === 'ch') { ph.push('ㅊ'); i += 2; } else if (two === 'll') { ph.push(...(/[aeiou]/.test(s[i + 2] || '') ? ['ㅇy'] : ['L'])); i += 2; } else if (two === 'rr') { ph.push('ㄹ'); i += 2; }
    else if (two === 'qu') { ph.push('ㅋ'); i += 2; } else if (two === 'gu' && /[ei]/.test(s[i + 2] || '')) { ph.push('ㄱ'); i += 2; }
    else if (/^[gcj]u$/.test(two) && /[ao]/.test(s[i + 2] || '')) { ph.push({ g: 'ㄱ', c: 'ㅋ', j: 'ㅎ' }[c] + 'w'); i += 2; } else if (c === 'c') { ph.push(/[ei]/.test(nx) ? 'ㅅ' : 'ㅋ'); i++; }
    else if (c === 'g') { ph.push(/[ei]/.test(nx) ? 'ㅎ' : 'ㄱ'); i++; } else if (c === 'ñ') { ph.push('ㄴy'); i++; } else if (c === 'x') { ph.push('ㄱ', 'ㅅ'); i++; } else if (c === 'h') { if (nx === 'u' && /[aeio]/.test(s[i + 2] || '')) { ph.push('ㅇw'); i++; } i++; }
    else if (c === 'y') { ph.push(/[aeiou]/.test(nx) ? 'ㅇy' : 'ㅣ'); i++; } else if (c === 'W') { ph.push('ㅜ'); i++; } else if (V5[c]) { ph.push(V5[c]); i++; } else {
      ph.push({ b: 'ㅂ', d: 'ㄷ', f: 'ㅍ', j: 'ㅎ', k: 'ㅋ', l: 'L', m: 'ㅁ', n: 'ㄴ', p: 'ㅍ', r: 'ㄹ', s: 'ㅅ', t: 'ㅌ', v: 'ㅂ', w: 'ㅇw', z: 'ㅅ' }[c] || 'ㅋ'); i++;
    }
  }
  return join(ph, { ㄴ: 'ㄴ', ㅁ: 'ㅁ', NG: 'ㅇ', L: 'ㄹ' });
}
function portuguese(w) {
  const s = w.toLowerCase().replace(/ões$/, 'O').replace(/ão/g, 'A').replace(/ç/g, 'S').normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const ph = [];
  const v = (c) => /[aeiouAO]/.test(c || '');
  for (let i = 0; i < s.length;) {
    const c = s[i], two = s.slice(i, i + 2), nx = s[i + 1] || '', end = i === s.length - 1 || (i === s.length - 2 && nx === 's');
    if (c === 'A') { ph.push('ㅏ', 'NG'); i++; } else if (c === 'O') { ph.push('ㅗ', 'NG', 'ㅣ', 'ㅅ'); i++; } else if (two === 'lh') { ph.push('ㄹy'); i += 2; } else if (two === 'nh') { ph.push('ㄴy'); i += 2; } else if (two === 'ch') { ph.push('ㅅy'); i += 2; }
    else if (two === 'rr' || (c === 'r' && i === 0)) { ph.push('ㅎ'); i += two === 'rr' ? 2 : 1; } else if (two === 'ss') { ph.push('ㅅ'); i += 2; } else if (two === 'qu') { ph.push(/[ei]/.test(s[i + 2] || '') ? 'ㅋ' : 'ㅋw'); i += 2; }
    else if (two === 'gu' && v(s[i + 2])) { ph.push(/[ei]/.test(s[i + 2]) ? 'ㄱ' : 'ㄱw'); i += 2; } else if (c === 'c') { ph.push(/[ei]/.test(nx) ? 'ㅅ' : 'ㅋ'); i++; } else if (c === 'g') { ph.push(/[ei]/.test(nx) ? 'ㅈ' : 'ㄱ'); i++; }
    else if (/[dt]/.test(c)) { const soft = nx === 'i' || (nx === 'e' && (i + 2 === s.length || (i + 3 === s.length && s[i + 2] === 's'))); ph.push(c === 'd' ? (soft ? 'ㅈ' : 'ㄷ') : soft ? 'ㅊ' : 'ㅌ'); i++; }
    else if (c === 'l' && !v(nx)) { ph.push('ㅜ'); i++; } else if (c === 'm' && i === s.length - 1) { ph.push('NG'); i++; } else if (c === 's' && v(s[i - 1]) && v(nx)) { ph.push('ㅈ'); i++; }
    else if (c === 'e' && end && i) { ph.push('ㅣ'); i++; } else if (c === 'o' && end && i) { ph.push('ㅜ'); i++; } else if (c === 'h') i++; else if (V5[c]) { ph.push(V5[c]); i++; } else {
      const k = { b: 'ㅂ', f: 'ㅍ', j: 'ㅈ', k: 'ㅋ', l: 'L', m: 'ㅁ', n: 'ㄴ', p: 'ㅍ', r: 'ㄹ', s: 'ㅅ', S: 'ㅅ', v: 'ㅂ', w: 'ㅇw', x: 'ㅅy', y: 'ㅣ', z: 'ㅈ' }[c] || 'ㅋ';
      ph.push(k); if (c === 'r' && !v(nx)) ph.push('ㅡ'); i++;
    }
  }
  return join(ph, { ㄴ: 'ㄴ', ㅁ: 'ㅁ', NG: 'ㅇ' });
}
function indonesian(w) {
  const s = bare(w).replace(/oe/g, 'u').replace(/dj/g, 'j').replace(/tj/g, 'c');
  const ph = [], v = (c) => /[aeiou]/.test(c || '');
  for (let i = 0; i < s.length;) {
    const c = s[i], two = s.slice(i, i + 2), nx = s[i + 1] || '';
    if (two === 'ng') { ph.push('NG'); if (v(s[i + 2])) ph.push('ㅇ'); i += 2; } else if (two === 'ny' && v(s[i + 2])) { ph.push('ㄴy'); i += 2; } else if (two === 'sy') { ph.push('ㅅy'); i += 2; } else if (two === 'kh') { ph.push('ㅎ'); i += 2; }
    else if (/^[bdgt]h$/.test(two)) { ph.push({ b: 'ㅂ', d: 'ㄷ', g: 'ㄱ', t: 'ㅌ' }[c]); i += 2; } else if (c === 'w' && v(nx)) { ph.push('ㅇw'); i++; } else if (c === 'y' && v(nx)) { ph.push('ㅇy'); i++; } else if (V5[c]) { if (s[i - 1] !== c) ph.push(V5[c]); i++; } else {
      if (s[i - 1] === c) { i++; continue; }
      const k = { b: 'ㅂ', c: 'ㅊ', d: 'ㄷ', f: 'ㅍ', g: 'ㄱ', h: 'ㅎ', j: 'ㅈ', k: 'ㅋ', l: 'L', m: 'ㅁ', n: 'ㄴ', p: 'ㅍ', q: 'ㅋ', r: 'ㄹ', s: 'ㅅ', t: 'ㅌ', v: 'ㅂ', x: 'ㅅ', z: 'ㅈ', w: 'ㅜ', y: 'ㅣ' }[c];
      ph.push(k); if (c === 'r' && !v(nx)) ph.push('ㅡ'); i++;
    }
  }
  return join(ph, { ㄴ: 'ㄴ', ㅁ: 'ㅁ', NG: 'ㅇ', L: 'ㄹ', ㅋ: 'ㄱ', ㅍ: 'ㅂ', ㅂ: 'ㅂ', ㅌ: 'ㅅ', ㄷ: 'ㅅ', ㄱ: 'ㄱ' });
}
const RULES = { zh: pinyin, es: spanish, pt: portuguese, id: indonesian, vi: (w) => vi(w) };

// ---- 번역문 고치기 ----
const HANGUL = /[가-힣]/;
const isLatin = (f) => /^[A-Za-zÀ-ỹ .'-]+$/.test(f);
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const ENTRIES = Object.entries(TABLE).filter(([k]) => k[0] !== '_').flatMap(([lang, rows]) => rows.map((r) => {
  const [forms, right, wrong] = r.split('=');
  return { lang, forms: forms.split('|'), right, wrong: (wrong || '').split('|').filter(Boolean).sort((a, b) => b.length - a.length) };
})).flatMap((e) => e.forms.map((form) => ({ ...e, form, re: isLatin(form) ? new RegExp(`(?<![A-Za-zÀ-ỹ])${esc(form)}(?![A-Za-zÀ-ỹ])`) : new RegExp(esc(form)) }))).sort((a, b) => b.form.length - a.form.length);

const PAIR = { 을: ['을', '를'], 를: ['을', '를'], 은: ['은', '는'], 는: ['은', '는'], 과: ['과', '와'], 와: ['과', '와'], 이: ['이', '가'], 가: ['이', '가'] };
/** 바꾼 이름 뒤의 조사를 받침에 맞춘다 */
function josa(name, rest) {
  const m = /^(을|를|은|는|과|와|이|가)(?![가-힣])/.exec(rest);
  if (!m) return rest;
  const p = parts(name[name.length - 1]);
  return p ? PAIR[m[1]][p[2] === ' ' ? 1 : 0] + rest.slice(1) : rest;
}
const TAIL = /^(?:[^가-힣]|$|성|시|현|군|구|주|항|강|도|섬|산|발|행|특별|직할|자치|지역|지방|총리|대통령|주석|당국|농|은|는|이|가|을|를|의|에|와|과|로|으로|만|서)/;
/** 이름 n이 끝나는 글자와 뒤 글자가 겹치면 하나로 (창장강 + 강) */
const put = (s, at, len, right) => { let rest = s.slice(at + len); if (/강$/.test(right) && rest.startsWith('강')) rest = rest.slice(1); return s.slice(0, at) + right + josa(right, rest); };
function swap(s, wrong, right) {
  for (let at = s.indexOf(wrong); at >= 0; at = s.indexOf(wrong, at + right.length)) {
    if ((at && HANGUL.test(s[at - 1])) || !TAIL.test(s.slice(at + wrong.length))) { if (s.indexOf(wrong, at + 1) < 0) break; at -= right.length - 1; continue; }
    s = put(s, at, wrong.length, right);
  }
  return s;
}

// 소리가 비슷한 자모를 한 무리로 보고 두 이름이 얼마나 다른지 (0 같다 ~ 1 다르다)
const FOLD = { ㄲ: 'ㄱ', ㅋ: 'ㄱ', ㄸ: 'ㄷ', ㅌ: 'ㄷ', ㅃ: 'ㅂ', ㅍ: 'ㅂ', ㅆ: 'ㅅ', ㅉ: 'ㅈ', ㅊ: 'ㅈ', ㅐ: 'ㅔ', ㅖ: 'ㅔ', ㅒ: 'ㅔ', ㅕ: 'ㅓ', ㅑ: 'ㅏ', ㅛ: 'ㅗ', ㅠ: 'ㅜ', ㅡ: 'ㅜ' };
const jamo = (w) => [...w.replace(/\s/g, '')].flatMap((c) => { const p = parts(c); return p ? p.filter((x, i) => x !== ' ' && !(i === 0 && x === 'ㅇ')) : [c]; });
function distance(a, b) {
  const x = jamo(a), y = jamo(b);
  let row = y.map((_, j) => j + 1); row.unshift(0);
  for (let i = 0; i < x.length; i++) {
    const next = [i + 1];
    for (let j = 0; j < y.length; j++) next.push(Math.min(next[j] + 1, row[j + 1] + 1, row[j] + (x[i] === y[j] ? 0 : (FOLD[x[i]] || x[i]) === (FOLD[y[j]] || y[j]) ? 0.25 : 1)));
    row = next;
  }
  return row[y.length] / Math.max(x.length, y.length, 1);
}
// 번역기가 영어식으로 옮긴 베트남 소리 → 비교할 때만 제 소리로 (트란 → 쩐)
const NAIVE = [['트란', '쩐'], ['트롱', '쫑'], ['트랑', '짱'], ['트린', '찐'], ['트루', '쭈'], ['트리', '찌'], ['구엔', '응우옌'], ['누엔', '응우옌']];
const naive = (w) => NAIVE.reduce((x, [a, b]) => x.replace(a, b), w);
// 나라 이름처럼 이름표로 고치지 않을 말 (Trung Quốc는 '중국'이다)
const VI_STOP = /^(?:Trung Quốc|Hàn Quốc|Triều Tiên|Nhật Bản|Việt Nam|Hoa Kỳ|Thái Lan|Ấn Độ|Đài Loan|Liên Hợp|Liên Bang|Đông Nam|Châu |Bộ |Thủ tướng|Tổng |Hội |Ban |Ủy )/;
const COUNTRY = /^(?:중국|한국|북한|일본|미국|베트남|태국|인도|대만|러시아|영국|호주)/;
/** 번역문에서 right와 소리가 가장 비슷한 덩이를 찾는다: 낱말 첫머리에서 시작해, 뒤가 조사·행정 단위이거나 비어야 한다 */
function similar(s, right, limit) {
  let best = null;
  const n = right.replace(/\s/g, '').length;
  for (let at = 0; at < s.length; at++) {
    if (!HANGUL.test(s[at]) || (at && HANGUL.test(s[at - 1]))) continue;
    for (let end = at + 1, k = 0; end <= s.length && k <= n + 1; end++) {
      const c = s[end - 1];
      if (HANGUL.test(c)) k++; else if (c !== ' ') break;
      if (k < Math.max(2, n - 1) || c === ' ' || !TAIL.test(s.slice(end))) continue;
      if (COUNTRY.test(s.slice(at, end))) continue;
      const d = Math.min(distance(right, s.slice(at, end)), distance(right, naive(s.slice(at, end))));
      if (d <= limit && (!best || d < best.d)) best = { at, len: end - at, d };
    }
  }
  return best;
}

/** 같은 이름을 괄호에 또 적은 것을 지운다: 탄짜(탄 짜), 응우옌 딴 둥(응우옌 탄 둥) */
const again = (t) => t.replace(/([가-힣]+(?: [가-힣]+){0,4})\s?\(\s*([가-힣]+(?: [가-힣]+){0,4})\s*\)/g, (m, a, b) => {
  const words = a.split(' ');
  for (let k = 1; k <= words.length; k++) if (distance(words.slice(-k).join(''), b) <= 0.3) return a;
  return m;
});

/** 원문(original)을 보고 번역문(spoken)의 이름을 바로잡는다 → { spoken, unsure: ['원문 이름→소리'] } */
function fix(spoken, original, lang) {
  let s = again(spoken).replace(/\s?\([\u4e00-\u9fff]+\)/g, ''), left = original || '';
  const unsure = [];
  for (const e of ENTRIES) {
    if (!e.re.test(left)) continue;
    left = left.replace(new RegExp(e.re.source, 'g'), ' ・ ');
    const before = s;
    for (const w of e.wrong) s = swap(s, w, e.right);
    for (const f of e.forms) if (isLatin(f)) s = s.replace(new RegExp(`(?<![A-Za-zÀ-ỹ])${esc(f)}(?![A-Za-zÀ-ỹ])(.?)`, 'g'), (m, r, at, all) => e.right + josa(e.right, all.slice(at + m.length - r.length)).slice(0, r.length));
    if (s === before && !s.replace(/\s/g, '').includes(e.right.replace(/\s/g, '')) && e.right.length >= 2) {
      const hit = similar(s, e.right, 0.3);
      if (hit) s = put(s, hit.at, hit.len, e.right);
    }
  }
  for (const e of ENTRIES) if (/^[\u4e00-\u9fff]{2,}$/.test(e.form) && s.includes(e.form)) s = s.split(e.form).join(e.right); // 번역문에 한자로 남은 지명
  if (lang === 'vi') { // 표에 없는 베트남 이름: 첫 글자가 대문자인 말이 둘 이상 이어진 것
    for (const m of left.matchAll(/(?<!\p{L})\p{Lu}\p{Ll}*(?: \p{Lu}\p{Ll}*)+(?!\p{L})/gu)) {
      if (!VI_MARK.test(m[0]) || VI_STOP.test(m[0])) continue;
      const right = vi(m[0]);
      if (!right || right.length < 2) continue;
      if (s.replace(/\s/g, '').includes(right)) continue;
      const hit = similar(s, right, 0.34);
      if (!hit) continue;
      const spaced = /\s/.test(s.slice(hit.at, hit.at + hit.len)) ? vi(m[0], false) : right;
      s = put(s, hit.at, hit.len, spaced);
      unsure.push(`${m[0]}→${spaced}`);
    }
  }
  const rule = RULES[lang];
  if (rule) s = s.replace(/(?<![A-Za-zÀ-ỹ0-9])([A-ZÀ-ỸĐ][a-zà-ỹđ]{2,})(?![A-Za-zÀ-ỹ0-9])(.?)/g, (m, w, r, at, all) => { // 영문 그대로 남은 이름
    if (DICT.has(w) || (lang !== 'zh' && !(original || '').includes(w))) return m;
    if (PHRASES.some((x) => x.split(' ').includes(w) && s.includes(x))) return m;
    const right = rule(w);
    if (!right || EN(w.toLowerCase()) === right) return m;
    unsure.push(`${w}→${right}`);
    return right + josa(right, all.slice(at + m.length - r.length)).slice(0, r.length);
  });
  return { spoken: s, unsure };
}

/** 영문 표기 → 소리 (js/pron.js·Pron.java 사전에 넣는다): 앱이 본문에서 만나는 이름도 같은 소리로 */
const latinWords = () => ENTRIES.filter((e) => isLatin(e.form)).map((e) => [e.form, e.right]);

module.exports = { PY, fix, vi, pinyin, spanish, portuguese, indonesian, distance, latinWords, ENTRIES };
if (require.main === module) for (const w of process.argv.slice(3)) console.log(w, '→', RULES[process.argv[2]](w));
