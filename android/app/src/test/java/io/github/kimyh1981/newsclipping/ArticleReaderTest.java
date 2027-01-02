package io.github.kimyh1981.newsclipping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

/** '전체 듣기': 폰이 원문 페이지에서 본문 문장만 뽑는다. 화면의 군글은 읽지 않는다 (시험용으로 지어낸 페이지) */
public class ArticleReaderTest {
    private static final String P1 = "정부가 내년 비료 가격 안정을 위해 무기질비료 구입비 보조 예산을 늘리기로 했다고 밝혔다.";
    private static final String P2 = "농가는 지난해보다 3.5% 낮은 값에 비료를 살 수 있을 것으로 보인다고 관계자는 설명했다.";

    private static final String PAGE = "<html><head><meta property=\"og:description\" content=\"요약 문장입니다 요약 문장입니다 요약 문장입니다 요약 문장입니다.\">"
            + "<script>var x = '스크립트는 읽지 않는다 스크립트는 읽지 않는다 스크립트는 읽지 않는다';</script></head><body>"
            + "<nav><p>홈 정치 경제 사회 국제 농업 비료 오피니언 많이 본 뉴스 전체 메뉴 보기 로그인 회원가입</p></nav>"
            + "<article><p>[서울=뉴스통신] 홍길동 기자 = " + P1 + "</p>"
            + "<figure><img src=x><figcaption>사진 설명은 읽지 않는다 사진 설명은 읽지 않는다 사진 설명은 읽지 않는다</figcaption></figure>"
            + "<p>" + P2 + " hong@example.com</p>"
            + "<p>▶ 관련 기사: 비료값 오른다는데 농가는 어떻게 대비해야 하나 지금 바로 확인하세요</p>"
            + "<p>&lt;저작권자 ⓒ 뉴스통신, 무단 전재 및 재배포 금지&gt; 이 기사를 공유하기 카카오톡 페이스북</p>"
            + "<p>짧은 줄</p></article>"
            + "<aside><p>많이 본 뉴스 1. 다른 기사 제목이 여기에 들어갑니다 2. 또 다른 기사 제목입니다 3. 세 번째</p></aside>"
            + "<footer><p>회사 소개 개인정보처리방침 청소년보호정책 고충처리인 광고 문의 Copyright 2026 All rights reserved.</p></footer>"
            + "</body></html>";

    @Test public void readsOnlyArticleSentences() {
        List<String> s = ArticleReader.sentences(PAGE);
        assertEquals(2, s.size());
        assertEquals(P1, s.get(0));
        assertEquals(P2, s.get(1)); // 이메일은 지우고, 3.5%의 점에서 자르지 않는다
        String all = String.join(" ", s);
        for (String junk : new String[] {"서울=", "홍길동 기자", "@", "사진 설명", "관련 기사", "저작권", "공유", "많이 본", "로그인", "Copyright", "스크립트"}) {
            assertFalse(junk, all.contains(junk));
        }
    }

    @Test public void naverBodyUsesLineBreaksAndSkipsPhotoCaptions() {
        String page = "<article id=\"dic_area\" class=\"go_trans\">" + P1 + "<br><br><em class=\"img_desc\">사진 설명 사진 설명 사진 설명 사진 설명 사진 설명</em><br>" + P2 + "<br></article>";
        List<String> s = ArticleReader.sentences(page);
        assertEquals(2, s.size());
        assertTrue(s.get(1).startsWith("농가는"));
    }

    @Test public void fallsBackToDescriptionThenNothing() {
        String onlyMeta = "<html><head><meta name=\"description\" content=\"" + P1 + "\"></head><body><p>메뉴</p></body></html>";
        assertEquals(1, ArticleReader.sentences(onlyMeta).size());
        assertTrue(ArticleReader.sentences("<html><body><p>로그인이 필요합니다</p></body></html>").isEmpty()); // 유료·로그인 페이지: 엉뚱한 것을 읽지 않는다
    }

