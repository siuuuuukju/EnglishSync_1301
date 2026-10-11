import java.io.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

class Profile extends Properties {
    Profile() {
        setProperty("level", "고등학교"); setProperty("grade", "1");
        setProperty("exam", LocalDate.now().plusDays(7).toString()); setProperty("mode", "핵심 벼락치기");
    }
    String get(String key) { return getProperty(key, ""); }
    void putText(String key, Object value) { setProperty(key, value.toString()); }
    long days() { return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(get("exam"))); }
    String dday() { return days() == 0 ? "D-Day" : days() > 0 ? "D-" + days() : "시험일 지남"; }
    String scope() { return get("book") + "|" + get("units"); }
    String schoolKey() { return get("code").isEmpty() ? "manual:" + get("school").replaceAll("\\s+", "") : get("office") + ":" + get("code"); }
    boolean cram() { return get("mode").equals("핵심 벼락치기"); }
    int target(String type, int total) {
        int count = cram() ? (type.equals("어휘") ? 10 : 5) : (int) Math.ceil(total / (double) Math.max(1, days()));
        return Math.min(total, Math.max(1, count));
    }
    String pack() throws IOException { StringWriter w = new StringWriter(); store(w, null); return w.toString(); }
    static Profile unpack(String text) throws IOException { Profile p = new Profile(); p.load(new StringReader(text)); return p; }
}
