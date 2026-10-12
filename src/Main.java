// 프로그램 실행 시작
import java.awt.*;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;

    // 프로그램 시작
public class Main {
    // 프로젝트 폴더 찾기
    static Path root() throws Exception {
        String override = System.getProperty("englishsync.home");
        if (override != null) return Path.of(override).toAbsolutePath();
        Path current = Path.of("").toAbsolutePath();
        if (Files.exists(current.resolve("textbooks.csv"))) return current;
        Path location = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (!Files.isDirectory(location)) location = location.getParent();
        for (int i = 0; location != null && i < 4; i++, location = location.getParent())
            if (Files.exists(location.resolve("textbooks.csv"))) return location;
        throw new IllegalStateException("textbooks.csv를 찾을 수 없습니다. 압축을 모두 풀고 EnglishSync 폴더에서 실행하세요.");
    }
    // 한글 폰트 설정
    static void fonts() {
        String chosen = "Dialog"; Set<String> installed = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String name : new String[]{"맑은 고딕", "Malgun Gothic", "Apple SD Gothic Neo", "Noto Sans CJK KR", "NanumGothic"})
            if (installed.contains(name)) { chosen = name; break; }
        for (Object key : UIManager.getDefaults().keySet()) if (UIManager.get(key) instanceof Font) UIManager.put(key, new javax.swing.plaf.FontUIResource(chosen, Font.PLAIN, 14));
    }
    // DB랑 문제 데이터 불러오고 화면 실행
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); fonts();
                Path root = root(); TextbookManager catalog = new TextbookManager(root); Database db = new Database(root.resolve("local-data"));
                new MainWindow(root, db, catalog);
            } catch (Exception | LinkageError e) { Design.error(e); }
        });
    }
}
