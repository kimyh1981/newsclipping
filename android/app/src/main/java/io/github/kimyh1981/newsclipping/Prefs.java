package io.github.kimyh1981.newsclipping;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** 설정: 차 블루투스, 재생 시간대, 평일만, 고른 언론사·섹션 순서·직접 넣은 언론사·농업 키워드, 목소리·빠르기, 오늘 이미 읽었는지. */
final class Prefs {
    static final int DEFAULT_START = 5 * 60; // 6시 전에 차에 타는 날도 읽게 (2026-10-13, 원고는 4시 40분에 만든다)
    static final int DEFAULT_END = 8 * 60;

    private final SharedPreferences p;
    private final Context c;

    Prefs(Context c) {
        this.c = c.getApplicationContext();
        p = c.getSharedPreferences("newsclipping", Context.MODE_PRIVATE);
        Brief.lessonCode = lessonCode(); // 원고를 읽기 전에 늘 Prefs를 만들므로 여기서 넣어 둔다
        // 예전에는 농업영어가 1기와 한 회씩 묶여 있었다: 함께 들은 데까지를 농업영어의 진도로 한 번 옮긴다
        if (!p.contains("englishDone")) p.edit().putString("englishDone", p.getBoolean("englishOn", true) ? p.getString("lessonDone", "") : "")
                .putInt("englishRound", p.getInt("lessonRound", 1)).apply();
    }

    /** 사내 코드를 물었던 잠금 표시: 같은 잠금이면 다시 묻지 않는다 (설치 후 한 번, 코드가 바뀌면 한 번 더) */
    String codeAskedSeal() { return p.getString("codeAskedSeal", ""); }
    void setCodeAskedSeal(String s) { p.edit().putString("codeAskedSeal", s).apply(); }

    /** 제품 공부를 여는 사내 코드 (정식판, 퇴사자가 나오면 회사가 바꾼다) */
    String lessonCode() { return p.getString("lessonCode", ""); }
    void setLessonCode(String code) { p.edit().putString("lessonCode", code.trim()).apply(); Brief.lessonCode = code.trim(); }

    boolean enabled() { return p.getBoolean("enabled", true); }
    void setEnabled(boolean v) { p.edit().putBoolean("enabled", v).apply(); }

    /** 비어 있으면 '오디오 기기면 모두'(차 오디오·헤드셋 등) */
    String carAddress() { return p.getString("carAddress", ""); }
    String carName() { return p.getString("carName", ""); }
    void setCar(String address, String name) { p.edit().putString("carAddress", address).putString("carName", name).apply(); }

    int start() { return p.getInt("start", DEFAULT_START); }
    int end() { return p.getInt("end", DEFAULT_END); }
    void setWindow(int start, int end) { p.edit().putInt("start", start).putInt("end", end).apply(); }

    boolean weekdaysOnly() { return p.getBoolean("weekdaysOnly", true); }
    void setWeekdaysOnly(boolean v) { p.edit().putBoolean("weekdaysOnly", v).apply(); }

    /** 고른 언론사 id. 한 번도 고르지 않았으면 null: 서버가 정한 기본 언론사를 쓴다 */
    Set<String> sources() { return p.contains("sources") ? new HashSet<>(p.getStringSet("sources", new HashSet<>())) : null; }
    void setSources(Set<String> ids) { p.edit().putStringSet("sources", new HashSet<>(ids)).apply(); }
    void resetSources() { p.edit().remove("sources").apply(); }

    /** 농업 뉴스를 제목 대신 하루 한 편 브리핑으로 (시범 2026-12-30, 끄면 예전처럼 제목) */
    boolean farmBrief() { return p.getBoolean("farmBrief", true); }
    void setFarmBrief(boolean v) { p.edit().putBoolean("farmBrief", v).apply(); }

    /** 섹션 재생 순서(섹션 id). 비어 있으면 서버 순서 */
    List<String> order() { return split(p.getString("order", "")); }

