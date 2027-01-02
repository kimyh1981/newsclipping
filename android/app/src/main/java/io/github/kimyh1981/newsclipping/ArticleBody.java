package io.github.kimyh1981.newsclipping;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 기사 페이지에서 본문 줄만 고른다 (주인 2027-01-02 "읽을 필요 없는 내용은 읽지 말고 본문만 읽도록").
 * 예전에는 &lt;p&gt; 문단만 모아서, 문단 표시를 안 쓰는 곳(AI타임스·전자신문·뉴스1·조선일보)은 요약 한 줄만 읽었고,
 * 입력 날짜·시각 줄('2027/01/02 09:06')은 길기만 하면 본문으로 읽었다. 2027-01-02 기사 86개로 재며 고쳤다.
 *
 * 차례: ① 본문 상자(articleBody 같은 이름)를 찾고 ② 없거나 작으면 문장이 가장 많이 모인 상자 ③ 화면 글이 없으면 페이지 안 자료(JSON)
 * ④ 그래도 없으면 기사 요약. 상자 안에서도 사진 설명·기자 이름·날짜·소제목·관련 기사처럼 본문이 아닌 줄은 뺀다.
 */
final class ArticleBody {
    private ArticleBody() {}

    /** 통째로 건너뛰는 태그 (안의 글이 글이 아니다) */
    private static final Set<String> RAW = set("script style noscript template textarea title");
    private static final Set<String> VOID = set("area base br col embed hr img input link meta source track wbr");
    /** 글줄 안의 태그: 떼어도 줄이 나뉘지 않는다 ('<b>AI</b>가'가 'AI 가'로 벌어져 끊겨 들렸다) */
    private static final Set<String> INLINE = set("a abbr b bdi bdo big cite code data del dfn em font i ins kbd mark q s samp small span strike strong sub sup time tt u var wbr");
    private static final Set<String> SKIP = set("figure figcaption nav footer header aside button select svg iframe form video audio object dialog menu canvas");
    /** 이런 이름의 상자는 본문이 아니다 */
    private static final Pattern BAD = Pattern.compile("(?i)(?:^|[\\s_-])(?:captions?|img[-_]?desc|photo[-_]?desc|desc[-_]?photo|copyrights?|byline|reporters?|journalist|writers?"
            + "|relat(?:ed|ion)[a-z]*|recommend[a-z]*|recirc[a-z]*|taboola[a-z]*|dable[a-z]*|outbrain[a-z]*|ads?|advert[a-z]*|banner|sns|share|sharing|social|subscri[a-z]*"
            + "|newsletter[a-z]*|promo[a-z]*|tags?|keywords?|comments?|reply|poll|vote|tts|blind|sr-only|visually-hidden|breadcrumbs?|popup|modal|paywall|toolbar|datetime|update-time)(?:$|[\\s_-])");
    private static final Pattern HIDDEN = Pattern.compile("(?i)\\sstyle\\s*=\\s*[\"'][^\"']*display\\s*:\\s*none|\\shidden(?:[\\s=>/]|$)");
    private static final Pattern BOX1 = Pattern.compile("(?i)itemprop\\s*=\\s*[\"']?articleBody|id\\s*=\\s*[\"']?dic_area");
    private static final Pattern BOX2 = Pattern.compile("(?i)(?:^|\\s)(?:article-view-content-div|article[-_]?body(?:[-_]?content)?|article[-_]?(?:text|content|txt)|articleCont(?:ent)?s?|news[-_]?body"
            + "|news[-_]?content|view[-_]?con(?:tent)?s?|entry-content|post[-_]?content|story[-_]?body|story[-_]?content|main[-_]?text|detail-content|hk-article-body|the_content"
            + "|ArticleBody-articleBody|ezrichtext-field|prose)(?=\\s|$)");
    private static final Pattern ID = attrPattern("id"), CLASS = attrPattern("class");
    private static final Pattern META = Pattern.compile("(?i)<meta[^>]+(?:property=\"og:description\"|name=\"description\")[^>]+content=\"([^\"]+)\"");
    private static final int MAX_BOXES = 40;

