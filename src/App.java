import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

    // 전체 프로그램 창: 로그인, 설정, 학습, 랭킹 화면 이동을 관리한다.
class App extends JFrame {
    final DB db;
    final Catalog catalog;
    final Scores scores;
    final Online online;
    String user = "";
    Profile profile = new Profile();
    QuizPanel quiz;
    final Map<String, String> rankPreview = new HashMap<>();
    static final String[] TYPES = {"어휘", "본문", "문법"};
    App(Path root, DB db, Catalog catalog) throws Exception {
        super("English Sync"); this.db = db; this.catalog = catalog;
        scores = new Scores(root.resolve("local-data")); online = new Online(root);
        setSize(1100, 810); setMinimumSize(new Dimension(970, 700)); setLocationRelativeTo(null);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { Ui.attempt(() -> go(() -> { db.close(); dispose(); })); }
        });
        login(false); setVisible(true);
        String saved = db.autoLogin(); if (!saved.isEmpty()) enter(saved);
    }
    // 진행 중인 퀴즈가 있을 때 확인한 뒤 다른 화면으로 이동한다.
    void go(Ui.Action action) throws Exception {
        if (quiz != null && !quiz.finished && JOptionPane.showConfirmDialog(this,
                "이미 푼 문제는 저장됩니다. 진행 중인 퀴즈를 나갈까요?", "학습 이동", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        if (quiz != null) quiz.stop(); quiz = null; action.run();
    }
    // 화면 본문과 왼쪽 메뉴를 배치하고 새로 그린다.
    void page(JPanel content, boolean nav) {
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Ui.BG);
        JScrollPane scroll = new JScrollPane(new Ui.View(content)); scroll.setBorder(null); scroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scroll, BorderLayout.CENTER); if (nav) root.add(sidebar(), BorderLayout.WEST);
        setContentPane(root); revalidate(); repaint();
        SwingUtilities.invokeLater(() -> scroll.getViewport().setViewPosition(new Point(0, 0)));
    }
    // 왼쪽 메뉴, D-day, 전체 진행률을 만든다.
    JPanel sidebar() {
        JPanel dday = Ui.card(Ui.label(profile.dday(), 35), Ui.text("시험까지\n" + profile.get("mode")));
        dday.setBackground(new Color(60, 91, 178));
        for (Component c : dday.getComponents()) {
            if (c instanceof JLabel) c.setForeground(Color.WHITE);
            if (c instanceof JTextArea) c.setForeground(Color.WHITE);
        }
        JPanel menu = Ui.column(dday);
        List<Question> all = catalog.selected(profile, ""); Map<String, String[]> progress = db.progress(user);
        int done = 0; for (Question q : all) if (solved(progress, q)) done++;
        Ui.add(menu, Ui.bar(done, all.size()));
        Ui.add(menu, Ui.text("전체 진행률 " + (all.isEmpty() ? 0 : done * 100 / all.size()) + "%"));
        Ui.add(menu, Ui.button("대시보드", () -> go(this::dashboard)));
        for (String type : TYPES) Ui.add(menu, Ui.button(type + " 학습", () -> go(() -> study(type))));
        Ui.add(menu, Ui.button("오답노트", () -> go(() -> mistakes("전체"))));
        Ui.add(menu, Ui.button("실전 랭킹 테스트", () -> go(this::rankTest)));
        Ui.add(menu, Ui.button("랭킹 보기", () -> go(() -> rankings(null))));
        JPanel bottom = Ui.column(
                Ui.button("모드 변경", () -> go(() -> days(Profile.unpack(profile.pack()), false))),
                Ui.button("범위 설정 변경", () -> go(this::settings)),
                Ui.button("로그아웃", () -> go(() -> { db.forget(user); user = ""; rankPreview.clear(); login(false); })));
        for (JPanel group : new JPanel[]{menu, bottom})
            for (Component c : group.getComponents()) if (c instanceof JButton) {
                c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
                c.setPreferredSize(new Dimension(190, 38));
            }
        JPanel side = new JPanel(new BorderLayout(0, 14));
        side.add(menu, BorderLayout.NORTH); side.add(bottom, BorderLayout.SOUTH);
        side.setBackground(new Color(242, 243, 247));
        side.setBorder(new javax.swing.border.EmptyBorder(24, 18, 16, 18));
        side.setPreferredSize(new Dimension(225, 700));
        return side;
    }
    // 회원가입 또는 로그인 입력 화면을 만든다.
    void login(boolean join) {
        JPanel page = Ui.page("English Sync", "시험까지 남은 시간에 맞춰, 오늘 공부할 영어를 정해요.");
        JTextField id = new JTextField(23); JPasswordField password = new JPasswordField(23); JLabel warning = new JLabel(" ");
        Ui.ascii(id, warning, 20); Ui.ascii(password, warning, 64);
        JCheckBox remember = new JCheckBox("자동 로그인 (개인 PC에서만, 7일)"); JCheckBox show = new JCheckBox("비밀번호 보기");
        char echo = password.getEchoChar(); show.addActionListener(e -> password.setEchoChar(show.isSelected() ? (char) 0 : echo));
        JPanel form = Ui.card(Ui.label(join ? "회원가입" : "로그인", 23), Ui.label("아이디", 14), id, Ui.label("비밀번호", 14), password, show,
                Ui.text("아이디: 영문·숫자 1~20자\n비밀번호: 영문과 숫자를 모두 포함한 4~64자"), warning);
        if (!join) Ui.add(form, remember);
        Ui.add(form, Ui.primary(join ? "가입하기" : "로그인", () -> {
            String name = id.getText(); char[] pass = password.getPassword();
            Ui.work(this, join ? "회원 정보를 저장하고 있어요." : "로그인 정보를 확인하고 있어요.", () -> {
                try { if (join) db.join(name, pass); else db.login(name, pass, remember.isSelected()); return name; }
                finally { Arrays.fill(pass, '\0'); }
            }, result -> Ui.attempt(() -> {
                if (join) { JOptionPane.showMessageDialog(this, "가입했습니다. 다시 로그인해 주세요."); login(false); }
                else enter(result);
            }));
        }));
        Ui.add(form, Ui.button(join ? "로그인으로 돌아가기" : "처음이라면 회원가입", () -> login(!join)));
        Ui.add(page, form); Ui.add(page, Ui.text("회원·오답은 이 컴퓨터에 저장됩니다. 다른 PC와 계정 자체가 동기화되는 방식은 아닙니다.")); page(page, false);
    }
    // 로그인 후 저장된 설정에 따라 처음 보여줄 화면을 결정한다.
    void enter(String name) throws Exception {
        user = name; profile = db.profile(user);
        if (catalog.book(profile.get("book")) == null || catalog.selected(profile, "").isEmpty()) settings();
        else if (profile.days() < 0) days(Profile.unpack(profile.pack()), true);
        else dashboard();
    }
    // 학교·교과서·단원 설정 화면을 연다.
    void settings() throws Exception { page(new SettingsPanel(this, Profile.unpack(profile.pack())), false); }
    // 시험일을 설정하고 D-day별 학습 모드를 선택한다.
    void days(Profile draft, boolean fetch) {
        JPanel p = Ui.page("시험일과 학습 모드", "STEP 2 / 2 · 남은 일수 또는 날짜를 입력하세요. 추천 모드는 직접 바꿀 수 있어요.");
        JSpinner count = new JSpinner(new SpinnerNumberModel((int) Math.max(0, Math.min(10000, draft.days())), 0, 10000, 1));
        JTextField date = new JTextField(LocalDate.now().plusDays((int) count.getValue()).toString(), 12);
        JRadioButton full = new JRadioButton("전 범위 꼼꼼"), cram = new JRadioButton("핵심 벼락치기");
        ButtonGroup group = new ButtonGroup(); group.add(full); group.add(cram); (draft.cram() ? cram : full).setSelected(true);
        JLabel recommend = new JLabel(), source = new JLabel("학사일정은 시험 시작일입니다. 실제 영어 시험일을 확인해 주세요.");
        JTextArea target = Ui.text(" "); target.setRows(3); target.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        Runnable preview = () -> {
            int d = (int) count.getValue(); draft.putText("exam", LocalDate.now().plusDays(d)); draft.putText("mode", cram.isSelected() ? "핵심 벼락치기" : "전 범위 꼼꼼");
            recommend.setText("추천: " + (d <= 7 ? "핵심 벼락치기" : "전 범위 꼼꼼") + " · D-7 이하면 핵심 모드를 추천해요.");
            StringJoiner goals = new StringJoiner(" · "); int seconds = 0;
            for (String type : TYPES) { List<Question> list = catalog.selected(draft, type); int n = draft.target(type, list.size()); goals.add(type + " " + n + "문제"); if (!list.isEmpty()) seconds += n * list.get(0).limit(); }
            target.setText("오늘 목표: " + goals + "\n풀이 제한시간 합계 약 " + (seconds + 59) / 60 + "분 + 해설·오답 복습 시간");
        };
        count.addChangeListener(e -> { int n = (int) count.getValue(); date.setText(LocalDate.now().plusDays(n).toString()); (n <= 7 ? cram : full).setSelected(true); preview.run(); });
        Ui.Action useDate = () -> {
            long d = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date.getText().trim()));
            if (d < 0 || d > 10000) throw new IllegalArgumentException("시험일은 오늘부터 10,000일 이내로 입력하세요.");
            count.setValue((int) d); preview.run();
        };
        date.addActionListener(e -> Ui.attempt(useDate)); full.addActionListener(e -> preview.run()); cram.addActionListener(e -> preview.run());
        Ui.Action load = () -> Ui.work(this, "나이스 학사일정에서 다음 시험을 찾고 있어요.", () -> online.exam(draft), result -> Ui.attempt(() -> {
            if (result == null) { source.setText("시험 일정이 없어요. 영어 시험일을 직접 입력하세요."); return; }
            date.setText(result[0]); useDate.run(); source.setText("나이스: " + result[0] + " · " + result[1] + " (직접 수정 가능)");
        }));
        Ui.add(p, Ui.card(Ui.label("시험까지 남은 일수", 18), Ui.row(Ui.label("D -", 25), count, Ui.label("일", 16), date,
                Ui.button("날짜 선택", () -> { LocalDate chosen = Ui.calendar(this, LocalDate.parse(draft.get("exam"))); if (chosen != null) { date.setText(chosen.toString()); useDate.run(); } }), Ui.button("날짜 적용", useDate)),
                Ui.button("학사일정 불러오기", load), source));
        Ui.add(p, Ui.card(recommend, full, Ui.text("시험 범위를 순서대로 학습해요. 유형별 전체 문제 수를 남은 일수로 나눠 오늘의 목표를 정해요."),
                cram, Ui.text("CSV에서 * 표시한 문제를 먼저 풀어요. 하루 목표는 어휘 최대 10개, 본문·문법 각 5개예요."), target));
        Ui.add(p, Ui.row(Ui.button("이전: 콘텐츠 설정", () -> page(new SettingsPanel(this, draft), false)), Ui.primary("이 모드로 학습 시작", () -> {
            count.commitEdit(); useDate.run(); db.save(user, draft); profile = draft; rankPreview.clear(); dashboard();
        }), Ui.button("취소", () -> { if (catalog.selected(profile, "").isEmpty()) login(false); else dashboard(); })));
        preview.run(); page(p, false);
        if (fetch && !draft.get("code").isEmpty() && !online.config.getProperty("neis.key", "").isBlank()) SwingUtilities.invokeLater(() -> Ui.attempt(load));
    }
    // 문제가 정답 처리된 상태인지 확인한다.
    static boolean solved(Map<String, String[]> progress, Question q) { return progress.containsKey(q.id) && progress.get(q.id)[1].equals("1"); }
    // 현재 선택한 교과서 범위에 해당하는 오답만 가져온다.
    List<String[]> currentMistakes() {
        Set<String> ids = new HashSet<>(); for (Question q : catalog.selected(profile, "")) ids.add(q.id);
        List<String[]> result = new ArrayList<>();
        for (String[] row : db.rows("SELECT qid,reason,seconds,average,chosen,choices FROM mistakes WHERE user=? ORDER BY rowid DESC", user)) if (ids.contains(row[0])) result.add(row);
        return result;
    }
    // 학교·학년·교과서 등 현재 학습 범위를 문자열로 만든다.
    String context() {
        Catalog.Book b = catalog.book(profile.get("book"));
        return profile.get("school") + " · " + profile.get("level") + " " + profile.get("grade") + "학년 · " + b.publisher + " (" + b.author + ") · " + profile.get("units").replace(";", ", ");
    }
    // 와이어프레임의 번호와 카드 구성을 유지하는 대시보드
    // 대시보드의 번호가 붙은 학습 순서 버튼을 만든다.
    JPanel dashboardStep(int number, String title, Ui.Action action) {
        JLabel badge = Ui.label(String.valueOf(number), 15);
        badge.setForeground(Color.WHITE);
        badge.setHorizontalAlignment(SwingConstants.CENTER);
        badge.setOpaque(true);
        badge.setBackground(new Color(57, 91, 220));
        badge.setPreferredSize(new Dimension(32, 32));
        JButton button = Ui.button(title, action);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBackground(Color.WHITE);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBackground(Color.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 221, 235)),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        row.add(badge, BorderLayout.WEST);
        row.add(button, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        return row;
    }
    // 오늘의 목표, 진행률, 오답 요약, 랭킹 카드를 보여준다.
    void dashboard() throws Exception {
        if (profile.days() < 0) { days(Profile.unpack(profile.pack()), true); return; }
        JPanel p = Ui.page(user + "님, 안녕하세요! 오늘도 화이팅하세요", profile.get("mode") + " · " + context());
        Ui.add(p, Ui.text(profile.days() == 0 ? "시험 당일이에요. 오늘은 아는 내용을 차분하게 확인해요." : "오늘 목표를 순서대로 진행해보세요."));
        Map<String, String[]> progress = db.progress(user);
        JPanel steps = Ui.column();
        JPanel cards = new JPanel(new GridLayout(1, 3, 12, 0)); cards.setOpaque(false);
        for (int i = 0; i < TYPES.length; i++) {
            String type = TYPES[i];
            List<Question> list = catalog.selected(profile, type);
            int done = 0, today = 0, goal = profile.target(type, list.size());
            for (Question q : list) if (solved(progress, q)) {
                done++;
                if (progress.get(q.id)[2].equals(LocalDate.now().toString())) today++;
            }
            boolean complete = !list.isEmpty() && (today >= goal || done == list.size());
            String stepText = (i == 0 ? "핵심 단어 " : i == 1 ? "핵심 본문 " : "문법 ")
                    + goal + "문제 " + (i == 0 ? "암기" : i == 1 ? "독해" : "학습") + " 퀴즈"
                    + (complete ? "    ✓ 완료" : "");
            if (i < 2) Ui.add(steps, dashboardStep(i + 1, stepText, () -> study(type)));
            JPanel tile = Ui.card(Ui.label(type + " 퀴즈" + (complete ? " ✓" : ""), 18),
                    Ui.label(done + "/" + list.size(), 23), Ui.bar(done, list.size()),
                    Ui.button(complete ? "다시 하기" : "시작하기", () -> study(type)));
            tile.setBackground(Color.WHITE);
            cards.add(tile);
        }
        List<String[]> wrong = currentMistakes();
        Ui.add(steps, dashboardStep(3, "오답 " + wrong.size() + "개 다시 풀기",
                () -> mistakes("전체")));
        Ui.add(steps, dashboardStep(4, "실전 랭킹 테스트 15문제"
                + (scores.completedToday(user, profile.scope()) ? "    ✓ 완료" : ""), this::rankTest));
        Ui.add(p, Ui.label("오늘의 맞춤 학습 순서", 19));
        Ui.add(p, steps);
        Ui.add(p, Ui.label("학습 콘텐츠", 19));
        Ui.add(p, cards);
        int[] counts = counts(wrong);
        Catalog.Book book = catalog.book(profile.get("book"));
        String school = myRank(scores.local(profile, book, true), user);
        String nation = myRank(scores.local(profile, book, false), user);
        JPanel summary = Ui.card(Ui.label("⑤  최근 오답 요약  →", 18),
                Ui.label("총 " + wrong.size() + "개", 22),
                Ui.text("개념 미숙 " + counts[0] + " · 기초 암기 부족 " + counts[1] + " · 시간 초과 " + counts[2]),
                Ui.button("오답노트 열기", () -> mistakes("전체")));
        JPanel rivals = Ui.card(Ui.label("⑥  라이벌 랭킹  →", 18),
                Ui.text("우리 학교 " + school + "\n전국 동일 출판사 " + nation),
                Ui.text("온라인: " + rankPreview.getOrDefault(profile.scope(), "랭킹 보기에서 조회해 주세요.")),
                Ui.button("랭킹 보기", () -> rankings(null)));
        summary.setBackground(new Color(255, 228, 231));
        rivals.setBackground(new Color(221, 248, 232));
        JPanel bottom = new JPanel(new GridLayout(1, 2, 14, 0));
        bottom.setOpaque(false);
        bottom.add(summary); bottom.add(rivals);
        Ui.add(p, bottom);
        Ui.add(p, Ui.text("샘플출판사의 문제는 직접 만든 예제이며 실제 교과서 내용이 아닙니다."));
        page(p, true);
    }
    // 랭킹 목록에서 현재 사용자의 순위를 찾는다.
    static String myRank(List<String[]> rows, String id) { for (String[] r : rows) if (r[1].equals(id)) return r[0] + "위"; return "기록 없음"; }
    // 오답을 원인별로 세어 그래프와 요약에 사용한다.
    static int[] counts(List<String[]> rows) {
        int[] c = new int[3]; for (String[] r : rows) c[r[1].equals("개념 미숙") ? 0 : r[1].equals("기초 암기 부족") ? 1 : 2]++; return c;
    }
    // 선택한 유형에서 아직 안 푼 문제를 우선 출제한다.
    void study(String type) {
        List<Question> list = catalog.selected(profile, type); Map<String, String[]> progress = db.progress(user);
        List<Question> pending = new ArrayList<>(); for (Question q : list) if (!solved(progress, q)) pending.add(q);
        if (!pending.isEmpty()) list = pending;
        if (profile.cram()) list.sort(Comparator.comparing(q -> !q.star));
        if (list.isEmpty()) { JOptionPane.showMessageDialog(this, "이 범위에는 " + type + " 문제가 없습니다."); return; }
        int goal = profile.target(type, catalog.selected(profile, type).size());
        startQuiz(new ArrayList<>(list.subList(0, Math.min(goal, list.size()))), "학습", null);
    }
    // 어휘·본문·문법에서 각 5개씩 골라 15문제 실전 테스트를 만든다.
    void rankTest() {
        List<Question> test = new ArrayList<>();
        for (String type : TYPES) {
            List<Question> list = catalog.selected(profile, type);
            if (list.size() < 5) { JOptionPane.showMessageDialog(this, "랭킹 테스트에는 유형별 5문제씩 필요해요. " + type + " 문제는 현재 " + list.size() + "개입니다. 범위를 늘려 주세요."); return; }
            Collections.shuffle(list); test.addAll(list.subList(0, 5));
        }
        Collections.shuffle(test); startQuiz(test, "랭킹", null);
    }
    // 퀴즈 화면을 만들고 타이머를 시작한다.
    void startQuiz(List<Question> list, String mode, List<String> fixedChoices) {
        QuizPanel next = new QuizPanel(this, list, mode, fixedChoices); quiz = next; page(next, true); next.begin();
    }
    // 퀴즈 결과를 처리하고 일반 학습 또는 랭킹 화면으로 이동한다.
    void finishQuiz(String mode, int correct, int total) throws Exception {
        if (quiz != null) quiz.finished = true;
        if (mode.equals("오답")) { quiz = null; mistakes("전체"); return; }
        if (!mode.equals("랭킹")) {
            quiz = null; JOptionPane.showMessageDialog(this, "학습 완료! " + total + "문제 중 " + correct + "문제 정답입니다.\n틀린 문제는 오답노트에서 다시 풀어 보세요."); dashboard(); return;
        }
        String[] old = scores.previous(user, profile.scope());
        String[] result = scores.add(user, profile, catalog.book(profile.get("book")), correct, total);
        String difference = old == null ? "첫 기록" : "이전 동일 범위 대비 " + String.format("%+d점", Integer.parseInt(result[9]) - Integer.parseInt(old[9]));
        quiz = null; rankings(result[9] + "/100점 · 정답 " + correct + "/" + total + " · " + difference);
    }
    // 오답 목록과 해설, 다시 풀기 기능을 보여준다.
    void mistakes(String filter) throws Exception {
        JPanel p = Ui.page("오답노트", context()); List<String[]> all = currentMistakes(); int[] c = counts(all);
        Ui.add(p, Ui.card(Ui.row(new Ui.Donut(c), Ui.text("총 " + all.size() + "개 · 개념 미숙 " + c[0] + " · 기초 암기 부족 " + c[1] + " · 시간 초과 " + c[2])),
                Ui.text("풀이 시간에 따른 원인 추정입니다. 실제 원인과 다를 수 있어요. 평균은 같은 유형의 이전 응답을 기준으로 해요.")));
        JPanel filters = Ui.row(); for (String s : new String[]{"전체", "개념 미숙", "기초 암기 부족", "시간 초과"}) filters.add(Ui.button(s, () -> mistakes(s))); Ui.add(p, filters);
        Map<String, Question> map = new HashMap<>(); for (Question q : catalog.selected(profile, "")) map.put(q.id, q);
        int shown = 0;
        for (String[] r : all) {
            if (!filter.equals("전체") && !r[1].equals(filter)) continue;
            Question q = map.get(r[0]); shown++;
            JTextArea explanation = Ui.text("정답: " + q.answer + "\n해설: " + q.explanation + "\n" + Question.advice(r[1])); explanation.setVisible(false);
            JPanel card = Ui.card(Ui.label(q.unit + " · " + q.type + " · " + r[1], 16), Ui.text(q.text),
                    Ui.text(String.format("내 답: %s · 풀이 %.1f초 / 이전 평균 %.1f초 / 제한 %d초", r[4].isEmpty() ? "미선택" : r[4], Double.parseDouble(r[2]), Double.parseDouble(r[3]), q.limit())));
            JButton toggle = Ui.button("해설 보기", () -> {});
            toggle.addActionListener(e -> { explanation.setVisible(!explanation.isVisible()); toggle.setText(explanation.isVisible() ? "해설 닫기" : "해설 보기"); card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height)); card.revalidate(); p.revalidate(); p.repaint(); });
            Ui.add(card, Ui.row(toggle, Ui.primary("다시 풀기", () -> startQuiz(Collections.singletonList(q), "오답", Arrays.asList(Csv.parse(r[5]).get(0)))))); Ui.add(card, explanation);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height)); Ui.add(p, card);
        }
        if (shown == 0) Ui.add(p, Ui.card(Ui.text("이 분류에는 오답이 없어요. 맞힌 문제는 오답노트에서 자동으로 지워집니다."))); page(p, true);
    }
    JComponent rankTable(List<String[]> rows, String myId) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"순위", "이름", "점수"}, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        for (String[] r : rows) model.addRow(new String[]{r[0] + "위", r[1].equals(myId) ? user + " (나)" : r[2], r[3] + "점"});
        JTable table = new JTable(model); table.setRowHeight(37); table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int r, int c) {
                Component item = super.getTableCellRendererComponent(t, value, selected, focus, r, c);
                item.setBackground(rows.get(r)[1].equals(myId) ? new Color(231, 235, 255) : Color.WHITE); item.setForeground(Ui.INK);
                item.setFont(t.getFont().deriveFont(Integer.parseInt(rows.get(r)[0]) <= 3 ? Font.BOLD : Font.PLAIN)); return item;
            }
        });
        JScrollPane scroll = new JScrollPane(table); scroll.setPreferredSize(new Dimension(700, 260)); return scroll;
    }
    // 로컬·온라인 랭킹 화면을 보여준다.
    void rankings(String result) throws Exception {
        Catalog.Book book = catalog.book(profile.get("book")); JPanel p = Ui.page("라이벌 랭킹", "개인별 최고 점수 · 동점은 공동 순위 · 다른 사람의 아이디는 일부만 표시해요.");
        if (result != null) Ui.add(p, Ui.card(Ui.label("실전 랭킹 테스트 결과", 18), Ui.label(result, 19)));
        JLabel status = new JLabel("현재 표시: 이 컴퓨터에 저장된 기록만 (온라인 전체 순위 아님)"); JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("우리 학교 " + profile.get("grade") + "학년", rankTable(scores.local(profile, book, true), user));
        tabs.addTab("전국 동일 출판사 " + profile.get("grade") + "학년", rankTable(scores.local(profile, book, false), user));
        Ui.Action refresh = () -> Ui.work(this, "온라인 순위를 불러오고 있어요. 연결에 실패해도 로컬 기록은 남습니다.", () -> {
            List<List<String[]>> both = new ArrayList<>(); both.add(online.ranking(db, user, profile, book, true)); both.add(online.ranking(db, user, profile, book, false)); return both;
        }, both -> {
            String id = db.rows("SELECT cloud_id FROM users WHERE id=?", user).get(0)[0];
            tabs.setComponentAt(0, rankTable(both.get(0), id)); tabs.setComponentAt(1, rankTable(both.get(1), id));
            status.setText("현재 표시: Supabase 온라인 기록 · 상위 50위와 내 순위");
            rankPreview.put(profile.scope(), "우리 학교 " + myRank(both.get(0), id) + " · 동일 출판사 " + myRank(both.get(1), id));
        });
        long pending = 0; for (String[] r : scores.all()) if (r[1].equals(user) && r[13].isEmpty()) pending++;
        Ui.add(p, status); Ui.add(p, tabs);
        Ui.add(p, Ui.text("미전송 기록 " + pending + "개 · 업로드 전에는 온라인 랭킹에 반영되지 않습니다.\n수동 입력 학교는 이름이 같은 학교를 구분하지 못할 수 있어요. 실제 학교 검색을 권장합니다."));
        Ui.add(p, Ui.row(Ui.button("온라인 순위 조회", refresh), Ui.primary("내 미전송 기록 업로드", () -> {
            if (JOptionPane.showConfirmDialog(this, "익명 표시 아이디, 학교, 학년, 출판사, 시험 범위, 점수 기록을 Supabase로 보낼까요?\n실명과 비밀번호는 보내지 않습니다.", "온라인 랭킹 참여", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Ui.work(this, "미전송 점수를 저장하고 있어요.", () -> online.sync(db, scores, user), n -> Ui.attempt(() -> { JOptionPane.showMessageDialog(this, n + "개 기록을 전송했습니다."); refresh.run(); }));
        })));
        Ui.add(p, Ui.row(Ui.button("다시 도전하기", this::rankTest), Ui.primary("학습 마무리", this::dashboard))); page(p, true);
    }
}