    /** 해외 농업·비료 시장 뉴스: 기사 수 (기본 5)와 우리말로 더 찾을 키워드 */
    int fertCount() { return p.getInt("fertCount", 5); }
    void setFertCount(int n) { p.edit().putInt("fertCount", n).apply(); }
    /** 해외농업 키워드 (영어나 우리말). 예전 이름 fertKeywords에 넣은 것도 이어 쓴다 */
    List<String> abroadKeywords() { return split(p.getString("abroadKeywords", p.getString("fertKeywords", ""))); }
    void setAbroadKeywords(List<String> words) { p.edit().putString("abroadKeywords", String.join(",", words)).apply(); }
    /** 해외농업 키워드를 찾을 나라 (우리말 이름, Countries) */
    List<String> abroadCountries() { return split(p.getString("abroadCountries", "미국,중국,인도,베트남,브라질")); }
    void setAbroadCountries(List<String> names) { p.edit().putString("abroadCountries", String.join(",", names)).apply(); }

    /** 홈 화면 로고로 지난번에 보인 언론사 누리집 주소들 (앱을 열자마자 보여 주려고) */
    List<String> logoSites() { return split(p.getString("logoSites", "")); }
    void setLogoSites(List<String> sites) { p.edit().putString("logoSites", String.join(",", sites)).apply(); }
    void setOrder(List<String> ids) { p.edit().putString("order", String.join(",", ids)).apply(); }

    /** 주소를 직접 넣은 언론사 (Extras.Custom 목록 JSON) */
    List<Extras.Custom> custom() { return Extras.parseCustom(p.getString("custom", "")); }
    void setCustom(List<Extras.Custom> list) { p.edit().putString("custom", Extras.customJson(list)).apply(); }

    /** 농업 키워드: 농업 헤드라인에 그 낱말 기사가 없으면 한 건 더 찾아 읽는다 */
    List<String> keywords() { return split(p.getString("keywords", "")); }
    void setKeywords(List<String> words) { p.edit().putString("keywords", String.join(",", words)).apply(); }

    // ---- 제품 공부·농업영어 ----

    /** 평일 뉴스 뒤에 제품 공부(2기, 아직 없으면 1기) 한 회를 읽는다 */
    boolean lessonOn() { return p.getBoolean("lessonOn", true); }
    void setLessonOn(boolean v) { p.edit().putBoolean("lessonOn", v).apply(); }
    /** 이어서 1기 기초도 한 회: 켠 사람만 (기본 꺼짐, 주인 결정 2026-12-26) */
    boolean basicOn() { return p.getBoolean("basicCourseOn", false); }
    void setBasicOn(boolean v) { p.edit().putBoolean("basicCourseOn", v).apply(); }
    /** 이어서 농업영어도 한 회: 켠 사람만 (예전 스위치 "englishOn"은 기본이 켜짐이었으므로 새 이름으로) */
    boolean englishOn() { return p.getBoolean("englishCourseOn", false); }
    void setEnglishOn(boolean v) { p.edit().putBoolean("englishCourseOn", v).apply(); }
    /** 뉴스 뒤에 읽을 공부가 하나라도 켜져 있는지 */
    boolean studyOn() { return lessonOn() || basicOn() || englishOn(); }

    /** 홈 화면의 진도 표시에 쓰는, 마지막으로 본 원고의 날마다 듣는 과정 */
    int mainCourse() { return p.getInt("mainCourse", Lessons.BASIC); }
    void setMainCourse(int course) { if (course != mainCourse()) p.edit().putInt("mainCourse", course).apply(); }

    // 진도는 과정마다 따로 저장한다. 1기는 예전 이름("lessonDone" 등)을 그대로 쓴다: 지금까지 들은 기록이 남는다
    private static String course(int course, String what) {
        return (course == Lessons.ENGLISH ? "english" : course == Lessons.SECOND ? "second" : "lesson") + what;
    }

    /** 이번 바퀴에서 끝까지 들은 회 → 들은 날 */
    java.util.Map<Integer, String> lessonDone(int course) { return Lessons.parseDone(p.getString(course(course, "Done"), "")); }
    int lessonRound(int course) { return p.getInt(course(course, "Round"), 1); }

