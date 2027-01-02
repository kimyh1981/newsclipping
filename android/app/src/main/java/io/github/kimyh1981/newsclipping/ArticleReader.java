package io.github.kimyh1981.newsclipping;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * '전체 듣기': 폰이 그 순간 원문 기사 페이지를 열어 본문 문장만 뽑는다 (주인 결정 2026-10-18).
 * 서버는 본문을 모으거나 녹음하지 않는다 (제목·언론사·원문 링크만). 여기서 뽑은 글은 폰에서 읽고 버린다.
 * 페이지에서 본문만 고르는 일은 ArticleBody가 하고(2027-01-02), 여기서는 옮기기(외국어)·문장 나누기·말투를 맡는다.
 * 안드로이드에 기대지 않아 단위 테스트로 확인한다.
 */
final class ArticleReader {
    private ArticleReader() {}

    /** 이보다 길면 본문이 아니라 목록·댓글이 섞였다고 보고 자른다 */
    static final int MAX_CHARS = 20000; // 6,000자에서 긴 분석 기사 뒷부분이 잘렸다 (팜인사이트 8천 자, 2026-10-27). 넘으면 문단 경계에서 자른다

    /** 원문 주소 → 읽을 문장들 (네트워크를 쓰므로 화면 밖 스레드에서). 외국어 기사는 우리말로 옮겨 읽는다 (제목처럼) */
    static List<List<String>> read(String url) throws Exception {
        String text = text(Extras.get(url, 15000)); // 늦는 사이트도 기다린다 (YTN 8초 초과, 10/18 점검)
        if (foreign(text)) text = translate(plainUnits(text));
        return spoken(paragraphs(text));
    }

