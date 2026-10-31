// 문제풀이 화면과 정답 판별
// 어휘, 본문, 문법 문제풀이 창
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.*;
import java.util.List;
import javax.swing.*;

    // 퀴즈 화면이랑 정답 처리
class QuizScreen extends JPanel {
    final MainWindow app;
    final List<Question> questions;
    final String mode;
    final List<String> fixedChoices;
    final javax.swing.Timer timer;
    List<String> choices;
    List<JButton> answers = new ArrayList<>();
    JLabel clock;
    JProgressBar timeBar;
    JTextArea feedback;
    JButton next, saveAgain;
    int index, correct;
    long started;
    boolean locked, saved, finished;
    Design.Action retry;
    // QuizScreen 기능
    QuizScreen(MainWindow app, List<Question> questions, String mode, List<String> fixedChoices) {
        super(new BorderLayout()); // 화면 배치 설정
        this.app = app; // 메인 창 저장
        this.questions = questions; // 문제 목록 저장
        this.mode = mode; // 문제풀이 모드 저장
        this.fixedChoices = fixedChoices; // 기존 보기 저장
        timer = new javax.swing.Timer(100, e -> {
            double seconds = elapsed(); // 지난 시간 계산
            updateClock(seconds); // 화면에 시간 표시
            if (seconds >= current().limit()) { // 제한시간이 지났으면
                finish(""); // 시간 초과 처리
            }
        });
        render();
    }
    // 현재 문제 가져오기
    Question current() { // 현재 문제 가져오기
        return questions.get(index);
    }
    // 풀이 시간 계산
    double elapsed() { // 문제 풀이 시간 계산
        return (System.nanoTime() - started) / 1_000_000_000.0;
    }
    // 타이머 정지
    void stop() { // 타이머 정지
        timer.stop();
    }
    // 타이머 시작
    void begin() { // 타이머 시작
        started = System.nanoTime(); // 시작 시간 저장
        timer.start(); // 시간 측정 시작
    }
    // 남은 시간 표시
    void updateClock(double seconds) {
        double time = Math.min(seconds, current().limit());
        clock.setText(String.format("스톱워치 %02d:%02d / 제한 %d초", (int) time / 60, (int) time % 60, current().limit()));
        timeBar.setValue((int) Math.max(0, (current().limit() - time) * 10));
    }
    // 문제 화면 표시
    void render() {
        removeAll(); // 이전 문제 화면 비우기
        locked = false; // 답변 잠금 해제
        saved = false; // 저장 상태 초기화
        answers.clear(); // 이전 정답 버튼 목록 비우기
        Question q = current(); // 현재 문제 가져오기
        JPanel p = Design.page(mode.equals("랭킹") ? "실전 랭킹 테스트" : app.profile.get("mode") + " · " + mode,
                "문제 " + (index + 1) + " / " + questions.size() + " · " + q.unit + (q.star ? " · * 핵심 문제" : ""));
        clock = Design.label("스톱워치 00:00 / 제한 " + q.limit() + "초", 18); timeBar = new JProgressBar(0, q.limit() * 10); timeBar.setValue(q.limit() * 10); timeBar.setForeground(Design.BLUE);
        Design.add(p, Design.bar(index, questions.size())); // 문제 진행률 표시
        Design.add(p, clock); // 풀이 시간 표시
        Design.add(p, timeBar); // 남은 시간 막대 표시
        JPanel types = Design.row();
        for (String type : MainWindow.TYPES) {
            JButton tab = Design.button(type, () -> app.go(() -> app.study(type))); tab.setEnabled(mode.equals("학습"));
            if (q.type.equals(type)) { tab.setForeground(Design.BLUE); tab.setBorder(new javax.swing.border.LineBorder(Design.BLUE, 2)); }
            types.add(tab); // 패널에 항목 추가
        }
        Design.add(p, types); // 문제 유형 버튼 추가
        Design.add(p, Design.card(Design.label(q.type + " 문제", 16), Design.text(q.text))); // 문제 내용 표시
        if (fixedChoices == null || !fixedChoices.contains(q.answer)) { // 저장된 보기를 사용할 수 없으면
            choices = q.choices(app.catalog.questions); // 새 보기 만들기
        } else {
            choices = new ArrayList<>(fixedChoices); // 저장된 보기 사용
        }
        for (int i = 0; i < choices.size(); i++) {
            String choice = choices.get(i); JButton button = Design.button((i + 1) + ".  " + choice, () -> finish(choice)); // 저장된 값 가져오기
            button.setHorizontalAlignment(SwingConstants.LEFT); // 보기 왼쪽 정렬
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45)); // 보기 버튼 높이
            answers.add(button); // 정답 버튼 목록에 추가
            Design.add(p, button); // 화면에 보기 추가
            String key = "answer" + i; int number = i;
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke((char) ('1' + i)), key); // 숫자 키와 보기 연결
            getActionMap().put(key, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { if (!locked && number < answers.size()) answers.get(number).doClick(0); } }); // 저장된 값 가져오기
        }
        feedback = Design.text("보기 또는 숫자 1~4로 답을 선택하세요. 선택하는 순간 시간이 기록됩니다.");
        feedback.setRows(4); // 해설 표시 줄 수
        feedback.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110)); // 해설 영역 높이
        Design.add(p, feedback); // 해설 영역 추가
        next = Design.primary(index + 1 == questions.size() ? "결과 보기" : "다음 문제 →", () -> {
            if (!saved) return;
            if (++index == questions.size()) { index--; stop(); app.finishQuiz(mode, correct, questions.size()); }
            else { render(); begin(); }
        });
        next.setEnabled(false); saveAgain = Design.button("저장 다시 시도", () -> retry.run()); saveAgain.setVisible(false); // 창 보이기 설정
        Design.add(p, Design.row(next, saveAgain)); // 다음 문제와 저장 버튼 추가
        add(p); // 문제 화면 추가
        revalidate(); // 화면 배치 다시 계산
        repaint(); // 화면 다시 표시
    }
    // 정답 확인하고 결과 저장
    void finish(String chosen) {
        if (locked) { // 이미 정답을 확인했으면
            return; // 중복 제출 방지
        }
        double seconds = Math.min(elapsed(), current().limit()); locked = true; stop(); updateClock(seconds);
        for (JButton b : answers) { // 정답 버튼 하나씩 확인
            b.setEnabled(false); // 답변 버튼 비활성화
        }
        retry = () -> {
            if (saved) return;
            Question q = current(); double average = app.db.average(app.user, q);
            String reason = app.db.answer(app.user, q, chosen, seconds, average, choices);
            if (reason.isEmpty()) { // 정답이면
                correct++; // 맞힌 문제 수 증가
            }
            feedback.setText((reason.isEmpty() ? "정답이에요!" : "오답 · " + reason + " (시간 기준 추정)")
                    + String.format(" · 풀이 %.1f초 / 이전 평균 %.1f초", seconds, average)
                    + "\n정답: " + q.answer + "\n" + q.explanation);
            saved = true; next.setEnabled(true); saveAgain.setVisible(false); // 창 보이기 설정
        };
        try { retry.run(); }
        catch (Exception e) { feedback.setText("답변 저장에 실패했어요. 저장 다시 시도를 눌러 주세요."); saveAgain.setVisible(true); Design.error(e); }
    }
}
