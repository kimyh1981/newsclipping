package io.github.kimyh1981.newsclipping;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * 표에 없는 외국 이름 읽기 (주인 2026-12-31 "나라별 표와 표에 없는 이름을 읽는 규칙을 함께", 2027-01-02).
 * tools/f1bench/foreign.js와 같은 규칙: tests/fixtures/hangulize.json으로 맞춘다. 소리표(assets/foreign.bin)는 tools/foreign-table.js가 만든다.
 * 차례: 베트남 이름(성 + 음절) → 중국 이름(성 + 병음) → 영어 발음사전 → 두 낱말이 붙은 말·복수 → 병음 → 소리 나는 대로(인도·아랍·인도네시아 등)
 */
final class Foreign {
    private Foreign() {}

    static final String ASSET = "foreign.bin";
    /** '낱말\t소리' 줄들 (바이트 차례). 13만 줄을 표로 풀면 메모리를 많이 써서 바이트 그대로 두고 이분 찾기를 한다 */
    private static volatile byte[] table = new byte[0];

    static boolean loaded() { return table.length > 0; }

    /** 소리표를 읽어 둔다 (F1Voice가 엔진을 띄울 때 한 번). 못 읽으면 철자 규칙만 쓴다 */
    static void load(InputStream gz) throws IOException {
        try (InputStream in = new GZIPInputStream(gz)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream(3_200_000);
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0;) b.write(buf, 0, n);
            table = b.toByteArray();
        }
    }

    static String get(String key) {
        byte[] t = table, k = (key + "\t").getBytes(StandardCharsets.UTF_8);
        int lo = 0, hi = t.length; // 줄 첫머리만 가리킨다
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            while (mid > lo && t[mid - 1] != '\n') mid--;
            int c = 0;
            for (int i = 0; i < k.length && c == 0; i++) c = (mid + i < t.length ? t[mid + i] & 255 : -1) - (k[i] & 255);
            int end = mid;
            while (end < t.length && t[end] != '\n') end++;
            if (c == 0) return new String(t, mid + k.length, end - mid - k.length, StandardCharsets.UTF_8);
            if (c < 0) lo = end + 1; else hi = mid;
        }
        return null;
    }

    private static Set<String> set(String words) { return new HashSet<>(Arrays.asList(words.split(" "))); }
    private static final Set<String> VI_SUR = set("nguyen tran pham hoang huynh phan vu vo dang bui do ho ngo duong ly dinh dao truong doan luong trinh le mai lam cao ha chu ta to thai quach luu vuong");
    private static final Set<String> ZH_SUR = set("wang li zhang liu chen yang huang zhao wu zhou xu sun ma zhu hu guo he lin gao luo zheng liang xie tang deng feng han cao zeng peng xiao cai pan tian dong yuan yu ye jiang du su wei cheng lu ding ren shen yao lei xi qin shi bai meng fan qiu hou xue yan duan gong");
    /** 다른 나라 말과 겹치지 않는 성: 이름이 영어 사전에 있어도 중국 이름으로 (Wang Yi 왕이, Zhang Wei 장웨이) */
    private static final Set<String> ZH_SURE = set("wang zhang zhao zhou xu guo zheng xie xiao jiang cai qin qiu xue xi liu zhu cao liang");
    /** 베트남어에만 쓰는 글자 */
    private static final Pattern VI_ONLY = Pattern.compile("[ăđơưĂĐƠƯ\\u1ea0-\\u1ef9]");
    static final String L = "A-Za-zÀ-ÖØ-öø-ɏ\\u1e00-\\u1eff"; // ×÷는 글자가 아니다
    private static final String CAP = "[A-ZÀ-ÖØ-ÞĐĂƠƯ\\u1ea0-\\u1ef8][" + L + "]*";
    private static final Pattern RUN = Pattern.compile("(?<![" + L + "])" + CAP + "(?: " + CAP + "){1,4}(?![" + L + "])");
    /** 우리나라 사람 이름: Lee Jae-myung, Park Chan-ho */
    private static final Pattern KOREAN = Pattern.compile("(?<![A-Za-z])(Lee|Park)(?= [A-Z][a-z]+-[a-z]+)");

    private static String low(String w) { return w.toLowerCase(Locale.ROOT); }
    /** 성조만 뗀다 (ă â đ ê ô ơ ư는 남긴다) */
    private static String toneless(String w) {
        return Normalizer.normalize(Normalizer.normalize(low(w), Normalizer.Form.NFD).replaceAll("[\\u0300\\u0301\\u0303\\u0309\\u0323]", ""), Normalizer.Form.NFC);
    }
    /** 모든 부호를 뗀다: Sébastien → Sebastien */
    static String plain(String w) {
        String s = Normalizer.normalize(Normalizer.normalize(w, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", ""), Normalizer.Form.NFC);
        return s.replace("đ", "d").replace("Đ", "D").replace("ø", "o").replace("Ø", "O").replace("ł", "l").replace("Ł", "L").replace("ß", "ss").replace("æ", "ae").replace("œ", "oe").replace("ı", "i");
    }
    static boolean vietnamese(String w) { return VI_ONLY.matcher(w).find(); }
    static String viWord(String w) {
        String r = get("v:" + toneless(w));
        return r != null ? r : get("v:" + low(plain(w)));
    }

    private static final Pattern PINYINISH = Pattern.compile("^(?:zh|x|q)|ng$|ao$|uo$|ian$|i[ue]$");

    private static List<String> syllables(String s, int at) {
        if (at == s.length()) return new ArrayList<>();
        for (int n = Math.min(6, s.length() - at); n > 0; n--) {
            String k = s.substring(at, at + n);
            if (at > 0 && "aeo".indexOf(k.charAt(0)) >= 0 || get("p:" + k) == null) continue;
            List<String> rest = syllables(s, at + n);
            if (rest != null) { rest.add(0, k); return rest; }
        }
        return null;
    }

    /** 병음 음절로 통째로 나뉘면 한글로. marked: zh·x·q·끝 ng처럼 병음다운 음절이 있어야 한다 (Banga는 인도네시아 말) */
    private static String pinyin(String w, boolean marked) {
        List<String> r = syllables(low(w), 0);
        if (r == null) return null;
        boolean mark = false;
        StringBuilder b = new StringBuilder();
        for (String k : r) { if (PINYINISH.matcher(k).find()) mark = true; b.append(get("p:" + k)); }
        return marked && (r.size() < 2 || !mark) ? null : b.toString();
    }

    /** 잇단 첫 대문자 낱말 속의 베트남·중국 사람 이름을 한 덩이 한글로 */
    static String people(String text) {
        if (!loaded()) return text;
        Matcher k = KOREAN.matcher(text);
        StringBuffer kb = new StringBuffer();
        while (k.find()) k.appendReplacement(kb, k.group(1).equals("Lee") ? "이" : "박");
        k.appendTail(kb);
        Matcher m = RUN.matcher(kb.toString());
        StringBuffer sb = new StringBuffer();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement(run(m.group().split(" "))));
        m.appendTail(sb);
        return sb.toString();
    }

    private static String run(String[] w) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < w.length; i++) {
            String sur = low(plain(w[i]));
            int n = i + 1;
            if (VI_SUR.contains(sur)) {
                while (n < w.length && viWord(w[n]) != null) n++;
                boolean sure = n - i >= 3;
                for (int j = i; j < n && !sure; j++) sure = vietnamese(w[j]) || get(low(plain(w[j]))) == null;
                if (n - i >= 2 && sure && viWord(w[i]) != null) {
                    StringBuilder b = new StringBuilder();
                    for (int j = i; j < n; j++) b.append(viWord(w[j]));
                    out.add(b.toString());
                    i = n - 1;
                    continue;
                }
            }
            if (ZH_SUR.contains(sur) && i + 1 < w.length && (ZH_SURE.contains(sur) || get(low(w[i + 1])) == null)) {
                String given = pinyin(w[i + 1], false);
                if (given != null) { out.add(get("p:" + sur) + given); i++; continue; }
            }
            out.add(w[i]);
        }
        if (out.size() > 1 && out.get(out.size() - 1).equals("St")) out.set(out.size() - 1, "Street"); // Rollins St
        return String.join(" ", out);
    }

    private static final Pattern ENGLISH = Pattern.compile("(?:ck|ght|[ts]ion|oo[a-z]|ee[a-z]|ea[a-z]|ough|th|sh|ley|ton|son|ford|ham|ing|ers?|field|burg|land|ware|tech|[^aeiou]e|[^aeiou]y|ows?|ews?|ss|ct|ft|ts|ps|ds|ism|ist|ment|ness|ble|ic|ics)$"
            + "|^(?:wh|kn|wr|mc|th|str|scr|spr)|ph|ck|wh|[bcdfgkpst]{3}");

    /** 영어 발음사전 → 복수 → 붙여 쓴 두 낱말 → 병음. 모르면 null (그다음은 철자 규칙) */
    static String known(String w) {
        String s = low(w), r = get(s);
        int n = s.length();
        if (r != null || n < 4) return r;
        if (s.charAt(n - 1) == 's' && s.charAt(n - 2) != 's' && (r = get(s.substring(0, n - 1))) != null) return r + "스";
        for (int i = n - 4; i >= 4; i--) { String a = get(s.substring(0, i)), b = a == null ? null : get(s.substring(i)); if (b != null) return a + b; } // Lovecraft 러브크래프트
        return w.charAt(0) >= 'A' && w.charAt(0) <= 'Z' ? pinyin(s, true) : null;
    }

    private static final Pattern ROMAN = Pattern.compile("^[A-Z]|kh|dh|bh|jh|aa"), SOME_VOWEL = Pattern.compile("[aeiouAEIOU]");
    /** 영어 철자로 보이지 않는 이름: 소리 나는 대로 (Surabaya 수라바야, Rajasthan 라자스탄) */
    static boolean isRoman(String w) {
        return w.length() >= 3 && ROMAN.matcher(w).find() && SOME_VOWEL.matcher(w).find() && !ENGLISH.matcher(low(w)).find();
    }

    private static final String[][] PAIRS = {{"tsch", "CH"}, {"sch", "SH"}, {"ch", "CH"}, {"sh", "SH"}, {"th", "t"}, {"kh", "k"}, {"gh", "g"}, {"bh", "b"}, {"dh", "d"}, {"jh", "j"}, {"zh", "j"}, {"qu", "k", "w"}, {"x", "k", "s"},
        {"aa", "V:ㅏL"}, {"ee", "V:ㅣL"}, {"oo", "V:ㅜL"}, {"ou", "V:ㅜL"}, {"ai", "V:ㅏL", "V:ㅣL"}, {"ei", "V:ㅔL", "V:ㅣL"}, {"au", "V:ㅏL", "V:ㅜL"}};
    private static boolean v(String s, int i) { return i < s.length() && "aeiou".indexOf(s.charAt(i)) >= 0; }

    /** 소리 조각으로 (F1Text.assemble이 한글로 모은다) */
    static List<String> roman(String w) {
        String s = low(w);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < s.length();) {
            char c = s.charAt(i), nx = i + 1 < s.length() ? s.charAt(i + 1) : ' ';
            if (c == 'n' && nx == 'g') { out.add("NG"); if (v(s, i + 2)) out.add("g"); i += 2; continue; }
            String[] p = null;
            for (String[] x : PAIRS) if (s.startsWith(x[0], i)) { p = x; break; }
            if (p != null) { out.addAll(Arrays.asList(p).subList(1, p.length)); i += p[0].length(); continue; }
            int k = "aeiou".indexOf(c);
            if (k >= 0) { out.add("V:" + "ㅏㅔㅣㅗㅜ".charAt(k) + "L"); i++; continue; }
            if (c == nx) { i++; continue; } // 겹자음은 하나로
            if (c == 'c') out.add("eiy".indexOf(nx) >= 0 ? "s" : "k");
            else if (c == 'q') out.add("k");
            else if (c == 'y') out.add(v(s, i + 1) ? "y" : "V:ㅣL");
            else if (c == 'w') out.add(v(s, i + 1) ? "w" : "V:ㅜL");
            else if (c != 'h' || v(s, i + 1)) out.add(String.valueOf(c));
            i++;
        }
        return out;
    }
}
