package io.github.kimyh1981.newsclipping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class KakaoTest {
    private static final String[] ROOM = {"com.kakao.talk.activity.RecentExcludeIntentFilterActivity", "카카오톡"};
    private static final String[] ME = {"com.kakao.talk.activity.SomeActivity", "나와의 채팅"};

    // 카카오톡 공유는 방 고르는 화면이 아니라 바로 '나에게' (2026-12-31)
    @Test public void opensSelfChatNotRoomPicker() {
        assertEquals(ME[0], Kakao.toMe(Arrays.asList(ROOM, ME)));
        assertEquals("com.kakao.talk.Me", Kakao.toMe(Arrays.asList(ROOM, new String[] {"com.kakao.talk.Me", "나에게 보내기"})));
        assertNull(Kakao.toMe(Collections.singletonList(ROOM))); // '나에게' 화면이 없으면 예전 방식으로
        assertNull(Kakao.toMe(Collections.<String[]>emptyList()));
    }
}
