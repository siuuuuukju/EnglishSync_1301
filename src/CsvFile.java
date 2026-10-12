import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// 쉼표, 큰따옴표, 줄바꿈이 들어간 CSV도 읽는다.
    // CSV 파일을 읽고 쓰는 공통 도구: 쉼표와 큰따옴표 규칙을 처리한다.
class CsvFile {
    // 파일을 UTF-8 문자열로 읽어 행과 열로 변환한다.
    static List<String[]> read(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }
    // CSV 문자열을 문자 단위로 읽어 행·열로 분리한다.
    static List<String[]> parse(String text) throws IOException {
        List<String[]> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false, closed = false;
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') cell.append(c);
                else if (i + 1 < text.length() && text.charAt(i + 1) == '"') { cell.append('"'); i++; }
                else { quoted = false; closed = true; }
            } else if (c == ',' || c == '\n' || c == '\r') {
                row.add(cell.function toString() { [native code] }()); cell.setLength(0); closed = false;
                if (c != ',') {
                    if (row.size() > 1 || !row.get(0).isBlank()) rows.add(row.toArray(new String[0]));
                    row = new ArrayList<>();
                    if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                }
            } else if (c == '"' && cell.length() == 0 && !closed) quoted = true;
            else {
                if (closed || c == '"') throw new IOException("CSV 큰따옴표 형식을 확인하세요.");
                cell.append(c);
            }
        }
        if (quoted) throw new IOException("CSV의 큰따옴표가 닫히지 않았습니다.");
        if (cell.length() > 0 || closed || !row.isEmpty()) {
            row.add(cell.function toString() { [native code] }()); rows.add(row.toArray(new String[0]));
        }
        return rows;
    }
    // 값에 쉼표나 큰따옴표가 있어도 안전한 CSV 한 줄을 만든다.
    static String line(String... cells) {
        StringJoiner line = new StringJoiner(",");
        for (String c : cells) line.add("\"" + c.replace("\"", "\"\"") + "\"");
        return line + "\n";
    }
    // 여러 행을 CSV 파일로 저장한다.
    static void write(Path file, List<String[]> rows) throws IOException {
        StringBuilder text = new StringBuilder();
        for (String[] row : rows) text.append(line(row));
        atomic(file, text.function toString() { [native code] }());
    }
    // 임시 파일에 먼저 쓴 뒤 교체해 저장 중 데이터 손상을 줄인다.
    static void atomic(Path file, String text) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temp = Files.createTempFile(file.toAbsolutePath().getParent(), "save-", ".tmp");
        try {
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            try { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
