// 프로그램 시작, DB와 교과서 데이터 준비
import java.awt.*; // 화면 글꼴 설정
import java.nio.file.*; // 프로젝트 폴더와 CSV 위치 확인
import java.util.*; // 글꼴 목록 저장
import javax.swing.*; // 프로그램 화면 실행

public class Main {

    // 교과서 CSV가 있는 폴더 찾기
    static Path root() throws Exception {
        String override = System.getProperty("englishsync.home"); // 따로 지정한 프로젝트 경로
        if (override != null) return Path.of(override).toAbsolutePath(); // 지정된 경로 가져오기

        Path current = Path.of("").toAbsolutePath(); // 현재 실행 위치
        if (Files.exists(current.resolve("textbooks.csv"))) return current; // 현재 폴더에 CSV가 있으면 그 폴더 사용

        Path location = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()); // 실행 파일 위치
        if (!Files.isDirectory(location)) location = location.getParent(); // 실행 파일이면 상위 폴더 확인

        // 상위 폴더에서 교과서 목록 찾기
        for (int i = 0; location != null && i < 4; i++, location = location.getParent())
            if (Files.exists(location.resolve("textbooks.csv"))) return location; // 찾은 폴더 가져오기

        throw new IllegalStateException("textbooks.csv를 찾을 수 없습니다. 압축을 모두 풀고 EnglishSync 폴더에서 실행하세요."); // 파일을 못 찾으면 오류 표시
    }

    // 한글 글꼴 설정
    static void fonts() {
        String chosen = "Dialog"; // 글꼴이 없으면 기본 글꼴 사용
        Set<String> installed = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())); // 설치된 글꼴 목록

        // 설치된 한글 글꼴 찾기
        for (String name : new String[]{"맑은 고딕", "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR", "NanumGothic"})
            if (installed.contains(name)) { chosen = name; break; }

        // Swing 글꼴 변경
        for (Object key : UIManager.getDefaults().keySet())
            if (UIManager.get(key) instanceof Font) UIManager.put(key, new javax.swing.plaf.FontUIResource(chosen, Font.PLAIN, 14));
    }

    // 프로그램이 처음 시작되는 메소드
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { // Swing 화면 작업 실행
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); // Swing 기본 디자인 설정
                fonts(); // 한글 글꼴 설정

                Path root = root(); // 프로젝트 폴더 찾기
                TextbookManager catalog = new TextbookManager(root); // 교과서 목록과 문제 데이터 준비
                Database db = new Database(root.resolve("local-data")); // SQLite 데이터 저장 위치 준비
                new MainWindow(root, db, catalog); // 실제 프로그램 창 열기

            } catch (Exception | LinkageError e) {
                Design.error(e); // 오류가 나면 안내창 표시
            }
        });
    }
}
