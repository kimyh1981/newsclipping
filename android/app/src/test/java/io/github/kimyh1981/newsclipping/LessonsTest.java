package io.github.kimyh1981.newsclipping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;

/** 제품 공부: 진도, 예정 날짜, 뉴스 뒤에 붙이기 */
public class LessonsTest {
    private static String read(String rel) throws Exception {
        for (Path p = Paths.get("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path f = p.resolve(rel);
            if (Files.exists(f)) return new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
        }
        throw new IllegalStateException(rel);
    }

    @Test public void starredComeFirstFromTheSecondRound() {
        List<Integer> all = Arrays.asList(1, 2, 3, 4);
        assertEquals(all, Lessons.order(all, Arrays.asList(3), 1));
        assertEquals(Arrays.asList(3, 1, 2, 4), Lessons.order(all, Arrays.asList(3), 2));
    }

    @Test public void nextSkipsDoneAndEndsAtMinusOne() {
        List<Integer> all = Arrays.asList(1, 2, 3);
        assertEquals(2, Lessons.next(all, Lessons.parseDone("1=2026-10-14")));
        assertEquals(-1, Lessons.next(all, Lessons.parseDone("1=a,2=b,3=c")));
    }

    @Test public void scheduleSkipsWeekends() {
        // 2026-10-16은 금요일
        Map<Integer, String> s = Lessons.schedule(Arrays.asList(1, 2, 3), Lessons.parseDone("1=2026-10-15"), "2026-10-16");
        assertEquals("2026-10-16", s.get(2));
        assertEquals("2026-10-19", s.get(3));
        assertEquals("2026-10-19", Lessons.weekday("2026-10-17", 0));
        assertEquals("10/16 (금)", Lessons.label("2026-10-16"));
    }

    @Test public void doneRoundTrips() {
        String s = "3=2026-10-15,4=2026-10-16";
        assertEquals(s, Lessons.doneString(Lessons.parseDone(s)));
        assertTrue(Lessons.parseDone("").isEmpty());
    }

    private static Brief brief(JSONObject lessons) throws Exception {
        return Brief.parse(new JSONObject(read("tests/fixtures/briefing.json")).put("lessons", lessons).toString());
    }

    // 2기 원고가 들어오기 전: 1기가 날마다 듣는 과정이고, 소개 줄도 예전 그대로
    @Test public void basicCourseStaysMainUntilSecondArrives() throws Exception {
        JSONObject sample = new JSONObject(read("tests/fixtures/lessons-sample.json")); // 진짜 원고는 잠겨 있어 시험용 샘플로
        Brief b = brief(new JSONObject().put("product", sample.getJSONObject("product")));
        assertEquals(4, b.lessons.size());
        assertEquals(Lessons.BASIC, b.mainCourse());
        Brief.Lesson l = b.lesson(Lessons.key(Lessons.BASIC, 1));
        assertEquals(Brief.lessonIntro(1, l.title), l.lines.get(0).text);
        List<Brief.Line> news = b.lines(null);
        List<Brief.Line> all = Brief.withLessons(news, Arrays.asList(l));
        assertEquals(news.size() + 1 + l.lines.size(), all.size());
        assertEquals(news.get(news.size() - 1).text, all.get(all.size() - 1).text);
        int first = -1;
        for (int i = 0; i < all.size(); i++) if (all.get(i).lesson == l.key()) { first = i; break; }
        assertEquals("", all.get(first - 1).text);
        assertEquals(0, all.get(all.size() - 1).lesson);
        assertEquals(news, Brief.withLessons(news, new java.util.ArrayList<>()));
        // 원고 없는 브리핑(예전 서버)은 그대로
        assertTrue(Brief.parse(read("tests/fixtures/briefing.json")).lessons.isEmpty());
    }

    // 기본은 2기만, 1기와 농업영어는 켠 사람만 (주인 결정 2026-12-26)
    @Test public void onlySecondCourseByDefault() {
        assertEquals(Arrays.asList(Lessons.SECOND), Lessons.courses(Lessons.SECOND, true, false, false));
        assertEquals(Arrays.asList(Lessons.SECOND, Lessons.BASIC, Lessons.ENGLISH), Lessons.courses(Lessons.SECOND, true, true, true));
        assertEquals(Arrays.asList(Lessons.ENGLISH), Lessons.courses(Lessons.SECOND, false, false, true));
        assertEquals(Arrays.asList(Lessons.BASIC), Lessons.courses(Lessons.BASIC, true, true, false)); // 1기를 두 번 읽지 않는다
        assertTrue(Lessons.courses(Lessons.SECOND, false, false, false).isEmpty());
    }

    @Test public void coursesFollowEachOtherWithTheirOwnNumbers() throws Exception {
        Brief b = brief(new JSONObject(read("tests/fixtures/lessons-sample.json")));
        assertEquals(Lessons.SECOND, b.mainCourse());
        assertEquals(Arrays.asList(1, 2), b.course(Lessons.SECOND));
        assertEquals(Arrays.asList(1, 2, 3, 4), b.course(Lessons.BASIC));
        assertEquals(Arrays.asList(1, 2, 3, 4), b.course(Lessons.ENGLISH));
        Brief.Lesson second = b.lesson(Lessons.key(Lessons.SECOND, 1)), basic = b.lesson(Lessons.key(Lessons.BASIC, 1)), english = b.lesson(Lessons.key(Lessons.ENGLISH, 4));
        assertEquals(Brief.lessonIntro(1, "샘플 심화 1회"), second.lines.get(0).text);
        assertEquals(Brief.basicIntro(1, "샘플 제품 1회"), basic.lines.get(0).text);
        assertEquals(4, english.lines.size());
        boolean en = false, pause = false;
        for (Brief.Line x : english.lines) { assertEquals(english.key(), x.lesson); en |= x.en; pause |= x.pause == 3000; }
        assertTrue(en && pause);
        assertEquals(Lessons.ENGLISH, Lessons.courseOf(english.key()));
        assertEquals(4, Lessons.numberOf(english.key()));
        assertNull(b.lesson(Lessons.key(Lessons.SECOND, -1))); // 들을 회가 없음
        // 뉴스 → 2기 → 1기 → 농업영어 → 맺음말, 사이마다 빈 줄이라 진행바도 따로 끊긴다
        List<Brief.Line> news = b.lines(null);
        List<Brief.Line> all = Brief.withLessons(news, Arrays.asList(second, basic, english));
        assertEquals(news.size() + 3 + second.lines.size() + basic.lines.size() + 4, all.size());
        assertEquals(Chapters.of(news, it -> "").count() + 3, Chapters.of(all, it -> "").count());
    }

    // 세계 비료시장 주간 브리핑: 서버(tools/report.js)가 잠근 시험 원고를 사내 코드로 풀고, 맨 끝에 넣는다 (2026-11-20, 순서 11-23)
    @Test public void weeklyFertilizerReportOpensWithCodeAndGoesBeforeForeignNews() throws Exception {
        JSONObject j = new JSONObject(read("tests/fixtures/briefing.json"));
        j.put("reportEnc", new JSONObject(read("tests/fixtures/report-enc.json")));
        try {
            Brief.lessonCode = "";
            assertNull(Brief.parse(j.toString()).report);
            Brief.lessonCode = "wrong-code";
            assertNull(Brief.parse(j.toString()).report);
            Brief.lessonCode = "test-code";
            Brief.Report r = Brief.parse(j.toString()).report;
            assertEquals("2026-11-23", r.date);
            assertEquals(2, r.segments.size());
            assertEquals("가격판", r.segments.get(1)[0]);
            List<Brief.Picked> picked = new java.util.ArrayList<>();
            picked.add(new Brief.Picked("papers", "국내 주요 언론 헤드라인", true));
            picked.add(new Brief.Picked("farm", "국내 농업 관련 뉴스", true));
            picked.add(new Brief.Picked("world", "해외 주요 언론 뉴스", false));
            Brief.addReport(picked, r);
            assertEquals(Brief.REPORT_SECTION, picked.get(3).id); // 맨 끝 (주인 2026-11-23)
            assertEquals("요소는 톤당 420달러입니다.", picked.get(3).items.get(1).spoken);
            assertTrue(picked.get(3).items.get(0).group.startsWith("rep-"));
            assertEquals("", picked.get(3).items.get(0).link); // 원문 보기·카톡 공유는 뜨지 않는다
        } finally {
            Brief.lessonCode = "";
        }
    }

    // 오늘의 농업 브리핑: 농업 제목 섹션들을 맨 앞 자리에서 한 편으로 바꾸고, 브리핑이 없으면 제목 그대로 (2026-12-30)
    @Test public void dailyFarmBriefReplacesFarmHeadlines() throws Exception {
        JSONObject j = new JSONObject(read("tests/fixtures/briefing.json"));
        try {
            Brief.lessonCode = "test-code";
            assertNull(Brief.parse(j.toString()).daily);
            j.put("dailyEnc", new JSONObject(read("tests/fixtures/report-enc.json")));
            Brief b = Brief.parse(j.toString());
            assertNull(b.report); // 주간 브리핑과 섞이지 않는다
            List<Brief.Picked> picked = new java.util.ArrayList<>();
            for (String id : new String[] {"papers", "farm", "world", "global-agri", Abroad.SECTION, "ai"}) picked.add(new Brief.Picked(id, id, true));
            assertFalse(Brief.replaceFarm(picked, null));
            assertEquals(6, picked.size());
            assertTrue(Brief.replaceFarm(picked, b.daily));
            StringBuilder ids = new StringBuilder();
            for (Brief.Picked p : picked) ids.append(p.id).append(' ');
            assertEquals("papers farm-brief world ai ", ids.toString());
            assertEquals("day-0", picked.get(1).items.get(0).group); // 주간 브리핑(rep-, 1.2배·한 주 한 번)과 따로
            assertEquals(2, picked.get(1).items.size());
            // 농업 언론사를 다 끈 사람에게는 넣지 않는다
            List<Brief.Picked> none = new java.util.ArrayList<>(Arrays.asList(new Brief.Picked("papers", "", true)));
            assertFalse(Brief.replaceFarm(none, b.daily));
            assertEquals(1, none.size());
            Brief.lessonCode = "wrong-code";
            assertNull(Brief.parse(j.toString()).daily);
        } finally {
            Brief.lessonCode = "";
        }
    }

    // 지난 브리핑 모음: 서버 도구(tools/report.js)가 잠근 것을 같은 코드로 풀어 새것부터 (2026-12-30)
    @Test public void reportArchiveOpensNewestFirst() throws Exception {
        String json = read("tests/fixtures/reports-enc.json");
        try {
            Brief.lessonCode = "test-code";
            List<Brief.Report> all = Brief.archive(json);
            assertEquals(2, all.size());
            assertEquals("2026-11-30", all.get(0).date);
            assertEquals("2026년 11월", all.get(0).month());
            assertEquals("요소가 내렸습니다.", all.get(0).headline()); // 읽는 머리말은 뺀다
            // 한 편만 듣기: 날짜와 제목 다음에 꼭지마다 한 줄, 1.2배로 읽는 브리핑 줄(rep-)이고 서버 녹음은 찾지 않는다
            List<Brief.Line> lines = all.get(0).lines();
            assertEquals(3, lines.size());
            assertEquals("11월 30일 세계 비료시장 주간 브리핑입니다.", lines.get(0).text);
            assertEquals("한 줄로 말씀드리면, 요소가 내렸습니다.", lines.get(1).text);
            assertEquals("rep-1", lines.get(2).item.group);
            for (Brief.Line l : lines) assertTrue(l.local);
            assertEquals("암모니아가 올랐습니다.", all.get(1).headline()); // '오늘의 한 줄'이 없으면 첫 꼭지
            Brief.lessonCode = "wrong-code";
            try { Brief.archive(json); org.junit.Assert.fail(); } catch (Exception expected) { }
        } finally {
            Brief.lessonCode = "";
        }
    }

    // 주간 브리핑 카톡 공유: 맺음말은 빼고, 사내용이 아니면 회사 이야기가 든 꼭지도 뺀다 (2026-12-30)
    @Test public void weeklyReportShareTextLeavesOutCompanyPartUnlessInside() {
        Brief.Report r = new Brief.Report("2026-12-28", "세계 비료시장 주간 브리핑");
        r.segments.add(new String[] {"가격판", "요소는 내렸습니다. "});
        r.segments.add(new String[] {"바이오플랜에 주는 의미", "첫째, 제안할 만합니다."});
        r.segments.add(new String[] {"맺음", "이상, 브리핑이었습니다."});
        assertEquals("[세계 비료시장 주간 브리핑] 2026-12-28\n\n■ 가격판\n요소는 내렸습니다.", r.shareText(false));
        assertEquals("[세계 비료시장 주간 브리핑] 2026-12-28\n\n■ 가격판\n요소는 내렸습니다.\n\n■ 바이오플랜에 주는 의미\n첫째, 제안할 만합니다.", r.shareText(true));
    }

    // 잠긴 제품 공부: 서버(tools/lessons-crypt.js)가 잠근 시험 원고를 같은 방식으로 푼다
    @Test public void lockedLessonsOpenOnlyWithCompanyCode() throws Exception {
        JSONObject j = new JSONObject(read("tests/fixtures/briefing.json"));
        j.put("lessonsEnc", new JSONObject(read("tests/fixtures/lessons-enc.json")));
        try {
            Brief.lessonCode = "";
            Brief none = Brief.parse(j.toString());
            assertTrue(none.lessonsLocked);
            assertTrue(none.lessons.isEmpty());
            Brief.lessonCode = "wrong-code";
            assertTrue(Brief.parse(j.toString()).lessonsLocked);
            Brief.lessonCode = " test-code ";
            Brief ok = Brief.parse(j.toString());
            assertFalse(ok.lessonsLocked);
            assertEquals(4 + 2 + 4, ok.lessons.size());
            assertEquals("샘플 제품 1회", ok.lesson(Lessons.key(Lessons.BASIC, 1)).title);
            assertEquals("샘플 심화 1회", ok.lesson(Lessons.key(Lessons.SECOND, 1)).title);
            assertEquals(new JSONObject(read("tests/fixtures/lessons-enc.json")).getString("salt"), ok.lessonsSeal); // 다시 잠그면 바뀌는 표시
            assertEquals("", Brief.parse(read("tests/fixtures/briefing.json")).lessonsSeal);
        } finally {
            Brief.lessonCode = "";
        }
    }
}