    private static Set<String> set(String words) { return new HashSet<>(Arrays.asList(words.split(" "))); }
    private static Pattern attrPattern(String a) { return Pattern.compile("(?i)\\s" + a + "\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))"); }

    /** 페이지 조각: 글(kind 't'), 여는 태그('o'), 닫는 태그('c') */
    private static final class Tok {
        final char kind;
        final String name;
        final int from, to;
        Tok(char kind, String name, int from, int to) { this.kind = kind; this.name = name; this.from = from; this.to = to; }
    }

    private static List<Tok> tokens(String h) {
        List<Tok> t = new ArrayList<>();
        String low = h.toLowerCase(Locale.ROOT); // 글자 수가 그대로인 ROOT 소문자만 쓴다
        if (low.length() != h.length()) low = h;
        int i = 0, n = h.length();
        while (i < n) {
            int j = h.indexOf('<', i);
            if (j < 0) j = n;
            if (j > i) t.add(new Tok('t', "", i, j));
            if (j >= n) break;
            if (h.startsWith("<!--", j)) { int e = h.indexOf("-->", j + 4); i = e < 0 ? n : e + 3; continue; }
            char c = j + 1 < n ? h.charAt(j + 1) : ' ';
            boolean letter = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
            if (!letter && c != '/' && c != '!' && c != '?') { t.add(new Tok('t', "", j, j + 1)); i = j + 1; continue; }
            int e = j + 1;
            char q = 0;
            for (; e < n; e++) {
                char x = h.charAt(e);
                if (q != 0) { if (x == q) q = 0; }
                else if ((x == '"' || x == '\'') && h.charAt(e - 1) == '=') q = x;
                else if (x == '>') break;
            }
            if (e >= n || e - j > 20000) { e = h.indexOf('>', j); if (e < 0) break; }
            boolean close = c == '/';
            int s = j + (close ? 2 : 1), m = s;
            while (m < e && Character.isLetterOrDigit(h.charAt(m)) && h.charAt(m) < 128) m++;
            String name = low.substring(s, Math.max(s, m));
            i = e + 1;
            if (name.isEmpty()) continue;
            if (!close && RAW.contains(name)) {
                int x = low.indexOf("</" + name, i);
                if (x < 0) break;
                int g = h.indexOf('>', x);
                i = g < 0 ? n : g + 1;
                continue;
            }
            t.add(new Tok(close ? 'c' : 'o', name, j, e + 1));
        }
        return t;
    }

    /** 여는 태그 i가 닫히는 자리 (없으면 끝). p는 다음 p 앞에서도 닫힌다 */
    private static int end(List<Tok> t, int i, int limit) {
        String n = t.get(i).name;
        if (VOID.contains(n)) return i;
        int depth = 0;
        for (int k = i; k < limit; k++) {
            Tok x = t.get(k);
            if (!x.name.equals(n)) continue;
            if (x.kind == 'o') { if (n.equals("p") && k > i) return k - 1; depth++; }
            else if (x.kind == 'c' && --depth == 0) return k;
        }
        return limit - 1;
    }

    private static int textLen(List<Tok> t, int a, int b) {
        int n = 0;
        for (int k = a; k <= b; k++) if (t.get(k).kind == 't') n += t.get(k).to - t.get(k).from;
        return n;
    }

    private static String attr(String tag, Pattern p) {
        Matcher m = p.matcher(tag);
        if (!m.find()) return "";
        return m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
    }

