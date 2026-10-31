// 프로그램 화면 디자인과 공통 안내창
import java.awt.*;
import java.time.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;

    // 화면 디자인 공통 코드
class Design {
    static final Color BLUE = new Color(67, 84, 210), BG = new Color(246, 247, 251), INK = new Color(36, 43, 63);
    // 버튼 누르면 실행할 기능
    interface Action { void run() throws Exception; }
    // 오류 나면 안내창 표시
    static void attempt(Action action) { // 버튼 기능 실행
        try {
            action.run(); // 전달받은 기능 실행
        } catch (Exception e) {
            error(e); // 오류 안내
        }
    }
    // 오류 메시지 표시
    static void error(Throwable e) {
        e.printStackTrace();
        String message; // 오류 내용
        if (e instanceof ClassNotFoundException) {
            message = "SQLite JDBC 파일이 없습니다. 처음실행_안내.md의 라이브러리 준비 방법을 확인하세요.";
        } else {
            message = e.getMessage(); // 실제 오류 내용
        }
        JOptionPane.showMessageDialog(null, text(message == null ? e.toString() : message), "확인해 주세요", JOptionPane.WARNING_MESSAGE);
    }
    // 제목 글자 만들기
    static JLabel label(String value, int size) {
        JLabel label = new JLabel(value); // 글자 생성
        label.setFont(label.getFont().deriveFont(Font.BOLD, size)); // 글자 크기 설정
        label.setForeground(INK); // 글자 색 설정
        return label; // 만든 글자 가져오기
    }
    // 설명 글자 만들기
    static JTextArea text(String value) {
        JTextArea a = new JTextArea(value, Math.max(1, Math.min(12, value.length() / 57 + value.split("\n", -1).length)), 48);
        a.setEditable(false); // 글자 수정 막기
        a.setFocusable(false); // 입력 선택 막기
        a.setOpaque(false); // 배경 투명하게 설정
        a.setLineWrap(true); // 긴 글자 줄바꿈
        a.setWrapStyleWord(true); // 단어 기준 줄바꿈
        a.setForeground(INK); // 글자 색
        a.setMaximumSize(new Dimension(Integer.MAX_VALUE, a.getPreferredSize().height + 8)); // 글자 영역 높이
        return a; // 만든 글자 영역 가져오기
    }
    // 세로 배치
    static JPanel column(Component... items) {
        JPanel p = new JPanel() { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } }; // 화면 요소를 넣을 패널 생성
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); // 세로 배치
        p.setOpaque(false); // 배경 투명하게 설정
        for (Component c : items) { // 화면 요소 하나씩 확인
            add(p, c); // 패널에 추가
        }
        return p; // 만든 패널 가져오기
    }
    // 간격 넣기
    static void add(JPanel p, Component c) {
        if (c instanceof JComponent) { // Swing 화면 요소이면
            ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT); // 왼쪽 정렬
        }
        p.add(c); // 화면 요소 추가
        p.add(Box.createVerticalStrut(12)); // 아래쪽 간격 추가
    }
    // 가로 배치
    static JPanel row(Component... items) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2)) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        }; p.setOpaque(false);
        for (Component c : items) { // 화면 요소 하나씩 확인
            p.add(c); // 가로 패널에 추가
        }
        return p;
    }
    // 카드 디자인
    static JPanel card(Component... items) {
        JPanel p = column(items); // 세로 패널 생성
        p.setOpaque(true); // 배경색 표시
        p.setBackground(Color.WHITE); // 흰색 배경
        p.setBorder(new CompoundBorder(new LineBorder(new Color(223, 226, 237)), new EmptyBorder(19, 21, 9, 21)));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height)); // 카드 높이
        return p; // 카드 가져오기
    }
    // 기본 화면
    static JPanel page(String title, String subtitle) {
        JPanel p = column(label(title, 25), text(subtitle)); // 제목과 설명 추가
        p.setBorder(new EmptyBorder(24, 26, 18, 26)); // 안쪽 여백
        p.setBackground(BG); // 배경색
        p.setOpaque(true); // 배경색 표시
        return p; // 화면 가져오기
    }
    // 버튼 만들기
    static JButton button(String caption, Action action) {
        JButton b = new JButton(caption); b.setFocusPainted(false); b.setMargin(new Insets(9, 14, 9, 14)); b.setFont(b.getFont().deriveFont(13f)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); // 클릭할 버튼 생성
        b.setBorder(new CompoundBorder(new LineBorder(new Color(209, 214, 227)), new EmptyBorder(7, 12, 7, 12)));
        b.addActionListener(e -> attempt(action)); return b; // 버튼을 누르면 실행할 기능 연결
    }
    // 파란 버튼 만들기
    static JButton primary(String caption, Action action) {
        JButton b = button(caption, action); // 기본 버튼 생성
        b.setBackground(BLUE); // 버튼 배경색
        b.setForeground(Color.WHITE); // 글자 색
        b.setOpaque(true); // 배경색 표시
        b.setBorder(new EmptyBorder(9, 15, 9, 15)); // 버튼 안쪽 간격
        return b; // 버튼 가져오기
    }
    // 진행률 막대
    static JProgressBar bar(int value, int total) {
        JProgressBar bar = new JProgressBar(0, Math.max(1, total)); // 진행률 막대 생성
        bar.setValue(value); // 현재 진행값
        bar.setForeground(BLUE); // 막대 색
        bar.setString(value + " / " + total); // 진행률 숫자 표시
        bar.setStringPainted(true); // 글자 표시 설정
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22)); // 막대 높이
        return bar; // 진행률 막대 가져오기
    }
    // 영문 / 숫자만 입력
    static void ascii(JTextField field, JLabel warning, int max) {
        Timer timer = new Timer(3000, e -> warning.setText(" ")); // 3초 뒤 경고 문구 지우기
        timer.setRepeats(false); // 한 번만 실행
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void replace(FilterBypass fb, int start, int count, String value, AttributeSet attrs) throws BadLocationException {
                if (value == null) { // 입력값이 없으면
                    value = ""; // 빈 글자로 변경
                }
                if (!value.matches("[A-Za-z0-9]*") || fb.getDocument().getLength() - count + value.length() > max) {
                    warning.setText("영문·숫자만 " + max + "자까지 입력하세요. 한/영 키를 확인하세요."); // 입력 오류 안내
                    timer.restart(); // 경고 표시 시간 다시 시작
                    return; // 입력 중단
                }
                super.replace(fb, start, count, value, attrs);
            }
            @Override public void insertString(FilterBypass fb, int offset, String value, AttributeSet attrs) throws BadLocationException { replace(fb, offset, 0, value, attrs); }
        });
    }
    // 오래 걸리는 작업은 따로 실행
    static <T> void work(JFrame owner, String message, Callable<T> task, Consumer<T> done) {
        JDialog wait = new JDialog(owner, "처리 중", true); // 처리 중 안내창
        wait.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE); // 작업 중 닫기 막기
        wait.add(card(text(message))); // 안내 문구 추가
        wait.pack(); // 안내창 크기 맞추기
        wait.setLocationRelativeTo(owner); // 창 가운데 배치
        SwingWorker<T, Void> worker = new SwingWorker<T, Void>() { // 오래 걸리는 작업
            @Override protected T doInBackground() throws Exception {
                return task.call(); // 다른 스레드에서 작업 실행
            }
            @Override protected void done() {
                wait.dispose(); // 대기창 닫기
                try {
                    done.accept(get()); // 작업 결과 화면에 표시
                } catch (Exception e) {
                    Throwable cause = e.getCause(); // 실제 오류 확인
                    if (cause == null) {
                        error(e); // 오류 안내
                    } else {
                        error(cause); // 원래 오류 안내
                    }
                }
            }
        };
        wait.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) {
                worker.execute(); // 대기창이 열린 다음 검색 시작
            }
        });
        wait.setVisible(true); // 창 보이기 설정
    }
    // 날짜 선택 달력
    static LocalDate calendar(JFrame owner, LocalDate initial) {
        JDialog dialog = new JDialog(owner, "시험일 선택", true); JPanel root = new JPanel(new BorderLayout(8, 8)); // 화면 요소를 넣을 패널 생성
        JPanel dates = new JPanel(new GridLayout(0, 7, 4, 4)); JLabel heading = label("", 18); // 화면 요소를 넣을 패널 생성
        LocalDate[] month = {initial.withDayOfMonth(1)}, chosen = {null};
        Runnable draw = () -> {
            dates.removeAll(); heading.setText(month[0].getYear() + "년 " + month[0].getMonthValue() + "월");
            for (String day : new String[]{"일", "월", "화", "수", "목", "금", "토"}) dates.add(new JLabel(day, SwingConstants.CENTER)); // 화면에 보여줄 글자 생성
            for (int i = 0; i < month[0].getDayOfWeek().getValue() % 7; i++) dates.add(new JLabel()); // 화면에 보여줄 글자 생성
            for (int i = 1; i <= month[0].lengthOfMonth(); i++) {
                LocalDate date = month[0].withDayOfMonth(i); JButton b = button(String.valueOf(i), () -> { chosen[0] = date; dialog.dispose(); });
                b.setEnabled(!date.isBefore(LocalDate.now()) && !date.isAfter(LocalDate.now().plusDays(10000))); dates.add(b); // 패널에 항목 추가
            }
            dates.revalidate(); dates.repaint(); dialog.pack(); // 화면 배치 다시 계산
        };
        root.add(row(button("<", () -> { month[0] = month[0].minusMonths(1); draw.run(); }), heading,
                button(">", () -> { month[0] = month[0].plusMonths(1); draw.run(); })), BorderLayout.NORTH);
        root.add(dates); root.setBorder(new EmptyBorder(16, 16, 16, 16)); dialog.add(root); draw.run(); dialog.setLocationRelativeTo(owner); dialog.setVisible(true); return chosen[0]; // 창 보이기 설정
    }
    // 스크롤 화면
    static class View extends JPanel implements Scrollable {
        View(JPanel content) { super(new BorderLayout()); setBackground(BG); add(content, BorderLayout.NORTH); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int direction, int sign) { return 18; }
        public int getScrollableBlockIncrement(Rectangle r, int direction, int sign) { return Math.max(18, r.height - 36); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
    // 오답 그래프
    static class Donut extends JPanel {
        final int[] counts;
        Donut(int[] counts) { this.counts = counts; setPreferredSize(new Dimension(125, 125)); setOpaque(false); }
        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics); Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int total = counts[0] + counts[1] + counts[2], start = 90;
            Color[] colors = {new Color(226, 109, 113), new Color(238, 177, 60), new Color(137, 150, 175)};
            g.setColor(new Color(230, 233, 241)); g.fillOval(7, 7, 108, 108);
            for (int i = 0; i < 3 && total > 0; i++) {
                int arc = (int) Math.round(counts[i] * 360.0 / total); g.setColor(colors[i]); g.fillArc(7, 7, 108, 108, start, -arc); start -= arc;
            }
            g.setColor(Color.WHITE); g.fillOval(25, 25, 72, 72); g.setColor(INK); g.setFont(getFont().deriveFont(Font.BOLD, 22));
            String value = String.valueOf(total); g.drawString(value, 61 - g.getFontMetrics().stringWidth(value) / 2, 70); g.dispose();
        }
    }
}
