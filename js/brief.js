/*
 * 브리핑 원고 만들기: 서버(tools/collect.js)와 웹 화면이 같이 쓴다. 안드로이드 앱의 Brief.java가 같은 규칙을 따른다.
 * briefing.json에는 언론사(source)마다 기사가 들어 있고, 사람마다 고른 언론사로 섹션과 원고를 만든다.
 */
(function (root, factory) {
  if (typeof module === 'object' && module.exports) module.exports = factory();
  else root.Brief = factory();
})(typeof self !== 'undefined' ? self : this, function () {
  const DAYS = ['일', '월', '화', '수', '목', '금', '토'];

  function koreanDate(now) {
    const kst = new Date(now + 9 * 3600e3);
    return `${kst.getUTCMonth() + 1}월 ${kst.getUTCDate()}일 ${DAYS[kst.getUTCDay()]}요일`;
  }

  // 문장 끝에 마침표를 붙이되, 번역문처럼 이미 . ? ! 로 끝나면 그대로 둔다
  function sentence(s) {
    return /[.?!]$/.test(s) ? s : `${s}.`;
  }

  // 아나운서처럼: 요일에 맞춘 인사, 섹션마다 다른 연결 말, 언론사 소개, 맺음말 (안드로이드 Brief.java와 같은 문장)
  // evening: 오후 원고 (퇴근길). 앱은 듣는 시각(낮 12시 이후)으로 고른다
  function opening(date, evening) {
    if (evening) return `안녕하세요. ${date} 저녁, 퇴근길 뉴스 브리핑입니다.${date.endsWith('금요일') ? ' 한 주 동안 수고 많으셨습니다.' : ''}`;
    const extra = date.endsWith('월요일') ? ' 새로운 한 주, 힘차게 시작해 보시죠.' : date.endsWith('금요일') ? ' 한 주의 마무리, 오늘도 힘내세요.' : '';
    return `좋은 아침입니다. ${date}, 출근길 뉴스 브리핑입니다.${extra}`;
  }

  function intro(title, i, n) {
    if (i === 0) return `먼저 ${title}부터 전해 드립니다.`;
    if (i === n - 1) return `끝으로 ${title}입니다.`;
    return `${i % 2 ? '다음은' : '이어서'} ${title}입니다.`;
  }

  const EMPTY = '오늘은 새로 들어온 소식이 없습니다.';
  // 서버가 오늘 원고를 아직 못 만들어 앱이 어제 원고를 읽을 때 인사 뒤에 붙인다 (Brief.STALE과 같은 문장)
  const STALE = '오늘 소식은 아직 정리되지 않아, 어제 모은 뉴스로 전해 드립니다.';
  // 뉴스가 하나도 없을 때 (Brief.noNews와 같은 문장)
  const noNews = (date, evening) => `${evening ? '안녕하세요' : '좋은 아침입니다'}. ${date}입니다. 오늘은 뉴스를 가져오지 못했습니다. 안전 운전하세요.`;
  // 뉴스 뒤 제품 공부 한 회의 첫 줄 (Brief.lessonIntro와 같은 문장)
  const lessonIntro = (n, title) => `이어서 바이오플랜 제품 공부 시간입니다. 오늘은 ${n}회, ${sentence(title)}`;
  // 2기가 나온 뒤, 앱 설정에서 켜서 듣는 1기의 첫 줄 (Brief.basicIntro와 같은 문장)
  const basicIntro = (n, title) => `이어서 제품 공부 1기 기초 ${n}회, ${sentence(title)}`;
  const closing = (date, evening) => (evening
    ? `지금까지 ${date} 저녁 뉴스였습니다. 오늘 하루도 수고 많으셨습니다. 안전 운전하세요.`
    : `지금까지 ${date} 아침 뉴스였습니다. 오늘도 안전 운전하시고, 좋은 하루 보내세요.`);

  // 차에서 들을 원고. 문장 끝마다 마침표를 넣어 음성이 잠깐 쉬게 한다
  function buildScript(sections, now, evening) {
    const date = koreanDate(now);
    const lines = [opening(date, evening)];
    sections.forEach((sec, i) => {
      lines.push('');
      lines.push(intro(sec.title, i, sections.length));
      if (!sec.items.length) {
        lines.push(EMPTY);
        return;
      }
      let last = null;
      for (const it of sec.items) {
        if (sec.perSourceLabel && it.source !== last) lines.push(`${it.source} 소식입니다.`);
        last = it.source;
        lines.push(sentence(it.spoken));
      }
    });
    lines.push('');
    lines.push(closing(date, evening));
    return lines.join('\n') + '\n';
  }

  function defaults(b) {
    const ids = [];
    for (const sec of b.sections) for (const src of sec.sources) if (src.default) ids.push(src.id);
    return ids;
  }

  // 고른 언론사(없으면 기본값)로 섹션을 만든다. 고른 언론사가 하나도 없는 섹션은 뺀다.
  // 같은 사건(group)은 처음 나온 곳에서 한 번만, 언론사마다 take건, 섹션마다 limit건까지.
  // 언론사를 돌아가며 한 건씩 고르므로 고른 언론사는 기사가 있으면 모두 한 건 이상 나오고,
  // 고른 언론사가 limit보다 많으면 섹션은 고른 언론사 수만큼 늘어난다 (원고는 언론사 순서대로)
  // order: 사람이 정한 섹션 순서(섹션 id). 거기 없는 섹션은 원래 순서대로 그 뒤에 (Brief.ordered와 같은 규칙)
  function ordered(b, order) {
    if (!order || !order.length) return b.sections;
    const first = order.map((id) => b.sections.find((s) => s.id === id)).filter((s, i, a) => s && a.indexOf(s) === i);
    return [...first, ...b.sections.filter((s) => !first.includes(s))];
  }

  function select(b, enabled, order) {
    const on = new Set(enabled || defaults(b));
    const groups = new Set();
    const out = [];
    for (const sec of ordered(b, order)) {
      const srcs = sec.sources.filter((s) => on.has(s.id));
      if (!srcs.length) continue;
      const cap = Math.max(sec.limit, srcs.length);
      const per = srcs.map(() => []);
      const at = srcs.map(() => 0);
      let total = 0;
      for (let more = true; more && total < cap;) {
        more = false;
        srcs.forEach((src, k) => {
          if (total >= cap || per[k].length >= (src.take ?? 3)) return;
          while (at[k] < src.items.length) {
            const it = src.items[at[k]++];
            if (groups.has(it.group)) continue;
            groups.add(it.group);
            per[k].push(it);
            total++;
            more = true;
            return;
          }
        });
      }
      out.push({ id: sec.id, title: sec.title, perSourceLabel: !!sec.perSourceLabel, items: per.flat() });
    }
    return out;
  }

  function script(b, enabled, order) {
    const now = Date.parse(b.generatedAt);
    const sections = select(b, enabled, order);
    const evening = b.edition === 'evening';
    if (!sections.some((s) => s.items.length)) return `${noNews(koreanDate(now), evening)}\n`;
    return buildScript(sections, now, evening);
  }

  // 아이폰 단축어용 조각 원고: 단축어가 고른 언론사 조각을 차례로 받아 읽는다 (ios/<id>.txt, 앞뒤에 open·close)
  // 조각마다 따로 만들어서, 같은 사건이 두 언론사에 다 나오면 두 번 읽힐 수 있다
  function piece(b, id) {
    const date = koreanDate(Date.parse(b.generatedAt));
    if (id === 'open') return opening(date, b.edition === 'evening') + '\n';
    if (id === 'close') return closing(date, b.edition === 'evening') + '\n';
    for (const sec of b.sections) {
      const src = sec.sources.find((x) => x.id === id);
      if (!src) continue;
      const groups = new Set();
      const items = [];
      for (const it of src.items) {
        if (items.length >= src.take) break;
        if (groups.has(it.group)) continue;
        groups.add(it.group);
        items.push(it);
      }
      if (!items.length) return '';
      const head = sec.perSourceLabel ? `${src.name} 소식입니다.` : `${sec.title}입니다.`;
      return [head, ...items.map((it) => sentence(it.spoken))].join('\n') + '\n';
    }
    return '';
  }

  // 단축어에 붙여 넣을 코드: 시작 인사, 고른 언론사(화면 순서), 맺음말
  function iosCode(b, enabled, order) {
    const on = new Set(enabled || defaults(b));
    const ids = ordered(b, order).flatMap((sec) => sec.sources.filter((x) => on.has(x.id)).map((x) => x.id));
    return ['open', ...ids, 'close'].join(' ');
  }

  return { koreanDate, sentence, lessonIntro, basicIntro, buildScript, defaults, ordered, select, script, piece, iosCode, opening, intro, closing, noNews, EMPTY, STALE };
});
