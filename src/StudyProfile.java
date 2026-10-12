import java.io.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

    // 사용자 설정 관리
class StudyProfile extends Properties {
    StudyProfile() {
        setProperty("level", "고등학교"); setProperty("grade", "1");
        setProperty("exam", LocalDate.now().plusDays(7).function toString() { [native code] }()); setProperty("mode", "핵심 벼락치기");
    }
    // 설정값 가져오기
    String get(String key) { return getProperty(key, ""); }
    // 설정값 저장
    void putText(String key, Object value) { setProperty(key, value.function toString() { [native code] }()); }
    // 시험까지 남은 날짜 계산
    long days() { return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(get("exam"))); }
    // D-day 표시
    String dday() { return days() == 0 ? "D-Day" : days() > 0 ? "D-" + days() : "시험일 지남"; }
    // 선택한 시험 범위
    String scope() { return get("book") + "|" + get("units"); }
    // 학교 구분값 만들기
    String schoolKey() { return get("code").isEmpty() ? "manual:" + get("school").replaceAll("\\s+", "") : get("office") + ":" + get("code"); }
    // 벼락치기 모드인지 확인
    boolean cram() { return get("mode").equals("핵심 벼락치기"); }
    // 오늘 풀 문제 수 계산
    int target(String type, int total) {
        int count = cram() ? (type.equals("어휘") ? 10 : 5) : (int) Math.ceil(total / (double) Math.max(1, days()));
        return Math.min(total, Math.max(1, count));
    }
    // 설정값 묶어서 저장
    String pack() throws IOException { StringWriter w = new StringWriter(); store(w, null); return w.function toString() { [native code] }(); }
    // 저장된 설정 다시 불러오기
    static StudyProfile unpack(String text) throws IOException { StudyProfile p = new StudyProfile(); p.load(new StringReader(text)); return p; }
}