    // 10/18 실제 기사 점검에서 나온 군글
    @Test public void dropsJunkFoundOnRealSites() {
        String page = "<article>"
                + "<p>서울특별시 서대문구 독립문로 59 농민신문사 사업자등록번호 102-82-05549 " + P1 + "</p>"
                + "<p>&lt;img id=img1 data-src= class=_LAZY_LOADING alt=사진 설명이 여기에 길게 붙어 나오는 경우가 있다 정말로 길게</p>"
                + "<p>[이 기사에 나온 스타트업에 대한 보다 다양한 기업정보는 빅데이터 플랫폼에서 볼 수 있습니다.] " + P2 + "</p>"
                + "<p>더 궁금한 점이 있으신가요? 읽으면서 머릿속에 맴돌던 질문들, 앨리스가 대답해 드릴게요.</p>"
                + "<p>Subscribe to our newsletter for the biggest tech news every single day of the week.</p>"
                + "<p>&lsquo;생활인구&rsquo;는 특정 지역에 거주하거나 체류하면서 생활을 영위하는 사람을 말하는 새로운 개념이다.</p>"
                + "<p>박시몬 기자 새 가족을 만나 행복한 견생 2회차를 살고 있는 반려견들이 남다른 참을성을 뽐냈다고 한다.</p>"
                + "<p>박시몬 기자 새 가족을 만나 행복한 견생 2회차를 살고 있는 반려견들이 남다른 참을성을 뽐냈다고 한다.</p>"
                + "</article>";
        List<String> s = ArticleReader.sentences(page);
        assertEquals(P1, s.get(0)); // 바닥글은 지우고 본문 첫 문장
        assertEquals(P2, s.get(1)); // 홍보 대괄호는 지움
        String all = String.join(" ", s);
        for (String junk : new String[] {"사업자", "img", "data-src", "스타트업", "앨리스", "Subscribe", "&lsquo;", "박시몬 기자"}) assertFalse(junk, all.contains(junk));
        assertTrue(all.contains("생활인구는"));
        assertTrue(ArticleReader.keep("봉준호 감독의 영화 <기생충>은 칸 영화제에서 황금종려상을 받으며 큰 화제가 되었다."));
        assertEquals(4, s.size()); // 같은 문장 반복은 한 번만
    }

    @Test public void foreignArticlesAreDetected() {
        assertTrue(ArticleReader.foreign("After each harvest, straw, crop stalks and leaves still contain a large amount of nutrients."));
        assertTrue(ArticleReader.foreign("Ngày 14/10, Cơ quan Cảnh sát điều tra Công an tỉnh Cà Mau đã khởi tố một người sản xuất phân bón giả."));
        assertFalse(ArticleReader.foreign(P1 + " KIA와 LG가 맞붙었다."));
    }

    // 2026-10-27 출근길: 팜인사이트 분석 기사(약 8천 자)가 6천 자에서 끊기고, '…왔다.' 같은 짧은 한 줄 문단이 빠졌다
    @Test public void longArticlesAndShortSentenceParagraphsAreRead() {
        StringBuilder page = new StringBuilder("<article>");
        for (int i = 0; i < 80; i++) page.append("<p>").append(i).append("번째 문단입니다. 농민들이 밤잠을 설치며 절규하는 이유는 명확하다고 관계자는 설명했다.</p>");
        page.append("<p>고랭지 무는 생산비조차 건지지 못했다.</p><p>■ 소제목</p><p>마지막 문단은 끝까지 읽어야 한다고 강조했다고 전했다.</p></article>");
        String all = String.join(" ", ArticleReader.sentences(page.toString()));
        assertTrue(all.contains("고랭지 무는 생산비조차 건지지 못했다.")); // 본문 안 짧은 문장
        assertTrue(all.contains("마지막 문단은 끝까지")); // 6천 자를 넘어도 끝까지
        assertFalse(all.contains("소제목")); // 문장이 아닌 짧은 줄은 그대로 뺀다
    }

