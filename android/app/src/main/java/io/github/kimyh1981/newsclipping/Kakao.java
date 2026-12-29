package io.github.kimyh1981.newsclipping;

import android.app.Activity;
import android.content.Intent;

/** 카카오톡으로 글 보내기: 카카오톡이 대화 상대 고르는 화면을 바로 띄운다. 카카오톡이 없으면 보통 공유 창. 보내는 것은 늘 사람이 누른다 */
final class Kakao {
    private Kakao() { }

    static void send(Activity a, String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        try {
            a.startActivity(new Intent(send).setPackage("com.kakao.talk"));
        } catch (android.content.ActivityNotFoundException e) {
            a.startActivity(Intent.createChooser(send, "공유"));
        }
    }

    /** 비료시장 주간 브리핑 (주인 요청 2026-12-30): 회사 이야기 꼭지는 사내용이라, 뺄지 넣을지 보낼 때마다 고른다 */
    static void report(Activity a, Brief.Report r) {
        new Sheet(a).setTitle("주간 브리핑 카톡 공유")
                .setItems(new String[] {"시장 소식만 보내기", "전체 보내기 (사내용: 바이오플랜 의미 포함)"}, (d, which) -> send(a, r.shareText(which == 1)))
                .setNegativeButton("취소", null)
                .show();
    }
}
