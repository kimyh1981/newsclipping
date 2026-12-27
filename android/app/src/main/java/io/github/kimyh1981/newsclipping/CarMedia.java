package io.github.kimyh1981.newsclipping;

import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;

/**
 * 차 화면·핸들 버튼과 이어지는 미디어 세션 (앱 전체에서 하나).
 * 안드로이드 오토는 '오토용 미디어 앱'(NewsBrowserService)의 세션에만 핸들의 다음·이전·재생 버튼을 보낸다 (2026-10-20 퇴근길: 핸들 버튼이 안 먹음).
 * 읽는 동안에는 NewsService가 이 세션에 자기 처리기를 붙이고, 끝나면 '재생을 누르면 읽기 시작'으로 돌려놓는다.
 */
final class CarMedia {
    private static MediaSession session;

    private CarMedia() { }

    static synchronized MediaSession session(Context c) {
        if (session == null) {
            session = new MediaSession(c.getApplicationContext(), "newsclipping");
            idle(c);
        }
        return session;
    }

    /**
     * 읽지 않을 때 온 '재생' 신호. 안드로이드 오토는 차에 붙을 때마다 마지막에 쓴 미디어 앱에 이 신호를 저절로 보낸다(미디어 자동 재개).
     * 이것을 직접 누른 것으로 쳐서 주말·휴일에도, 하루에 몇 번이고 읽기 시작했다 (주인 2026-12-27, 벤츠·캐스퍼 둘 다).
     * 저절로 온 것인지 누른 것인지 알 수 없어 차 블루투스 연결과 같은 규칙(자동 재생 켬·평일·시간대·판마다 하루 한 번)을 따른다.
     * 그 밖의 때에 듣고 싶으면 오토 목록의 '오늘의 뉴스'를 누른다 (onPlayFromMediaId: 늘 읽는다)
     */
    static void playSignal(Context app) {
        Prefs prefs = new Prefs(app);
        boolean ok = CarReceiver.autoNow(prefs);
        prefs.noteAudio(ok ? "차·오토 재생 신호: 자동 재생 조건 → 읽음" : "차·오토 재생 신호: 자동 재생 조건 아님 → 읽지 않음");
        if (ok) NewsService.start(app, false);
    }

    /** 읽지 않을 때: 오토 목록에서 '오늘의 뉴스'를 누르면 읽기 시작, 저절로 오는 '재생' 신호는 자동 재생 규칙대로. 버튼을 가로채지 않게 비활성 */
    static synchronized void idle(Context c) {
        if (session == null) return;
        Context app = c.getApplicationContext();
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { playSignal(app); }
            @Override public void onPlayFromMediaId(String id, Bundle extras) { NewsService.start(app, true); }
            @Override public void onPlayFromSearch(String query, Bundle extras) { NewsService.start(app, true); }
            @Override public boolean onMediaButtonEvent(Intent i) { return false; } // 차가 연결될 때 저절로 보내는 '재생'으로 시작하지 않는다
        });
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID | PlaybackState.ACTION_PLAY_FROM_SEARCH)
                .setState(PlaybackState.STATE_STOPPED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 0f).build());
        // 차 화면에 마지막 기사 제목이 남지 않게
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "오늘의 뉴스").build());
        session.setActive(false);
    }
}
