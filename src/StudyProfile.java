// 학교, 교과서, 시험일 등 학습 설정 정보
import java.io.*; // 설정 내용을 문자열로 저장하거나 읽을 때 사용
import java.time.*; // 오늘 날짜와 시험 날짜 계산
import java.time.temporal.ChronoUnit; // 두 날짜 사이의 일수 계산
import java.util.*; // Properties 사용

// 사용자 학습 설정 관리
class StudyProfile extends Properties {

    StudyProfile() { // 기본 설정 만들기
        setProperty("level", "고등학교"); // 기본 학교급
        setProperty("grade", "1"); // 기본 학년
        setProperty("exam", LocalDate.now().plusDays(7).toString()); // 기본 시험일은 일주일 뒤
        setProperty("mode", "핵심 벼락치기"); // 기본 학습 모드
    }

    String get(String key) { // 설정값 가져오기
        return getProperty(key, ""); // 값이 없으면 빈 문자열
    }

    void putText(String key, Object value) { // 설정값 저장
        setProperty(key, value.toString()); // 문자열로 바꿔서 저장
    }

    long days() { // 시험일까지 남은 날짜 계산
        LocalDate today = LocalDate.now(); // 오늘 날짜
        LocalDate exam = LocalDate.parse(get("exam")); // 저장된 시험 날짜
        return ChronoUnit.DAYS.between(today, exam); // 날짜 차이 가져오기
    }

    String dday() { // D-day 글자 만들기
        long left = days(); // 남은 날짜 가져오기
        if (left == 0) { // 시험 당일이면
            return "D-Day";
        } else if (left > 0) { // 시험이 남았으면
            return "D-" + left;
        } else { // 시험 날짜가 지났으면
            return "시험일 지남";
        }
    }

    String scope() { // 교과서와 단원으로 시험 범위 구분
        return get("book") + "|" + get("units"); // 범위 구분값
    }

    String schoolKey() { // 학교 구분값 만들기
        if (get("code").isEmpty()) { // 학교 코드를 못 찾았으면
            return "manual:" + get("school").replaceAll("\\s+", ""); // 직접 입력한 학교명 사용
        } else {
            return get("office") + ":" + get("code"); // 교육청 코드와 학교 코드 사용
        }
    }

    boolean cram() { // 벼락치기 모드인지 확인
        return get("mode").equals("핵심 벼락치기"); // 선택한 모드 비교
    }

    int target(String type, int total) { // 하루에 풀 문제 수 계산
        int count; // 목표 문제 수
        if (cram()) { // 벼락치기 모드이면
            if (type.equals("어휘")) {
                count = 10; // 어휘는 10문제
            } else {
                count = 5; // 본문과 문법은 5문제
            }
        } else { // 꼼꼼 모드이면
            int remaining = (int) Math.max(1, days()); // 남은 날짜가 0 이하면 1일로 계산
            count = (int) Math.ceil(total / (double) remaining); // 남은 날짜에 나눠서 계산
        }
        count = Math.max(1, count); // 최소 1문제
        return Math.min(total, count); // 전체 문제 수보다 많지 않게 설정
    }

    String pack() throws IOException { // 설정값을 문자열로 저장
        StringWriter writer = new StringWriter(); // 문자열 저장 공간
        store(writer, null); // 설정값 기록
        return writer.toString(); // 저장된 문자열 가져오기
    }

    static StudyProfile unpack(String text) throws IOException { // 저장한 설정 다시 불러오기
        StudyProfile profile = new StudyProfile(); // 설정 객체 생성
        profile.load(new StringReader(text)); // 문자열에서 설정 읽기
        return profile; // 설정 객체 가져오기
    }
}
