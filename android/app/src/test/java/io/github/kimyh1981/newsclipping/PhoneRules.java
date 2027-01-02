package io.github.kimyh1981.newsclipping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;

/** 읽는 규칙을 안드로이드에서 그대로 돌려 본다 (tools/phone_check.py가 app_process로 부른다): 안드로이드의 정규식은 PC 자바와 달라, PC 시험만으로는 모른다 */
public class PhoneRules {
    public static void main(String[] a) throws Exception {
        int n = 0, bad = 0;
        // 앱 꾸러미에 든 이름 소리표를 그대로 읽는다
        for (String p : System.getProperty("java.class.path", "").split(":")) try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(p)) {
            java.util.zip.ZipEntry e = z.getEntry("assets/" + Foreign.ASSET);
            if (e != null) Foreign.load(z.getInputStream(e));
        } catch (java.io.IOException ignored) { }
        System.out.println("names " + Foreign.loaded());
        for (String f : new String[] {"pron", "hangulize", "polite", "units"}) {
            JSONArray cases = new JSONArray(new String(Files.readAllBytes(Paths.get(a[0], f + ".json")), StandardCharsets.UTF_8));
            for (int i = 0; i < cases.length(); i++) {
                JSONArray c = cases.getJSONArray(i);
                String in = c.getString(0), got, want;
                if (f.equals("polite")) {
                    List<List<String>> r = ArticleReader.spoken(Arrays.asList(Arrays.asList(in)));
                    got = String.join(" / ", r.get(0));
                    StringBuilder w = new StringBuilder();
                    for (int k = 0; k < c.getJSONArray(1).length(); k++) w.append(k > 0 ? " / " : "").append(c.getJSONArray(1).getString(k));
                    want = w.toString();
                } else {
                    got = f.equals("pron") ? Pron.say(in) : f.equals("units") ? ArticleReader.plainUnits(in) : F1Text.hangulize(in);
                    want = c.getString(1);
                }
                n++;
                if (!want.equals(got)) { bad++; System.out.println("BAD " + f + ": " + in + " | " + want + " | " + got); }
            }
        }
        System.out.println("RULES " + n + " bad " + bad);
        System.exit(0);
    }
}
