// 로그인, 회원가입, 메인 화면과 화면 이동
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

    // 전체 화면 관리
class MainWindow extends JFrame {
    final Database db;
    final TextbookManager catalog;
    final ScoreManager scores;
    final OnlineService online;
    String user = "";
    StudyProfile profile = new StudyProfile();
    QuizScreen quiz;
    final Map<String, String> rankPreview = new HashMap<>();
    static final String[] TYPES = {"어휘", "본문", "문법"};
    // MainWindow 기능
    MainWindow(Path root, Database db, TextbookManager catalog) throws Exception {
        super("English Sync"); // 창 제목
        this.db = db; // DB 저장
        this.catalog = catalog; // 교과서 데이터 저장
        scores = new ScoreManager(root.resolve("local-data")); // 점수 관리 준비
        online = new OnlineService(root); // 나이스와 온라인 랭킹 준비
        setSize(1100, 810); // 창 크기
        setMinimumSize(new Dimension(970, 700)); // 최소 창 크기
        setLocationRelativeTo(null); // 화면 가운데 배치
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        // addWindowListener 기능
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { Design.attempt(() -> go(() -> { db.close(); dispose(); })); }
        });
        login(false); // 로그인 화면 표시
        setVisible(true); // 창 보이기
        String saved = db.autoLogin(); // 자동 로그인 정보 가져오기
        if (!saved.isEmpty()) {
            enter(saved); // 로그인 유지 중이면 메인으로 이동
        }
    }
    // 퀴즈 중에 이동할 때 확인
    void go(Design.Action action) throws Exception {
        if (quiz != null && !quiz.finished) { // 퀴즈가 진행 중이면
            int choice = JOptionPane.showConfirmDialog(this,
                    "이미 푼 문제는 저장됩니다. 진행 중인 퀴즈를 나갈까요?",
                    "학습 이동", JOptionPane.YES_NO_OPTION); // 이동 여부 확인
            if (choice != JOptionPane.YES_OPTION) {
                return; // 이동 취소
            }
        }
        if (quiz != null) {
            quiz.stop(); // 진행 중인 타이머 정지
        }
        quiz = null; // 퀴즈 화면 정보 비우기
        action.run(); // 선택한 화면으로 이동
    }
    // 화면 바꾸기
    void page(JPanel content, boolean nav) {
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Design.BG); // 화면 요소를 넣을 패널 생성
        JScrollPane scroll = new JScrollPane(new Design.View(content)); scroll.setBorder(null); scroll.getVerticalScrollBar().setUnitIncrement(18);
        root.add(scroll, BorderLayout.CENTER); // 가운데 내용 추가
        if (nav) {
            root.add(sidebar(), BorderLayout.WEST); // 왼쪽 메뉴 추가
        }
        setContentPane(root); // 현재 화면 교체
        revalidate(); // 화면 배치 다시 계산
        repaint(); // 화면 다시 표시
        SwingUtilities.invokeLater(() -> scroll.getViewport().setViewPosition(new Point(0, 0)));
    }
    // 왼쪽 메뉴 만들기
    JPanel sidebar() {
        JPanel dday = Design.card(Design.label(profile.dday(), 35), Design.text("시험까지\n" + profile.get("mode"))); // 저장된 값 가져오기
        dday.setBackground(new Color(60, 91, 178));
        for (Component c : dday.getComponents()) {
            if (c instanceof JLabel) c.setForeground(Color.WHITE);
            if (c instanceof JTextArea) c.setForeground(Color.WHITE);
        }
        JPanel menu = Design.column(dday);
        List<Question> all = catalog.selected(profile, ""); Map<String, String[]> progress = db.progress(user);
        int done = 0; // 푼 문제 개수
        for (Question q : all) { // 문제 하나씩 확인
            if (solved(progress, q)) {
                done++; // 푼 문제 개수 증가
            }
        }
        Design.add(menu, Design.bar(done, all.size())); // 학습 진행률 막대 추가
        int percent = 0; // 전체 진행률
        if (!all.isEmpty()) {
            percent = done * 100 / all.size(); // 푼 문제 비율 계산
        }
        Design.add(menu, Design.text("전체 진행률 " + percent + "%")); // 진행률 표시
        Design.add(menu, Design.button("대시보드", () -> go(this::dashboard))); // 대시보드 이동 버튼
        for (String type : TYPES) { // 학습 유형 하나씩 확인
            Design.add(menu, Design.button(type + " 학습", () -> go(() -> study(type)))); // 학습 버튼 추가
        }
        Design.add(menu, Design.button("오답노트", () -> go(() -> mistakes("전체")))); // 오답노트 이동 버튼
        Design.add(menu, Design.button("실전 랭킹 테스트", () -> go(this::rankTest))); // 실전 테스트 이동 버튼
        Design.add(menu, Design.button("랭킹 보기", () -> go(() -> rankings(null)))); // 랭킹 화면 이동 버튼
        JPanel bottom = Design.column(
                Design.button("모드 변경", () -> go(() -> days(StudyProfile.unpack(profile.pack()), false))),
                Design.button("범위 설정 변경", () -> go(this::settings)),
                Design.button("로그아웃", () -> go(() -> { db.forget(user); user = ""; rankPreview.clear(); login(false); }))); // 목록 비우기
        for (JPanel group : new JPanel[]{menu, bottom})
            for (Component c : group.getComponents()) if (c instanceof JButton) {
                c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
                c.setPreferredSize(new Dimension(190, 38));
            }
        JPanel side = new JPanel(new BorderLayout(0, 14)); // 화면 요소를 넣을 패널 생성
        side.add(menu, BorderLayout.NORTH); side.add(bottom, BorderLayout.SOUTH); // 패널에 항목 추가
        side.setBackground(new Color(242, 243, 247));
        side.setBorder(new javax.swing.border.EmptyBorder(24, 18, 16, 18));
        side.setPreferredSize(new Dimension(225, 700));
        return side;
    }
    // 로그인 / 회원가입 화면
    void login(boolean join) {
        JPanel page = Design.page("English Sync", "시험까지 남은 시간에 맞춰, 오늘 공부할 영어를 정해요.");
        JTextField id = new JTextField(23); JPasswordField password = new JPasswordField(23); JLabel warning = new JLabel(" "); // 화면에 보여줄 글자 생성
        Design.ascii(id, warning, 20); Design.ascii(password, warning, 64);
        JCheckBox remember = new JCheckBox("자동 로그인 (개인 PC에서만, 7일)"); JCheckBox show = new JCheckBox("비밀번호 보기"); // 체크해서 항목 선택
        char echo = password.getEchoChar(); show.addActionListener(e -> password.setEchoChar(show.isSelected() ? (char) 0 : echo)); // 버튼을 누르면 실행할 기능 연결
        JPanel form = Design.card(Design.label(join ? "회원가입" : "로그인", 23), Design.label("아이디", 14), id, Design.label("비밀번호", 14), password, show,
                Design.text("아이디: 영문·숫자 1~20자\n비밀번호: 영문과 숫자를 모두 포함한 4~64자"), warning);
        if (!join) { // 로그인 화면이면
            Design.add(form, remember); // 자동 로그인 체크박스 추가
        }
        Design.add(form, Design.primary(join ? "가입하기" : "로그인", () -> {
            String name = id.getText(); char[] pass = password.getPassword(); // 입력한 글자 가져오기
            Design.work(this, join ? "회원 정보를 저장하고 있어요." : "로그인 정보를 확인하고 있어요.", () -> {
                try { if (join) db.join(name, pass); else db.login(name, pass, remember.isSelected()); return name; }
                finally { Arrays.fill(pass, '\0'); }
            }, result -> Design.attempt(() -> {
                if (join) { JOptionPane.showMessageDialog(this, "가입했습니다. 다시 로그인해 주세요."); login(false); }
                else enter(result);
            }));
        }));
        Design.add(form, Design.button(join ? "로그인으로 돌아가기" : "처음이라면 회원가입", () -> login(!join))); // 화면에 항목 추가
        Design.add(page, form); // 로그인 입력 영역 추가
        Design.add(page, Design.text("회원·오답은 이 컴퓨터에 저장됩니다. 다른 PC와 계정 자체가 동기화되는 방식은 아닙니다.")); // 저장 안내
        page(page, false); // 로그인 화면 표시
    }
    // 로그인 후 화면 선택
    void enter(String name) throws Exception {
        user = name; profile = db.profile(user);
        if (catalog.book(profile.get("book")) == null || catalog.selected(profile, "").isEmpty()) {
            settings(); // 학습 설정 화면
        } else if (profile.days() < 0) {
            days(StudyProfile.unpack(profile.pack()), true); // 시험일 다시 설정
        } else {
            dashboard(); // 대시보드 이동
        }
    }
    // 교과서 설정 화면
    void settings() throws Exception { page(new StudySettings(this, StudyProfile.unpack(profile.pack())), false); }
    // 시험일이랑 공부 모드 설정
    void days(StudyProfile draft, boolean fetch) {
        JPanel p = Design.page("시험일과 학습 모드", "STEP 2 / 2 · 남은 일수 또는 날짜를 입력하세요. 추천 모드는 직접 바꿀 수 있어요.");
        JSpinner count = new JSpinner(new SpinnerNumberModel((int) Math.max(0, Math.min(10000, draft.days())), 0, 10000, 1));
        JTextField date = new JTextField(LocalDate.now().plusDays((int) count.getValue()).toString(), 12); // 글자 입력창 생성
        JRadioButton full = new JRadioButton("전 범위 꼼꼼"), cram = new JRadioButton("핵심 벼락치기");
        ButtonGroup group = new ButtonGroup(); group.add(full); group.add(cram); (draft.cram() ? cram : full).setSelected(true); // 패널에 항목 추가
        JLabel recommend = new JLabel(), source = new JLabel("학사일정은 시험 시작일입니다. 실제 영어 시험일을 확인해 주세요."); // 화면에 보여줄 글자 생성
        JTextArea target = Design.text(" "); target.setRows(3); target.setMaximumSize(new Dimension(Integer.MAX_VALUE, 72));
        Runnable preview = () -> {
            int d = (int) count.getValue(); draft.putText("exam", LocalDate.now().plusDays(d)); draft.putText("mode", cram.isSelected() ? "핵심 벼락치기" : "전 범위 꼼꼼"); // 체크 여부 확인
            recommend.setText("추천: " + (d <= 7 ? "핵심 벼락치기" : "전 범위 꼼꼼") + " · D-7 이하면 핵심 모드를 추천해요.");
            StringJoiner goals = new StringJoiner(" · "); int seconds = 0;
            for (String type : TYPES) { List<Question> list = catalog.selected(draft, type); int n = draft.target(type, list.size()); goals.add(type + " " + n + "문제"); if (!list.isEmpty()) seconds += n * list.get(0).limit(); }
            target.setText("오늘 목표: " + goals + "\n풀이 제한시간 합계 약 " + (seconds + 59) / 60 + "분 + 해설·오답 복습 시간");
        };
        count.addChangeListener(e -> { int n = (int) count.getValue(); date.setText(LocalDate.now().plusDays(n).toString()); (n <= 7 ? cram : full).setSelected(true); preview.run(); });
        Design.Action useDate = () -> {
            long d = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date.getText().trim())); // 입력한 글자 가져오기
            if (d < 0 || d > 10000) throw new IllegalArgumentException("시험일은 오늘부터 10,000일 이내로 입력하세요.");
            count.setValue((int) d); preview.run();
        };
        date.addActionListener(e -> Design.attempt(useDate)); full.addActionListener(e -> preview.run()); cram.addActionListener(e -> preview.run()); // 버튼을 누르면 실행할 기능 연결
        Design.Action load = () -> Design.work(this, "나이스 학사일정에서 다음 시험을 찾고 있어요.", () -> online.exam(draft), result -> Design.attempt(() -> {
            if (result == null) { source.setText("시험 일정이 없어요. 영어 시험일을 직접 입력하세요."); return; }
            date.setText(result[0]); useDate.run(); source.setText("나이스: " + result[0] + " · " + result[1] + " (직접 수정 가능)");
        }));
        Design.add(p, Design.card(Design.label("시험까지 남은 일수", 18), Design.row(Design.label("D -", 25), count, Design.label("일", 16), date,
                Design.button("날짜 선택", () -> { LocalDate chosen = Design.calendar(this, LocalDate.parse(draft.get("exam"))); if (chosen != null) { date.setText(chosen.toString()); useDate.run(); } }), Design.button("날짜 적용", useDate)),
                Design.button("학사일정 불러오기", load), source));
        Design.add(p, Design.card(recommend, full, Design.text("시험 범위를 순서대로 학습해요. 유형별 전체 문제 수를 남은 일수로 나눠 오늘의 목표를 정해요."),
                cram, Design.text("CSV에서 * 표시한 문제를 먼저 풀어요. 하루 목표는 어휘 최대 10개, 본문·문법 각 5개예요."), target));
        Design.add(p, Design.row(Design.button("이전: 콘텐츠 설정", () -> page(new StudySettings(this, draft), false)), Design.primary("이 모드로 학습 시작", () -> {
            count.commitEdit(); useDate.run(); db.save(user, draft); profile = draft; rankPreview.clear(); dashboard(); // 목록 비우기
        }), Design.button("취소", () -> { if (catalog.selected(profile, "").isEmpty()) login(false); else dashboard(); })));
        preview.run(); page(p, false);
        if (fetch && !draft.get("code").isEmpty() && !online.config.getProperty("neis.key", "").isBlank()) SwingUtilities.invokeLater(() -> Design.attempt(load)); // 설정값 가져오기
    }
    // 푼 문제인지 확인
    static boolean solved(Map<String, String[]> progress, Question q) { return progress.containsKey(q.id) && progress.get(q.id)[1].equals("1"); }
    // 현재 범위 오답 가져오기
    List<String[]> currentMistakes() {
        Set<String> ids = new HashSet<>(); for (Question q : catalog.selected(profile, "")) ids.add(q.id); // 패널에 항목 추가
        List<String[]> result = new ArrayList<>();
        for (String[] row : db.rows("SELECT qid,reason,seconds,average,chosen,choices FROM mistakes WHERE user=? ORDER BY rowid DESC", user)) {
            if (ids.contains(row[0])) {
                result.add(row); // 현재 범위의 오답만 추가
            }
        }
        return result;
    }
    // 현재 공부 범위 표시
    String context() {
        TextbookManager.Book b = catalog.book(profile.get("book")); // 저장된 값 가져오기
        return profile.get("school") + " · " + profile.get("level") + " " + profile.get("grade") + "학년 · " + b.publisher + " (" + b.author + ") · " + profile.get("units").replace(";", ", "); // 저장된 값 가져오기
    }
    // 대시보드 디자인
    // 학습 순서 버튼 만들기
    JPanel dashboardStep(int number, String title, Design.Action action) {
        JLabel badge = Design.label(String.valueOf(number), 15);
        badge.setForeground(Color.WHITE);
        badge.setHorizontalAlignment(SwingConstants.CENTER);
        badge.setOpaque(true);
        badge.setBackground(new Color(57, 91, 220));
        badge.setPreferredSize(new Dimension(32, 32));
        JButton button = Design.button(title, action);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setBackground(Color.WHITE);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel row = new JPanel(new BorderLayout(12, 0)); // 화면 요소를 넣을 패널 생성
        row.setBackground(Color.WHITE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(215, 221, 235)),
                BorderFactory.createEmptyBorder(6, 12, 6, 12)));
        row.add(badge, BorderLayout.WEST); // 패널에 항목 추가
        row.add(button, BorderLayout.CENTER); // 패널에 항목 추가
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        return row;
    }
    // 메인 대시보드
    void dashboard() throws Exception {
        if (profile.days() < 0) { days(StudyProfile.unpack(profile.pack()), true); return; }
        JPanel p = Design.page(user + "님, 안녕하세요! 오늘도 화이팅하세요", profile.get("mode") + " · " + context()); // 저장된 값 가져오기
        Design.add(p, Design.text(profile.days() == 0 ? "시험 당일이에요. 오늘은 아는 내용을 차분하게 확인해요." : "오늘 목표를 순서대로 진행해보세요.")); // 화면에 항목 추가
        Map<String, String[]> progress = db.progress(user);
        JPanel steps = Design.column();
        JPanel cards = new JPanel(new GridLayout(1, 3, 12, 0)); cards.setOpaque(false); // 화면 요소를 넣을 패널 생성
        for (int i = 0; i < TYPES.length; i++) {
            String type = TYPES[i];
            List<Question> list = catalog.selected(profile, type);
            int done = 0, today = 0, goal = profile.target(type, list.size());
            for (Question q : list) if (solved(progress, q)) {
                done++;
                if (progress.get(q.id)[2].equals(LocalDate.now().toString())) today++; // 저장된 값 가져오기
            }
            boolean complete = !list.isEmpty() && (today >= goal || done == list.size());
            String stepText = (i == 0 ? "핵심 단어 " : i == 1 ? "핵심 본문 " : "문법 ")
                    + goal + "문제 " + (i == 0 ? "암기" : i == 1 ? "독해" : "학습") + " 퀴즈"
                    + (complete ? "    ✓ 완료" : "");
            if (i < 2) Design.add(steps, dashboardStep(i + 1, stepText, () -> study(type))); // 화면에 항목 추가
            JPanel tile = Design.card(Design.label(type + " 퀴즈" + (complete ? " ✓" : ""), 18),
                    Design.label(done + "/" + list.size(), 23), Design.bar(done, list.size()),
                    Design.button(complete ? "다시 하기" : "시작하기", () -> study(type)));
            tile.setBackground(Color.WHITE);
            cards.add(tile); // 패널에 항목 추가
        }
        List<String[]> wrong = currentMistakes();
        Design.add(steps, dashboardStep(3, "오답 " + wrong.size() + "개 다시 풀기",
                () -> mistakes("전체")));
        Design.add(steps, dashboardStep(4, "실전 랭킹 테스트 15문제"
                + (scores.completedToday(user, profile.scope()) ? "    ✓ 완료" : ""), this::rankTest));
        Design.add(p, Design.label("오늘의 맞춤 학습 순서", 19)); // 화면에 항목 추가
        Design.add(p, steps); // 오늘의 학습 순서 표시
        Design.add(p, Design.label("학습 콘텐츠", 19)); // 화면에 항목 추가
        Design.add(p, cards); // 유형별 학습 카드 표시
        int[] counts = counts(wrong);
        TextbookManager.Book book = catalog.book(profile.get("book")); // 저장된 값 가져오기
        String school = myRank(scores.local(profile, book, true), user);
        String nation = myRank(scores.local(profile, book, false), user);
        JPanel summary = Design.card(Design.label("⑤  최근 오답 요약  →", 18),
                Design.label("총 " + wrong.size() + "개", 22),
                Design.text("개념 미숙 " + counts[0] + " · 기초 암기 부족 " + counts[1] + " · 시간 초과 " + counts[2]),
                Design.button("오답노트 열기", () -> mistakes("전체")));
        JPanel rivals = Design.card(Design.label("⑥  라이벌 랭킹  →", 18),
                Design.text("우리 학교 " + school + "\n전국 동일 출판사 " + nation),
                Design.text("온라인: " + rankPreview.getOrDefault(profile.scope(), "랭킹 보기에서 조회해 주세요.")),
                Design.button("랭킹 보기", () -> rankings(null)));
        summary.setBackground(new Color(255, 228, 231));
        rivals.setBackground(new Color(221, 248, 232));
        JPanel bottom = new JPanel(new GridLayout(1, 2, 14, 0)); // 화면 요소를 넣을 패널 생성
        bottom.setOpaque(false);
        bottom.add(summary); bottom.add(rivals); // 패널에 항목 추가
        Design.add(p, bottom); // 요약 카드 영역 추가
        Design.add(p, Design.text("샘플출판사의 문제는 직접 만든 예제이며 실제 교과서 내용이 아닙니다.")); // 화면에 항목 추가
        page(p, true);
    }
    // 내 순위 찾기
    static String myRank(List<String[]> rows, String id) { // 내 순위 찾기
        for (String[] r : rows) { // 랭킹 하나씩 확인
            if (r[1].equals(id)) {
                return r[0] + "위"; // 내 순위 가져오기
            }
        }
        return "기록 없음"; // 내 점수가 없을 때
    }
    // 오답 종류별 개수 세기
    static int[] counts(List<String[]> rows) {
        int[] c = new int[3]; // 오답 원인별 개수
        for (String[] r : rows) { // 오답 하나씩 확인
            switch (r[1]) { // 오답 원인 구분
                case "개념 미숙":
                    c[0]++; // 개념 미숙
                    break;
                case "기초 암기 부족":
                    c[1]++; // 암기 부족
                    break;
                default:
                    c[2]++; // 시간 초과 등 나머지
            }
        }
        return c; // 오답 개수 가져오기
    }
    // 안 푼 문제부터 출제
    void study(String type) {
        List<Question> list = catalog.selected(profile, type); Map<String, String[]> progress = db.progress(user);
        List<Question> pending = new ArrayList<>(); // 아직 안 푼 문제 목록
        for (Question q : list) {
            if (!solved(progress, q)) {
                pending.add(q); // 안 푼 문제 추가
            }
        }
        if (!pending.isEmpty()) {
            list = pending; // 안 푼 문제 먼저 사용
        }
        if (profile.cram()) { // 벼락치기 모드이면
            List<Question> ordered = new ArrayList<>(); // 핵심 문제를 먼저 넣을 목록
            for (Question q : list) {
                if (q.star) {
                    ordered.add(q); // 핵심 문제 먼저 추가
                }
            }
            for (Question q : list) {
                if (!q.star) {
                    ordered.add(q); // 일반 문제 나중에 추가
                }
            }
            list = ordered; // 정리한 문제 목록 사용
        }
        if (list.isEmpty()) { // 문제가 없으면
            JOptionPane.showMessageDialog(this, "이 범위에는 " + type + " 문제가 없습니다.");
            return;
        }
        int goal = profile.target(type, catalog.selected(profile, type).size());
        startQuiz(new ArrayList<>(list.subList(0, Math.min(goal, list.size()))), "학습", null);
    }
    // 실전 테스트 15문제 만들기
    void rankTest() {
        List<Question> test = new ArrayList<>();
        for (String type : TYPES) {
            List<Question> list = catalog.selected(profile, type);
            if (list.size() < 5) { JOptionPane.showMessageDialog(this, "랭킹 테스트에는 유형별 5문제씩 필요해요. " + type + " 문제는 현재 " + list.size() + "개입니다. 범위를 늘려 주세요."); return; }
            Collections.shuffle(list); test.addAll(list.subList(0, 5)); // 문제 순서 섞기
        }
        Collections.shuffle(test); // 실전 테스트 문제 순서 섞기
        startQuiz(test, "랭킹", null); // 실전 테스트 시작
    }
    // 퀴즈 시작
    void startQuiz(List<Question> list, String mode, List<String> fixedChoices) {
        QuizScreen next = new QuizScreen(this, list, mode, fixedChoices); // 퀴즈 화면 만들기
        quiz = next; // 현재 퀴즈 저장
        page(next, true); // 퀴즈 화면 표시
        next.begin(); // 타이머 시작
    }
    // 퀴즈 끝나면 결과 처리
    void finishQuiz(String mode, int correct, int total) throws Exception {
        if (quiz != null) { // 퀴즈 화면이 있으면
            quiz.finished = true; // 퀴즈 완료 표시
        }
        if (mode.equals("오답")) { quiz = null; mistakes("전체"); return; }
        if (!mode.equals("랭킹")) {
            quiz = null; JOptionPane.showMessageDialog(this, "학습 완료! " + total + "문제 중 " + correct + "문제 정답입니다.\n틀린 문제는 오답노트에서 다시 풀어 보세요."); dashboard(); return;
        }
        String[] old = scores.previous(user, profile.scope());
        String[] result = scores.add(user, profile, catalog.book(profile.get("book")), correct, total); // 실전 테스트 점수 저장
        String difference = old == null ? "첫 기록" : "이전 동일 범위 대비 " + String.format("%+d점", Integer.parseInt(result[9]) - Integer.parseInt(old[9]));
        quiz = null; rankings(result[9] + "/100점 · 정답 " + correct + "/" + total + " · " + difference);
    }
    // 오답노트 화면
    void mistakes(String filter) throws Exception {
        JPanel p = Design.page("오답노트", context()); List<String[]> all = currentMistakes(); int[] c = counts(all);
        Design.add(p, Design.card(Design.row(new Design.Donut(c), Design.text("총 " + all.size() + "개 · 개념 미숙 " + c[0] + " · 기초 암기 부족 " + c[1] + " · 시간 초과 " + c[2])),
                Design.text("풀이 시간에 따른 원인 추정입니다. 실제 원인과 다를 수 있어요. 평균은 같은 유형의 이전 응답을 기준으로 해요.")));
        JPanel filters = Design.row(); // 오답 종류 버튼 공간
        for (String s : new String[]{"전체", "개념 미숙", "기초 암기 부족", "시간 초과"}) {
            filters.add(Design.button(s, () -> mistakes(s))); // 오답 종류 버튼 추가
        }
        Design.add(p, filters); // 오답 종류 버튼 표시
        Map<String, Question> map = new HashMap<>(); // 문제 번호와 문제 연결
        for (Question q : catalog.selected(profile, "")) { // 문제 하나씩 확인
            map.put(q.id, q); // 문제 번호별 저장
        }
        int shown = 0;
        for (String[] r : all) {
            if (!filter.equals("전체") && !r[1].equals(filter)) continue;
            Question q = map.get(r[0]); shown++; // 저장된 값 가져오기
            JTextArea explanation = Design.text("정답: " + q.answer + "\n해설: " + q.explanation + "\n" + Question.advice(r[1])); explanation.setVisible(false); // 창 보이기 설정
            JPanel card = Design.card(Design.label(q.unit + " · " + q.type + " · " + r[1], 16), Design.text(q.text),
                    Design.text(String.format("내 답: %s · 풀이 %.1f초 / 이전 평균 %.1f초 / 제한 %d초", r[4].isEmpty() ? "미선택" : r[4], Double.parseDouble(r[2]), Double.parseDouble(r[3]), q.limit())));
            JButton toggle = Design.button("해설 보기", () -> {});
            toggle.addActionListener(e -> { explanation.setVisible(!explanation.isVisible()); toggle.setText(explanation.isVisible() ? "해설 닫기" : "해설 보기"); card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height)); card.revalidate(); p.revalidate(); p.repaint(); }); // 버튼을 누르면 실행할 기능 연결
            Design.add(card, Design.row(toggle, Design.primary("다시 풀기", () -> startQuiz(Collections.singletonList(q), "오답", Arrays.asList(CsvFile.parse(r[5]).get(0)))))); Design.add(card, explanation); // 화면에 항목 추가
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, card.getPreferredSize().height)); Design.add(p, card); // 화면에 항목 추가
        }
        if (shown == 0) {
            Design.add(p, Design.card(Design.text("이 분류에는 오답이 없어요. 맞힌 문제는 오답노트에서 자동으로 지워집니다."))); // 빈 목록 안내
        }
        page(p, true); // 오답노트 화면 표시
    }
    // rankTable 기능
    JComponent rankTable(List<String[]> rows, String myId) {
        DefaultTableModel model = new DefaultTableModel(new String[]{"순위", "이름", "점수"}, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        for (String[] r : rows) model.addRow(new String[]{r[0] + "위", r[1].equals(myId) ? user + " (나)" : r[2], r[3] + "점"});
        JTable table = new JTable(model); table.setRowHeight(37); table.setFillsViewportHeight(true);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int r, int c) {
                Component item = super.getTableCellRendererComponent(t, value, selected, focus, r, c);
                item.setBackground(rows.get(r)[1].equals(myId) ? new Color(231, 235, 255) : Color.WHITE); item.setForeground(Design.INK); // 저장된 값 가져오기
                item.setFont(t.getFont().deriveFont(Integer.parseInt(rows.get(r)[0]) <= 3 ? Font.BOLD : Font.PLAIN)); return item; // 저장된 값 가져오기
            }
        });
        JScrollPane scroll = new JScrollPane(table); scroll.setPreferredSize(new Dimension(700, 260)); return scroll;
    }
    // 랭킹 화면
    void rankings(String result) throws Exception {
        TextbookManager.Book book = catalog.book(profile.get("book")); JPanel p = Design.page("라이벌 랭킹", "개인별 최고 점수 · 동점은 공동 순위 · 다른 사람의 아이디는 일부만 표시해요."); // 저장된 값 가져오기
        if (result != null) Design.add(p, Design.card(Design.label("실전 랭킹 테스트 결과", 18), Design.label(result, 19))); // 화면에 항목 추가
        JLabel status = new JLabel("현재 표시: 이 컴퓨터에 저장된 기록만 (온라인 전체 순위 아님)"); JTabbedPane tabs = new JTabbedPane(); // 화면에 보여줄 글자 생성
        tabs.addTab("우리 학교 " + profile.get("grade") + "학년", rankTable(scores.local(profile, book, true), user)); // 저장된 값 가져오기
        tabs.addTab("전국 동일 출판사 " + profile.get("grade") + "학년", rankTable(scores.local(profile, book, false), user)); // 저장된 값 가져오기
        Design.Action refresh = () -> Design.work(this, "온라인 순위를 불러오고 있어요. 연결에 실패해도 로컬 기록은 남습니다.", () -> {
            List<List<String[]>> both = new ArrayList<>(); both.add(online.ranking(db, user, profile, book, true)); both.add(online.ranking(db, user, profile, book, false)); return both; // 패널에 항목 추가
        }, both -> {
            String id = db.rows("SELECT cloud_id FROM users WHERE id=?", user).get(0)[0]; // 저장된 값 가져오기
            tabs.setComponentAt(0, rankTable(both.get(0), id)); tabs.setComponentAt(1, rankTable(both.get(1), id)); // 저장된 값 가져오기
            status.setText("현재 표시: Supabase 온라인 기록 · 상위 50위와 내 순위");
            rankPreview.put(profile.scope(), "우리 학교 " + myRank(both.get(0), id) + " · 동일 출판사 " + myRank(both.get(1), id)); // 저장된 값 가져오기
        });
        long pending = 0; // 아직 업로드하지 않은 기록 수
        for (String[] r : scores.all()) { // 점수 하나씩 확인
            if (r[1].equals(user) && r[13].isEmpty()) {
                pending++; // 미전송 기록 증가
            }
        }
        Design.add(p, status); Design.add(p, tabs); // 화면에 항목 추가
        Design.add(p, Design.text("미전송 기록 " + pending + "개 · 업로드 전에는 온라인 랭킹에 반영되지 않습니다.\n수동 입력 학교는 이름이 같은 학교를 구분하지 못할 수 있어요. 실제 학교 검색을 권장합니다.")); // 화면에 항목 추가
        Design.add(p, Design.row(Design.button("온라인 순위 조회", refresh), Design.primary("내 미전송 기록 업로드", () -> {
            if (JOptionPane.showConfirmDialog(this, "익명 표시 아이디, 학교, 학년, 출판사, 시험 범위, 점수 기록을 Supabase로 보낼까요?\n실명과 비밀번호는 보내지 않습니다.", "온라인 랭킹 참여", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Design.work(this, "미전송 점수를 저장하고 있어요.", () -> online.sync(db, scores, user), n -> Design.attempt(() -> { JOptionPane.showMessageDialog(this, n + "개 기록을 전송했습니다."); refresh.run(); }));
        })));
        Design.add(p, Design.row(Design.button("다시 도전하기", this::rankTest), Design.primary("학습 마무리", this::dashboard))); page(p, true); // 화면에 항목 추가
    }
}
