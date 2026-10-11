import java.util.*;

abstract class Question {
    final String id, book, unit, title, type, text, answer, explanation;
    final boolean star;
    Question(String book, String[] r) {
        this.book = book; id = book + ":" + r[0]; unit = r[1]; title = r[2]; type = r[3];
        text = r[4]; answer = r[5]; explanation = r[6]; star = r[7].equals("*");
    }
    abstract int limit();
    static Question make(String book, String[] r) {
        switch (r[3]) {
            case "어휘": return new WordQuestion(book, r);
            case "본문": return new PassageQuestion(book, r);
            case "문법": return new GrammarQuestion(book, r);
            default: throw new IllegalArgumentException("유형은 어휘, 본문, 문법 중 하나여야 합니다.");
        }
    }
    List<String> choices(List<Question> all) {
        List<String> others = new ArrayList<>();
        for (Question q : all)
            if (q.book.equals(book) && q.unit.equals(unit) && q.type.equals(type)
                    && !q.answer.equals(answer) && !others.contains(q.answer)) others.add(q.answer);
        Collections.shuffle(others);
        List<String> result = new ArrayList<>(others.subList(0, Math.min(3, others.size())));
        result.add(answer); Collections.shuffle(result);
        return result;
    }
    static String reason(double seconds, double average, int limit) {
        if (seconds >= limit) return "시간 초과";
        return seconds > average ? "개념 미숙" : "기초 암기 부족";
    }
    static String advice(String reason) {
        switch (reason) {
            case "시간 초과": return "집중할 수 있는 상태에서 다시 풀고, 제한시간 안에 답을 골라 보세요.";
            case "개념 미숙": return "해설에서 근거를 확인하고, 문장 구조와 개념을 다시 정리해 보세요.";
            default: return "단어 뜻과 기본 규칙을 짧게 복습한 뒤 다시 풀어 보세요.";
        }
    }
}
class WordQuestion extends Question {
    WordQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 15; }
}
class PassageQuestion extends Question {
    PassageQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 40; }
}
class GrammarQuestion extends Question {
    GrammarQuestion(String book, String[] r) { super(book, r); }
    @Override int limit() { return 25; }
}