    /** 상자(a~b) 안의 글을 줄로. 본문이 아닌 상자는 건너뛴다 (단, 상자 글의 절반이 넘으면 이름이 어떻든 본문이다) */
    private static List<String> lines(String h, List<Tok> t, int a, int b) {
        int total = Math.max(1, textLen(t, a, b));
        StringBuilder out = new StringBuilder();
        for (int k = a; k <= b; k++) {
            Tok x = t.get(k);
            if (x.kind == 't') {
                for (int c = x.from; c < x.to; c++) { char ch = h.charAt(c); out.append(ch == '\r' || ch == '\n' || ch == '\t' || ch == '\u0001' ? ' ' : ch); }
                continue;
            }
            if (x.kind == 'o' && k > a && !VOID.contains(x.name)) {
                String s = h.substring(x.from, x.to);
                if (SKIP.contains(x.name) || HIDDEN.matcher(s).find() || BAD.matcher(attr(s, CLASS) + " " + attr(s, ID)).find()) {
                    int e = end(t, k, b + 1);
                    if (textLen(t, k, e) * 2 < total) { if (!INLINE.contains(x.name)) out.append('\n'); k = e; continue; }
                }
            }
            if (x.name.equals("br")) out.append('\u0001');
            else if (!INLINE.contains(x.name) && !x.name.equals("img")) out.append('\n');
        }
        List<String> res = new ArrayList<>();
        for (String block : out.toString().split("\n")) {
            String[] ps = block.split("\u0001", -1);
            StringBuilder cur = new StringBuilder();
            for (int i = 0; i < ps.length; i++) {
                String p = clean(ps[i]);
                if (!p.isEmpty()) {
                    if (cur.length() > 0) cur.append(' ');
                    cur.append(p);
                    // 화면 너비에 맞춰 끊은 줄(30자 넘고 문장이 안 끝남)은 이어 붙인다
                    boolean ended = p.length() < 30 || LINE_END.matcher(p).find() || i + 1 < ps.length && BULLET.matcher(clean(ps[i + 1])).find();
                    if (!ended) continue;
                }
                if (cur.length() > 0) res.add(cur.toString());
                cur.setLength(0);
            }
            if (cur.length() > 0) res.add(cur.toString());
        }
        return res;
    }
    private static final Pattern LINE_END = Pattern.compile("[.?!。\"”'’\\])]$"), BULLET = Pattern.compile("^[▲△■●◆○□◇▶▷※<\\[【-]");

    private static final Map<String, String> NAMED = new HashMap<>();
    static {
        String[] e = {"lsquo", "'", "rsquo", "'", "ldquo", "\"", "rdquo", "\"", "sbquo", "'", "bdquo", "\"", "prime", "'", "middot", "·", "hellip", "…", "ndash", "-", "mdash", "-", "minus", "-",
            "times", "×", "deg", "°", "plusmn", "±", "frac12", "½", "euro", "€", "pound", "£", "yen", "¥", "cent", "¢", "reg", "", "trade", "", "copy", "ⓒ", "laquo", "\"", "raquo", "\"", "lsaquo", "'", "rsaquo", "'",
            "uarr", "↑", "darr", "↓", "rarr", "→", "larr", "←", "ensp", " ", "emsp", " ", "thinsp", " ", "nbsp", " ", "bull", " ", "shy", "", "zwnj", "", "zwj", "", "lrm", "", "rlm", "",
            "amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'"};
        for (int i = 0; i < e.length; i += 2) NAMED.put(e[i], e[i + 1]);
    }
    private static final Pattern ENTITY = Pattern.compile("&(?:#(\\d{1,7})|#[xX]([0-9a-fA-F]{1,6})|([a-zA-Z]+\\d*));");
    private static final Pattern TAG_TEXT = Pattern.compile("</?[a-zA-Z][^>]{0,300}>");

    /** 기호 이름(&amp;lsquo; 따위)을 글자로 풀고 빈칸을 고른다 */
    static String clean(String s) {
        for (int round = 0; round < 2 && s.indexOf('&') >= 0; round++) { // &amp;lsquo; 처럼 두 번 감싼 것도
            Matcher m = ENTITY.matcher(s);
            StringBuffer b = new StringBuffer();
            while (m.find()) {
                String r = m.group();
                if (m.group(3) != null) { String v = NAMED.get(m.group(3)); if (v != null) r = v; }
                else {
                    int cp = m.group(1) != null ? Integer.parseInt(m.group(1)) : Integer.parseInt(m.group(2), 16);
                    r = cp == 160 || cp < 32 ? " " : Character.isValidCodePoint(cp) ? new String(Character.toChars(cp)) : " ";
                }
                m.appendReplacement(b, Matcher.quoteReplacement(r));
            }
            m.appendTail(b);
            s = b.toString();
        }
        return TAG_TEXT.matcher(s).replaceAll("").replaceAll("[\\s\\u00a0\\u200b-\\u200f\\ufeff\\u2028\\u2029\\u3000]+", " ").trim();
    }