    /** 본문 문장 나누기 → 소리 글 (앱 '전체 듣기' 경로). 문장은 " / "로 잇는다 */
    private static String heard(String text) {
        StringBuilder b = new StringBuilder();
        for (String x : ArticleReader.split(text)) b.append(b.length() > 0 ? " / " : "").append(Pron.say(x));
        return b.toString();
    }

    // 2026-10-27 주인 '9,11 테러를 구 십일로 읽는다': NFKC가 ㆍ를 옛 자모로 바꿔 지워졌다. 가운뎃점 닮은 기호는 먼저 ·로
    @Test public void middleDotVariantsAreReadAsDates() {
        assertEquals("9·11 테러 25주년을 맞아 추모식이 열렸다.", ArticleReader.split("9ㆍ11 테러 25주년을 맞아 추모식이 열렸다.").get(0));
        assertEquals("나인 일레븐 테러 이십오주년을 맞아 추모식이 열렸다.", heard("9ㆍ11 테러 25주년을 맞아 추모식이 열렸다."));
        assertEquals("나인 일레븐 테러 이십오주년을 맞아 추모식이 열렸다.", heard("9‧11 테러 25주년을 맞아 추모식이 열렸다."));
        assertEquals("오일팔 민주화운동 기념식이 열렸다.", heard("5ㆍ18 민주화운동 기념식이 열렸다."));
        assertEquals("선별, 포장, 출하를 한곳에서 맡는다.", heard("선별ㆍ포장ㆍ출하를 한곳에서 맡는다.")); // 지금은 '선별포장'으로 붙었다
    }

    // 숫자 아닌 ~는 쉼표가 아니라 '에서', 범위 앞 숫자에도 단위 (2026-10-27)
    @Test public void tildeIsReadAsRange() {
        assertEquals("서울~부산 구간이 막혔다.", ArticleReader.split("서울~부산 구간이 막혔다.").get(0)); // 자막은 쓴 글 그대로
        assertEquals("서울에서 부산 구간이 막혔다.", heard("서울~부산 구간이 막혔다."));
        assertEquals("오전 아홉 시에서 오후 여섯 시까지 문을 연다.", heard("오전 9시~오후 6시까지 문을 연다."));
        assertEquals("삼월에서 사월에 씨를 뿌린다.", heard("3~4월에 씨를 뿌린다."));
        assertEquals("시월 일일에서 십오일 접수한다.", heard("10월 1~15일 접수한다."));
    }

    // 괄호를 지운 자리에 조사만 떨어져 들렸다 ('구매력 을'), 약어 풀이는 풀이를 읽는다 (2026-10-27)
    @Test public void parenthesesDoNotLeaveLoneParticles() {
        assertEquals("구매력을 바탕으로 성장했다.", ArticleReader.split("구매력(바잉 파워)을 바탕으로 성장했다.").get(0));
        assertEquals("지목이 산이라는 이유로 막혔다.", ArticleReader.split("지목(地目)이 산이라는 이유로 막혔다.").get(0));
        assertEquals("국제통화기금이 전망을 내놨다.", ArticleReader.split("IMF(국제통화기금)가 전망을 내놨다.").get(0)); // 받침에 맞춰 '가'→'이'
        assertEquals("조류인플루엔자 등 질병이 늘었다.", ArticleReader.split("AI(조류인플루엔자) 등 질병이 늘었다.").get(0));
        // 바뀌면 안 됨
        assertEquals("비무장지대 일대에서 훈련했다.", ArticleReader.split("비무장지대(DMZ) 일대에서 훈련했다.").get(0));
        assertEquals("정부는 대책을 내놨다.", ArticleReader.split("(서울=연합뉴스) 정부는 대책을 내놨다.").get(0));
        assertEquals("조류인플루엔자가 퍼졌다.", ArticleReader.split("조류인플루엔자(AI)가 퍼졌다.").get(0));
        assertEquals("GDP는 늘었다.", ArticleReader.split("GDP(명목 기준)는 늘었다.").get(0)); // 풀이가 아닌 덧붙임은 읽지 않는다
    }

