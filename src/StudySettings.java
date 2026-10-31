// 학습 콘텐츠 설정 창
import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;

    // 학교랑 교과서 설정 화면
class StudySettings extends JPanel {
    final MainWindow app;
    final StudyProfile draft;
    final JTextField school = new JTextField(27);
    final JComboBox<String> level = new JComboBox<>(new String[]{"고등학교", "중학교"});
    final JComboBox<String> grade = new JComboBox<>(new String[]{"1", "2", "3"});
    final JComboBox<String> publisher = new JComboBox<>();
    final JComboBox<TextbookManager.Book> author = new JComboBox<>();
    final JPanel units = new JPanel(new GridLayout(0, 1, 4, 4));
    final Map<String, JCheckBox> checks = new LinkedHashMap<>();
    final JTextArea preview = Design.text("자료를 선택해 주세요.");
    final JLabel schoolInfo = new JLabel("학교 검색 또는 직접 입력이 가능합니다.");
    final JComboBox<String> schoolResults = new JComboBox<>(); // 학교 검색 결과
    final JPanel searchArea = new JPanel(new BorderLayout(6, 6)); // 검색 결과 표시 영역
    List<String[]> foundSchools = new ArrayList<>(); // 검색된 학교 목록
    final JButton next;
    boolean changing, selectedSchool, searching;
    StudySettings(MainWindow app, StudyProfile draft) {
        super(new BorderLayout()); // 화면 배치
        this.app = app; // 메인 창 저장
        this.draft = draft; // 학습 설정 저장
        school.setText(draft.get("school")); // 학교 이름 가져오기
        level.setSelectedItem(draft.get("level")); // 학교급 가져오기
        grade.setSelectedItem(draft.get("grade")); // 학년 가져오기
        units.setOpaque(false); // 단원 선택 영역 배경 설정
        preview.setRows(3); // 미리보기 줄 수
        preview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78)); // 미리보기 최대 높이
        searchArea.setOpaque(false); // 배경 투명하게 설정
        searchArea.add(schoolResults, BorderLayout.CENTER); // 학교 목록 추가
        searchArea.add(Design.button("이 학교 선택", this::chooseSchool), BorderLayout.EAST); // 선택 버튼
        searchArea.setVisible(false); // 검색 전에는 숨기기
        next = Design.primary("다음: 시험일 입력 →", () -> {
            if (school.getText().trim().length() < 2 || school.getText().length() > 80) throw new IllegalArgumentException("학교 이름은 2~80자로 입력하세요.");
            TextbookManager.Book book = (TextbookManager.Book) author.getSelectedItem();
            draft.putText("school", school.getText().trim()); draft.putText("level", level.getSelectedItem()); draft.putText("grade", grade.getSelectedItem());
            draft.putText("book", book.id); draft.putText("units", selectedUnits()); app.days(draft, true);
        });
        level.addActionListener(e -> {
            if (!changing) {
                if (!selectedSchool && !level.getSelectedItem().equals(draft.get("level"))) { draft.putText("office", ""); draft.putText("code", ""); schoolInfo.setText("학교급을 바꿨어요. 자동 조회는 학교를 다시 검색하세요."); }
                publishers();
            }
        }); grade.addActionListener(e -> { if (!changing) publishers(); });
        publisher.addActionListener(e -> { if (!changing) authors(); }); author.addActionListener(e -> { if (!changing) lessons(); });
        author.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                TextbookManager.Book b = null; // 교과서 정보
                if (value instanceof TextbookManager.Book) {
                    b = (TextbookManager.Book) value; // 교과서 객체로 변환
                }
                return super.getListCellRendererComponent(list, b == null ? "" : b.author + (app.catalog.units(b.id).isEmpty() ? " (데이터 없음)" : ""), index, selected, focus);
            }
        });
        school.getDocument().addDocumentListener(new DocumentListener() {
    // 설정 바꾸면 미리보기 갱신
            void changed() {
                if (!selectedSchool) { draft.putText("office", ""); draft.putText("code", ""); schoolInfo.setText("수동 입력 학교 · 자동 시험일 조회는 학교 검색 후 가능합니다."); }
                SwingUtilities.invokeLater(() -> updatePreview());
            }
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
        });
        JPanel p = Design.page("학습 콘텐츠 설정", "STEP 1 / 2 · 학교와 시험 범위를 선택하세요. CSV에 등록된 자료만 표시돼요.");
        JPanel left = Design.column(
                Design.card(Design.label("학교 이름", 16), Design.row(school, Design.button("학교 검색", this::search)), schoolInfo, searchArea,
                        Design.row(Design.label("학교급", 14), level, Design.label("학년", 14), grade)),
                Design.card(Design.label("교과서 출판사", 16), publisher, Design.label("저자", 16), author,
                        Design.text("샘플출판사 / 직접 제작을 선택하면 예제 문제로 실행할 수 있어요.\\n실제 교과서 문제는 CSV로 직접 추가해야 합니다.")),
                Design.card(Design.label("학습 단원 (여러 개 선택 가능)", 17), units));
        JPanel right = Design.column(Design.card(Design.label("불러올 데이터 미리보기", 17), preview,
                Design.text("선택한 출판사와 단원의 어휘·본문·문법 문제를 미리 확인하세요.")));
        JPanel content = new JPanel(new GridBagLayout()); content.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints(); c.gridy = 0; c.fill = GridBagConstraints.BOTH; c.anchor = GridBagConstraints.NORTH;
        c.gridx = 0; c.weightx = 0.66; c.insets = new Insets(0, 0, 0, 14); content.add(left, c);
        c.gridx = 1; c.weightx = 0.34; c.insets = new Insets(0, 0, 0, 0); content.add(right, c);
        Design.add(p, content);
        Design.add(p, Design.row(Design.button("뒤로", () -> { if (app.catalog.selected(app.profile, "").isEmpty()) app.login(false); else app.dashboard(); }), next));
        add(p); publishers();
    }
    // 출판사 목록
    void publishers() {
        changing = true; // 목록 수정 중 표시
        publisher.removeAllItems(); // 이전 출판사 목록 지우기
        Set<String> names = new LinkedHashSet<>();
        for (TextbookManager.Book b : app.catalog.books) { // 교과서 하나씩 확인
            if (b.level.equals(level.getSelectedItem()) && b.grade.equals(grade.getSelectedItem())) {
                names.add(b.publisher); // 학교급과 학년이 맞는 출판사 추가
            }
        }
        for (String name : names) {
            publisher.addItem(name); // 출판사 선택창에 추가
        }
        TextbookManager.Book saved = app.catalog.book(draft.get("book")); if (saved != null && names.contains(saved.publisher)) publisher.setSelectedItem(saved.publisher);
        changing = false; // 목록 수정 완료
        authors(); // 저자 목록 변경
    }
    // 저자 목록
    void authors() {
        changing = true; // 목록 수정 중 표시
        author.removeAllItems(); // 이전 저자 목록 지우기
        for (TextbookManager.Book b : app.catalog.books) { // 교과서 하나씩 확인
            if (b.level.equals(level.getSelectedItem()) && b.grade.equals(grade.getSelectedItem())
                    && b.publisher.equals(publisher.getSelectedItem())) {
                author.addItem(b); // 조건에 맞는 저자 추가
            }
        }
        TextbookManager.Book saved = app.catalog.book(draft.get("book"));
        if (saved != null) {
            for (int i = 0; i < author.getItemCount(); i++) { // 저자 목록 확인
                if (author.getItemAt(i).id.equals(saved.id)) {
                    author.setSelectedIndex(i); // 저장한 저자 선택
                }
            }
        }
        changing = false; // 목록 수정 완료
        lessons(); // 단원 목록 변경
    }
    // 단원 목록
    void lessons() {
        units.removeAll(); checks.clear(); TextbookManager.Book book = (TextbookManager.Book) author.getSelectedItem();
        if (book != null) for (Map.Entry<String, String> entry : app.catalog.units(book.id).entrySet()) {
            JCheckBox box = new JCheckBox(entry.getKey() + " · " + entry.getValue()); box.setOpaque(false);
            box.setSelected(!book.id.equals(draft.get("book")) || Arrays.asList(draft.get("units").split(";")).contains(entry.getKey()));
            box.addActionListener(e -> updatePreview()); checks.put(entry.getKey(), box); units.add(box);
        }
        if (checks.isEmpty()) units.add(Design.text("데이터 없음 · 등록된 단원 CSV 파일이 없습니다."));
        units.setMaximumSize(new Dimension(Integer.MAX_VALUE, units.getPreferredSize().height)); units.revalidate(); units.repaint(); updatePreview();
    }
    // 선택한 단원 저장
    String selectedUnits() {
        StringJoiner result = new StringJoiner(";"); // 선택한 단원을 묶을 공간
        for (String key : checks.keySet()) { // 단원 하나씩 확인
            if (checks.get(key).isSelected()) {
                result.add(key); // 체크한 단원만 추가
            }
        }
        return result.toString(); // 선택한 단원 가져오기
    }
    // 문제 수 미리보기
    void updatePreview() {
        TextbookManager.Book book = (TextbookManager.Book) author.getSelectedItem();
        StudyProfile p = new StudyProfile(); p.putText("book", book == null ? "" : book.id); p.putText("units", selectedUnits());
        StringJoiner counts = new StringJoiner(" · ");
        for (String type : MainWindow.TYPES) counts.add(type + " " + app.catalog.selected(p, type).size() + "개");
        preview.setText(counts + "\n선택 단원: " + (p.get("units").isEmpty() ? "없음" : p.get("units").replace(";", ", ")));
        next.setEnabled(!school.getText().isBlank() && !app.catalog.selected(p, "").isEmpty());
    }
    // 학교 검색 결과 선택
    void chooseSchool() {
        int index = schoolResults.getSelectedIndex(); // 선택한 학교 번호
        if (index < 0 || index >= foundSchools.size()) {
            return; // 선택한 학교가 없으면 종료
        }
        String[] r = foundSchools.get(index); // 학교 정보 가져오기
        selectedSchool = true; // 학교 이름 변경 중 설정 보호
        try {
            draft.putText("office", r[1]); // 교육청 코드 저장
            draft.putText("code", r[2]); // 학교 코드 저장
            draft.putText("level", r[3]); // 학교급 저장
            school.setText(r[0]); // 학교 이름 표시
            level.setSelectedItem(r[3]); // 학교급 선택
        } finally {
            selectedSchool = false; // 설정 보호 종료
        }
        schoolInfo.setText("확인됨: " + r[3] + " · " + r[4]); // 선택한 학교 표시
        searchArea.setVisible(false); // 검색 결과 목록 숨기기
        revalidate(); // 화면 배치 다시 계산
        repaint(); // 화면 다시 표시
        SwingUtilities.invokeLater(() -> updatePreview()); // 미리보기 갱신
    }

    // 학교 검색
    void search() {
        String keyword = school.getText().trim(); // 검색할 학교 이름
        if (keyword.length() < 2) {
            JOptionPane.showMessageDialog(app, "학교 이름을 2자 이상 입력하세요.");
            return;
        }
        if (searching) {
            return; // 검색 중에는 중복 검색 막기
        }
        searching = true; // 검색 시작
        searchArea.setVisible(false); // 이전 결과 숨기기
        schoolInfo.setText("학교 검색 중..."); // 검색 상태 표시
        new SwingWorker<List<String[]>, Void>() {
            @Override protected List<String[]> doInBackground() throws Exception {
                return app.online.schools(keyword); // 화면과 별도로 학교 검색
            }
            @Override protected void done() {
                searching = false; // 검색 종료
                try {
                    foundSchools = get(); // 검색 결과 가져오기
                    schoolResults.removeAllItems(); // 이전 학교 목록 비우기
                    for (String[] r : foundSchools) {
                        schoolResults.addItem(r[0] + " · " + r[4]); // 학교 이름과 주소 표시
                    }
                    if (foundSchools.isEmpty()) {
                        schoolInfo.setText("검색 결과 없음 · 학교 이름 직접 입력 가능");
                    } else {
                        schoolInfo.setText("검색 결과에서 학교를 선택해 주세요.");
                        searchArea.setVisible(true); // 현재 화면에 학교 목록 표시
                    }
                    revalidate(); // 화면 배치 다시 계산
                    repaint(); // 화면 다시 표시
                } catch (Exception e) {
                    Throwable cause = e.getCause(); // 실제 오류 확인
                    String message = cause == null ? e.getMessage() : cause.getMessage();
                    schoolInfo.setText("학교 검색 실패: " + message); // 오류 안내
                }
            }
        }.execute(); // 검색 시작
    }
}
