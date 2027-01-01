package io.github.kimyh1981.newsclipping;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import java.util.ArrayList;
import java.util.List;

/** 카카오톡으로 글 보내기: 카카오톡의 '나에게' 보내는 화면을 바로 띄운다. 카카오톡이 없으면 보통 공유 창. 보내는 것은 늘 사람이 누른다 */
final class Kakao {
    private Kakao() { }

    private static final String PKG = "com.kakao.talk";

    static void send(Activity a, String text) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        List<String[]> found = new ArrayList<>();
        for (ResolveInfo r : a.getPackageManager().queryIntentActivities(new Intent(send).setPackage(PKG), 0))
            found.add(new String[] {r.activityInfo.name, String.valueOf(r.loadLabel(a.getPackageManager()))});
        String me = toMe(found);
        StringBuilder note = new StringBuilder("카톡 공유 화면:");
        for (String[] f : found) note.append(f[0].equals(me) ? " *" : " ").append(f[1]).append('(').append(f[0].substring(f[0].lastIndexOf('.') + 1)).append(')');
        new Prefs(a).noteAudio(note.toString()); // 카카오톡이 화면 이름을 바꾸면 기록으로 안다
        try {
            if (me != null) { a.startActivity(new Intent(send).setClassName(PKG, me)); return; }
        } catch (android.content.ActivityNotFoundException | SecurityException ignored) { }
        try {
            a.startActivity(new Intent(send).setPackage(PKG)); // v1.109까지의 방식: 폰이 기억한 카카오톡 화면으로
            return;
        } catch (android.content.ActivityNotFoundException | SecurityException ignored) { }
        a.startActivity(Intent.createChooser(send, "공유"));
    }

    /**
     * 카카오톡에서 글을 받는 화면 가운데 '나에게' 보내는 화면. {화면 이름, 보이는 이름} 목록에서 고르고, 없으면 null.
     * v1.110에서 방 고르는 화면으로 바꿨다가, 바로 나에게 가는 쪽으로 되돌렸다 (주인 2026-12-31)
     */
    static String toMe(List<String[]> found) {
        for (String[] f : found) if (f[1].contains("나에게") || f[1].contains("나와의")) return f[0];
        return null;
    }

    /** 비료시장 주간 브리핑 (주인 요청 2026-12-30): 회사 이야기 꼭지는 사내용이라, 뺄지 넣을지 보낼 때마다 고른다 */
    static void report(Activity a, Brief.Report r) {
        if (r.daily) { send(a, r.shareText(false)); return; } // 농업 브리핑에는 회사 이야기가 없다
        new Sheet(a).setTitle("주간 브리핑 카톡 공유")
                .setItems(new String[] {"시장 소식만 보내기", "전체 보내기 (사내용: 바이오플랜 의미 포함)"}, (d, which) -> send(a, r.shareText(which == 1)))
                .setNegativeButton("취소", null)
                .show();
    }
}