    // 큰따옴표는 남겨 Pron이 인용 앞에서 쉬게 한다. 마침표에서 잘린 인용(홀수 따옴표)은 따옴표를 지운다 (2026-10-27)
    @Test public void doubleQuotesKeptForQuotePause() {
        String q = "이 회장은 \"한돈산업은 농업 생산액 1위 품목이지만 낡은 규제에 묶여 있다\"고 말했다.";
        assertEquals(q, ArticleReader.split(q).get(0));
        assertEquals("이 회장은, 한돈산업은 농업 생산액 일위 품목이지만, 낡은 규제에 묶여 있다고 말했다.", heard(q));
        List<String> two = ArticleReader.split("그는 \"농협은 민간 조직이다. 정부가 간섭해선 안 된다\"고 말했다.");
        assertEquals(2, two.size());
        assertEquals("그는 농협은 민간 조직이다.", two.get(0));
        assertEquals("정부가 간섭해선 안 된다고 말했다.", two.get(1));
        assertEquals("농민들이 설립한 민간 자주 조직이다.", ArticleReader.split("농민들이 설립한 '민간 자주 조직'이다.").get(0)); // 작은따옴표는 지금처럼 지운다
    }

    // 2026. 10. 27. 은 세 문장으로 잘렸고, U.S.는 통째로 사라졌다 (2026-10-27)
    @Test public void datesAndInitialsAreNotSentenceEnds() {
        assertEquals(java.util.Arrays.asList("2026년 10월 27일 발표했다."), ArticleReader.split("2026. 10. 27. 발표했다."));
        assertEquals("이천이십육년 시월 이십칠일 발표했다.", heard("2026. 10. 27. 발표했다."));
        assertEquals(java.util.Arrays.asList("U.S. 농무부는 전망을 내놨다."), ArticleReader.split("U.S. 농무부는 전망을 내놨다."));
        assertEquals("유에스 농무부는 전망을 내놨다.", heard("U.S. 농무부는 전망을 내놨다."));
        assertEquals(java.util.Arrays.asList("3.5% 올랐다.", "이어 발표했다."), ArticleReader.split("3.5% 올랐다. 이어 발표했다.")); // 바뀌면 안 됨
    }

    @Test public void spacedBracketBeforeNewWordKeepsTheSpace() {
        String s = String.join(" ", ArticleReader.split("정부는 (가칭)농업위원회를 만들기로 했다고 관계자가 오늘 밝혔다고 전했다."));
        assertTrue(s, s.startsWith("정부는 농업위원회를"));
        String t = String.join(" ", ArticleReader.split("중앙회가 막강한 구매력(바잉 파워)을 바탕으로 제조사와 직접 협상한다고 밝혔다."));
        assertTrue(t, t.contains("구매력을"));
    }

    @Test public void keepsParagraphBoundaries() {
        List<List<String>> p = ArticleReader.paragraphs(ArticleReader.text(PAGE));
        assertEquals(2, p.size()); // 문단 둘 (군글 문단은 빠짐)
        assertEquals(P1, p.get(0).get(0));
        assertEquals(P2, p.get(1).get(0));
    }

    // 본문을 말하듯: tools/polite.js와 같은 기대값(tests/fixtures/polite.json)을 같이 쓴다 (주인 2026-12-31)
    @Test public void bodyIsSpokenPolitely() throws Exception {
        java.nio.file.Path f = null;
        for (java.nio.file.Path p = java.nio.file.Paths.get("").toAbsolutePath(); p != null && f == null; p = p.getParent())
            if (java.nio.file.Files.exists(p.resolve("tests/fixtures/polite.json"))) f = p.resolve("tests/fixtures/polite.json");
        org.json.JSONArray cases = new org.json.JSONArray(new String(java.nio.file.Files.readAllBytes(f), java.nio.charset.StandardCharsets.UTF_8));
        for (int i = 0; i < cases.length(); i++) {
            org.json.JSONArray c = cases.getJSONArray(i), want = c.getJSONArray(1);
            List<String> got = ArticleReader.spoken(java.util.Arrays.asList(java.util.Arrays.asList(c.getString(0)))).get(0);
            assertEquals(c.getString(0), want.length(), got.size());
            for (int k = 0; k < want.length(); k++) assertEquals(want.getString(k), got.get(k));
        }
    }

