import java.io.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

    // 사용자별 학습 설정을 키와 값으로 관리하는 클래스다.
class Profile extends Properties {
    Profile() {
        setProperty("level", "고등학교"); setProperty("grade", "1");
        setProperty("exam", LocalDate.now().plusDays(7).toString()); setProperty("mode", "핵심 벼락치기");
    }
    // 설정값을 읽고 없으면 빈 문자열을 반환한다.
    String get(String key) { return getProperty(key, ""); }
    // 학습 설정값을 문자열로 저장한다.
    void putText(String key, Object value) { setProperty(key, value.toString()); }
    // 오늘부터 시험일까지 남은 날짜 수를 계산한다.
    long days() { return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(get("exam"))); }
    // 남은 날짜를 D-7, D-Day 같은 표시 문자열로 바꾼다.
    String dday() { return days() == 0 ? "D-Day" : days() > 0 ? "D-" + days() : "시험일 지남"; }
    // 교과서와 선택 단원을 합쳐 시험 범위를 구분한다.
    String scope() { return get("book") + "|" + get("units"); }
    // 학교 코드가 있으면 사용하고 없으면 수동 입력 학교명으로 구분한다.
    String schoolKey() { return get("code").isEmpty() ? "manual:" + get("school").replaceAll("\\s+", "") : get("office") + ":" + get("code"); }
    // 현재 모드가 핵심 벼락치기인지 확인한다.
    boolean cram() { return get("mode").equals("핵심 벼락치기"); }
    // 시험일까지 남은 날짜와 모드에 따라 오늘 목표 문제 수를 정한다.
    int target(String type, int total) {
        int count = cram() ? (type.equals("어휘") ? 10 : 5) : (int) Math.ceil(total / (double) Math.max(1, days()));
        return Math.min(total, Math.max(1, count));
    }
    // 여러 설정값을 DB에 저장할 문자열로 묶는다.
    String pack() throws IOException { StringWriter w = new StringWriter(); store(w, null); return w.toString(); }
    // DB에 저장된 문자열에서 설정값을 복원한다.
    static Profile unpack(String text) throws IOException { Profile p = new Profile(); p.load(new StringReader(text)); return p; }
}
