// 영어 문제 정보와 정답 확인
// 문제 종류 구분, 정답과 제한시간 관리
import java.util.*;

    // 문제 공통 부모 클래스
abstract class Question {
    final String id, book, unit, title, type, text, answer, explanation;
    final boolean star;
    // Question 기능
    Question(String book, String[] r) {
        this.book = book; id = book + ":" + r[0]; unit = r[1]; title = r[2]; type = r[3];
        text = r[4]; answer = r[5]; explanation = r[6]; star = r[7].equals("*");
    }
    // 문제 종류별 제한시간
    abstract int limit();
    // 문제 종류에 맞는 객체 만들기
    static Question make(String book, String[] r) {
        switch (r[3]) {
            case "어휘": return new WordQuestion(book, r);
            case "본문": return new PassageQuestion(book, r);
            case "문법": return new GrammarQuestion(book, r);
            default: throw new IllegalArgumentException("유형은 어휘, 본문, 문법 중 하나여야 합니다.");
        }
    }
    // 객관식 보기 만들기
    List<String> choices(List<Question> all) {
        List<String> others = new ArrayList<>();
        for (Question q : all)
            if (q.book.equals(book) && q.unit.equals(unit) && q.type.equals(type)
                    && !q.answer.equals(answer) && !others.contains(q.answer)) others.add(q.answer); // 화면에 요소 추가
        Collections.shuffle(others); // 문제 순서 섞기
        List<String> result = new ArrayList<>(others.subList(0, Math.min(3, others.size())));
        result.add(answer); Collections.shuffle(result); // 화면에 요소 추가
        return result;
    }
    // 풀이 시간으로 오답 원인 구분
    static String reason(double seconds, double average, int limit) {
        if (seconds >= limit) return "시간 초과";
        return seconds > average ? "개념 미숙" : "기초 암기 부족";
    }
    // 오답 원인별 조언
    static String advice(String reason) {
        switch (reason) {
            case "시간 초과": return "집중할 수 있는 상태에서 다시 풀고, 제한시간 안에 답을 골라 보세요.";
            case "개념 미숙": return "해설에서 근거를 확인하고, 문장 구조와 개념을 다시 정리해 보세요.";
            default: return "단어 뜻과 기본 규칙을 짧게 복습한 뒤 다시 풀어 보세요.";
        }
    }
}
    // 어휘 문제 상속
class WordQuestion extends Question {
    WordQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 15; }
}
    // 본문 문제 상속
class PassageQuestion extends Question {
    PassageQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 40; }
}
    // 문법 문제 상속
class GrammarQuestion extends Question {
    GrammarQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 25; }
}
