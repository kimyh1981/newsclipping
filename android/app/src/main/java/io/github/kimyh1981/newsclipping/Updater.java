package io.github.kimyh1981.newsclipping;

import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.provider.Settings;
import android.util.Log;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 앱 안에서 업데이트: 깃허브 최신 릴리스(빌드 번호 rNN)가 지금 앱보다 새것이면 알려 주고, 누르면 받아서 설치 화면을 띄운다.
 * 같은 키로 서명한 APK라 기존 앱 위에 그대로 설치된다. 처음 한 번은 '이 출처의 앱 설치 허용'이 필요하다.
 */
final class Updater {
    private Updater() {}

    private static final String TAG = "newsclipping";
    static final String LATEST = "https://api.github.com/repos/kimyh1981/newsclipping/releases/latest";
    private static final int NOTIFY_ID = 7;

    /** 최신 릴리스: 보이는 버전(1.37), 빌드 번호(앱 versionCode와 같은 수), APK 주소 */
    static final class Release {
        final String name;
        final int code;
        final String apk;
        Release(String name, int code, String apk) { this.name = name; this.code = code; this.apk = apk; }
    }

    /** 릴리스 태그 'v1.37-r70' → 70, 예전 태그 'v1.0.62' → 62. 모르는 모양이면 -1 */
    static int buildOf(String tag) {
        if (tag == null) return -1;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("-r(\\d+)$").matcher(tag);
        if (m.find()) return Integer.parseInt(m.group(1));
        m = java.util.regex.Pattern.compile("^v1\\.0\\.(\\d+)$").matcher(tag);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** 'v1.37-r70' → '1.37' */
    static String nameOf(String tag) {
        String t = tag == null ? "" : tag.replaceFirst("^v", "");
        int r = t.indexOf("-r");
        return r > 0 ? t.substring(0, r) : t;
    }

    /** apkName: 이 앱의 APK 이름 (정식 newsclipping.apk, 라이트 newsclipping-lite.apk).
     *  라이트 APK의 표시 이름(label)에는 라이트 버전('v1.56')이 붙어 있어 그것을 보이는 버전으로 쓴다 */
    static Release parse(String json, String apkName) throws Exception {
        JSONObject o = new JSONObject(json);
        String tag = o.optString("tag_name");
        String apk = "", name = nameOf(tag);
        JSONArray assets = o.optJSONArray("assets");
        if (assets != null) for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            if (!a.optString("name").equals(apkName)) continue;
            apk = a.optString("browser_download_url");
            String label = a.isNull("label") ? "" : a.optString("label", "").replaceFirst("^v", "");
            if (label.matches("\\d+\\.\\d+")) name = label; // 버전 모양일 때만 (표시 이름이 없으면 null)
        }
        return new Release(name, buildOf(tag), apk);
    }

    /** 깔린 앱(빌드 번호 code, 보이는 버전 name)보다 새 릴리스인가.
     *  라이트판은 보이는 버전도 달라야 한다: 제품 공부·농업영어만 바뀐 릴리스는 라이트 버전이 그대로라 건너뛴다 */
    static boolean isNewer(Release r, int code, String name, boolean lite) {
        if (r.apk.isEmpty() || r.code <= code) return false;
        return !lite || !r.name.equals(name);
    }

    /** 지금 앱보다 새 릴리스가 있으면 그것, 없거나 못 알아보면 null (네트워크를 쓰므로 화면 스레드 밖에서) */
    static Release newer() {
        try {
            Release r = parse(NewsService.fetch(LATEST), BuildConfig.APK_NAME);
            return isNewer(r, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, !BuildConfig.LESSONS) ? r : null;
        } catch (Exception e) {
            Log.w(TAG, "업데이트 확인 실패: " + e);
            return null;
        }
    }

