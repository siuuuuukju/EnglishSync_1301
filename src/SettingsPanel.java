import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.event.*;

    // 학교·학년·교과서·저자·단원을 선택하는 설정 화면이다.
class SettingsPanel extends JPanel {
    final App app;
    final Profile draft;
    final JTextField school = new JTextField(27);
    final JComboBox<String> level = new JComboBox<>(new String[]{"고등학교", "중학교"});
    final JComboBox<String> grade = new JComboBox<>(new String[]{"1", "2", "3"});
    final JComboBox<String> publisher = new JComboBox<>();
    final JComboBox<Catalog.Book> author = new JComboBox<>();
    final JPanel units = new JPanel(new GridLayout(0, 1, 4, 4));
    final Map<String, JCheckBox> checks = new LinkedHashMap<>();
    final JTextArea preview = Ui.text("자료를 선택해 주세요.");
    final JLabel schoolInfo = new JLabel("학교 검색 또는 직접 입력이 가능합니다.");
    final JButton next;
    boolean changing, selectedSchool;
    SettingsPanel(App app, Profile draft) {
        super(new BorderLayout()); this.app = app; this.draft = draft;
        school.setText(draft.get("school")); level.setSelectedItem(draft.get("level")); grade.setSelectedItem(draft.get("grade"));
        units.setOpaque(false); preview.setRows(3); preview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        next = Ui.primary("다음: 시험일 입력 →", () -> {
            if (school.getText().trim().length() < 2 || school.getText().length() > 80) throw new IllegalArgumentException("학교 이름은 2~80자로 입력하세요.");
            Catalog.Book book = (Catalog.Book) author.getSelectedItem();
            draft.putText("school", school.getText().trim()); draft.putText("level", level.getSelectedItem()); draft.putText("grade", grade.getSelectedItem());
            draft.putText("book", book.id); draft.putText("units", selectedUnits()); app.days(draft, true);
        });
        level.addActionListener(e -> {
            if (!changing) {
                if (!level.getSelectedItem().equals(draft.get("level"))) { draft.putText("office", ""); draft.putText("code", ""); schoolInfo.setText("학교급을 바꿨어요. 자동 조회는 학교를 다시 검색하세요."); }
                publishers();
            }
        }); grade.addActionListener(e -> { if (!changing) publishers(); });
        publisher.addActionListener(e -> { if (!changing) authors(); }); author.addActionListener(e -> { if (!changing) lessons(); });
        author.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focus) {
                Catalog.Book b = value instanceof Catalog.Book ? (Catalog.Book) value : null;
                return super.getListCellRendererComponent(list, b == null ? "" : b.author + (app.catalog.units(b.id).isEmpty() ? " (데이터 없음)" : ""), index, selected, focus);
            }
        });
        school.getDocument().addDocumentListener(new DocumentListener() {
    // 설정이 바뀌면 미리보기와 다음 버튼 상태를 갱신한다.
            void changed() {
                if (!selectedSchool) { draft.putText("office", ""); draft.putText("code", ""); schoolInfo.setText("수동 입력 학교 · 자동 시험일 조회는 학교 검색 후 가능합니다."); }
                updatePreview();
            }
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
        });
        JPanel p = Ui.page("학습 콘텐츠 설정", "STEP 1 / 2 · 학교와 시험 범위를 선택하세요. CSV에 등록된 자료만 표시돼요.");
        JPanel left = Ui.column(
                Ui.card(Ui.label("학교 이름", 16), Ui.row(school, Ui.button("학교 검색", this::search)), schoolInfo,
                        Ui.row(Ui.label("학교급", 14), level, Ui.label("학년", 14), grade)),
                Ui.card(Ui.label("교과서 출판사", 16), publisher, Ui.label("저자", 16), author,
                        Ui.text("샘플출판사 / 직접 제작을 선택하면 예제 문제로 실행할 수 있어요.\\n실제 교과서 문제는 CSV로 직접 추가해야 합니다.")),
                Ui.card(Ui.label("학습 단원 (여러 개 선택 가능)", 17), units));
        JPanel right = Ui.column(Ui.card(Ui.label("불러올 데이터 미리보기", 17), preview,
                Ui.text("선택한 출판사와 단원의 어휘·본문·문법 문제를 미리 확인하세요.")));
        JPanel content = new JPanel(new GridBagLayout()); content.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints(); c.gridy = 0; c.fill = GridBagConstraints.BOTH; c.anchor = GridBagConstraints.NORTH;
        c.gridx = 0; c.weightx = 0.66; c.insets = new Insets(0, 0, 0, 14); content.add(left, c);
        c.gridx = 1; c.weightx = 0.34; c.insets = new Insets(0, 0, 0, 0); content.add(right, c);
        Ui.add(p, content);
        Ui.add(p, Ui.row(Ui.button("뒤로", () -> { if (app.catalog.selected(app.profile, "").isEmpty()) app.login(false); else app.dashboard(); }), next));
        add(p); publishers();
    }
    // 학교급·학년에 맞는 출판사 목록을 만든다.
    void publishers() {
        changing = true; publisher.removeAllItems();
        Set<String> names = new LinkedHashSet<>();
        for (Catalog.Book b : app.catalog.books) if (b.level.equals(level.getSelectedItem()) && b.grade.equals(grade.getSelectedItem())) names.add(b.publisher);
        for (String name : names) publisher.addItem(name);
        Catalog.Book saved = app.catalog.book(draft.get("book")); if (saved != null && names.contains(saved.publisher)) publisher.setSelectedItem(saved.publisher);
        changing = false; authors();
    }
    // 출판사에 맞는 저자 목록을 만든다.
    void authors() {
        changing = true; author.removeAllItems();
        for (Catalog.Book b : app.catalog.books)
            if (b.level.equals(level.getSelectedItem()) && b.grade.equals(grade.getSelectedItem()) && b.publisher.equals(publisher.getSelectedItem())) author.addItem(b);
        Catalog.Book saved = app.catalog.book(draft.get("book"));
        if (saved != null) for (int i = 0; i < author.getItemCount(); i++) if (author.getItemAt(i).id.equals(saved.id)) author.setSelectedIndex(i);
        changing = false; lessons();
    }
    // 선택한 교과서의 단원 목록을 만든다.
    void lessons() {
        units.removeAll(); checks.clear(); Catalog.Book book = (Catalog.Book) author.getSelectedItem();
        if (book != null) for (Map.Entry<String, String> entry : app.catalog.units(book.id).entrySet()) {
            JCheckBox box = new JCheckBox(entry.getKey() + " · " + entry.getValue()); box.setOpaque(false);
            box.setSelected(!book.id.equals(draft.get("book")) || Arrays.asList(draft.get("units").split(";")).contains(entry.getKey()));
            box.addActionListener(e -> updatePreview()); checks.put(entry.getKey(), box); units.add(box);
        }
        if (checks.isEmpty()) units.add(Ui.text("데이터 없음 · 등록된 단원 CSV 파일이 없습니다."));
        units.setMaximumSize(new Dimension(Integer.MAX_VALUE, units.getPreferredSize().height)); units.revalidate(); units.repaint(); updatePreview();
    }
    // 체크한 단원들을 하나의 문자열로 합친다.
    String selectedUnits() {
        StringJoiner result = new StringJoiner(";"); for (String key : checks.keySet()) if (checks.get(key).isSelected()) result.add(key); return result.toString();
    }
    // 현재 설정으로 불러올 문제 수를 미리 보여준다.
    void updatePreview() {
        Catalog.Book book = (Catalog.Book) author.getSelectedItem();
        Profile p = new Profile(); p.putText("book", book == null ? "" : book.id); p.putText("units", selectedUnits());
        StringJoiner counts = new StringJoiner(" · ");
        for (String type : App.TYPES) counts.add(type + " " + app.catalog.selected(p, type).size() + "개");
        preview.setText(counts + "\n선택 단원: " + (p.get("units").isEmpty() ? "없음" : p.get("units").replace(";", ", ")));
        next.setEnabled(!school.getText().isBlank() && !app.catalog.selected(p, "").isEmpty());
    }
    // 나이스 API로 학교를 검색하고 선택 결과를 반영한다.
    void search() {
        String keyword = school.getText().trim();
        if (keyword.length() < 2) { JOptionPane.showMessageDialog(app, "학교 이름을 2자 이상 입력하세요."); return; }
        Ui.work(app, "나이스에서 학교를 찾고 있어요.", () -> app.online.schools(keyword), rows -> {
            if (rows.isEmpty()) { JOptionPane.showMessageDialog(app, "검색 결과가 없어요. 학교 이름을 직접 입력해도 됩니다."); return; }
            String[] names = new String[rows.size()]; for (int i = 0; i < names.length; i++) names[i] = rows.get(i)[0] + " · " + rows.get(i)[4];
            Object chosen = JOptionPane.showInputDialog(app, "학교와 주소를 확인해 주세요.", "학교 선택", JOptionPane.PLAIN_MESSAGE, null, names, names[0]);
            if (chosen == null) return;
            String[] r = rows.get(Arrays.asList(names).indexOf(chosen)); selectedSchool = true; school.setText(r[0]); selectedSchool = false;
            draft.putText("office", r[1]); draft.putText("code", r[2]); draft.putText("level", r[3]); level.setSelectedItem(r[3]);
            schoolInfo.setText("확인됨: " + r[3] + " · " + r[4]);
        });
    }
}
