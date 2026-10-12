import java.awt.*;
import java.time.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.text.*;

    // Swing 버튼·카드·글자·진행 막대 등을 만드는 공통 화면 도구다.
class Ui {
    static final Color BLUE = new Color(67, 84, 210), BG = new Color(246, 247, 251), INK = new Color(36, 43, 63);
    // 버튼 클릭 시 실행할 동작을 표현한다.
    interface Action { void run() throws Exception; }
    // 실행 중 오류가 나면 안내창을 띄운다.
    static void attempt(Action action) { try { action.run(); } catch (Exception e) { error(e); } }
    // 오류 메시지를 사용자에게 보여준다.
    static void error(Throwable e) {
        e.printStackTrace();
        String message = e instanceof ClassNotFoundException ? "SQLite JDBC 파일이 없습니다. 처음실행_안내.md의 라이브러리 준비 방법을 확인하세요." : e.getMessage();
        JOptionPane.showMessageDialog(null, text(message == null ? e.toString() : message), "확인해 주세요", JOptionPane.WARNING_MESSAGE);
    }
    // 제목용 글자를 만든다.
    static JLabel label(String value, int size) {
        JLabel label = new JLabel(value); label.setFont(label.getFont().deriveFont(Font.BOLD, size)); label.setForeground(INK); return label;
    }
    // 줄바꿈 가능한 읽기 전용 글자를 만든다.
    static JTextArea text(String value) {
        JTextArea a = new JTextArea(value, Math.max(1, Math.min(12, value.length() / 57 + value.split("\n", -1).length)), 48);
        a.setEditable(false); a.setFocusable(false); a.setOpaque(false); a.setLineWrap(true); a.setWrapStyleWord(true); a.setForeground(INK);
        a.setMaximumSize(new Dimension(Integer.MAX_VALUE, a.getPreferredSize().height + 8)); return a;
    }
    // 컴포넌트를 세로로 배치한다.
    static JPanel column(Component... items) {
        JPanel p = new JPanel() { @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); } };
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setOpaque(false);
        for (Component c : items) add(p, c); return p;
    }
    // 컴포넌트 사이 간격을 추가한다.
    static void add(JPanel p, Component c) {
        if (c instanceof JComponent) ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(c); p.add(Box.createVerticalStrut(12));
    }
    // 컴포넌트를 가로로 배치한다.
    static JPanel row(Component... items) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2)) {
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        }; p.setOpaque(false);
        for (Component c : items) p.add(c);
        return p;
    }
    // 테두리가 있는 카드 형태를 만든다.
    static JPanel card(Component... items) {
        JPanel p = column(items); p.setOpaque(true); p.setBackground(Color.WHITE);
        p.setBorder(new CompoundBorder(new LineBorder(new Color(223, 226, 237)), new EmptyBorder(19, 21, 9, 21)));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height)); return p;
    }
    // 제목과 설명을 포함한 기본 페이지를 만든다.
    static JPanel page(String title, String subtitle) {
        JPanel p = column(label(title, 25), text(subtitle)); p.setBorder(new EmptyBorder(24, 26, 18, 26)); p.setBackground(BG); p.setOpaque(true); return p;
    }
    // 클릭 동작이 연결된 버튼을 만든다.
    static JButton button(String caption, Action action) {
        JButton b = new JButton(caption); b.setFocusPainted(false); b.setMargin(new Insets(9, 14, 9, 14)); b.setFont(b.getFont().deriveFont(13f)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new CompoundBorder(new LineBorder(new Color(209, 214, 227)), new EmptyBorder(7, 12, 7, 12)));
        b.addActionListener(e -> attempt(action)); return b;
    }
    // 주요 동작을 강조한 버튼을 만든다.
    static JButton primary(String caption, Action action) {
        JButton b = button(caption, action); b.setBackground(BLUE); b.setForeground(Color.WHITE); b.setOpaque(true);
        b.setBorder(new EmptyBorder(9, 15, 9, 15)); return b;
    }
    // 진행률을 표시하는 막대를 만든다.
    static JProgressBar bar(int value, int total) {
        JProgressBar bar = new JProgressBar(0, Math.max(1, total)); bar.setValue(value); bar.setForeground(BLUE);
        bar.setString(value + " / " + total); bar.setStringPainted(true); bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22)); return bar;
    }
    // 입력값을 영문·숫자로 제한한다.
    static void ascii(JTextField field, JLabel warning, int max) {
        Timer timer = new Timer(3000, e -> warning.setText(" ")); timer.setRepeats(false);
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override public void replace(FilterBypass fb, int start, int count, String value, AttributeSet attrs) throws BadLocationException {
                if (value == null) value = "";
                if (!value.matches("[A-Za-z0-9]*") || fb.getDocument().getLength() - count + value.length() > max) {
                    warning.setText("영문·숫자만 " + max + "자까지 입력하세요. 한/영 키를 확인하세요."); timer.restart(); return;
                }
                super.replace(fb, start, count, value, attrs);
            }
            @Override public void insertString(FilterBypass fb, int offset, String value, AttributeSet attrs) throws BadLocationException { replace(fb, offset, 0, value, attrs); }
        });
    }
    // 오래 걸리는 작업을 백그라운드에서 실행한다.
    static <T> void work(JFrame owner, String message, Callable<T> task, Consumer<T> done) {
        JDialog wait = new JDialog(owner, "처리 중", false); wait.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        wait.add(card(text(message))); wait.pack(); wait.setLocationRelativeTo(owner);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return task.call(); }
            @Override protected void done() {
                wait.dispose();
                try { done.accept(get()); }
                catch (Exception e) { error(e.getCause() == null ? e : e.getCause()); }
            }
        }.execute();
        wait.setVisible(true);
    }
    // 날짜 선택 달력을 만든다.
    static LocalDate calendar(JFrame owner, LocalDate initial) {
        JDialog dialog = new JDialog(owner, "시험일 선택", true); JPanel root = new JPanel(new BorderLayout(8, 8));
        JPanel dates = new JPanel(new GridLayout(0, 7, 4, 4)); JLabel heading = label("", 18);
        LocalDate[] month = {initial.withDayOfMonth(1)}, chosen = {null};
        Runnable draw = () -> {
            dates.removeAll(); heading.setText(month[0].getYear() + "년 " + month[0].getMonthValue() + "월");
            for (String day : new String[]{"일", "월", "화", "수", "목", "금", "토"}) dates.add(new JLabel(day, SwingConstants.CENTER));
            for (int i = 0; i < month[0].getDayOfWeek().getValue() % 7; i++) dates.add(new JLabel());
            for (int i = 1; i <= month[0].lengthOfMonth(); i++) {
                LocalDate date = month[0].withDayOfMonth(i); JButton b = button(String.valueOf(i), () -> { chosen[0] = date; dialog.dispose(); });
                b.setEnabled(!date.isBefore(LocalDate.now()) && !date.isAfter(LocalDate.now().plusDays(10000))); dates.add(b);
            }
            dates.revalidate(); dates.repaint(); dialog.pack();
        };
        root.add(row(button("<", () -> { month[0] = month[0].minusMonths(1); draw.run(); }), heading,
                button(">", () -> { month[0] = month[0].plusMonths(1); draw.run(); })), BorderLayout.NORTH);
        root.add(dates); root.setBorder(new EmptyBorder(16, 16, 16, 16)); dialog.add(root); draw.run(); dialog.setLocationRelativeTo(owner); dialog.setVisible(true); return chosen[0];
    }
    // 스크롤 가능한 본문 영역이다.
    static class View extends JPanel implements Scrollable {
        View(JPanel content) { super(new BorderLayout()); setBackground(BG); add(content, BorderLayout.NORTH); }
        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle r, int direction, int sign) { return 18; }
        public int getScrollableBlockIncrement(Rectangle r, int direction, int sign) { return Math.max(18, r.height - 36); }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
    // 오답 통계를 도넛 그래프로 그린다.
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