    /** 새 버전이 있으면 알림을 한 번 띄운다 (버전마다 한 번). 누르면 앱 설정 화면이 열리고 거기서 업데이트한다 */
    static void notifyIfNew(Context c) {
        Release r = newer();
        if (r == null) return;
        Prefs prefs = new Prefs(c);
        if (prefs.updateNotified() == r.code) return;
        prefs.setUpdateNotified(r.code);
        NewsService.ensureChannel(c);
        PendingIntent open = PendingIntent.getActivity(c, 9, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, NewsService.CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(c.getApplicationInfo().loadLabel(c.getPackageManager()) + " 새 버전 " + r.name)
                .setContentText("눌러서 앱을 열고 '업데이트'를 누르면 설치됩니다.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build();
        c.getSystemService(NotificationManager.class).notify(NOTIFY_ID, n);
    }

    /** 이 앱이 APK를 설치해도 되는지 ('출처를 알 수 없는 앱' 허용) */
    static boolean canInstall(Context c) {
        return c.getPackageManager().canRequestPackageInstalls();
    }

    /** 갤럭시 '자동 차단' 상태. 공개된 방법이 없어 폰이 적어 둔 값을 읽는다: 없거나 못 읽으면 모름(예전처럼 보안 설정부터) */
    static final int GUARD_UNKNOWN = -1, GUARD_OFF = 0, GUARD_ON = 1;
    private static final String GUARD_KEY = "rampart_main_switch_enabled";

    static int autoBlocker(Context c) {
        String secure = null, global = null;
        try { secure = Settings.Secure.getString(c.getContentResolver(), GUARD_KEY); } catch (RuntimeException ignored) { } // 폰에 따라 읽기를 막는다
        try { global = Settings.Global.getString(c.getContentResolver(), GUARD_KEY); } catch (RuntimeException ignored) { }
        return guardOf(secure, global);
    }

    /** 두 곳 중 하나라도 켜짐이면 켜짐, 꺼짐만 있으면 꺼짐, 그 밖에는 모름 */
    static int guardOf(String secure, String global) {
        if ("1".equals(secure) || "1".equals(global)) return GUARD_ON;
        boolean odd = secure != null && !secure.equals("0") || global != null && !global.equals("0");
        return !odd && (secure != null || global != null) ? GUARD_OFF : GUARD_UNKNOWN;
    }

    static String guardName(int guard) { return guard == GUARD_ON ? "켜짐" : guard == GUARD_OFF ? "꺼짐" : "모름"; }

    /** '이 출처 허용' 설정 화면 */
    static void openAllowSettings(Activity a) {
        a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
    }

    /** 설치가 막혔을 때 사람에게 보여 줄 안내 종류 */
    static final int HELP_NONE = 0, HELP_SECURITY = 1, HELP_REINSTALL = 2, HELP_OTHER = 3;

    /** 설치 결과(PackageInstaller.STATUS_…) → 안내 종류 */
    static int helpFor(int status) {
        switch (status) {
            case PackageInstaller.STATUS_SUCCESS:
            case PackageInstaller.STATUS_PENDING_USER_ACTION:
                return HELP_NONE;
            case PackageInstaller.STATUS_FAILURE_BLOCKED:
            case PackageInstaller.STATUS_FAILURE_ABORTED: // Play 프로텍트·자동 차단 화면에서 멈춘 경우도 여기로 온다
                return HELP_SECURITY;
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                return HELP_REINSTALL;
            default:
                return HELP_OTHER;
        }
    }

    interface Progress { void at(int percent); }

    /** 받아 둔 APK (캐시 폴더). 다 받은 것만 이 이름이 된다 */
    static java.io.File saved(java.io.File dir, int code) { return new java.io.File(dir, "update-" + code + ".apk"); }

    /** 받아 둔 APK를 지운다: keep번 빌드만 남긴다 (0 = 모두) */
    static void clean(java.io.File dir, int keep) {
        java.io.File[] all = dir.listFiles((d, n) -> n.startsWith("update-"));
        if (all != null) for (java.io.File f : all) if (!f.getName().equals("update-" + keep + ".apk")) f.delete();
    }

    /**
     * APK를 받아 두고 설치 세션에 넣어 확정한다. 이어서 시스템 설치 확인 화면이 뜬다 (InstallResult가 띄움). 화면 스레드 밖에서.
     * 받은 파일은 남겨 둔다: 보안 설정에 막혀 다시 설치할 때 또 받지 않게 (주인 2026-12-30)
     */
    static void install(Context c, Release r, Progress progress) throws Exception {
        java.io.File apk = saved(c.getCacheDir(), r.code);
        clean(c.getCacheDir(), r.code);
        if (!apk.exists()) download(r, apk, progress);
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        int id = pi.createSession(params);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new java.io.FileInputStream(apk); OutputStream out = s.openWrite("app.apk", 0, apk.length())) {
                byte[] buf = new byte[64 * 1024];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                s.fsync(out);
            }
            Intent done = new Intent(c, InstallResult.class);
            PendingIntent pending = PendingIntent.getBroadcast(c, id, done, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            s.commit(pending.getIntentSender());
        } catch (Exception e) {
            pi.abandonSession(id);
            throw e;
        }
    }

    private static void download(Release r, java.io.File apk, Progress progress) throws Exception {
        java.io.File part = new java.io.File(apk.getPath() + ".part");
        HttpURLConnection conn = (HttpURLConnection) new URL(r.apk).openConnection();
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        try {
            int total = conn.getContentLength();
            long got = 0;
            try (InputStream in = conn.getInputStream(); OutputStream out = new java.io.FileOutputStream(part)) {
                byte[] buf = new byte[64 * 1024];
                int last = -1;
                for (int n; (n = in.read(buf)) > 0; ) {
                    out.write(buf, 0, n);
                    got += n;
                    int pct = total > 0 ? (int) (got * 100 / total) : -1;
                    if (pct != last) { last = pct; progress.at(pct); }
                }
            }
            if (total > 0 && got != total) throw new java.io.IOException("덜 받음 " + got + "/" + total);
            if (!part.renameTo(apk)) throw new java.io.IOException("파일을 저장하지 못함");
        } finally {
            conn.disconnect();
            part.delete(); // 다 받았으면 이름이 바뀌어 없다
        }
    }

    /** 설치 세션의 결과. 사용자 확인이 필요하면 시스템 설치 화면을 띄운다 */
    public static final class InstallResult extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (status != PackageInstaller.STATUS_SUCCESS) {
                String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                Log.w(TAG, "업데이트 설치 실패 " + status + ": " + msg);
                // 앱 화면으로 돌아오면 방법을 팝업으로 알려 준다 (뒤에서 화면을 바로 띄우는 것은 막힐 수 있어 저장해 둔다)
                Prefs prefs = new Prefs(c);
                prefs.setInstallError(status, msg == null ? "" : msg);
                EventLog.note(c, "업데이트 설치 안 됨 " + status + " · 자동 차단 " + guardName(autoBlocker(c)));
                // 꺼졌다고 읽었는데 막혔다: 이 버전에서는 그 값을 믿지 않고 보안 설정부터 간다
                if (status == PackageInstaller.STATUS_FAILURE_BLOCKED && autoBlocker(c) == GUARD_OFF) prefs.setGuardWrongAt(BuildConfig.VERSION_CODE);
                if (helpFor(status) != HELP_SECURITY) clean(c.getCacheDir(), 0); // 보안 설정에 막힌 것만 받아 둔 파일로 다시 설치한다. 다른 까닭이면 새로 받는다
                try {
                    c.startActivity(new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
                } catch (Exception ignored) { }
            }
        }
    }
}