    // ---- 줄 거르기 ----
    /** 이런 말이 있으면 본문이 아니다 */
    private static final Pattern HARD = Pattern.compile("(?i)무단\\s*전재|재배포\\s*(?:금지|를? 금)|저작권자|copyright|ⓒ|©|all rights reserved|▶|☞|기사\\s*제보|제보하기|제보는|제보가\\s*뉴스|광고\\s*문의|글자\\s*크기|URL\\s*복사|링크\\s*복사"
            + "|기사를?\\s*공유|공유하기|대답해\\s*드릴게요|읽어\\s*드립니다|투자\\s*(?:판단|권유).{0,60}(?:책임|아닙니다|않습니다)|투자\\s*권유|손실\\s*책임|AI\\s*요약|요약\\s*정보|사진\\s*=|사진\\s*제공|그래픽\\s*="
            + "|data-src|class=|src=|<\\s*/?[a-zA-Z]+[ >/]|getty\\s*images|e-?mail\\s*:|điện\\s*thoại|ghi\\s*rõ\\s*nguồn|dilarang\\s*keras|google\\s*news|구글\\s*뉴스");
    /** 이런 말은 본문 문장에도 나온다 ('카카오톡이 새 기능을 내놨다'): 온전한 문장이면 읽는다 */
    private static final Pattern SOFT = Pattern.compile("(?i)관련\\s*기사|많이\\s*본|인기\\s*기사|추천\\s*기사|이\\s*시각|구독|좋아요|댓글|카카오톡|페이스북|트위터|앱\\s*다운|로그인|회원가입|궁금한\\s*점|subscribe|newsletter|sign\\s*up|save\\s*up\\s*to"
            + "|advertisement|cookie|follow\\s*us|share\\s*this|read\\s*more|see\\s*also|related\\s*:|baca\\s*juga|xem\\s*thêm|disclaimer|(?<![a-z])register(?![a-z])|click\\s*here|(?<![a-z])fax(?![a-z])|(?<![a-z])tel(?![a-z])"
            + "|view\\s*details|記事共有|有料登録|無料登録|リンク先");
    private static final String ROLE = "(?:인턴\\s*|수습\\s*|선임\\s*|전문\\s*|객원\\s*|사진\\s*|영상\\s*)?(?:기자|특파원|논설위원|해설위원|편집위원|편집국장|편집장|통신원|리포터|앵커|PD|에디터)";
    private static final String NAMES = "(?:[가-힣]{2,4}[\\s·,ㆍ]+){0,4}";
    private static final Pattern BYLINE = Pattern.compile("^(?:글|취재|사진|영상|정리|편집)?[\\s·=:/]*" + NAMES + "[가-힣]{2,4}\\s*" + ROLE + "(?:[\\s,·/|]|[가-힣]{2,4}\\s*" + ROLE + ")*$");
    private static final String SURNAME = "[김이박최정강조윤장임한오서신권황안송류전홍고문양손배백허유남심노하곽성차주우구민진지엄채원천방공현함변염여추도소석선설마길연위표명기반라왕금옥육인맹제모탁국어은편용]";
    /** 문단 앞 '홍길동 기자 =', '박시몬 기자 ' */
    private static final Pattern LEAD = Pattern.compile("^(?:" + NAMES + "[가-힣]{2,4}\\s*" + ROLE + "\\s*[=|ㅣ/:]|" + SURNAME + "[가-힣]{2}\\s*" + ROLE + "(?=\\s))\\s*");
    private static final Pattern HAS_DATE = Pattern.compile("(?:19|20)\\d{2}\\s*[./년-]\\s*\\d{1,2}|\\d{1,2}:\\d{2}");
    private static final Pattern DATE_TIME = Pattern.compile("(?:19|20)\\d{2}\\s*[./년-]\\s*\\d{1,2}\\s*[./월-]\\s*\\d{1,2}\\s*일?\\.?|\\(?[월화수목금토일](?:요일)?\\)|(?:오전|오후|AM|PM|am|pm)\\s*(?=\\d)"
            + "|\\d{1,2}\\s*[:시]\\s*\\d{1,2}\\s*분?(?::\\d{1,2})?|(?:AM|PM|KST)(?![A-Za-z])");
    private static final Pattern DATE_LABEL = Pattern.compile("(?i)기사|입력|수정|등록|승인|게재|발행|업데이트|최종|송고|작성|날짜|일시|시간|댓글|조회수?|추천|공유|인쇄|스크랩|글자|크기|폰트|가나?|지면|[A-Z]?\\d+면|published|updated|posted|last|modified|on|at|by|date");
    private static final Pattern CREDIT = Pattern.compile("(?:갈무리|캡처|캡쳐|제공|자료\\s*사진|연합뉴스|뉴시스|로이터|게티이미지\\S*|셔터스톡|픽사베이|합성\\s*사진|일러스트|홈페이지)[\\s\\].)]*$|^(?:자료|출처|사진|그래픽|표|그림|이미지|영상)\\s*[=:]");
    private static final Pattern END_KO = Pattern.compile("(?:[다요까죠오자네군]|는가|인가|시길|세요|시오)[.?!…]*[\"'”’)\\]]*$|[가-힣][.?!]\\s*[\"'”’)\\]]*$");
    private static final Pattern END_ANY = Pattern.compile("[.?!。？！][\"'”’)\\]]*$");
    private static final Pattern VERB_END = Pattern.compile("[다요]\\.?[\"'”’]*$"), VERB_DOT = Pattern.compile("[다요]\\.[\"'”’]*$");
    /** 통째로 괄호인 줄: [축산신문 권재만 기자] */
    private static final Pattern WHOLE_BRACKET = Pattern.compile("^[\\[(【<〈][^\\])】>〉]{1,60}[\\])】>〉]\\.?$");
    private static final Pattern LAST_PAREN = Pattern.compile("\\s*[(（][^()（）]{1,24}[)）]\\s*$");

