package io.github.kimyh1981.newsclipping;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

/**
 * 업데이트하러 보안 설정에 간 동안 '자동 차단'이 꺼지는지 지켜보다, 꺼지면 앱을 다시 앞으로 부른다 (그러면 MainActivity가 이어서 받아 설치한다).
 * 주인 2027-01-02 "해제되어 있는게 확인되면 바로 다운로드로 이어져서 설치로".
 * 서비스인 까닭: 화면이 뒤로 가면 안드로이드가 앱을 얼려(10초쯤) 지켜볼 수 없다. 1분쯤 뒤에는 이것도 멈추는데, 그러면 예전처럼 직접 돌아오면 이어진다
 */
public final class UpdateWait extends Service {
    private static final long EVERY = 700, LIMIT = 180_000;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long until;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        until = System.currentTimeMillis() + LIMIT;
        main.removeCallbacksAndMessages(null);
        main.postDelayed(this::look, EVERY);
        return START_NOT_STICKY;
    }

    private void look() {
        int now = Updater.autoBlocker(this);
        if (now == Updater.GUARD_ON && System.currentTimeMillis() < until) { main.postDelayed(this::look, EVERY); return; }
        boolean can = Settings.canDrawOverlays(this); // 화면 밖에서 앱을 부르려면 '다른 앱 위에 표시'가 필요하다
        EventLog.note(this, "업데이트: 자동 차단 " + Updater.guardName(now) + (now != Updater.GUARD_OFF ? "" : can ? " → 앱으로 돌아옴" : " (다른 앱 위에 표시가 꺼져 있어 저절로 돌아오지 못함)"));
        if (now == Updater.GUARD_OFF && can) main.postDelayed(() -> { // 폰이 설정을 적용할 틈
            try {
                startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (RuntimeException e) {
                Log.w("newsclipping", "앱으로 돌아오지 못함: " + e);
            }
            stopSelf();
        }, 500);
        else stopSelf();
    }

    @Override public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
