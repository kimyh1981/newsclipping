package io.github.kimyh1981.newsclipping;

import java.io.File;

/**
 * 앱의 F1 엔진(F1Engine·F1Text·Pron)을 PC용 ONNX Runtime으로 그대로 돌려 소리를 만든다 (단위 테스트가 아니라 android.yml의 f1-live가 돌린다).
 * java F1Live <모델 폴더> <저장할 wav> <글>...
 */
public final class F1Live {
    public static void main(String[] args) throws Exception {
        long t0 = System.currentTimeMillis();
        Foreign.load(new java.io.FileInputStream("android/app/src/main/assets/" + Foreign.ASSET));
        try (F1Engine e = new F1Engine(new File(args[0]))) {
            System.out.println("엔진 준비 " + (System.currentTimeMillis() - t0) + "ms");
            StringBuilder all = new StringBuilder();
            for (int i = 2; i < args.length; i++) all.append(i > 2 ? " " : "").append(args[i]);
            String said = F1Text.said(all.toString()); // 앱과 같이: 남은 영문은 한글 소리로
            System.out.println("읽을 글: " + said);
            long t = System.currentTimeMillis();
            float[] pcm = e.synth(said, "ko", 1.05f);
            double sec = pcm.length / (double) e.sampleRate, took = (System.currentTimeMillis() - t) / 1000.0;
            double rms = 0;
            for (float x : pcm) rms += x * x;
            rms = Math.sqrt(rms / Math.max(1, pcm.length));
            System.out.printf("소리 %.1f초 · 만든 시간 %.1f초 · 실시간의 %.1f배 · 크기(RMS) %.3f%n", sec, took, sec / took, rms);
            F1Engine.writeWav(pcm, e.sampleRate, new File(args[1]));
            if (sec < 2 || rms < 0.01) throw new IllegalStateException("소리가 너무 짧거나 작다");
            // 앱은 늘 보통 빠르기(1.05)로 만들고 말 빠르기는 재생 빠르기로 준다 (2026-11-27). 덩이마다 쉼을 뺀 말 빠르기가 고른지 본다 (2027-01-02)
            double sps = F1Text.syllables(said) / sec;
            float talk = F1Text.talkRate(pcm, e.sampleRate, F1Text.syllables(said));
            System.out.printf("빠르기: 쉼 포함 초당 %.1f음절 · 쉼 빼고 %.1f음절 (고르는 기준 %.1f)%n", sps, talk, F1Text.TALK_SPS);
            if (talk > F1Text.TALK_SPS * 1.15) throw new IllegalStateException("말이 너무 빠르다");
            if (sps < 3.0) throw new IllegalStateException("너무 느리다 (상한 계산이 영문 글자 수를 세는 것 같은)");
        }
    }
}
