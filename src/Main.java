// English Sync 프로그램을 시작하고 필요한 데이터와 화면을 준비하는 파일
import java.awt.*; // 화면 글꼴을 설정할 때 사용
import java.nio.file.*; // 프로젝트 폴더와 CSV 파일 위치 확인
import java.util.*; // 글꼴 이름 목록을 저장할 때 사용
import javax.swing.*; // 프로그램 화면을 실행할 때 사용

public class Main {

    // 교과서 CSV 파일이 있는 프로젝트 폴더 찾기
    static Path root() throws Exception {
        String override = System.getProperty("englishsync.home"); // 별도로 지정한 프로젝트 경로
        if (override != null) return Path.of(override).toAbsolutePath(); // 지정된 경로 사용

        Path current = Path.of("").toAbsolutePath(); // 현재 실행 위치
        if (Files.exists(current.resolve("textbooks.csv"))) return current; // 현재 폴더에 CSV가 있으면 사용

        Path location = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI()); // 실행 파일 위치
        if (!Files.isDirectory(location)) location = location.getParent(); // 파일이면 상위 폴더 확인

        // 상위 폴더를 최대 4번 확인하면서 교과서 목록 찾기
        for (int i = 0; location != null && i < 4; i++, location = location.getParent())
            if (Files.exists(location.resolve("textbooks.csv"))) return location; // 찾은 폴더 반환

        throw new IllegalStateException("textbooks.csv를 찾을 수 없습니다. 압축을 모두 풀고 EnglishSync 폴더에서 실행하세요."); // 파일을 못 찾으면 오류
    }

    // 한글이 화면에 잘 보이도록 글꼴 설정
    static void fonts() {
        String chosen = "Dialog"; // 사용할 글꼴을 못 찾으면 기본 글꼴 사용
        Set<String> installed = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames())); // 설치된 글꼴 목록

        // 컴퓨터에 설치된 한글 글꼴 중 하나 선택
        for (String name : new String[]{"맑은 고딕", "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR", "NanumGothic"})
            if (installed.contains(name)) { chosen = name; break; }

        // Swing 화면에서 사용하는 글꼴을 선택한 글꼴로 변경
        for (Object key : UIManager.getDefaults().keySet())
            if (UIManager.get(key) instanceof Font) UIManager.put(key, new javax.swing.plaf.FontUIResource(chosen, Font.PLAIN, 14));
    }

    // Java 프로그램이 처음 시작되는 메소드
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> { // Swing 화면 관련 작업을 화면 처리 스레드에서 실행
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); // Swing 기본 디자인 설정
                fonts(); // 한글 글꼴 설정

                Path root = root(); // 프로젝트 폴더 찾기
                TextbookManager catalog = new TextbookManager(root); // 교과서 목록과 문제 데이터 준비
                Database db = new Database(root.resolve("local-data")); // SQLite 데이터 저장 위치 준비
                new MainWindow(root, db, catalog); // 실제 프로그램 창 열기

            } catch (Exception | LinkageError e) {
                Design.error(e); // 실행 중 오류가 나면 안내창 표시
            }
        });
    }
}
