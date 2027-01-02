package io.github.kimyh1981.newsclipping;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 설정 화면 (아이폰 설정 앱처럼 묶음 목록): 지금 듣기 → 처음 한 번만(권한) → 자동 재생 → 듣기 → 더 보기.
 * 설정을 마치면 앱을 닫아도 차에 타면 자동으로 읽는다.
 */
public class MainActivity extends Activity {
    private static final String SITE = "https://kimyh1981.github.io/newsclipping/";
    private static final String APK = "https://github.com/kimyh1981/newsclipping/releases/latest/download/" + BuildConfig.APK_NAME;
    private Prefs prefs;
    private TextView footer, permVal, batteryVal, overlayVal, carVal, timeVal, sourcesVal, orderVal, customVal, keywordsVal, fertVal, lessonVal, voiceVal, rateVal, f1Val;
    private Switch enabledSw, weekdaysSw, captionsSw, eveningSw, farmSw; // 켜짐은 refresh()에서만 정한다: 화면을 만드는 중에 켜면 아직 없는 칸을 그리다 꺼진다 (v1.112·v1.113이 열리지 않았다)
    private ImageView playBtn;
    private TextToSpeech preview; // 목소리·빠르기를 고를 때 미리 들려준다
    private boolean previewReady;
    private Runnable afterPreview;
    private boolean loadingSources;
    /** 새 버전 안내 (맨 위 파란 띠). 있으면 누르면 받아서 설치 */
    private TextView updateBar;
    /** 탭 화면들과 아래 탭 버튼, 지금 탭 */
    private ScrollView[] pages;
    private TextView[] tabs;
    private int tab;
    private Updater.Release update;
    /** 홈 화면 언론사 로고와, 로고를 고르려고 받아 둔 오늘 뉴스 목록 */
    private LogoWall logos;
    private ChapterBar bar;
    private TextView timeText;
    /** 읽는 동안 0.5초마다 진행바와 시간을 고친다 */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            showProgress();
        }
    };
    private String briefJson;
    /** 서버의 원고 만들기(Deploy news site) 최근 실행: 공개 정보라 열쇠 없이 읽는다 */
    private static final String PAGES_RUNS = "https://api.github.com/repos/kimyh1981/newsclipping/actions/workflows/pages.yml/runs?per_page=1";
    /** 홈 화면 맨 위 한 줄: 원고 시각, 당기는 중 안내, 받는 중 % (당겨서 새로 받기, 주인 요청 2026-10-17) */
    private TextView briefLine;
    private boolean refreshing;
    private boolean loadingLogos;
    private boolean updating;
    /** '이 출처 허용'을 켜러 설정에 갔다 오면 업데이트를 이어서 한다 */
    private boolean resumeInstall;
    /** 보안 설정을 열어 주었다: 돌아오면 업데이트를 잇는다 / 이번 업데이트는 보안 설정을 확인했다 */
    private boolean resumeSecurity, securityOk;
    /** 앱 화면이 앞에 떠 있다 */
    private boolean front;
    private long updateChecked;

    // 아이폰 설정 앱의 색 (밝은 화면 / 어두운 화면)
    private boolean dark;
    private int bg, card, label, secondary, separator, tint, green, red;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Crash.install(this);
        prefs = new Prefs(this);
        NewsService.ensureChannel(this);
        // 앱 아이콘으로 새로 들어왔는데 읽는 중이면 자막 화면을 위에 올린다: 다른 앱을 보다 돌아오면 읽는 화면을 찾을 수 없었다 (주인 2026-11-21)
        Intent in = getIntent();
        if (b == null && in != null && Intent.ACTION_MAIN.equals(in.getAction()) && in.hasCategory(Intent.CATEGORY_LAUNCHER)
                && NewsService.isRunning() && prefs.captions()) startActivity(new Intent(this, CaptionActivity.class));
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        bg = dark ? 0xFF000000 : 0xFFF2F2F7;
        card = dark ? 0xFF1C1C1E : 0xFFFFFFFF;
        label = dark ? 0xFFFFFFFF : 0xFF000000;
        secondary = dark ? 0xFF8E8E93 : 0xFF8A8A8E;
        separator = dark ? 0xFF38383A : 0xFFC6C6C8;
        tint = dark ? 0xFF0A84FF : 0xFF007AFF;
        green = dark ? 0xFF30D158 : 0xFF34C759;
        red = dark ? 0xFFFF453A : 0xFFFF3B30;
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        if (!dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        // ── 뉴스클리핑 탭: 맨 위 재생 버튼, 그 아래는 고른 언론사 로고로 채운다 ──
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(16), dp(8), dp(16), dp(16));
        briefLine = text("", 13, secondary);
        briefLine.setGravity(Gravity.CENTER);
        briefLine.setVisibility(View.GONE); // 평소엔 숨기고, 당기는 중·받는 중에만 (원고 시각은 새로고침 팝업에서, 주인 요청 2026-10-17)
        LinearLayout.LayoutParams bt = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bt.bottomMargin = dp(8);
        col.addView(briefLine, bt);
        updateBar = text("", 16, 0xFFFFFFFF);
        updateBar.setTypeface(Typeface.DEFAULT_BOLD);
        updateBar.setGravity(Gravity.CENTER);
        updateBar.setPadding(dp(16), dp(14), dp(16), dp(14));
        updateBar.setBackground(pressable(rounded(green, dp(14))));
        updateBar.setVisibility(View.GONE);
        updateBar.setOnClickListener(v -> installUpdate());
        LinearLayout.LayoutParams ub = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ub.bottomMargin = dp(14);
        col.addView(updateBar, ub);

        // ── '듣기' 카드: 재생 단추들과 진행바 (주인 요청 2026-10-17: 단추부와 기사부를 나누기). 간격은 8의 배수 ──
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setBackground(rounded(card, dp(20)));
        controls.setPadding(dp(16), dp(16), dp(16), dp(8));
        col.addView(controls, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // 지금 듣기 / 멈춤
        LinearLayout play = new LinearLayout(this);
        play.setOrientation(LinearLayout.HORIZONTAL);
        // 재생 버튼은 누를 때마다 재생 ↔ 일시정지 (일시정지하면 멈춘 기사부터 이어 읽는다)
        playBtn = iconPill(Glyph.PLAY, "지금 듣기", tint, 0xFFFFFFFF, v -> {
            int st = NewsService.state();
            if (st == NewsService.PLAYING) NewsService.control(NewsService.ACTION_PAUSE);
            else if (st == NewsService.PAUSED) NewsService.control(NewsService.ACTION_RESUME);
            else NewsService.start(this, true);
        });
        play.addView(playBtn, new LinearLayout.LayoutParams(0, dp(72), 1f));
        play.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        play.addView(iconPill(Glyph.STOP, "멈춤", bg, red, v -> NewsService.stopIfRunning()), new LinearLayout.LayoutParams(0, dp(72), 1f));
        controls.addView(play, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // 이전 기사 / 듣던 기사 전체 듣기 / 다음 기사 (읽는 중에만 동작)
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, dp(12), 0, 0);
        nav.addView(holdForSpeed(iconPill(Glyph.PREV, "이전 기사", bg, tint, v -> NewsService.control(NewsService.ACTION_PREV))), new LinearLayout.LayoutParams(0, dp(56), 1f));
        nav.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        TextView fullBtn = text("전체 듣기", 16, tint);
        fullBtn.setTypeface(Typeface.DEFAULT_BOLD);
        fullBtn.setGravity(Gravity.CENTER);
        fullBtn.setBackground(pressable(rounded(bg, dp(14))));
        // 전체 듣기: 듣던 기사(멈췄으면 멈춘 곳, 안 읽는 중이면 지난번 듣던 기사)부터 이어서, 자막 화면으로 넘어간다
        fullBtn.setOnClickListener(v -> {
            if (NewsService.isRunning()) NewsService.control(NewsService.ACTION_MORE);
            else NewsService.start(this, true);
            startActivity(new Intent(this, CaptionActivity.class));
        });
        nav.addView(fullBtn, new LinearLayout.LayoutParams(0, dp(56), 1f));
        nav.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
        nav.addView(holdForSpeed(iconPill(Glyph.NEXT, "다음 기사", bg, tint, v -> NewsService.control(NewsService.ACTION_NEXT))), new LinearLayout.LayoutParams(0, dp(56), 1f));
        controls.addView(nav, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        // 진행바: 섹션마다 끊어 보이고, 끌면 그 언론사 로고가 커지고, 놓으면 거기부터 읽는다 (홈 화면의 핵심, 주인 요청 2026-10-17)
        bar = new ChapterBar(this, tint, separator);
        bar.setListener(new ChapterBar.Listener() {
            @Override public void onScrub(int line) {
                Chapters c = NewsService.chapters();
                if (line < 0 || c == null) showProgress();
                else logos.setFocus(c.site(line));
            }
            @Override public void onSeek(int line) {
                Chapters c = NewsService.chapters();
                if (c != null) logos.setFocus(c.site(line));
                NewsService.seek(line);
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bl.topMargin = dp(8);
        controls.addView(bar, bl);
        // 진행바 가운데 아래: 지난 시간 / 전체 시간 (숫자 폭이 같아 흔들리지 않게)
        timeText = text("", 13, secondary);
        timeText.setGravity(Gravity.CENTER);
        timeText.setFontFeatureSettings("tnum");
        timeText.setVisibility(View.INVISIBLE);
        controls.addView(timeText, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // ── '듣는 언론사' 카드: 로고 벽 (지금 읽는 곳이 커진다). 아래 메뉴 막대와 16 띄운다 ──
        LinearLayout outlets = new LinearLayout(this);
        outlets.setOrientation(LinearLayout.VERTICAL);
        outlets.setBackground(rounded(card, dp(20)));
        outlets.setPadding(dp(8), dp(8), dp(8), dp(8));
        logos = new LogoWall(this, dark, separator);
        outlets.addView(logos, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        ol.topMargin = dp(16);
        col.addView(outlets, ol);

        // ── 뉴스설정 탭 ──
        LinearLayout newsPage = page("뉴스 설정");
        LinearLayout today = section(newsPage, "오늘 뉴스", null);
        row(today, "오늘 기사 목록 (웹)", v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SITE + "?app"))), true).setText("");
        if (BuildConfig.LESSONS) row(today, "비료시장 주간 브리핑 모음", v -> showReports(), true).setText("");
        if (BuildConfig.LESSONS) farmSw = switchRow(today, "농업 뉴스는 하루 한 편 브리핑으로 (끄면 제목)", on -> prefs.setFarmBrief(on), true);
        sourcesVal = row(today, "들을 언론사", v -> withBrief(this::showSources), true);
        orderVal = row(today, "섹션 순서", v -> withBrief(this::showOrder), true);
        customVal = row(today, "언론사 직접 넣기 (주소)", v -> withBrief(this::showCustom), true);
        keywordsVal = row(today, "국내농업 키워드", v -> showKeywords(), true);
        fertVal = row(today, "해외농업 키워드", v -> withBrief(this::showAbroad), false);
        if (BuildConfig.LESSONS) { // 라이트판에는 제품 공부·농업영어가 없다
            LinearLayout study = section(newsPage, "뉴스 뒤에 듣기", "평일 아침 뉴스가 끝나면 제품 공부 한 회를 읽습니다. 농업영어와 1기 기초는 진도 화면에서 켜면 이어서 읽습니다.");
            lessonVal = row(study, "제품 공부 진도 · 농업영어 켜기", v -> withBrief(this::showLessons), true);
            row(study, "사내 코드 (제품 공부 열기)", v -> askLessonCode(null), false).setText("");
        }

        // ── 설정 탭: 처음 한 번만 · 자동 재생 · 듣기 ──
        LinearLayout setPage = page("설정");
        LinearLayout setup = section(setPage, "처음 한 번만", "두 가지를 허용해야 차에 탔을 때 앱을 열지 않아도 자동으로 읽습니다.");
        permVal = row(setup, "블루투스·알림 권한", v -> askPermissions(), true);
        batteryVal = row(setup, "배터리 사용 제한 없음", v -> askBattery(), false);

        LinearLayout auto = section(setPage, "자동 재생", "공휴일은 서버가 알아서 건너뜁니다. 자막 화면은 '다른 앱 위에 표시'를 허용해야 차에 탔을 때 저절로 뜹니다.");
        enabledSw = switchRow(auto, "차에 타면 자동으로 읽기", on -> prefs.setEnabled(on), true);
        carVal = row(auto, "차 블루투스", v -> pickCar(), true);
        timeVal = row(auto, "재생 시간", v -> pickTime(), true);
        eveningSw = switchRow(auto, "퇴근길에도 읽기 (오후 6~8시, 그날 많이 본 기사)", on -> prefs.setEveningOn(on), true);
        weekdaysSw = switchRow(auto, "평일에만", on -> prefs.setWeekdaysOnly(on), true);
        captionsSw = switchRow(auto, "자막 화면 띄우기", on -> prefs.setCaptions(on), true);
        overlayVal = row(auto, "다른 앱 위에 표시 (자막 화면용)", v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))), false);

        LinearLayout listen = section(setPage, "듣기", "목소리와 빠르기는 고르는 동안 미리 들려 드립니다. F1 음성은 폰이 직접 만들어 읽는 자연스러운 목소리입니다(처음 한 번 약 400MB 받기).");
        f1Val = row(listen, "F1 음성", v -> pickF1(), true);
        voiceVal = row(listen, "목소리", v -> withPreview(this::pickVoice), true);
        rateVal = row(listen, "말 빠르기", v -> withPreview(this::pickRate), false);

        footer = text("", 13, secondary);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(24), 0, 0);
        // 누르면 차에서 남긴 기록 전체를 카톡·메일 등으로 보낸다 (주인이 보내야만 나간다)
        footer.setOnClickListener(v -> {
            String log = EventLog.all(this);
            if (log.isEmpty()) return;
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "뉴스클리핑 기록 " + BuildConfig.VERSION_NAME)
                    .putExtra(Intent.EXTRA_TEXT, "뉴스클리핑 " + BuildConfig.VERSION_NAME + " 기록\n" + log);
            startActivity(Intent.createChooser(send, "기록 보내기"));
        });
        setPage.addView(footer);

        // 화면 = 지금 탭 + 아래 아이콘 탭 막대
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        android.widget.FrameLayout body = new android.widget.FrameLayout(this);
        pages = new ScrollView[] {scrollOf(col), scrollOf(newsPage), scrollOf(setPage)};
        pullToRefresh(pages[0], col);
        for (ScrollView sv : pages) body.addView(sv);
        root.addView(body, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        View line = new View(this);
        line.setBackgroundColor(separator);
        root.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(dark ? 0xFF121212 : 0xFFF9F9F9);
        bar.setPadding(0, dp(6), 0, dp(6));
        String[] names = {"뉴스클리핑", "자막실행", "제품공부", "뉴스설정", "설정"};
        tabs = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            final int at = i;
            TextView t = text(names[i], 11, secondary);
            t.setMaxLines(1);
            t.setGravity(Gravity.CENTER);
            // 글자 크기를 크게 해 둔 폰에서도 '뉴스클리핑'이 잘리지 않게 칸에 맞춰 줄인다
            t.setAutoSizeTextTypeUniformWithConfiguration(8, 11, 1, TypedValue.COMPLEX_UNIT_SP);
            t.setCompoundDrawablePadding(dp(3));
            t.setPadding(0, dp(2), 0, dp(2));
            t.setBackground(pressable(new ColorDrawable(0)));
            t.setOnClickListener(v -> {
                if (at == 1) startActivity(new Intent(this, CaptionActivity.class)); // 자막 화면: 듣던 곳에서 이어 보기
                else if (at == 2) withBrief(this::showLessons); // 제품 공부·농업영어 진도
                else showTab(at == 0 ? 0 : at - 2);
            });
            if (at == 2 && !BuildConfig.LESSONS) t.setVisibility(View.GONE); // 라이트판: '제품공부' 탭 없음
            tabs[i] = t;
            bar.addView(t, new LinearLayout.LayoutParams(0, dp(52), 1f));
        }
        root.addView(bar);
        // 시작 화면: 폰에서 앱 아이콘을 눌러 열 때만 1.5초 (주인 요청 2026-10-18, 시안 B 파란 바탕). 차에서 저절로 읽을 때는 화면을 열지 않는다
        boolean launcher = Intent.ACTION_MAIN.equals(getIntent().getAction()) && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER);
        if (b == null && launcher) {
            android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
            frame.addView(root);
            frame.addView(splash(), new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
            setContentView(frame);
        } else {
            setContentView(root);
        }
        if (b != null) resumeSecurity = b.getBoolean("resumeSecurity");
        showTab(b == null ? getIntent().getIntExtra("tab", 0) : b.getInt("tab", 0));
    }

    /** 자막 화면의 '홈' 버튼처럼 이미 열린 앱으로 돌아올 때: 부탁받은 탭(홈)을 연다 */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.hasExtra("tab")) showTab(intent.getIntExtra("tab", 0));
    }

    @Override
    protected void onDestroy() {
        if (preview != null) preview.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        NewsService.onStateChange = this::showPlayState;
        NewsService.onProgress = this::showProgress;
        showPlayState();
        showProgress();
        refresh();
        checkUpdate();
        loadLogos();
        front = true;
        stopService(new Intent(this, UpdateWait.class)); // 돌아왔으니 그만 지켜본다
        if (resumeSecurity) { // 보안 설정을 보고 돌아왔다
            continueUpdate();
        } else if (resumeInstall && Updater.canInstall(this)) {
            resumeInstall = false;
            installUpdate();
        }
        showInstallError();
        showLastExit();
    }

    /** 지난번 앱이 갑자기 꺼졌으면 그 이유를 한 번 보여 준다 (캡처해서 보내 달라고) */
    private void showLastExit() {
        boolean f1 = Crash.f1Crashed(this, prefs);
        String r = Crash.lastReport(this, prefs);
        if (r == null && !f1) return;
        new Sheet(this)
                .setTitle(f1 ? "F1 음성을 쓰다 앱이 꺼졌습니다" : "지난번 앱이 갑자기 꺼졌습니다")
                .setMessage((f1 ? "다시 꺼지지 않게 F1 음성을 껐습니다. 뉴스는 예전처럼 읽습니다.\n\n" : "")
                        + "이 화면을 캡처해서 보내 주시면 고치는 데 씁니다.\n\n" + (r == null ? "(자세한 기록 없음)" : r))
                .setPositiveButton("확인", null)
                .show();
        refresh();
    }

    /** 설치가 막혔으면 이유에 맞는 해결 방법을 띄운다 (한 번만) */
    private void showInstallError() {
        int status = prefs.installErrorStatus();
        if (status == -999) return;
        prefs.clearInstallError();
        int help = Updater.helpFor(status);
        if (help == Updater.HELP_NONE) return;
        updateChecked = 0; // 업데이트 띠를 다시 띄운다
        checkUpdate();
        if (help == Updater.HELP_SECURITY) {
            new Sheet(this)
                    .setTitle("휴대폰 보안 설정이 설치를 막았습니다")
                    .setMessage("1. 아래 '보안 설정 열기'를 누릅니다.\n"
                            + "2. 갤럭시는 '자동 차단'을 끕니다 (설정 › 보안 및 개인정보 보호 › 자동 차단).\n"
                            + "3. 'Play 프로텍트' 경고가 뜨면 '세부정보 더보기' › '무시하고 설치'를 누릅니다.\n"
                            + "4. 앱으로 돌아오면 설치가 저절로 이어집니다. 받아 둔 파일로 설치해 다시 받지 않습니다.")
                    .setPositiveButton("보안 설정 열기", (d, w) -> openSecurity())
                    .setNegativeButton("닫기", null)
                    .show();
        } else if (help == Updater.HELP_REINSTALL) {
            new Sheet(this)
                    .setTitle("덮어서 설치할 수 없습니다")
                    .setMessage("지금 앱과 새 앱의 서명이 달라 업데이트가 안 됩니다. 뉴스클리핑을 지운 뒤 아래 링크로 다시 설치해 주세요. 설정은 처음부터 다시 해야 합니다.")
                    .setPositiveButton("다운로드 링크 열기", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(APK))))
                    .setNegativeButton("닫기", null)
                    .show();
        } else {
            String why = prefs.installErrorMessage();
            new Sheet(this)
                    .setTitle("업데이트를 설치하지 못했습니다")
                    .setMessage("휴대폰 저장 공간이 넉넉한지 확인하고 초록색 업데이트 띠를 다시 눌러 주세요. 그래도 안 되면 아래 링크로 받아 설치해 주세요." + (why.isEmpty() ? "" : "\n\n(" + why + ")"))
                    .setPositiveButton("다운로드 링크 열기", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(APK))))
                    .setNegativeButton("닫기", null)
                    .show();
        }
    }

    /** 업데이트하러 보안 설정으로: 돌아오면 이어서 설치한다. '자동 차단'이 켜진 것을 알면 꺼질 때 저절로 돌아온다 */
    private void openSecurity() {
        resumeSecurity = true;
        if (Updater.autoBlocker(this) == Updater.GUARD_ON) startService(new Intent(this, UpdateWait.class));
        openSettings(Settings.ACTION_SECURITY_SETTINGS);
    }

    private void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    /** 고른 언론사 로고: 받아 둔 주소로 바로 보여 주고, 오늘 뉴스 목록을 받아 새로 고친다 */
    private void loadLogos() {
        logos.setSites(prefs.logoSites());
        if (loadingLogos) return;
        loadingLogos = true;
        new Thread(() -> {
            String json;
            try {
                json = NewsService.fetch(BuildConfig.NEWS_URL);
            } catch (Exception e) {
                json = null;
            }
            final String got = json;
            runOnUiThread(() -> {
                loadingLogos = false;
                if (got != null) { briefJson = got; showLogos(); }
                showBriefTime(null);
            });
        }, "logos").start();
    }

    /** 언론사를 고르거나 직접 넣은 곳을 바꾸면 refresh()에서 다시 불린다 */
    private void showLogos() {
        if (briefJson == null) return;
        Brief b;
        try {
            b = Brief.parse(briefJson);
        } catch (Exception e) {
            return;
        }
        for (Extras.Custom c : prefs.custom()) b.addSource(c.section, new Brief.Source(c.id, c.name, "ko", true, Extras.TAKE, new ArrayList<>()).site(Extras.siteOf(c.url)));
        List<String> sites = b.sites(prefs.sources(), prefs.order());
        prefs.setLogoSites(sites);
        logos.setSites(sites);
        if (!b.lessons.isEmpty()) {
            prefs.setMainCourse(b.mainCourse());
            showLessonVal();
        }
        // 앱을 켤 때 묻는다 (주인 요청 2026-10-18): 설치 후 한 번, 사내 코드가 바뀌면 한 번 더. 뉴스를 읽는 중(차에서 듣는 중)이면 묻지 않고 다음으로 미룬다.
        if (BuildConfig.LESSONS && b.lessonsLocked && !codeAsked && prefs.studyOn()
                && !b.lessonsSeal.equals(prefs.codeAskedSeal()) && !NewsService.isRunning()) {
            codeAsked = true;
            prefs.setCodeAskedSeal(b.lessonsSeal);
            String why = prefs.lessonCode().isEmpty() ? null : "사내 코드가 바뀌었습니다. 새 코드를 넣어 주세요.";
            if (splashing) afterSplash = () -> askLessonCode(why, false); else askLessonCode(why, false);
        }
    }

    /** 깃허브에 새 버전이 있으면 맨 위에 '업데이트' 띠를 띄운다 (30분에 한 번만 확인) */
    private void checkUpdate() {
        if (updating || System.currentTimeMillis() - updateChecked < 30 * 60_000L) return;
        updateChecked = System.currentTimeMillis();
        new Thread(() -> {
            Updater.Release r = Updater.newer();
            if (r == null) Updater.clean(getCacheDir(), 0); // 업데이트를 마쳤으면 받아 둔 파일은 필요 없다
            runOnUiThread(() -> {
                update = r;
                if (r == null) { resumeSecurity = false; updateBar.setVisibility(View.GONE); return; }
                updateBar.setText("새 버전 " + r.name + "이 있습니다 · 눌러서 업데이트");
                updateBar.setVisibility(View.VISIBLE);
                continueUpdate();
            });
        }, "news-update").start();
    }

    /** 보안 설정에 다녀왔으면 이어서 업데이트. 그새 화면이 새로 만들어져 새 버전을 아직 모르면, 확인이 끝날 때(checkUpdate) 다시 불린다 */
    private void continueUpdate() {
        if (!resumeSecurity || !front || update == null) return;
        resumeSecurity = false;
        securityOk = true;
        installUpdate();
    }

    private void installUpdate() {
        if (update == null || updating) return;
        // '자동 차단'이 꺼진 것이 확인되면 바로 받는다 (주인 2027-01-02)
        int guard = prefs.guardWrongAt() == BuildConfig.VERSION_CODE ? Updater.GUARD_UNKNOWN : Updater.autoBlocker(this);
        if (!securityOk) EventLog.note(this, "업데이트 누름 · 자동 차단 " + Updater.guardName(guard));
        if (guard == Updater.GUARD_OFF) securityOk = true;
        // 켜져 있거나 모르면 받기 전에 보안 설정부터 (주인 2026-12-30): 받고 막히고 또 받는 일이 버전마다 되풀이됐다
        // 안내 창 없이 바로 보안 설정으로 가고, 바꿨든 안 바꿨든 돌아오면 이어서 받아 설치한다
        if (!securityOk) {
            android.widget.Toast.makeText(this, guard == Updater.GUARD_ON ? "'자동 차단'을 꺼 주세요. 끄면 이어서 설치합니다." : "'자동 차단'이 켜져 있으면 끄고 돌아오세요. 이어서 설치합니다.", android.widget.Toast.LENGTH_LONG).show();
            openSecurity();
            return;
        }
        if (!Updater.canInstall(this)) {
            new Sheet(this)
                    .setTitle("설치 허용이 한 번 필요합니다")
                    .setMessage("휴대폰 보안 설정 때문에 앱이 스스로 업데이트하려면 허용이 한 번 필요합니다.\n\n"
                            + "1. 아래 '설정 열기'를 누릅니다.\n"
                            + "2. 열린 화면에서 '이 출처 허용'(또는 '출처를 알 수 없는 앱 설치')을 켭니다.\n"
                            + "3. 뒤로 가기를 누르면 업데이트가 저절로 이어집니다.\n\n"
                            + "켜는 칸이 회색으로 막혀 있으면 갤럭시의 '자동 차단'이 켜진 것입니다. 설정 › 보안 및 개인정보 보호 › 자동 차단을 먼저 끄세요.")
                    .setPositiveButton("설정 열기", (d, w) -> { resumeInstall = true; Updater.openAllowSettings(this); })
                    .setNeutralButton("보안 설정 열기", (d, w) -> openSettings(Settings.ACTION_SECURITY_SETTINGS))
                    .setNegativeButton("나중에", null)
                    .show();
            return;
        }
        updating = true;
        securityOk = false; // 다음 업데이트 때는 다시 보안 설정부터
        Updater.Release r = update;
        updateBar.setText("새 버전 받는 중…");
        new Thread(() -> {
            try {
                Updater.install(this, r, pct -> runOnUiThread(() -> updateBar.setText(pct < 0 ? "새 버전 받는 중…" : "새 버전 받는 중 " + pct + "%")));
                runOnUiThread(() -> { updating = false; updateBar.setText("설치 화면에서 '업데이트'를 눌러 주세요"); });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    updating = false;
                    updateBar.setText("새 버전 " + r.name + "이 있습니다 · 눌러서 업데이트");
                    new Sheet(this).setMessage("새 버전을 받지 못했습니다. 인터넷 연결을 확인하고 다시 눌러 주세요.").setPositiveButton("확인", null).show();
                });
            }
        }, "news-update-get").start();
    }

    @Override
    protected void onPause() {
        NewsService.onStateChange = null;
        front = false;
        super.onPause();
    }

    /** 진행바와 로고: 지금 읽는 줄까지 칠하고, 그 줄의 언론사 로고를 키운다 (끄는 중에는 손가락이 정한다) */
    private void showProgress() {
        if (bar == null || logos == null) return;
        Chapters c = NewsService.chapters();
        int line = NewsService.progressLine();
        float[] t = NewsService.times(this);
        if (NewsService.buffering()) {
            timeText.setText("기사를 불러오는 중…");
            timeText.setVisibility(View.VISIBLE);
        } else if (t != null && t[1] > 0) {
            timeText.setText(Rules.clock(t[0]) + " / " + Rules.clock(t[1]));
            timeText.setVisibility(View.VISIBLE);
        } else {
            timeText.setVisibility(View.INVISIBLE);
        }
        bar.removeCallbacks(tick);
        if (NewsService.state() == NewsService.PLAYING) bar.postDelayed(tick, 500);
        if (bar.dragging()) return;
        bar.set(c, line, t != null && t[1] > 0 && line >= 0 ? t[0] / t[1] : -1);
        logos.setFocus(c == null || line < 0 ? null : c.site(line));
    }

    private void showPlayState() {
        boolean playing = NewsService.state() == NewsService.PLAYING;
        playBtn.setImageDrawable(new Glyph(playing ? Glyph.PAUSE : Glyph.PLAY, 0xFFFFFFFF, dp(22)));
        playBtn.setContentDescription(playing ? "일시정지" : NewsService.state() == NewsService.PAUSED ? "이어 듣기" : "지금 듣기");
    }

    private void refresh() {
        showLogos();
        status(permVal, hasBluetoothPermission() && hasNotifyPermission());
        status(batteryVal, batteryOk());
        carVal.setText(prefs.carAddress().isEmpty() ? "모든 오디오 기기" : prefs.carName());
        timeVal.setText(Rules.hhmm(prefs.start()) + " – " + Rules.hhmm(prefs.end()));
        Set<String> chosen = prefs.sources();
        sourcesVal.setText(chosen == null ? "기본" : chosen.size() + "곳");
        orderVal.setText(prefs.order().isEmpty() ? "기본" : "직접 정함");
        customVal.setText(prefs.custom().isEmpty() ? "없음" : prefs.custom().size() + "곳");
        keywordsVal.setText(prefs.keywords().isEmpty() ? "없음" : String.join(", ", prefs.keywords()));
        fertVal.setText(prefs.abroadCountries().size() + "개국" + (prefs.abroadKeywords().isEmpty() ? "" : " · " + String.join(", ", prefs.abroadKeywords())));
        showLessonVal();
        voiceVal.setText(prefs.voice().isEmpty() ? "자동" : "직접 고름");
        f1Val.setText(f1Label());
        rateVal.setText(Rules.rateLabel(prefs.rate()));
        enabledSw.setChecked(prefs.enabled());
        weekdaysSw.setChecked(prefs.weekdaysOnly());
        eveningSw.setChecked(prefs.eveningOn());
        captionsSw.setChecked(prefs.captions());
        if (farmSw != null) farmSw.setChecked(prefs.farmBrief());
        status(overlayVal, Settings.canDrawOverlays(this));
        String last = prefs.lastPlayed();
        String button = prefs.lastButton();
        footer.setText("버전 " + BuildConfig.VERSION_NAME + (last.isEmpty() ? "" : " · 마지막 자동 재생 " + last) + (button.isEmpty() ? "" : "\n마지막 차 버튼 " + button)
                + (prefs.audioLog().isEmpty() ? "" : "\n\n최근 소리 기록 (새것이 위) · 누르면 전체 기록 보내기\n" + prefs.audioLog()));
    }

    private void status(TextView v, boolean ok) {
        v.setText(ok ? "허용됨" : "허용 필요");
        v.setTextColor(ok ? green : red);
    }

    // ── 아이폰 설정 앱 모양의 화면 조각 ──

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private Drawable pressable(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(dark ? 0x33FFFFFF : 0x1F000000), content, null);
    }

    /** 글자 없이 기호(재생·멈춤·이전·다음)만 그린 버튼. 글꼴마다 ▶와 ■ 크기가 달라서 직접 같은 크기로 그린다 */
    private ImageView iconPill(int kind, String label, int fill, int color, View.OnClickListener l) {
        ImageView v = new ImageView(this);
        v.setImageDrawable(new Glyph(kind, color, dp(22)));
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setContentDescription(label);
        v.setBackground(pressable(rounded(fill, dp(14))));
        v.setOnClickListener(l);
        return v;
    }

    /** size×size 칸에 그리는 기호: 재생 삼각형, 같은 칸에서 같은 크기로 보이는 정사각형, 이전·다음(막대 + 삼각형) */
    private static final class Glyph extends Drawable {
        static final int PLAY = 0, STOP = 1, PREV = 2, NEXT = 3, PAUSE = 4;
        private final int kind;
        private final int size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Glyph(int kind, int color, int size) {
            this.kind = kind;
            this.size = size;
            paint.setColor(color);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float s = size, x = b.left, y = b.top;
            if (kind == PLAY) {
                Path p = new Path();
                p.moveTo(x + s * 0.12f, y);
                p.lineTo(x + s, y + s / 2f);
                p.lineTo(x + s * 0.12f, y + s);
                p.close();
                c.drawPath(p, paint);
            } else if (kind == PAUSE) {
                float w = s * 0.3f;
                c.drawRoundRect(new RectF(x + s * 0.14f, y + s * 0.06f, x + s * 0.14f + w, y + s * 0.94f), s * 0.06f, s * 0.06f, paint);
                c.drawRoundRect(new RectF(x + s * 0.86f - w, y + s * 0.06f, x + s * 0.86f, y + s * 0.94f), s * 0.06f, s * 0.06f, paint);
            } else if (kind == PREV || kind == NEXT) {
                float bar = s * 0.16f, top = y + s * 0.1f, bottom = y + s * 0.9f;
                Path p = new Path();
                if (kind == NEXT) {
                    p.moveTo(x + s * 0.08f, top);
                    p.lineTo(x + s * 0.76f, y + s / 2f);
                    p.lineTo(x + s * 0.08f, bottom);
                    c.drawRect(x + s * 0.8f, top, x + s * 0.8f + bar, bottom, paint);
                } else {
                    p.moveTo(x + s * 0.92f, top);
                    p.lineTo(x + s * 0.24f, y + s / 2f);
                    p.lineTo(x + s * 0.92f, bottom);
                    c.drawRect(x + s * 0.2f - bar, top, x + s * 0.2f, bottom, paint);
                }
                p.close();
                c.drawPath(p, paint);
            } else {
                float in = s * 0.1f;
                c.drawRoundRect(new RectF(x + in, y + in, x + s - in, y + s - in), s * 0.08f, s * 0.08f, paint);
            }
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** 탭 한 장: 큰 제목이 맨 위에 있는 세로 화면 */
    private LinearLayout page(String name) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(24), dp(16), dp(32));
        TextView title = text(name, 34, label);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(4), dp(8), 0, dp(8));
        col.addView(title);
        return col;
    }

    /** 홈 화면 맨 위 줄에 원고 시각. head: 앞에 붙일 말(없으면 null) */
    private void showBriefTime(String head) {
        briefLine.removeCallbacks(hideStatus);
        if (head == null) { briefLine.setVisibility(View.GONE); return; }
        status(head);
        briefLine.postDelayed(hideStatus, 3000); // 잠깐 알리고 숨긴다
    }

    /** 맨 위 한 줄에 지금 하는 일을 보여 준다 (당기는 중, 확인 중, 받는 중 %) */
    private void status(String text) {
        briefLine.removeCallbacks(hideStatus);
        briefLine.setText(text);
        briefLine.setVisibility(View.VISIBLE);
    }

    private final Runnable hideStatus = () -> briefLine.setVisibility(View.GONE);

    /** 가진 원고를 만든 시각 ('오늘 오후 3:34'), 모르면 "" */
    private String myBriefTime() {
        return briefJson == null ? "" : Rules.briefTime(generatedAt(briefJson), System.currentTimeMillis());
    }

    /** 홈 화면을 맨 위에서 아래로 당겼다 놓으면 서버의 최신 원고를 다시 받는다 (받는 동안 맨 위에 %) */
    private void pullToRefresh(ScrollView sv, View content) {
        final float need = dp(72);
        final float[] from = {-1};
        sv.setOnTouchListener((v, e) -> {
            if (refreshing) return false;
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    from[0] = sv.getScrollY() == 0 ? e.getRawY() : -1;
                    break;
                case android.view.MotionEvent.ACTION_MOVE:
                    if (from[0] < 0 && sv.getScrollY() == 0) from[0] = e.getRawY(); // 버튼에서 시작한 끌기
                    if (from[0] < 0) break;
                    float dy = e.getRawY() - from[0];
                    if (dy <= 0 || sv.getScrollY() > 0) { content.setTranslationY(0); break; }
                    content.setTranslationY(Math.min(dy, need * 1.5f) * 0.5f);
                    status(dy >= need ? "놓으면 최신 원고를 받습니다" : "↓ 더 당기면 새로 받기");
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    boolean go = from[0] >= 0 && e.getActionMasked() == android.view.MotionEvent.ACTION_UP && e.getRawY() - from[0] >= need;
                    from[0] = -1;
                    content.animate().translationY(0).setDuration(150).start();
                    if (go) askRefresh(); else showBriefTime(null);
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    /** 당겨서 놓으면 바로 받지 않고 한 번 묻는다: 듣는 중에 손이 닿아 저절로 일이 엉키지 않게 (주인 요청 2026-10-17) */
    /** 당겼다 놓으면 먼저 묻는다 (팝업에 지금 원고 시각). '받기'를 누르면 새 원고가 있는지 확인하고 받는다 (주인 요청 2026-10-17) */
    private void askRefresh() {
        showBriefTime(null);
        String when = myBriefTime();
        boolean listening = NewsService.isRunning();
        new Sheet(this)
                .setTitle("최신 원고를 받을까요?")
                .setMessage((when.isEmpty() ? "" : "지금 원고: " + when + "\n\n") + "서버가 만들어 둔 새 원고가 있는지 확인하고, 있으면 받습니다."
                        + (listening ? "\n\n지금 듣는 뉴스는 끊기지 않고 그대로 이어 읽습니다. 새 원고는 다음에 재생할 때부터 씁니다." : ""))
                .setPositiveButton("받기", (d, w) -> checkAndFetch())
                .setNegativeButton("취소", null)
                .show();
    }

    /** 새 원고가 있는지(작은 latest.json), 서버가 지금 모으는 중인지(GitHub 공개 정보) 보고, 새 원고면 받는다.
     *  이미 받은 원고를 또 받고 나서야 '같은 원고'라고 알던 것을 없앤다 */
    private void checkAndFetch() {
        refreshing = true;
        status("새 원고가 있는지 확인하는 중…");
        String mine = briefJson == null ? "" : generatedAt(briefJson);
        new Thread(() -> {
            String server = null;
            int collecting = -1; // 서버가 모으기 시작한 지 몇 분 (모으는 중이 아니면 -1)
            try {
                server = new org.json.JSONObject(NewsService.fetch(BuildConfig.NEWS_URL.replace("briefing.json", "latest.json"))).optString("generatedAt", null);
            } catch (Exception ignored) { } // 옛 서버(latest.json 없음)면 예전처럼 묻는다
            try {
                org.json.JSONArray runs = new org.json.JSONObject(NewsService.fetch(PAGES_RUNS)).getJSONArray("workflow_runs");
                if (runs.length() > 0) {
                    org.json.JSONObject r = runs.getJSONObject(0);
                    if (!"completed".equals(r.optString("status"))) {
                        long started = java.time.Instant.parse(r.optString("created_at")).toEpochMilli();
                        collecting = (int) Math.max(0, (System.currentTimeMillis() - started) / 60000);
                    }
                }
            } catch (Exception ignored) { }
            final String latest = server;
            final int minutes = collecting;
            runOnUiThread(() -> {
                refreshing = false;
                showBriefTime(null);
                String when = latest == null ? "" : Rules.briefTime(latest, System.currentTimeMillis());
                if (latest == null || mine.isEmpty() || latest.compareTo(mine) > 0) { refreshBrief(); return; } // 새 원고(또는 옛 서버): 바로 받는다
                Sheet s = new Sheet(this);
                if (minutes >= 0) {
                    s.setTitle("서버가 지금 새 원고를 모으는 중입니다")
                            .setMessage("모으기 시작한 지 " + minutes + "분 됐습니다. 보통 5~10분 걸립니다. 조금 뒤에 다시 당겨 주세요.\n\n지금 원고: " + when)
                            .setPositiveButton("확인", null);
                } else {
                    s.setTitle("이미 최신 원고입니다")
                            .setMessage(when + "에 만든 원고입니다. 서버는 평일 새벽 5시쯤(출근길 1면)과 오후 5시 30분쯤(퇴근길 많이 본 기사)에 새 원고를 모읍니다.")
                            .setPositiveButton("확인", null);
                }
                s.show();
            });
        }, "refresh-check").start();
    }

    /** 서버의 최신 원고(briefing.json)를 다시 받는다. 읽는 중인 원고는 그대로 (다음 재생부터 새 원고) */
    private void refreshBrief() {
        refreshing = true;
        status("최신 원고를 받는 중…");
        String before = briefJson;
        new Thread(() -> {
            String got;
            try {
                got = NewsService.fetch(BuildConfig.NEWS_URL, p -> runOnUiThread(() -> { if (p >= 0) status("최신 원고를 받는 중 " + p + "%"); }));
            } catch (Exception e) {
                got = null;
            }
            final String json = got;
            runOnUiThread(() -> {
                refreshing = false;
                if (json == null) { showBriefTime("받지 못했습니다. 인터넷 연결을 확인해 주세요"); return; }
                boolean same = before != null && generatedAt(before).equals(generatedAt(json));
                briefJson = json;
                showLogos();
                showBriefTime(same ? "이미 최신 원고입니다" : "새 원고를 받았습니다 · " + myBriefTime());
            });
        }, "refresh").start();
    }

    private static String generatedAt(String json) {
        try { return new org.json.JSONObject(json).optString("generatedAt"); } catch (Exception e) { return ""; }
    }

    private ScrollView scrollOf(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        sv.addView(col);
        return sv;
    }

    /** i: 0 뉴스클리핑, 1 뉴스설정, 2 설정 (아래 막대의 자막·제품공부는 화면을 띄우는 버튼) */
    private void showTab(int i) {
        tab = i;
        for (int k = 0; k < pages.length; k++) pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
        int selected = i == 0 ? 0 : i + 2;
        for (int k = 0; k < tabs.length; k++) {
            int color = k == selected ? tint : secondary;
            tabs[k].setTextColor(color);
            tabs[k].setCompoundDrawablesWithIntrinsicBounds(null, new TabIcon(k, color, dp(24)), null, null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putBoolean("resumeSecurity", resumeSecurity); // 설정에 가 있는 동안 앱이 정리돼도 돌아오면 이어지게
    }

    /** 아래 탭 막대의 그림: 0 뉴스클리핑(가로 신문), 1 자막실행(말풍선), 2 제품공부(책), 3 뉴스설정(조절 막대), 4 설정(톱니) */
    /** 홈 화면 이전·다음 단추: 누른 채 0.25초면 읽는 동안 2배속, 손을 떼면 보통 (짧게 누르면 그대로 이전·다음 기사). 3배속은 자막 화면에서만 (주인 요청 2026-10-18) */
    private View holdForSpeed(View button) {
        final boolean[] fast = {false};
        final Runnable on = () -> { if (NewsService.isRunning()) { fast[0] = true; NewsService.setBoost(2f); } };
        button.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    fast[0] = false;
                    v.postDelayed(on, 250);
                    break;
                case android.view.MotionEvent.ACTION_UP:
                case android.view.MotionEvent.ACTION_CANCEL:
                    v.removeCallbacks(on);
                    if (fast[0]) {
                        NewsService.setBoost(1f);
                        v.setPressed(false);
                        return true; // 빨리 듣기였으면 이전·다음으로 치지 않는다
                    }
                    break;
                default:
                    break;
            }
            return false; // 그 밖에는 단추가 평소처럼 (누름 모양, 짧게 누르면 이전·다음)
        });
        return button;
    }

    /** 회사 파랑 (받기 페이지와 같은 색) */
    private static final int BRAND = 0xFF0063BA;
    private static final long SPLASH_MS = 1500;

    /** 시작 화면: 파란 바탕, 흰 둥근 칸 안의 신문 아이콘, 앱 이름, 한 줄 소개, 아래 회사 이름(정식판). 1.5초 뒤 흐려지며 홈이 드러난다. 누르면 바로 넘어간다 */
    private View splash() {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setGravity(Gravity.CENTER);
        s.setBackgroundColor(BRAND);
        s.setClickable(true);
        android.widget.ImageView tile = new android.widget.ImageView(this);
        tile.setImageDrawable(new TabIcon(0, BRAND, dp(56)));
        tile.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        tile.setBackground(rounded(0xFFFFFFFF, dp(26)));
        s.addView(tile, new LinearLayout.LayoutParams(dp(112), dp(112)));
        TextView name = text(getApplicationInfo().loadLabel(getPackageManager()).toString(), 28, 0xFFFFFFFF);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER); // 글자 칸이 화면 너비라서 글자도 가운데로 (1.73에서 왼쪽에 붙었음)
        name.setPadding(0, dp(24), 0, dp(8));
        s.addView(name);
        TextView tag = text("출근길 1면 · 퇴근길 많이 본 뉴스", 15, 0xE6FFFFFF);
        tag.setGravity(Gravity.CENTER);
        s.addView(tag);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.addView(s, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        splashing = true;
        getWindow().setStatusBarColor(BRAND);
        getWindow().setNavigationBarColor(BRAND);
        View decor = getWindow().getDecorView();
        int lightBars = decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(lightBars & ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR)); // 파란 바탕 위 흰 글자
        Runnable away = () -> {
            if (box.getParent() == null || box.getAlpha() < 1f) return;
            box.animate().alpha(0f).setDuration(300).withEndAction(() -> {
                if (box.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) box.getParent()).removeView(box);
                getWindow().setStatusBarColor(bg);
                getWindow().setNavigationBarColor(bg);
                decor.setSystemUiVisibility(lightBars);
                splashing = false;
                if (afterSplash != null) { Runnable r = afterSplash; afterSplash = null; r.run(); }
            }).start();
        };
        s.setOnClickListener(v -> away.run());
        box.postDelayed(away, SPLASH_MS);
        return box;
    }

    private static final class TabIcon extends Drawable {
        private final int kind, size;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        TabIcon(int kind, int color, int size) {
            this.kind = kind;
            this.size = size;
            paint.setColor(color);
            setBounds(0, 0, size, size);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float s = size, x = b.left, y = b.top, cx = x + s / 2f, cy = y + s / 2f;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(s * 0.09f);
            if (kind == 0) {
                paint.setStrokeWidth(s * 0.08f);
                c.drawRoundRect(new RectF(x + s * 0.04f, y + s * 0.2f, x + s * 0.96f, y + s * 0.8f), s * 0.08f, s * 0.08f, paint);
                c.drawLine(x + s * 0.16f, y + s * 0.33f, x + s * 0.84f, y + s * 0.33f, paint);
                paint.setStyle(Paint.Style.FILL);
                c.drawRect(new RectF(x + s * 0.16f, y + s * 0.43f, x + s * 0.44f, y + s * 0.68f), paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(s * 0.06f);
                c.drawLine(x + s * 0.53f, y + s * 0.46f, x + s * 0.84f, y + s * 0.46f, paint);
                c.drawLine(x + s * 0.53f, y + s * 0.56f, x + s * 0.84f, y + s * 0.56f, paint);
                c.drawLine(x + s * 0.53f, y + s * 0.66f, x + s * 0.76f, y + s * 0.66f, paint);
            } else if (kind == 1) {
                Path p = new Path();
                p.addRoundRect(new RectF(x + s * 0.08f, y + s * 0.14f, x + s * 0.92f, y + s * 0.7f), s * 0.14f, s * 0.14f, Path.Direction.CW);
                c.drawPath(p, paint);
                paint.setStyle(Paint.Style.FILL);
                Path tail = new Path();
                tail.moveTo(x + s * 0.28f, y + s * 0.66f);
                tail.lineTo(x + s * 0.24f, y + s * 0.9f);
                tail.lineTo(x + s * 0.48f, y + s * 0.66f);
                tail.close();
                c.drawPath(tail, paint);
                paint.setStrokeWidth(s * 0.07f);
                paint.setStyle(Paint.Style.STROKE);
                c.drawLine(x + s * 0.26f, y + s * 0.36f, x + s * 0.74f, y + s * 0.36f, paint);
                c.drawLine(x + s * 0.26f, y + s * 0.5f, x + s * 0.6f, y + s * 0.5f, paint);
            } else if (kind == 2) {
                Path p = new Path(); // 펼친 책
                p.moveTo(cx, y + s * 0.26f);
                p.cubicTo(cx - s * 0.12f, y + s * 0.16f, x + s * 0.2f, y + s * 0.16f, x + s * 0.06f, y + s * 0.2f);
                p.lineTo(x + s * 0.06f, y + s * 0.8f);
                p.cubicTo(x + s * 0.2f, y + s * 0.76f, cx - s * 0.12f, y + s * 0.76f, cx, y + s * 0.86f);
                p.cubicTo(cx + s * 0.12f, y + s * 0.76f, x + s * 0.8f, y + s * 0.76f, x + s * 0.94f, y + s * 0.8f);
                p.lineTo(x + s * 0.94f, y + s * 0.2f);
                p.cubicTo(x + s * 0.8f, y + s * 0.16f, cx + s * 0.12f, y + s * 0.16f, cx, y + s * 0.26f);
                p.close();
                c.drawPath(p, paint);
                c.drawLine(cx, y + s * 0.26f, cx, y + s * 0.86f, paint);
            } else if (kind == 3) {
                paint.setStrokeWidth(s * 0.08f); // 조절 막대 셋
                float[] knob = {0.34f, 0.66f, 0.46f};
                for (int i = 0; i < 3; i++) {
                    float ly = y + s * (0.22f + i * 0.28f), kx = x + s * knob[i];
                    c.drawLine(x + s * 0.08f, ly, x + s * 0.92f, ly, paint);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(kx, ly, s * 0.11f, paint);
                    paint.setStyle(Paint.Style.STROKE);
                }
            } else {
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45f, cx, cy);
                    c.drawRoundRect(new RectF(cx - s * 0.07f, y + s * 0.04f, cx + s * 0.07f, y + s * 0.24f), s * 0.03f, s * 0.03f, paint);
                    c.restore();
                }
                paint.setStyle(Paint.Style.STROKE); // 가운데가 빈 고리
                paint.setStrokeWidth(s * 0.13f);
                c.drawCircle(cx, cy, s * 0.26f, paint);
            }
        }

        @Override public int getIntrinsicWidth() { return size; }
        @Override public int getIntrinsicHeight() { return size; }
        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** 회색 소제목 + 흰 둥근 묶음 + 회색 설명. 묶음(행을 담는 곳)을 돌려준다 */
    private LinearLayout section(LinearLayout parent, String header, String note) {
        TextView h = text(header, 13, secondary);
        h.setPadding(dp(16), dp(28), dp(16), dp(6));
        parent.addView(h);
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setBackground(rounded(card, dp(12)));
        group.setClipToOutline(true);
        parent.addView(group);
        if (note != null) {
            TextView n = text(note, 13, secondary);
            n.setPadding(dp(16), dp(6), dp(16), 0);
            parent.addView(n);
        }
        return group;
    }

    private LinearLayout line(LinearLayout group, String name) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(48));
        r.setPadding(dp(16), dp(6), dp(12), dp(6));
        r.addView(text(name, 17, label), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        group.addView(r);
        return r;
    }

    private void divider(LinearLayout group) {
        View d = new View(this);
        d.setBackgroundColor(separator);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
        lp.leftMargin = dp(16);
        group.addView(d, lp);
    }

    /** 누르면 고르는 행: 이름 · 회색 값 · ›. 값 TextView를 돌려준다 */
    private TextView row(LinearLayout group, String name, View.OnClickListener l, boolean dividerAfter) {
        LinearLayout r = line(group, name);
        TextView value = text("", 17, secondary);
        value.setPadding(dp(8), 0, dp(6), 0);
        value.setSingleLine(true);
        value.setMaxWidth(dp(170));
        value.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(value);
        r.addView(text("›", 22, separator));
        r.setBackground(pressable(new ColorDrawable(card)));
        r.setOnClickListener(l);
        if (dividerAfter) divider(group);
        return value;
    }

    private Switch switchRow(LinearLayout group, String name, java.util.function.Consumer<Boolean> onChange, boolean dividerAfter) {
        LinearLayout r = line(group, name);
        Switch sw = new Switch(this);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[] {0xFFFFFFFF, 0xFFFFFFFF}));
        sw.setTrackTintList(new ColorStateList(states, new int[] {green, dark ? 0xFF39393D : 0xFFE9E9EA}));
        sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
        sw.setOnCheckedChangeListener((x, on) -> { onChange.accept(on); refresh(); });
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        if (dividerAfter) divider(group);
        return sw;
    }

    private boolean hasBluetoothPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasNotifyPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean batteryOk() {
        return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }

    private void askPermissions() {
        List<String> want = new ArrayList<>();
        if (!hasBluetoothPermission()) want.add(Manifest.permission.BLUETOOTH_CONNECT);
        if (!hasNotifyPermission()) want.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!want.isEmpty()) requestPermissions(want.toArray(new String[0]), 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        refresh();
    }

    @android.annotation.SuppressLint("BatteryLife")
    private void askBattery() {
        if (batteryOk()) return;
        // 배터리 최적화 예외여야 Android 12 이상에서 차 연결 순간 백그라운드에서 읽기를 시작할 수 있다
        startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
    }

    private void pickCar() {
        if (!hasBluetoothPermission()) { askPermissions(); return; }
        BluetoothAdapter adapter = getSystemService(BluetoothManager.class).getAdapter();
        List<String> names = new ArrayList<>();
        List<String> addrs = new ArrayList<>();
        names.add("자동 (오디오 블루투스 기기 모두)");
        addrs.add("");
        try {
            Set<BluetoothDevice> bonded = adapter == null ? null : adapter.getBondedDevices();
            if (bonded != null) for (BluetoothDevice d : bonded) {
                names.add(d.getName() == null ? d.getAddress() : d.getName());
                addrs.add(d.getAddress());
            }
        } catch (SecurityException e) {
            askPermissions();
            return;
        }
        new Sheet(this)
                .setTitle("차 블루투스를 고르세요")
                .setItems(names.toArray(new String[0]), (d, i) -> { prefs.setCar(addrs.get(i), i == 0 ? "" : names.get(i)); refresh(); })
                .show();
    }

    private void pickTime() {
        int theme = dark ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
        new TimePickerDialog(this, theme, (v1, h1, m1) ->
                new TimePickerDialog(this, theme, (v2, h2, m2) -> { prefs.setWindow(h1 * 60 + m1, h2 * 60 + m2); refresh(); },
                        prefs.end() / 60, prefs.end() % 60, true) {{ setTitle("끝나는 시각"); }}.show(),
                prefs.start() / 60, prefs.start() % 60, true) {{ setTitle("시작 시각"); }}.show();
    }

    /** 언론사 체크 목록: 오늘 브리핑에 든 언론사 전체를 섹션별로 보여 주고, 고른 것만 읽는다 */
    /** 오늘 브리핑(섹션·언론사 목록)을 받아 next를 화면에서 실행한다. 직접 넣은 언론사도 목록에 넣는다 */
    /** 사내 코드를 묻는다: 맞으면 제품 공부를 연다 (퇴사자가 못 보게 잠가 둠, 2026-10-17). why: 다시 묻는 까닭 (처음이면 null) */
    /** 이 화면을 연 동안 사내 코드를 한 번 물었다 (취소하면 다시 묻지 않는다) */
    private boolean codeAsked;
    /** 시작 화면이 떠 있다 / 시작 화면이 사라지면 할 일 */
    private boolean splashing;
    private Runnable afterSplash;

    private void askLessonCode(String why) { askLessonCode(why, true); }

    /** open: 맞으면 제품 공부 진도 화면을 연다 (앱을 켤 때 물은 것이면 열리기만 알린다) */
    private void askLessonCode(String why, boolean open) {
        android.widget.EditText in = new android.widget.EditText(this);
        in.setHint("예: BP-XXXX-XXXX-XXXX");
        in.setSingleLine(true);
        in.setText(prefs.lessonCode());
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        box.addView(in, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new Sheet(this)
                .setTitle("사내 코드")
                .setMessage((why == null ? "" : why + "\n\n") + "제품 공부는 직원만 들을 수 있습니다. 회사에서 받은 사내 코드를 넣어 주세요.")
                .setView(box)
                .setPositiveButton("확인", (d, w) -> {
                    prefs.setLessonCode(in.getText().toString());
                    // 새 코드로 다시 읽어 본다: 틀리면 다시 묻고, 맞으면 열거나 열렸다고 알린다
                    withBrief(br -> {
                        if (br.lessonsLocked) askLessonCode("사내 코드가 맞지 않습니다. 다시 확인해 주세요.", open);
                        else if (open) showLessons(br);
                        else android.widget.Toast.makeText(this, "제품 공부가 열렸습니다", android.widget.Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("취소", null) // 넘기면 뉴스만. 일부러 안 듣는 단추는 두지 않는다 (주인 2026-10-18): 차에서 아침마다 코드를 넣으라고 알린다
                .show();
    }

    private void withBrief(java.util.function.Consumer<Brief> next) {
        if (loadingSources) return;
        loadingSources = true;
        sourcesVal.setText("불러오는 중…");
        android.widget.Toast.makeText(this, "오늘 뉴스 목록을 불러오는 중…", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Brief b;
            try {
                b = Brief.parse(NewsService.fetch(BuildConfig.NEWS_URL));
                for (Extras.Custom c : prefs.custom()) b.addSource(c.section, new Brief.Source(c.id, c.name, "ko", true, Extras.TAKE, new ArrayList<>()).site(Extras.siteOf(c.url)));
            } catch (Exception e) {
                b = null;
            }
            final Brief brief = b;
            runOnUiThread(() -> {
                loadingSources = false;
                refresh();
                if (brief == null) {
                    new Sheet(this).setMessage("언론사 목록을 불러오지 못했습니다. 인터넷 연결을 확인해 주세요.").setPositiveButton("확인", null).show();
                    return;
                }
                next.accept(brief);
            });
        }, "news-sources").start();
    }

    private void showSources(Brief b) {
        List<String[]> rows = b.catalog(prefs.order());
        Set<String> chosen = prefs.sources() == null ? b.defaults() : prefs.sources();
        String[] labels = new String[rows.size()];
        boolean[] checked = new boolean[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            labels[i] = r[0] + " · " + r[1] + (r[3].isEmpty() ? "" : " (" + r[3] + ")");
            checked[i] = chosen.contains(r[2]);
        }
        new Sheet(this)
                .setTitle("들을 언론사를 고르세요")
                .setMultiChoiceItems(labels, checked, (d, i, on) -> checked[i] = on)
                .setPositiveButton("저장", (d, w) -> {
                    Set<String> ids = new HashSet<>();
                    for (int i = 0; i < rows.size(); i++) if (checked[i]) ids.add(rows.get(i)[2]);
                    prefs.setSources(ids);
                    refresh();
                })
                .setNeutralButton("기본값으로", (d, w) -> { prefs.resetSources(); refresh(); })
                .setNegativeButton("취소", null)
                .show();
    }

    /** 섹션 재생 순서: ▲▼로 옮기고 저장한다 */
    private void showOrder(Brief b) {
        List<Brief.Section> secs = new ArrayList<>(b.ordered(prefs.order()));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(4), dp(8), dp(4));
        list.setBackground(rounded(card, dp(12)));
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            list.removeAllViews();
            for (int i = 0; i < secs.size(); i++) {
                final int at = i;
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setMinimumHeight(dp(44));
                r.addView(text((i + 1) + ". " + secs.get(i).title, 16, label), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                TextView up = text("▲", 20, i == 0 ? separator : tint);
                TextView down = text("▼", 20, i == secs.size() - 1 ? separator : tint);
                up.setPadding(dp(14), dp(6), dp(14), dp(6));
                down.setPadding(dp(14), dp(6), dp(14), dp(6));
                up.setOnClickListener(v -> { if (at > 0) { secs.add(at - 1, secs.remove(at)); draw[0].run(); } });
                down.setOnClickListener(v -> { if (at < secs.size() - 1) { secs.add(at + 1, secs.remove(at)); draw[0].run(); } });
                r.addView(up);
                r.addView(down);
                list.addView(r);
            }
        };
        draw[0].run();
        new Sheet(this)
                .setTitle("섹션 순서 (위에서부터 읽습니다)")
                .setView(list)
                .setPositiveButton("저장", (d, w) -> {
                    List<String> ids = new ArrayList<>();
                    for (Brief.Section x : secs) ids.add(x.id);
                    prefs.setOrder(ids);
                    refresh();
                })
                .setNeutralButton("기본 순서", (d, w) -> { prefs.setOrder(new ArrayList<>()); refresh(); })
                .setNegativeButton("취소", null)
                .show();
    }

    /** 주소를 직접 넣은 언론사 목록: 누르면 지우고, '추가'로 새로 넣는다 */
    private void showCustom(Brief b) {
        List<Extras.Custom> list = prefs.custom();
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) labels[i] = list.get(i).name + " · " + sectionTitle(b, list.get(i).section);
        Sheet d = new Sheet(this)
                .setTitle(list.isEmpty() ? "직접 넣은 언론사가 없습니다" : "직접 넣은 언론사 (누르면 지웁니다)")
                .setPositiveButton("추가", (x, w) -> addCustom(b))
                .setNegativeButton("닫기", null);
        if (!list.isEmpty()) d.setItems(labels, (x, i) -> new Sheet(this)
                .setMessage(list.get(i).name + "을(를) 지울까요?")
                .setPositiveButton("지우기", (y, w) -> {
                    Extras.Custom gone = list.remove(i);
                    prefs.setCustom(list);
                    Set<String> on = prefs.sources();
                    if (on != null && on.remove(gone.id)) prefs.setSources(on);
                    refresh();
                })
                .setNegativeButton("취소", null).show());
        else d.setMessage("언론사 홈페이지나 RSS 주소를 넣으면 고른 섹션에 들어가고, 들을 언론사 목록에 체크됩니다. 폰이 아침마다 직접 가져와 폰 음성으로 읽습니다.");
        d.show();
    }

    private static String sectionTitle(Brief b, String id) {
        for (Brief.Section s : b.sections) if (s.id.equals(id)) return s.title;
        return id;
    }

    private void addCustom(Brief b) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(8), dp(16), dp(8));
        form.setBackground(rounded(card, dp(12)));
        android.widget.EditText url = new android.widget.EditText(this);
        url.setHint("주소 (예: www.nongmin.com 또는 RSS 주소)");
        url.setSingleLine(true);
        url.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_URI | android.text.InputType.TYPE_CLASS_TEXT);
        android.widget.EditText name = new android.widget.EditText(this);
        name.setHint("이름 (비우면 자동)");
        name.setSingleLine(true);
        form.addView(url);
        form.addView(name);
        TextView pick = text("넣을 섹션", 14, secondary);
        pick.setPadding(0, dp(12), 0, dp(4));
        form.addView(pick);
        android.widget.RadioGroup group = new android.widget.RadioGroup(this);
        List<Brief.Section> secs = b.ordered(prefs.order());
        for (int i = 0; i < secs.size(); i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            rb.setText(secs.get(i).title);
            rb.setId(1000 + i);
            group.addView(rb);
            if (Extras.FARM.equals(secs.get(i).id)) group.check(rb.getId());
        }
        if (group.getCheckedRadioButtonId() == -1 && !secs.isEmpty()) group.check(1000);
        form.addView(group);
        new Sheet(this)
                .setTitle("언론사 직접 넣기")
                .setView(form)
                .setPositiveButton("확인", (d, w) -> {
                    String u = Extras.normalize(url.getText().toString());
                    int idx = group.getCheckedRadioButtonId() - 1000;
                    if (u.isEmpty() || idx < 0 || idx >= secs.size()) return;
                    checkCustom(u, name.getText().toString().trim(), secs.get(idx));
                })
                .setNegativeButton("취소", null)
                .show();
    }

    /** 주소에서 기사를 실제로 찾아 보고 저장한다 */
    private void checkCustom(String url, String name, Brief.Section sec) {
        customVal.setText("확인 중…");
        new Thread(() -> {
            Extras.Found f = Extras.find(url, "");
            runOnUiThread(() -> {
                if (f == null) {
                    refresh();
                    new Sheet(this).setMessage("이 주소에서 기사를 찾지 못했습니다. 주소를 확인하거나 RSS 주소를 넣어 주세요.").setPositiveButton("확인", null).show();
                    return;
                }
                String n = !name.isEmpty() ? name : !f.name.isEmpty() && !f.viaGoogle ? f.name : Extras.host(url);
                List<Extras.Custom> list = prefs.custom();
                String id = Extras.customId(url);
                for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id.equals(id)) list.remove(i);
                list.add(new Extras.Custom(id, n, url, f.feed, sec.id));
                prefs.setCustom(list);
                Set<String> on = prefs.sources();
                if (on != null) { on.add(id); prefs.setSources(on); } // 기본값을 쓰면 새 언론사는 저절로 켜진다
                refresh();
                new Sheet(this)
                        .setMessage(n + "을(를) '" + sec.title + "'에 넣었습니다. " + (f.viaGoogle ? "RSS가 없어 구글 뉴스에서 이 사이트 기사를 찾아 읽습니다. " : "")
                                + "지금 기사 " + f.entries.size() + "건이 보입니다. 다음 재생부터 언론사마다 " + Extras.TAKE + "건씩 폰 음성으로 읽습니다.")
                        .setPositiveButton("확인", null).show();
            });
        }, "news-custom-check").start();
    }

    private void showLessonVal() {
        if (lessonVal == null) return;
        int course = prefs.mainCourse(), round = prefs.lessonRound(course);
        lessonVal.setText(!prefs.studyOn() ? "끔" : (round > 1 ? round + "바퀴 · " : "") + prefs.lessonDone(course).size() + "회 완료");
    }

    private static final String REPORTS = "https://raw.githubusercontent.com/kimyh1981/newsclipping/fert-report/reports.enc.json";
    private boolean loadingReports;

    /** 비료시장 주간 브리핑 모음: 지난 것까지 날짜별로 보고 카톡으로 보낸다. 차에서는 한 주에 한 번만 읽으므로 언제든 여기서 (주인 요청 2026-12-30) */
    private void showReports() {
        if (prefs.lessonCode().isEmpty()) { askLessonCode("주간 브리핑도 사내 코드로 열립니다.", false); return; }
        if (loadingReports) return;
        loadingReports = true;
        android.widget.Toast.makeText(this, "주간 브리핑을 불러오는 중…", android.widget.Toast.LENGTH_SHORT).show();
        String today = briefJson;
        new Thread(() -> {
            List<Brief.Report> all = new ArrayList<>();
            boolean wrong = false, missed = false;
            try {
                String json = NewsService.fetch(REPORTS);
                try { all = Brief.archive(json); } catch (Exception e) { wrong = true; }
            } catch (Exception e) { // 모음을 못 받았다: 오늘 원고에 든 이번 주 것이라도
                missed = true;
                try { Brief.Report r = today == null ? null : Brief.parse(today).report; if (r != null) all.add(r); } catch (Exception ignored) { }
            }
            final List<Brief.Report> got = all;
            final boolean badCode = wrong, partial = missed;
            runOnUiThread(() -> {
                loadingReports = false;
                if (isFinishing() || isDestroyed()) return;
                if (badCode) askLessonCode("사내 코드가 맞지 않습니다. 바뀐 코드를 받았으면 새로 넣어 주세요.", false);
                else if (got.isEmpty()) new Sheet(this).setMessage("주간 브리핑을 불러오지 못했습니다. 인터넷 연결을 확인해 주세요.").setPositiveButton("확인", null).show();
                else listReports(got, partial);
            });
        }, "reports").start();
    }

    /** 달마다 묶은 목록: 그 주의 한 줄과 날짜. 누르면 전체 글 */
    private void listReports(List<Brief.Report> all, boolean partial) {
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        Sheet[] dlg = new Sheet[1];
        LinearLayout g = null;
        for (int i = 0; i < all.size(); i++) {
            Brief.Report r = all.get(i);
            if (i == 0 || !r.month().equals(all.get(i - 1).month())) g = group(list, r.month());
            boolean more = i + 1 < all.size() && r.month().equals(all.get(i + 1).month());
            lessonRow(g, r.headline(), Lessons.label(r.date), label, more, () -> { dlg[0].dismiss(); showReport(r, () -> listReports(all, partial)); });
        }
        dlg[0] = new Sheet(this).setTitle("비료시장 주간 브리핑")
                .setMessage(partial ? "지난 브리핑을 불러오지 못해 이번 주 것만 보입니다." : null)
                .setView(list).setPositiveButton("닫기", null).show();
    }

    private void showReport(Brief.Report r, Runnable back) {
        new Sheet(this).setMessage(r.shareText(true))
                .setPositiveButton("▶ 읽어 주기", (d, w) -> { NewsService.playReport(this, r); showTab(0); }) // 홈에서 멈춤·이전·다음을 누를 수 있게
                .setNeutralButton("카톡 공유", (d, w) -> Kakao.report(this, r))
                .setNegativeButton("목록으로", (d, w) -> back.run())
                .show();
    }

    /** 공부 진도: 스위치 세 개와, 날마다 듣는 과정·켠 과정의 회차 목록. 1기와 농업영어는 켜야 목록에 나온다 (주인 결정 2026-12-26) */
    private void showLessons(Brief b) {
        if (b.lessonsLocked) { askLessonCode(prefs.lessonCode().isEmpty() ? null : "사내 코드가 맞지 않습니다. 바뀐 코드를 받았으면 새로 넣어 주세요."); return; }
        if (b.lessons.isEmpty()) {
            new Sheet(this).setMessage("제품 공부 원고가 아직 서버에 없습니다. 내일 아침 원고부터 들어옵니다.").setPositiveButton("확인", null).show();
            return;
        }
        int main = b.mainCourse();
        int basics = main == Lessons.BASIC ? 0 : b.course(Lessons.BASIC).size(), english = b.course(Lessons.ENGLISH).size();
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        LinearLayout onOff = group(list, null);
        LinearLayout courses = new LinearLayout(this);
        courses.setOrientation(LinearLayout.VERTICAL);
        list.addView(courses);
        Sheet[] dlg = new Sheet[1];
        Runnable fill = () -> {
            courses.removeAllViews();
            for (int c : Lessons.courses(main, true, prefs.basicOn(), prefs.englishOn())) addCourse(courses, b, c, dlg);
        };
        switchRow(onOff, "평일 뉴스 뒤에 " + Lessons.name(main), prefs::setLessonOn, basics + english > 0).setChecked(prefs.lessonOn());
        if (basics > 0) switchRow(onOff, "이어서 1기 기초 " + basics + "회", on -> { prefs.setBasicOn(on); fill.run(); }, english > 0).setChecked(prefs.basicOn());
        if (english > 0) switchRow(onOff, "이어서 농업영어 " + english + "회", on -> { prefs.setEnglishOn(on); fill.run(); }, false).setChecked(prefs.englishOn());
        fill.run();
        dlg[0] = new Sheet(this).setTitle("제품 공부").setView(list).setPositiveButton("닫기", null).show();
    }

    /** 한 과정의 목록: 오늘 회, 남은 회(예정 날짜), 완료한 회(누르면 다시 듣기·다시 듣기 표시) */
    private void addCourse(LinearLayout list, Brief b, int course, Sheet[] dlg) {
        List<Integer> all = b.course(course);
        if (all.isEmpty()) return;
        java.util.Map<Integer, String> done = prefs.lessonDone(course);
        List<Integer> stars = prefs.lessonStars(course);
        int round = prefs.lessonRound(course);
        int todayN = prefs.lessonForToday(course, all, false);
        boolean nextRound = done.size() >= all.size();
        List<Integer> order = Lessons.order(all, stars, nextRound ? round + 1 : round);
        java.util.Map<Integer, String> left = Lessons.schedule(order, nextRound ? new java.util.HashMap<>() : done, Prefs.today());

        TextView name = text(Lessons.name(course) + (round > 1 ? " · " + round + "바퀴째" : "") + " · " + done.size() + "/" + all.size(), 17, label);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setPadding(dp(16), dp(22), dp(16), 0);
        list.addView(name);
        Brief.Lesson t = b.lesson(Lessons.key(course, todayN));
        if (t != null) {
            LinearLayout g = group(list, (done.containsKey(todayN) && !nextRound ? "오늘 (들음)" : "오늘") + " · " + Lessons.label(left.containsKey(todayN) ? left.get(todayN) : Prefs.today()));
            lessonRow(g, todayN + "회 " + t.title, "▶", label, false, () -> { dlg[0].dismiss(); NewsService.playLesson(this, t.key()); });
        }
        List<java.util.Map.Entry<Integer, String>> rest = new ArrayList<>();
        for (java.util.Map.Entry<Integer, String> e : left.entrySet()) if (e.getKey() != todayN) rest.add(e);
        if (!rest.isEmpty()) {
            LinearLayout g = group(list, "남은 회 · 평일 하루 한 회");
            for (int i = 0; i < rest.size(); i++) {
                Brief.Lesson l = b.lesson(Lessons.key(course, rest.get(i).getKey()));
                lessonRow(g, l.n + "회 " + l.title, Lessons.label(rest.get(i).getValue()), secondary, i < rest.size() - 1, () -> { dlg[0].dismiss(); NewsService.playLesson(this, l.key()); });
            }
        }
        List<java.util.Map.Entry<Integer, String>> fin = new ArrayList<>();
        for (java.util.Map.Entry<Integer, String> e : done.entrySet()) if (all.contains(e.getKey())) fin.add(e);
        if (!fin.isEmpty()) {
            LinearLayout g = group(list, "완료 · 누르면 다시 듣기, 길게 누르면 ★ 다시 듣기 표시");
            for (int i = 0; i < fin.size(); i++) {
                Brief.Lesson l = b.lesson(Lessons.key(course, fin.get(i).getKey()));
                String day = Lessons.label(fin.get(i).getValue());
                TextView v = lessonRow(g, "✓ " + l.n + "회 " + l.title, (stars.contains(l.n) ? "★ " : "") + day, label, i < fin.size() - 1, () -> { dlg[0].dismiss(); NewsService.playLesson(this, l.key()); });
                ((View) v.getParent()).setOnLongClickListener(x -> {
                    prefs.toggleStar(course, l.n);
                    v.setText((prefs.lessonStars(course).contains(l.n) ? "★ " : "") + day);
                    return true;
                });
            }
        }
    }

    /** 팝업 안의 회색 소제목 + 흰 둥근 묶음 */
    private LinearLayout group(LinearLayout parent, String header) {
        if (header != null) {
            TextView h = text(header, 13, secondary);
            h.setPadding(dp(16), dp(16), dp(16), dp(6));
            parent.addView(h);
        }
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(rounded(card, dp(12)));
        g.setClipToOutline(true);
        parent.addView(g);
        return g;
    }

    /** 회차 한 줄: 이름 · 회색 값(날짜). 값 TextView를 돌려준다 */
    private TextView lessonRow(LinearLayout g, String name, String value, int color, boolean dividerAfter, Runnable onTap) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(48));
        r.setPadding(dp(16), dp(8), dp(14), dp(8));
        r.addView(text(name, 16, color), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = text(value, 15, secondary);
        v.setPadding(dp(8), 0, 0, 0);
        r.addView(v);
        r.setBackground(pressable(new ColorDrawable(card)));
        r.setOnClickListener(x -> onTap.run());
        g.addView(r);
        if (dividerAfter) divider(g);
        return v;
    }

    /**
     * 해외농업 키워드 (바이오플랜 해외 영업용): 영어나 우리말 키워드, 나라(대륙별 GDP 상위 100개국), 해외 비료 시장 뉴스 기사 수.
     * 고른 나라는 해외 농업·비료 시장 뉴스의 나라별 검색도 켜고 끈다
     */
    private void showAbroad(Brief b) {
        List<String> picked = new ArrayList<>(prefs.abroadCountries());
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout g = group(box, null);
        android.widget.EditText words = new android.widget.EditText(this);
        words.setText(String.join(", ", prefs.abroadKeywords()));
        words.setHint("예: biostimulant, 미생물비료, 토양개량");
        words.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(12), dp(4), dp(12), dp(4));
        wrap.addView(words, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        g.addView(wrap);
        divider(g);
        TextView[] countryVal = new TextView[1];
        countryVal[0] = lessonRow(g, "나라", picked.size() + "개국 ›", label, true, () -> pickCountries(picked, () -> countryVal[0].setText(picked.size() + "개국 ›")));
        // 기사 수는 숫자로 직접 넣는다 (1~50건)
        LinearLayout countRow = new LinearLayout(this);
        countRow.setGravity(Gravity.CENTER_VERTICAL);
        countRow.setMinimumHeight(dp(48));
        countRow.setPadding(dp(16), dp(4), dp(14), dp(4));
        countRow.addView(text("해외 비료 시장 뉴스 기사 수", 16, label), new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.EditText countIn = new android.widget.EditText(this);
        countIn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        countIn.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(2)});
        countIn.setText(String.valueOf(prefs.fertCount()));
        countIn.setSelectAllOnFocus(true);
        countIn.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        countIn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        countIn.setTextColor(label);
        countRow.addView(countIn, new LinearLayout.LayoutParams(dp(56), LinearLayout.LayoutParams.WRAP_CONTENT));
        countRow.addView(text("건", 15, secondary));
        g.addView(countRow);
        new Sheet(this)
                .setTitle("해외농업 키워드")
                .setMessage("영어나 우리말로 넣으면 고른 나라의 말로 옮겨 그 나라 뉴스에서 찾고, 우리말로 옮겨 나라 이름부터 읽습니다. "
                        + "그 나라 언론사를 듣고 있으면 그 언론사에서 키워드 기사를 먼저 고르고, 없으면 나라마다 키워드마다 한 건씩 찾습니다. 쉼표로 여러 개 넣을 수 있습니다.")
                .setView(box)
                .setPositiveButton("저장", (d, w) -> {
                    List<String> out = new ArrayList<>();
                    for (String k : words.getText().toString().split("[,，]")) if (!k.trim().isEmpty() && !out.contains(k.trim())) out.add(k.trim());
                    prefs.setAbroadKeywords(out);
                    prefs.setAbroadCountries(picked);
                    prefs.setFertCount(Rules.clampCount(countIn.getText().toString(), prefs.fertCount()));
                    // 해외 농업·비료 시장 뉴스의 나라별 검색도 고른 나라에 맞춘다
                    Set<String> before = prefs.sources() == null ? b.defaults() : prefs.sources();
                    Set<String> ids = new HashSet<>(before);
                    for (Brief.Source src : b.sourcesOf(Extras.FERT_WORLD)) {
                        if (src.country.isEmpty()) continue;
                        if (picked.contains(src.country)) ids.add(src.id);
                        else ids.remove(src.id);
                    }
                    if (!ids.equals(before)) prefs.setSources(ids);
                    refresh();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    /** 나라 고르기: 대륙별 묶음, 누르면 ✓ */
    private void pickCountries(List<String> picked, Runnable changed) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        for (java.util.Map.Entry<String, List<Countries.Country>> e : Countries.byContinent().entrySet()) {
            LinearLayout g = group(box, e.getKey());
            List<Countries.Country> list = e.getValue();
            for (int i = 0; i < list.size(); i++) {
                Countries.Country c = list.get(i);
                TextView[] mark = new TextView[1];
                mark[0] = lessonRow(g, c.ko, picked.contains(c.ko) ? "✓" : "", label, i < list.size() - 1, () -> {
                    if (picked.remove(c.ko)) mark[0].setText("");
                    else { picked.add(c.ko); mark[0].setText("✓"); }
                    changed.run();
                });
                mark[0].setTextColor(tint);
                mark[0].setTypeface(Typeface.DEFAULT_BOLD);
            }
        }
        new Sheet(this)
                .setTitle("나라 고르기")
                .setMessage("국내총생산(GDP) 상위 100개국입니다. 많이 고를수록 읽는 기사가 늘어납니다.")
                .setView(box)
                .setPositiveButton("확인", null)
                .show();
    }

    /** 농업 키워드: 쉼표로 여러 개 */
    private void showKeywords() {
        android.widget.EditText words = new android.widget.EditText(this);
        words.setText(String.join(", ", prefs.keywords()));
        words.setHint("예: 비료, 미생물, 퇴비");
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        box.setBackground(rounded(card, dp(12)));
        box.addView(words, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new Sheet(this)
                .setTitle("국내농업 키워드")
                .setMessage("국내 농업 신문에서 키워드가 든 기사를 먼저 골라 읽습니다. 그래도 키워드 기사가 없으면 그 키워드의 오늘 기사를 한 건씩 더 찾아 읽습니다. 쉼표로 여러 개 넣을 수 있습니다.")
                .setView(box)
                .setPositiveButton("저장", (d, w) -> {
                    List<String> out = new ArrayList<>();
                    for (String k : words.getText().toString().split("[,，]")) if (!k.trim().isEmpty() && !out.contains(k.trim())) out.add(k.trim());
                    prefs.setKeywords(out);
                    refresh();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    /** 미리 듣기용 음성 엔진을 한 번만 띄우고, 준비되면 next를 실행한다 */
    private void withPreview(Runnable next) {
        if (previewReady) { next.run(); return; }
        afterPreview = next;
        if (preview != null) return; // 준비 중
        preview = new TextToSpeech(this, st -> runOnUiThread(() -> {
            if (st != TextToSpeech.SUCCESS) {
                preview = null;
                new Sheet(this).setMessage("음성 엔진을 시작하지 못했습니다.").setPositiveButton("확인", null).show();
                return;
            }
            preview.setLanguage(Locale.KOREAN);
            previewReady = true;
            if (afterPreview != null) afterPreview.run();
            afterPreview = null;
        }));
    }

    private void say(Voice v, int rate) {
        if (v != null) preview.setVoice(v);
        preview.setSpeechRate(rate / 100f);
        preview.speak(Voices.SAMPLE, TextToSpeech.QUEUE_FLUSH, null, "preview");
    }

    private void openTtsSettings() {
        try {
            startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    /** 폰에 든 한국어 음성 목록: 누르면 미리 들려주고, 저장하면 차에서 그 음성으로 읽는다 */
    private void pickVoice() {
        List<Voice> voices = Voices.korean(preview);
        if (voices.isEmpty()) {
            new Sheet(this)
                    .setMessage("고를 수 있는 한국어 음성이 없습니다. 설정의 '텍스트 음성 변환'에서 Google 음성 서비스와 한국어 음성 데이터를 받아 주세요.")
                    .setPositiveButton("설정 열기", (d, w) -> openTtsSettings())
                    .setNegativeButton("닫기", null).show();
            return;
        }
        String[] labels = new String[voices.size() + 1];
        labels[0] = "자동 (서버 녹음 음성, 다 녹음되지 않은 날은 폰 음성)";
        int[] choice = {0};
        for (int i = 0; i < voices.size(); i++) {
            labels[i + 1] = Voices.label(voices.get(i), i);
            if (voices.get(i).getName().equals(prefs.voice())) choice[0] = i + 1;
        }
        new Sheet(this)
                .setTitle("목소리를 고르세요 (누르면 들려 드립니다)")
                .setSingleChoiceItems(labels, choice[0], (d, i) -> {
                    choice[0] = i;
                    say(i == 0 ? Voices.best(voices) : voices.get(i - 1), prefs.rate());
                })
                .setPositiveButton("저장", (d, w) -> {
                    preview.stop();
                    prefs.setVoice(choice[0] == 0 ? "" : voices.get(choice[0] - 1).getName());
                    refresh();
                })
                .setNeutralButton("음성 더 받기", (d, w) -> { preview.stop(); openTtsSettings(); })
                .setNegativeButton("취소", (d, w) -> preview.stop())
                .show();
    }

    private void pickRate() {
        int[] choice = {1};
        for (int i = 0; i < Rules.RATES.length; i++) if (Rules.RATES[i] == prefs.rate()) choice[0] = i;
        List<Voice> voices = Voices.korean(preview);
        Voice current = null;
        for (Voice v : voices) if (v.getName().equals(prefs.voice())) current = v;
        if (current == null) current = Voices.best(voices);
        final Voice voice = current;
        new Sheet(this)
                .setTitle("말 빠르기 (누르면 들려 드립니다)")
                .setSingleChoiceItems(Rules.RATE_LABELS, choice[0], (d, i) -> {
                    choice[0] = i;
                    // F1을 쓰면 F1으로 들려준다 (예전엔 폰 음성으로만 들려줘서 F1 빠르기는 안 바뀌는 것처럼 들렸다, 2026-10-17)
                    if (prefs.f1On() && F1Voice.ready(this)) previewF1(Rules.RATES[i]);
                    else say(voice, Rules.RATES[i]);
                })
                .setPositiveButton("저장", (d, w) -> { preview.stop(); prefs.setRate(Rules.RATES[choice[0]]); refresh(); })
                .setNegativeButton("취소", (d, w) -> preview.stop())
                .show();
    }

    /** F1 음성 행의 값: 받는 중 · 켬 · 끔 */
    private String f1Label() {
        if (F1Voice.progress >= 0) return "받는 중 " + F1Voice.progress + "%";
        if (!F1Voice.ready(this)) return F1Voice.error.isEmpty() ? "끔" : "받기 실패";
        if (!prefs.f1On()) return "끔 (받아 둠)";
        float x = prefs.f1Speed();
        return x > 0 ? String.format(Locale.KOREA, "켬 · %.1f배 빠름", x) : "켬";
    }

    private void pickF1() {
        if (F1Voice.progress >= 0) {
            new Sheet(this).setMessage("F1 목소리를 받는 중입니다 (" + F1Voice.progress + "%). 다 받으면 저절로 켜집니다.").setPositiveButton("확인", null).show();
            return;
        }
        if (!F1Voice.ready(this)) {
            String why = F1Voice.error.isEmpty() ? "" : "\n\n지난번에 받지 못했습니다: " + F1Voice.error;
            new Sheet(this)
                    .setTitle("F1 음성 받기")
                    .setMessage("자연스러운 F1 목소리를 폰에 받습니다. 약 " + F1Voice.TOTAL_MB + "MB라 와이파이에서 받으세요. 받은 뒤에는 인터넷 없이도 F1으로 읽고, 서버 녹음은 받지 않습니다." + why)
                    .setPositiveButton("받기", (d, w) -> downloadF1())
                    .setNegativeButton("취소", null)
                    .show();
            return;
        }
        new Sheet(this)
                .setTitle("F1 음성")
                .setMessage("켜면 뉴스를 F1 목소리로 읽습니다. 만들기가 늦거나 안 되면 그 줄만 폰 음성으로 읽습니다." + (prefs.f1Speed() > 0 ? String.format(Locale.KOREA, "\n\n이 폰 속도: 실시간의 %.1f배 (1배보다 커야 끊기지 않습니다)", prefs.f1Speed()) : ""))
                .setPositiveButton(prefs.f1On() ? "끄기" : "켜기", (d, w) -> { prefs.setF1On(!prefs.f1On()); refresh(); })
                .setNeutralButton("미리 듣기", (d, w) -> previewF1())
                .setNegativeButton("모델 지우기", (d, w) -> { prefs.setF1On(false); F1Voice.delete(this); refresh(); })
                .show();
    }

    private void downloadF1() {
        new Thread(() -> {
            boolean ok = F1Voice.download(this);
            runOnUiThread(() -> {
                if (ok) { prefs.setF1On(true); previewF1(); }
                refresh();
            });
        }).start();
        tickF1();
    }

    /** 받는 동안 1초마다 진행률을 고친다 */
    private void tickF1() {
        refresh();
        if (F1Voice.progress >= 0) f1Val.postDelayed(this::tickF1, 1000);
    }

    /** F1 미리 듣기는 한 번에 하나씩 (말 빠르기를 연달아 눌러도 차례로), 앞의 소리는 멈춘다 */
    private final java.util.concurrent.ExecutorService f1Preview = java.util.concurrent.Executors.newSingleThreadExecutor();
    private android.media.MediaPlayer f1Player;

    private void previewF1() { previewF1(prefs.rate()); }

    /** 견본 한 문장을 F1으로 만들어 들려주고 이 폰의 속도를 잰다. rate: 말 빠르기 (보통 100) */
    private void previewF1(int rate) {
        f1Val.setText("준비 중…");
        f1Preview.execute(() -> {
            String msg;
            try {
                F1Engine e = F1Voice.engine(this);
                if (e == null) throw new IllegalStateException(F1Voice.error);
                long t = System.currentTimeMillis();
                // 앱이 읽을 때와 같이: 늘 같은 빠르기로 만들고 말 빠르기는 재생 빠르기로 (2026-11-27)
                float[] pcm = F1Text.tidyAudio(F1Voice.synth(this, e, F1Text.said(Voices.SAMPLE), "ko", F1Voice.speed(100)), e.sampleRate, F1Engine.LEAD_SEC);
                float x = pcm.length / (float) e.sampleRate / Math.max(0.001f, (System.currentTimeMillis() - t) / 1000f);
                prefs.setF1Speed(x);
                java.io.File f = new java.io.File(getCacheDir(), "f1-preview.wav");
                F1Engine.writeWav(pcm, e.sampleRate, f);
                synchronized (this) {
                    if (f1Player != null) { try { f1Player.release(); } catch (Exception ignored) { } }
                    f1Player = new android.media.MediaPlayer();
                    f1Player.setDataSource(f.getPath());
                    f1Player.prepare();
                    if (rate != 100) f1Player.setPlaybackParams(f1Player.getPlaybackParams().setSpeed(rate / 100f));
                    f1Player.start();
                }
                msg = null;
            } catch (Throwable ex) {
                msg = "F1 음성을 만들지 못했습니다: " + ex.getMessage();
            }
            String m = msg;
            runOnUiThread(() -> {
                refresh();
                if (m != null) new Sheet(this).setMessage(m).setPositiveButton("확인", null).show();
            });
        });
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
