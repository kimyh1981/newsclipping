package io.github.kimyh1981.newsclipping;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class KakaoTest {
    private static final String[] ROOM = {"com.kakao.talk.activity.RecentExcludeIntentFilterActivity", "카카오톡"};
    private static final String[] ME = {"com.kakao.talk.activity.SomeActivity", "나와의 채팅"};

    // 카카오톡 공유는 '나에게'가 아니라 친구·채팅방을 고르는 화면으로 (2026-12-30)
    @Test public void opensRoomPickerNotSelfChat() {
        assertEquals(ROOM[0], Kakao.roomPicker(Arrays.asList(ME, ROOM)));
        assertEquals("com.kakao.talk.New", Kakao.roomPicker(Arrays.asList(ME, new String[] {"com.kakao.talk.New", "카카오톡"}))); // 화면 이름이 바뀌어도
        assertNull(Kakao.roomPicker(Collections.singletonList(ME))); // '나에게'뿐이면 보통 공유 창
        assertNull(Kakao.roomPicker(Collections.<String[]>emptyList()));
    }
}