    // ---- 본문만 읽기 (주인 2027-01-02 "2027/01/02 시간 이런 것도 읽는다") ----
    @Test public void datesAndBylinesAreNotRead() {
        String page = "<div itemprop=\"articleBody\"><p>입력 :2027/01/02 09:06&nbsp;&nbsp; 수정: 2027/01/02 11:03</p><p>홍길동 기자</p><p>[뉴스통신 홍길동 기자]</p>"
                + "<p>" + P1 + "</p><p>" + P2 + "</p><p>사진은 2일 서울 시내 식당 앞에 걸린 메뉴판. 2026.01.02. hong@example.com</p></div>";
        assertEquals(java.util.Arrays.asList(P1, P2), ArticleReader.sentences(page));
        for (String junk : new String[] {"2027.01.02 09:06", "승인 2027-01-02 14:20 댓글 0", "입력 2027.01.02. 오전 9:06 | 수정 2027.01.02. 오후 1:10", "기사입력 2027년 1월 2일 (토) 09:06", "김철수 기자", "※ 당신의 제보가 뉴스가 됩니다."}) assertFalse(junk, ArticleReader.keep(junk));
        assertTrue(ArticleReader.keep("정부는 2027년 1월 2일 새 제도를 시행한다.")); // 날짜가 든 본문은 읽는다
    }

    // AI타임스·전자신문: 문단 표시 없이 <br>로만 나눈 본문 (요약 한 줄만 읽거나 아예 못 읽었다)
    @Test public void readsBodiesWithoutParagraphTags() {
        String page = "<html><head><meta property=\"og:description\" content=\"" + P1 + "\"></head><body><div class=\"article_body\"><div>" + P1 + "<br><br>구글이 만든 <b>AI</b>가 농사를 돕는다고 회사가 설명했다.<br><br>" + P2 + "</div></div></body></html>";
        assertEquals(java.util.Arrays.asList(P1, "구글이 만든 AI가 농사를 돕는다고 회사가 설명했다.", P2), ArticleReader.sentences(page));
    }

    // 조선일보·뉴스1: 화면 글은 비어 있고 페이지 안 자료에 본문이 있다
    @Test public void readsBodyFromPageData() {
        String page = "<html><body><div id=\"app\"></div><script>var d={\"items\":[{\"type\":\"text\",\"content\":\"" + P1 + "\"},{\"type\":\"image\",\"caption\":\"사진\"},{\"type\":\"text\",\"content\":\"" + P2 + "\"}]}</script></body></html>";
        assertEquals(java.util.Arrays.asList(P1, P2), ArticleReader.sentences(page));
    }

    @Test public void realSentencesWithMenuWordsAreKept() {
        assertTrue(ArticleReader.keep("카카오톡이 농민을 위한 새 상담 기능을 다음 달부터 내놓는다고 밝혔다."));
        assertFalse(ArticleReader.keep("카카오톡 페이스북 트위터 공유"));
    }

    @Test public void indianUnitsAreMadePlainBeforeTranslation() throws Exception {
        org.json.JSONArray cases = new org.json.JSONArray(new String(java.nio.file.Files.readAllBytes(F1TextTest.repo("tests/fixtures/units.json")), java.nio.charset.StandardCharsets.UTF_8));
        for (int i = 0; i < cases.length(); i++) assertEquals(cases.getJSONArray(i).getString(1), ArticleReader.plainUnits(cases.getJSONArray(i).getString(0)));
    }
}