    /** 문단별 문장들 (자막 화면에서 위로 쓸면 다음 문단, 아래로 쓸면 이전 문단, 주인 요청 2026-10-18). 빈 문단은 뺀다 */
    static List<List<String>> paragraphs(String text) {
        List<List<String>> out = new ArrayList<>();
        String last = "";
        if (text == null) return out;
        for (String p : text.split("\n")) {
            if (!keep(p)) continue;
            List<String> s = new ArrayList<>();
            for (String x : split(p)) {
                if (x.equals(last)) continue; // 문단을 넘어 같은 문장이 되풀이되면 한 번만
                s.add(x);
                last = x;
            }
            if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    // ---- 본문을 말하듯 (주인 2026-12-31): '~했다' → '~했습니다', 긴 문장은 '했으며·했고'에서 나눈다. tools/polite.js와 같은 규칙 (tests/fixtures/polite.json) ----
    private static final String LAST = " ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";
    /** '다'로 끝나도 서술어가 아닌 말 */
    private static final Pattern NOT_VERB = Pattern.compile("(?:캐나다|바다|르완다|우간다|그레나다|보다|마다|모두 다|아마다|람다|소다|판다|^다|\\s다)$");
    private static final Pattern ENDS_DA = Pattern.compile("(?s)^(.*[가-힣]다)([.!?]*)$");
    private static final Pattern CLAUSE = Pattern.compile("([가-힣])(으며|고|지만),? ");
    private static final Pattern STAYS = Pattern.compile("(?:있|없|말|밝|전|덧|강|설|했|주|보|해)");
    private static final int LONG = 80, PART = 25;

    private static char coda(char c) { return c >= '가' && c <= '힣' ? LAST.charAt((c - '가') % 28) : '?'; }
    private static char withCoda(char c, char k) { return (char) (c - (c - '가') % 28 + LAST.indexOf(k)); }

    /** 문장 끝만 존댓말로 ('…다."'처럼 남의 말을 옮긴 것은 그대로) */
    static String polite(String s) {
        Matcher m = ENDS_DA.matcher(s);
        if (!m.find()) return s;
        String w = m.group(1);
        int n = w.length();
        if (n < 2 || NOT_VERB.matcher(w).find()) return s;
        char c = w.charAt(n - 2), k = coda(c);
        if (k == '?' || c == '니' && n > 2 && coda(w.charAt(n - 3)) == 'ㅂ') return s;
        String head = w.substring(0, n - 2);
        String v;
        if (c == '는' && !head.isEmpty()) v = head + "습니다"; // 먹는다 → 먹습니다
        else if (c == '니' && head.endsWith("아")) v = head + "닙니다";
        else if (c == '째' || c == '해') v = head + c + "입니다"; // 2년째다, 30년이 되는 해다
        else if (k == 'ㄴ' || k == ' ' || k == 'ㄹ') v = head + withCoda(c, 'ㅂ') + "니다"; // 한다 합니다, 크다 큽니다, 것이다 것입니다
        else v = head + c + "습니다"; // 했다 했습니다
        return v + m.group(2);
    }

    /** 긴 문장을 '…했으며, …' '…했고, …'에서 나눈다: 가운데에 가장 가까운 곳. 큰따옴표 안에서는 나누지 않는다 */
    static List<String> splitLong(String s) {
        List<String> out = new ArrayList<>();
        if (s.length() < LONG) { out.add(s); return out; }
        double best = -1;
        int left = 0, next = 0;
        boolean but = false;
        Matcher m = CLAUSE.matcher(s);
        while (m.find()) {
            if (coda(m.group(1).charAt(0)) != 'ㅆ' || m.group(2).equals("고") && STAYS.matcher(s.substring(m.end())).lookingAt()) continue;
            int l = m.start() + 1, r = s.length() - m.end();
            if (l < PART || r < PART || s.substring(0, l).replaceAll("[^\"“”]", "").length() % 2 == 1) continue;
            double off = Math.abs(l - s.length() / 2.0);
            if (best < 0 || off < best) { best = off; left = l; next = m.end(); but = m.group(2).equals("지만"); }
        }
        if (best < 0) { out.add(s); return out; }
        out.addAll(splitLong(s.substring(0, left) + "다."));
        out.addAll(splitLong((but ? "하지만 " : "") + s.substring(next)));
        return out;
    }

    static List<List<String>> spoken(List<List<String>> paragraphs) {
        List<List<String>> out = new ArrayList<>();
        for (List<String> p : paragraphs) {
            List<String> q = new ArrayList<>();
            for (String s : p) for (String x : splitLong(s)) q.add(polite(x));
            out.add(q);
        }
        return out;
    }

    /** 한글이 거의 없으면 외국어 기사 */
    static boolean foreign(String text) {
        int hangul = 0, letters = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c)) { letters++; if (c >= 0xAC00 && c <= 0xD7A3) hangul++; }
        }
        return letters >= 40 && hangul * 10 < letters * 3;
    }

    // ---- 번역기에 넣기 전에 인도식 수·단위를 흔한 꼴로 (tools/units.js와 같은 규칙, tests/fixtures/units.json) ----
    private static final String NUM = "(\\d[\\d,]*(?:\\.\\d+)?)";
    private static final Pattern LAKH = Pattern.compile("(?i)" + NUM + "[\\s-]*(lakh crore|lakhs?|lacs?|crores?)(?![A-Za-z0-9_])");
    private static final Pattern INDIAN = Pattern.compile("(?<![\\d,.])\\d{1,2}(?:,\\d{2})+,\\d{3}(?![\\d,])");
    private static final Pattern QUINTAL = Pattern.compile("(?i)" + NUM + "[\\s-]*quintals?(?![A-Za-z0-9_])");

    private static double num(String s) { return Double.parseDouble(s.replace(",", "")); }
    private static String grouped(double n) { return String.format(java.util.Locale.ROOT, "%,d", Math.round(n)); }
    private static String amount(double n) {
        double[] u = {1e12, 1e9, 1e6};
        String[] w = {" trillion", " billion", " million"};
        for (int i = 0; i < 3; i++) if (n >= u[i]) {
            double x = Math.round(n / u[i] * 100) / 100.0;
            return (x == Math.rint(x) ? String.valueOf((long) x) : String.valueOf(x)) + w[i];
        }
        return grouped(n);
    }

    /** 무료 번역기는 'quintal'을 '5분'으로, 'crore'를 열 배 틀리게 옮겼고, 'Dr.'의 점에서 문장을 끊었다 (2027-01-02) */
    static String plainUnits(String s) {
        s = s.replaceAll("(?<![A-Za-z0-9_])(Rs|Rp)\\.\\s?(?=\\d)", "$1 ");
        Matcher m = LAKH.matcher(s);
        StringBuffer b = new StringBuffer();
        while (m.find()) {
            String u = m.group(2).toLowerCase(java.util.Locale.ROOT);
            m.appendReplacement(b, amount(num(m.group(1)) * (u.contains(" ") ? 1e12 : u.startsWith("c") ? 1e7 : 1e5)));
        }
        m.appendTail(b);
        m = INDIAN.matcher(b.toString());
        b = new StringBuffer();
        while (m.find()) m.appendReplacement(b, grouped(num(m.group())));
        m.appendTail(b);
        m = QUINTAL.matcher(b.toString());
        b = new StringBuffer();
        while (m.find()) m.appendReplacement(b, grouped(num(m.group(1)) * 100) + " kg");
        m.appendTail(b);
        return b.toString()
                .replaceAll("(?i)\\s*/\\s?(?:quintal|qtl)(?![A-Za-z0-9_])", " per 100 kg").replaceAll("(?i)(?<![A-Za-z0-9_])(?:per|an?)\\s+(?:quintal|qtl)(?![A-Za-z0-9_])", "per 100 kg")
                .replaceAll("(?<![A-Za-z0-9_])(Mr|Mrs|Ms|Dr|Prof|Gen|Sen|Rep|Gov|Smt|Shri|St)\\.(?=\\s[A-Z])", "$1")
                .replaceAll("(?<![A-Za-z0-9_])No\\.\\s?(?=\\d)", "No ")
                .replaceAll("(?<![A-Za-z0-9_])(Inc|Ltd|Co|Corp)\\.(?=,|\\s[a-z])", "$1");
    }

    /** 문단을 모아 1,500자씩 무료 구글 번역(gtx)으로 옮긴다. 못 옮긴 덩어리는 버린다 (외국어를 한국어 목소리로 읽지 않게) */
    static String translate(String text) {
        StringBuilder out = new StringBuilder(), chunk = new StringBuilder();
        for (String p : (text + "\n").split("\n")) {
            if (chunk.length() > 0 && chunk.length() + p.length() > 1500) { out.append(translateChunk(chunk.toString())); chunk.setLength(0); }
            if (!p.trim().isEmpty()) chunk.append(p).append('\n');
        }
        if (chunk.length() > 0) out.append(translateChunk(chunk.toString()));
        return out.toString();
    }

    private static String translateChunk(String text) {
        try {
            String json = Extras.get("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=ko&dt=t&q=" + java.net.URLEncoder.encode(text, "UTF-8"), 15000);
            org.json.JSONArray parts = new org.json.JSONArray(json).optJSONArray(0);
            StringBuilder b = new StringBuilder();
            if (parts != null) for (int i = 0; i < parts.length(); i++) {
                org.json.JSONArray x = parts.optJSONArray(i);
                if (x != null && !x.isNull(0)) b.append(x.optString(0));
            }
            return b.toString().trim().isEmpty() ? "" : b.append('\n').toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** 페이지 HTML → 읽을 문장들. 본문을 못 찾으면 빈 목록 (그러면 앱이 '본문을 가져오지 못했습니다'라고 하고 넘어간다) */
    static List<String> sentences(String html) {
        List<String> all = new ArrayList<>();
        for (List<String> p : paragraphs(text(html))) all.addAll(p);
        return all;
    }

    /** 본문 문단 (줄마다 한 문단). 본문 고르기·군글 거르기는 ArticleBody */
    static String text(String html) {
        StringBuilder out = new StringBuilder();
        for (String p : ArticleBody.read(html)) out.append(p).append('\n');
        return cap(out.toString());
    }

    /** 본문 문단인가: 날짜·기자 이름·사진 설명 같은 군글이면 버린다. 짧아도 '…다.'처럼 끝나면 읽는다 */
    static boolean keep(String p) { return ArticleBody.keep(p, true); }
    static String tidy(String p) { return ArticleBody.tidy(p); }

    private static String cap(String text) {
        if (text.length() <= MAX_CHARS) return text;
        int cut = text.lastIndexOf('\n', MAX_CHARS);
        return text.substring(0, cut > 0 ? cut + 1 : MAX_CHARS);
    }

    /** 20자 이하 괄호 (앞 빈칸까지) */
    private static final Pattern PAREN = Pattern.compile("\\s*\\(\\s*[^()]{1,20}\\s*\\)");
    /** U.S. 같은 점 찍은 머리글자 */
    private static final Pattern INITIALS = Pattern.compile("(?<![A-Za-z])((?:[A-Z]\\.){2,})");
    /** 영문 약어 + 우리말 풀이: 풀이를 읽는다 (IMF(국제통화기금)가 → 국제통화기금이, 2026-10-27) */
    private static final Pattern GLOSS = Pattern.compile("(?<![A-Za-z])([A-Z]{2,6})\\s?\\(([가-힣]{3,15}(?: [가-힣]{2,8})?)\\)(으로|로|을|를|은|는|과|와|이(?![가-힣])|가(?![가-힣]))?");
    /** 이런 말이 든 괄호는 풀이가 아니라 덧붙임이다 (GDP(명목 기준)) */
    private static final Pattern NOT_GLOSS = Pattern.compile("기준|대비|명목|실질|잠정|추정|예상|전년|전월|포함|제외|단위|평균|누적|이하|이상|미만|초과");

    /** '사진은 2일 서울 시내 식당 앞에 걸린 메뉴판.': 사진 설명 */
    private static final Pattern PHOTO_LINE = Pattern.compile("^사진은 .*[^다요까]\\.?$");

    static String gloss(String s) {
        Matcher m = GLOSS.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String r = NOT_GLOSS.matcher(m.group(2)).find() ? m.group() : Pron.josa(m.group(2), m.group(3));
            m.appendReplacement(sb, Matcher.quoteReplacement(r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** 문단들 → 문장들. 소리 내어 읽기 좋게 다듬는다 (서버 speechSentences의 주요 규칙) */
    static List<String> split(String text) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;
        StringBuilder all = new StringBuilder();
        for (String p : text.split("\n")) if (keep(p)) all.append(tidy(p)).append(' ');
        // 가운뎃점 닮은 기호는 NFKC 전에 ·로: NFKC가 ㆍ를 옛 한글 자모로 바꿔 소리에서 지워졌다 ('9ㆍ11'을 '구십일'로, 2026-10-27)
        String s = Normalizer.normalize(all.toString().replaceAll("[ㆍᆞ‧⋅・･∙]", "·"), Normalizer.Form.NFKC);
        s = s.replaceAll("\\s*(?:[가-힣]{3}\\s+){0,2}[가-힣]{2,4}\\s*(?:기자|특파원|객원기자)\\s*=\\s*", ". "); // 부제 … 홍길동 기자 = 본문 → 부제. 본문
        s = gloss(s); // IMF(국제통화기금)가 → 국제통화기금이
        // 비무장지대(DMZ) → 비무장지대. 뒤에 조사가 붙으면 앞 빈칸까지 지운다: '구매력 을'처럼 조사만 떨어져 들렸다 (2026-10-27)
        Matcher pm = PAREN.matcher(s);
        StringBuffer pb = new StringBuffer();
        while (pm.find()) {
            boolean glued = pm.end() < s.length() && s.charAt(pm.end()) >= '가' && s.charAt(pm.end()) <= '힣';
            boolean spaced = Character.isWhitespace(pm.group().charAt(0)); // '정부는 (가칭)농업위원회를': 괄호 앞이 띄어져 있었으면 뒤는 새 낱말이다
            pm.appendReplacement(pb, glued && !spaced ? "" : " ");
        }
        pm.appendTail(pb);
        s = pb.toString();
        s = s.replaceAll("[\\u4e00-\\u9fff]+", ""); // 한자는 읽지 않는다
        s = s.replaceAll("[‘’'`]", ""); // 큰따옴표는 남긴다: 인용 앞 쉼을 Pron이 만들고 지운다 (2026-10-27)
        // 숫자 아닌 ~(서울~부산, 9시~오후 6시)는 Pron이 '에서'로 읽는다 (쉼표로 바꾸면 '서울, 부산'으로 들렸다, 2026-10-27)
        s = s.replaceAll("…|\\.{3,}", ", ").replaceAll("(\\d)\\s*~\\s*(?=\\d)", "$1에서 ");
        s = s.replaceAll("\\s+", " ");
        s = s.replaceAll("(\\d)\\.(?=\\d)", "$1․"); // 3.5% 의 점에서 자르지 않는다
        // 2026. 10. 27. 같은 날짜와 U.S. 같은 머리글자의 점에서 자르지 않는다 (날짜는 세 문장으로, U.S.는 통째로 사라졌다, 2026-10-27)
        s = s.replaceAll("(\\d{4})\\.\\s?(\\d{1,2})\\.\\s?(\\d{1,2})\\.?", "$1년 $2월 $3일");
        Matcher im = INITIALS.matcher(s);
        StringBuffer ib = new StringBuffer();
        while (im.find()) im.appendReplacement(ib, Matcher.quoteReplacement(im.group(1).replace('.', '․')));
        im.appendTail(ib);
        s = ib.toString();
        Matcher m = Pattern.compile("[^.?!。]+(?:[.?!。]+|$)").matcher(s);
        while (m.find()) {
            String x = m.group().replace('․', '.').replaceAll("^[\\s,]+|[\\s,]+$", "");
            // 큰따옴표가 홀수면(여러 문장 인용이 마침표에서 잘림) 이 문장의 큰따옴표를 모두 지운다: 자막이 깨지고 쉼이 엉뚱해진다
            if (x.replaceAll("[^\"“”]", "").length() % 2 == 1) x = x.replaceAll("[\"“”]", "").trim();
            x = x.replaceAll("^[가-힣]{2,4}\\s*(?:기자|특파원)\\s+(?=\\S)", ""); // 문장 앞 '고봉준 기자 프로야구…'
            if (!x.matches(".*[가-힣a-zA-Z0-9]{2}.*") || ArticleBody.onlyDate(x) || PHOTO_LINE.matcher(x).find()) continue; // 사진 설명에 붙은 '2026.01.02.' (뉴스핌)
            x = x.matches(".*[.?!][\"”]?$") ? x : x + ".";
            if (!out.isEmpty() && out.get(out.size() - 1).equals(x)) continue; // 같은 문장이 잇따르면 한 번만 (요약문 반복)
            out.add(x);
        }
        return out;
    }
}
