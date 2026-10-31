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
        super(new BorderLayout()); this.app = app; this.questions = questions; this.mode = mode; this.fixedChoices = fixedChoices;
        timer = new javax.swing.Timer(100, e -> {
            double seconds = elapsed(); updateClock(seconds);
            if (seconds >= current().limit()) finish("");
        });
        render();
    }
    // 현재 문제 가져오기
    Question current() { return questions.get(index); }
    // 풀이 시간 계산
    double elapsed() { return (System.nanoTime() - started) / 1_000_000_000.0; }
    // 타이머 정지
    void stop() { timer.stop(); }
    // 타이머 시작
    void begin() { started = System.nanoTime(); timer.start(); }
    // 남은 시간 표시
    void updateClock(double seconds) {
        double time = Math.min(seconds, current().limit());
        clock.setText(String.format("스톱워치 %02d:%02d / 제한 %d초", (int) time / 60, (int) time % 60, current().limit()));
        timeBar.setValue((int) Math.max(0, (current().limit() - time) * 10));
    }
    // 문제 화면 표시
    void render() {
        removeAll(); locked = false; saved = false; answers.clear(); Question q = current(); // 목록 비우기
        JPanel p = Design.page(mode.equals("랭킹") ? "실전 랭킹 테스트" : app.profile.get("mode") + " · " + mode,
                "문제 " + (index + 1) + " / " + questions.size() + " · " + q.unit + (q.star ? " · * 핵심 문제" : ""));
        clock = Design.label("스톱워치 00:00 / 제한 " + q.limit() + "초", 18); timeBar = new JProgressBar(0, q.limit() * 10); timeBar.setValue(q.limit() * 10); timeBar.setForeground(Design.BLUE);
        Design.add(p, Design.bar(index, questions.size())); Design.add(p, clock); Design.add(p, timeBar); // 화면에 요소 추가
        JPanel types = Design.row();
        for (String type : MainWindow.TYPES) {
            JButton tab = Design.button(type, () -> app.go(() -> app.study(type))); tab.setEnabled(mode.equals("학습"));
            if (q.type.equals(type)) { tab.setForeground(Design.BLUE); tab.setBorder(new javax.swing.border.LineBorder(Design.BLUE, 2)); }
            types.add(tab); // 화면에 요소 추가
        }
        Design.add(p, types); Design.add(p, Design.card(Design.label(q.type + " 문제", 16), Design.text(q.text))); // 화면에 요소 추가
        choices = fixedChoices == null || !fixedChoices.contains(q.answer) ? q.choices(app.catalog.questions) : new ArrayList<>(fixedChoices);
        for (int i = 0; i < choices.size(); i++) {
            String choice = choices.get(i); JButton button = Design.button((i + 1) + ".  " + choice, () -> finish(choice)); // 값 가져오기
            button.setHorizontalAlignment(SwingConstants.LEFT); button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 45)); answers.add(button); Design.add(p, button); // 화면에 요소 추가
            String key = "answer" + i; int number = i;
            getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke((char) ('1' + i)), key); // 값 저장
            getActionMap().put(key, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { if (!locked && number < answers.size()) answers.get(number).doClick(0); } }); // 값 저장
        }
        feedback = Design.text("보기 또는 숫자 1~4로 답을 선택하세요. 선택하는 순간 시간이 기록됩니다.");
        feedback.setRows(4); feedback.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110)); Design.add(p, feedback); // 화면에 요소 추가
        next = Design.primary(index + 1 == questions.size() ? "결과 보기" : "다음 문제 →", () -> {
            if (!saved) return;
            if (++index == questions.size()) { index--; stop(); app.finishQuiz(mode, correct, questions.size()); }
            else { render(); begin(); }
        });
        next.setEnabled(false); saveAgain = Design.button("저장 다시 시도", () -> retry.run()); saveAgain.setVisible(false); // 창 보이기 설정
        Design.add(p, Design.row(next, saveAgain)); add(p); revalidate(); repaint(); // 화면에 요소 추가
    }
    // 정답 확인하고 결과 저장
    void finish(String chosen) {
        if (locked) return;
        double seconds = Math.min(elapsed(), current().limit()); locked = true; stop(); updateClock(seconds);
        for (JButton b : answers) b.setEnabled(false);
        retry = () -> {
            if (saved) return;
            Question q = current(); double average = app.db.average(app.user, q);
            String reason = app.db.answer(app.user, q, chosen, seconds, average, choices);
            if (reason.isEmpty()) correct++;
            feedback.setText((reason.isEmpty() ? "정답이에요!" : "오답 · " + reason + " (시간 기준 추정)")
                    + String.format(" · 풀이 %.1f초 / 이전 평균 %.1f초", seconds, average)
                    + "\n정답: " + q.answer + "\n" + q.explanation);
            saved = true; next.setEnabled(true); saveAgain.setVisible(false); // 창 보이기 설정
        };
        try { retry.run(); }
        catch (Exception e) { feedback.setText("답변 저장에 실패했어요. 저장 다시 시도를 눌러 주세요."); saveAgain.setVisible(true); Design.error(e); }
    }
}