    /** 입력·수정 날짜와 시각뿐인 줄 ('입력 :2027/01/02 09:06 수정: 2027/01/02 11:03') */
    static boolean onlyDate(String s) {
        if (s.length() >= 120 || !HAS_DATE.matcher(s).find() || VERB_DOT.matcher(s).find()) return false;
        String r = DATE_LABEL.matcher(DATE_TIME.matcher(s).replaceAll(" ")).replaceAll(" ").replaceAll("[^가-힣A-Za-z]", "");
        return r.length() <= 6;
    }

    private static final Pattern BRACKET_HEAD = Pattern.compile("^\\s*([\\[(【<〈])[^\\])】>〉]{1,200}[\\])】>〉]\\s*(?=\\S)");
    private static final Pattern AFTER_LAST = Pattern.compile("([가-힣][다요]\\.[\"'”’]?)\\s*([^.?!]{1,60}|[^가-힣]{1,60})$");

    /** 문단 앞뒤 군말을 지운다: [서울=뉴시스], (사진=연합뉴스), 홍길동 기자 =, 이메일, 주소, 마지막 문장 뒤 꼬리 */
    static String tidy(String p) {
        String s = p.replaceAll("^.*?사업자\\s*등록\\s*번호\\s*[\\d-]+\\s*", ""); // 사이트 바닥글(주소·사업자번호)이 첫 문단에 붙은 것
        for (int i = 0; i < 3; i++) {
            Matcher m = BRACKET_HEAD.matcher(s);
            if (m.find()) {
                boolean angle = m.group(1).equals("<") || m.group(1).equals("〈"); // <기생충>은 본문, <서울=홍길동 기자>는 군말
                if (!angle || m.group().contains("=") || m.group().contains("기자") || m.group().contains("특파원")) s = s.substring(m.end());
            }
            s = LEAD.matcher(s).replaceFirst("");
        }
        s = s.replaceAll("[A-Za-z0-9_.+-]+@[A-Za-z0-9_-]+\\.[A-Za-z0-9_.]+", "")
                .replaceAll("\\([^)]{0,30}(?:사진|제공|=)[^)]{0,30}\\)", "")
                .replaceAll("\\(?https?://\\S+", "")
                .replaceAll("^[\\s·,–-]+", "").trim();
        Matcher m = AFTER_LAST.matcher(s);
        if (m.find() && !END_KO.matcher(m.group(2)).find()) s = s.substring(0, m.end(1));
        return s.trim();
    }