    /** key: Lessons.key */
    void markLessonDone(int key) {
        int course = Lessons.courseOf(key), n = Lessons.numberOf(key);
        java.util.Map<Integer, String> done = lessonDone(course);
        if (!done.containsKey(n)) done.put(n, today());
        p.edit().putString(course(course, "Done"), Lessons.doneString(done)).apply();
    }

    /** 다시 듣기로 표시한 회 (다음 바퀴에서 먼저) */
    List<Integer> lessonStars(int course) {
        List<Integer> out = new ArrayList<>();
        for (String x : split(p.getString(course(course, "Stars"), ""))) { try { out.add(Integer.parseInt(x)); } catch (NumberFormatException ignored) { } }
        return out;
    }

    void toggleStar(int course, int n) {
        List<Integer> stars = lessonStars(course);
        if (!stars.remove(Integer.valueOf(n))) stars.add(n);
        List<String> s = new ArrayList<>();
        for (int x : stars) s.add(String.valueOf(x));
        p.edit().putString(course(course, "Stars"), String.join(",", s)).apply();
    }

    /** 그 과정에서 오늘 들을 회: 오늘 이미 정했으면 그 회, 아니면 이번 바퀴의 다음 회(다 들었으면 다음 바퀴의 첫 회).
     *  assign이면 오늘 회로 정해 저장한다 (바퀴가 끝났으면 다음 바퀴로 넘긴다). 회차가 없으면 -1 */
    int lessonForToday(int course, List<Integer> all, boolean assign) {
        if (all.isEmpty()) return -1;
        String t = p.getString(course(course, "Today"), "");
        if (t.startsWith(today() + ":")) {
            try { int n = Integer.parseInt(t.substring(11)); if (all.contains(n)) return n; } catch (NumberFormatException ignored) { }
        }
        int round = lessonRound(course);
        int n = Lessons.next(Lessons.order(all, lessonStars(course), round), lessonDone(course));
        if (n < 0) {
            n = Lessons.order(all, lessonStars(course), round + 1).get(0);
            if (assign) p.edit().putInt(course(course, "Round"), round + 1).putString(course(course, "Done"), "").apply();
        }
        if (assign) p.edit().putString(course(course, "Today"), today() + ":" + n).apply();
        return n;
    }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        for (String x : s.split(",")) if (!x.trim().isEmpty()) out.add(x.trim());
        return out;
    }

    /** 고른 음성 이름. 비어 있으면 자동(가장 자연스러운 음성) */
    String voice() { return p.getString("voice", ""); }
    void setVoice(String name) { p.edit().putString("voice", name).apply(); }

    /** F1 목소리(폰에서 실시간으로 만듦)로 읽기. 모델을 받아 둬야 실제로 쓴다 */
    boolean f1On() { return p.getBoolean("f1", false); }
    void setF1On(boolean on) { p.edit().putBoolean("f1", on).apply(); }
    /** 마지막으로 잰 F1 속도: 실시간의 몇 배 (1보다 커야 끊기지 않는다). 안 쟀으면 0 */
    float f1Speed() { return p.getFloat("f1Speed", 0f); }
    void setF1Speed(float x) { p.edit().putFloat("f1Speed", x).apply(); }
    /** F1 엔진을 띄우거나 소리를 만드는 중 표시. 그 사이 앱이 꺼지면 다음에 남아 있다 (바로 디스크에 쓴다) */
    boolean f1Busy() { return p.getBoolean("f1Busy", false); }
    void setF1Busy(boolean on) { p.edit().putBoolean("f1Busy", on).commit(); }
    /** F1을 쓰다 앱이 꺼져 저절로 껐다 (화면에서 한 번 알린다) */
    boolean f1AutoOff() { return p.getBoolean("f1AutoOff", false); }
    void setF1AutoOff(boolean on) { p.edit().putBoolean("f1AutoOff", on).commit(); }

    /** '앱이 꺼진 이유'를 마지막으로 보여 준 종료 시각 */
    long crashSeen() { return p.getLong("crashSeen", 0); }
    void setCrashSeen(long t) { p.edit().putLong("crashSeen", t).apply(); }

    /** 말 빠르기, 보통 = 100 */
    int rate() { int r = p.getInt("rate", 100); return r == 115 ? 122 : r == 130 ? 145 : r; } // 「조금 빠르게」 1.15 → 1.22배, 「빠르게」 1.3 → 1.45배 (2027-01-02)
    void setRate(int rate) { p.edit().putInt("rate", rate).apply(); }

    /** 차에서 자동으로 읽기 시작하면 자막 화면(지금 읽는 헤드라인, 터치하면 전체 듣기)을 띄운다 */
    boolean captions() { return p.getBoolean("captions", true); }
    /** 새 버전 알림을 띄운 빌드 번호 (같은 버전은 한 번만 알린다) */
    int updateNotified() { return p.getInt("updateNotified", 0); }

    /** 마지막 업데이트 설치 실패 (상태 번호, 시스템 설명). 없으면 상태 -999 */
    int installErrorStatus() { return p.getInt("installErrorStatus", -999); }
    String installErrorMessage() { return p.getString("installErrorMessage", ""); }
    void setInstallError(int status, String message) { p.edit().putInt("installErrorStatus", status).putString("installErrorMessage", message).apply(); }
    void clearInstallError() { p.edit().remove("installErrorStatus").remove("installErrorMessage").apply(); }
    /** '자동 차단' 꺼짐으로 읽고도 설치가 막힌 앱 버전 */
    int guardWrongAt() { return p.getInt("guardWrongAt", 0); }
    void setGuardWrongAt(int code) { p.edit().putInt("guardWrongAt", code).apply(); }
    void setUpdateNotified(int code) { p.edit().putInt("updateNotified", code).apply(); }
    void setCaptions(boolean v) { p.edit().putBoolean("captions", v).apply(); }

    static String today() { return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date()); }
    boolean playedToday() { return today().equals(p.getString("lastPlayed", "")); }
    /** 퇴근길(오후판)을 오늘 자동으로 읽었나 */
    boolean playedEveningToday() { return today().equals(p.getString("lastPlayedEvening", "")); }
    /** evening: 오후판(퇴근길)을 읽었으면 true */
    void markPlayed(boolean evening) { p.edit().putString(evening ? "lastPlayedEvening" : "lastPlayed", today()).apply(); }
    /** 퇴근길(평일 18~20시)에도 자동으로 읽기. 기본 켬 (주인 요청 2026-10-17) */
    boolean eveningOn() { return p.getBoolean("eveningOn", true); }
    void setEveningOn(boolean v) { p.edit().putBoolean("eveningOn", v).apply(); }
    String lastPlayed() { return p.getString("lastPlayed", ""); }

    /** 마지막으로 받은 차·이어폰 버튼과 시각 (앱 화면 맨 아래에 보인다) */
    String lastButton() { return p.getString("lastButton", ""); }
    /** 차에서 소리 차례·내비·음성 비서가 어떻게 오갔는지 최근 8줄 (2026-10-21 교차 검토: 기기에서만 알 수 있는 것을 기록으로 확인) */
    /** 이번 주 비료시장 브리핑(월요일 날짜)을 이미 들었나: 한 주에 한 번만 읽는다 */
    boolean reportHeard(String date) { return !date.isEmpty() && date.equals(p.getString("reportHeard", "")); }
    void setReportHeard(String date) { p.edit().putString("reportHeard", date).apply(); }

    void noteAudio(String event) { EventLog.note(c, event); }

    String audioLog() { return String.join("\n", EventLog.recent(c, 8)); }

    void noteButton(String key) { p.edit().putString("lastButton", new SimpleDateFormat("M/d HH:mm", Locale.KOREA).format(new Date()) + " " + key).apply(); }

    /** 오늘 멈추거나 끈 기사 제목: 다시 들으면 거기서 시작한다. 날이 바뀌었거나 끝까지 들었으면 "" */
    String resumeTitle() { return today().equals(p.getString("resumeDay", "")) ? p.getString("resumeTitle", "") : ""; }
    void setResumeTitle(String title) { p.edit().putString("resumeTitle", title).putString("resumeDay", today()).apply(); }
}