    /**
     * 읽을 줄인가. loose: 문장으로 끝나지 않아도 40자가 넘으면 읽는다 (본문 상자가 확실하거나 번역한 글)
     */
    static boolean keep(String p, boolean loose) {
        String s = LAST_PAREN.matcher(tidy(p)).replaceFirst("");
        if (s.length() < 2 || onlyDate(p) || onlyDate(s) || BYLINE.matcher(s).find() || BYLINE.matcher(p).find()) return false;
        if (WHOLE_BRACKET.matcher(s).find()) return false;
        int hangul = 0, letters = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '가' && c <= '힣') hangul++;
            if (Character.isLetter(c)) letters++;
        }
        boolean ko = hangul * 5 >= letters, sentence = (ko ? END_KO : END_ANY).matcher(s).find();
        if (HARD.matcher(s).find()) return false;
        if (SOFT.matcher(s).find() && !(sentence && ko && VERB_END.matcher(s).find() && s.length() >= 25) && !(!ko && sentence && s.length() >= 160)) return false;
        if (CREDIT.matcher(s).find() && !VERB_DOT.matcher(s).find()) return false;
        if (sentence && s.length() >= (ko ? 5 : 20)) return true;
        return loose && s.length() >= 40;
    }

    private static List<String> kept(List<String> lines, boolean loose) {
        List<String> out = new ArrayList<>();
        for (String p : lines) if (keep(p, loose)) out.add(p);
        return out;
    }

    private static int score(List<String> lines) {
        int n = 0;
        for (String p : lines) n += p.length();
        return n;
    }

    /** 고른 상자: 줄 전부와 그중 읽을 줄의 글자 수 */
    private static final class Box {
        final List<String> all;
        final int score;
        final boolean named;
        Box(List<String> all, boolean named) { this.all = all; this.named = named; this.score = score(kept(all, false)); }
    }

    private static Box better(Box a, Box b) { return a == null || b.score > a.score ? b : a; }

    private static Box choose(String h, List<Tok> t) {
        Box one = null, two = null, art = null;
        int n1 = 0, n2 = 0, n3 = 0;
        // 문단이 가장 많이 모인 상자: 문단마다 바로 위 상자에 글자 수를 더한다
        Map<Integer, Integer> sums = new LinkedHashMap<>();
        List<Integer> open = new ArrayList<>();
        for (int i = 0; i < t.size(); i++) {
            Tok x = t.get(i);
            if (x.kind == 't') continue;
            if (x.kind == 'c') {
                if (!x.name.equals("p")) for (int k = open.size() - 1; k >= 0; k--) if (t.get(open.get(k)).name.equals(x.name)) { open.subList(k, open.size()).clear(); break; }
                continue;
            }
            if (VOID.contains(x.name) || INLINE.contains(x.name)) continue;
            String tag = h.substring(x.from, x.to);
            if (BOX1.matcher(tag).find()) { if (n1++ < MAX_BOXES) one = better(one, new Box(lines(h, t, i, end(t, i, t.size())), true)); }
            else if (BOX2.matcher(attr(tag, ID)).find() || BOX2.matcher(attr(tag, CLASS)).find()) { if (n2++ < MAX_BOXES) two = better(two, new Box(lines(h, t, i, end(t, i, t.size())), true)); }
            if (x.name.equals("article") && n3++ < MAX_BOXES) art = better(art, new Box(lines(h, t, i, end(t, i, t.size())), false));
            if (!x.name.equals("p")) { open.add(i); continue; }
            int e = end(t, i, t.size());
            StringBuilder b = new StringBuilder();
            for (int k = i; k <= e; k++) if (t.get(k).kind == 't') b.append(h, t.get(k).from, t.get(k).to);
            String p = clean(b.toString());
            if (keep(p, false)) { int at = open.isEmpty() ? 0 : open.get(open.size() - 1); Integer was = sums.get(at); sums.put(at, (was == null ? 0 : was) + p.length()); }
        }
        if (one != null && one.score >= 80) return one;
        Box best = art;
        int at = -1, most = 0;
        for (Map.Entry<Integer, Integer> s : sums.entrySet()) if (s.getValue() > most) { most = s.getValue(); at = s.getKey(); }
        if (most >= 80) {
            Box c = new Box(lines(h, t, at, t.get(at).kind == 'o' ? end(t, at, t.size()) : t.size() - 1), false);
            if (best == null || c.score >= best.score * 0.8) best = c;
        }
        if (two != null && two.score >= 80 && (best == null || two.score * 2 >= best.score)) return two; // 이름은 본문인데 글이 적으면 요약 상자다
        if (best != null && best.score >= 80) return best;
        return one != null ? one : two != null ? two : best;
    }

    /** 화면 글 대신 페이지 안 자료에만 본문이 있는 곳: 조선일보·뉴스1은 "type":"text","content":"…", 그 밖에는 "articleBody":"…" */
    private static List<String> json(String h) {
        List<String> a = new ArrayList<>();
        String key = "\"content\":\"";
        for (int i = h.indexOf(key); i >= 0; i = h.indexOf(key, i + 1)) {
            int from = i + key.length(), e = stringEnd(h, from);
            int o = h.lastIndexOf('{', i), c = h.indexOf('}', e);
            if (o >= 0 && h.substring(o, i).contains("\"type\":\"text\"") || c >= 0 && h.substring(e, c).contains("\"type\":\"text\""))
                for (String x : unescape(h.substring(from, e)).split("(?i)<br\\s*/?>\\s*<br\\s*/?>|\n+")) a.add(clean(x.replaceAll("(?i)<br\\s*/?>", " ")));
            i = e;
        }
        if (score(kept(a, false)) >= 80) return a;
        a.clear();
        Matcher m = Pattern.compile("\"articleBody\"\\s*:\\s*\"").matcher(h);
        if (m.find()) for (String x : unescape(h.substring(m.end(), stringEnd(h, m.end()))).split("\n+")) a.add(clean(x));
        return a;
    }

    private static int stringEnd(String h, int i) {
        for (; i < h.length(); i++) { char c = h.charAt(i); if (c == '\\') i++; else if (c == '"') return i; }
        return h.length();
    }

    private static String unescape(String s) {
        try { return new org.json.JSONArray("[\"" + s + "\"]").getString(0); } catch (Exception e) { return ""; }
    }

    /** 페이지 HTML → 본문 줄들. 못 찾으면 빈 목록 */
    static List<String> read(String html) {
        List<Tok> t = tokens(html);
        Box box = choose(html, t);
        List<String> got = box == null ? new ArrayList<>() : kept(box.all, false);
        if (score(got) < 200) {
            List<String> j = kept(json(html), false);
            if (score(j) > score(got)) got = j;
        }
        if (score(got) < 80 && box != null && box.named) {
            List<String> l = kept(box.all, true);
            if (score(l) >= 80) got = l;
        }
        if (score(got) < 80) {
            got = new ArrayList<>();
            Matcher m = META.matcher(html);
            if (m.find()) { String d = clean(m.group(1)); if (d.length() >= 40 && keep(d, true)) got.add(d); }
        }
        List<String> out = new ArrayList<>();
        for (String p : got) { String s = tidy(p); if (!s.isEmpty()) out.add(s); }
        return out;
    }
}
