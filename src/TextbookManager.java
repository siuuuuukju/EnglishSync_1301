// 교과서와 단원별 문제 불러오기
import java.io.*;
import java.nio.file.*;
import java.util.*;

    // 교과서 문제 불러오기
class TextbookManager {
    final List<Book> books = new ArrayList<>();
    final List<Question> questions = new ArrayList<>();
    TextbookManager(Path root) throws IOException {
        List<String[]> rows = CsvFile.read(root.resolve("textbooks.csv"));
        Set<String> ids = new HashSet<>(), bookIds = new HashSet<>();
        for (int i = 1; i < rows.size(); i++) {
            String[] r = rows.get(i);
            if (r.length != 5 || !r[0].matches("[A-Za-z0-9_-]+") || !bookIds.add(r[0]))
                throw new IOException("textbooks.csv " + (i + 1) + "행: 열 개수 또는 교과서 ID를 확인하세요.");
            Book book = new Book(r); books.add(book);
            Path dir = root.resolve("textbook_data").resolve(book.id);
            if (!Files.isDirectory(dir)) continue;
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.csv")) {
                for (Path file : files) {
                    List<String[]> data = CsvFile.read(file);
                    for (int j = 1; j < data.size(); j++) {
                        String[] q = data.get(j);
                        if (q.length != 8 || !q[0].matches("[A-Za-z0-9_-]+") || !q[1].matches("[A-Za-z0-9_-]+")
                                || q[4].isBlank() || q[5].isBlank() || q[6].isBlank() || !ids.add(book.id + ":" + q[0]))
                            throw new IOException(file.getFileName() + " " + (j + 1) + "행: 빈 값, 열 개수, 중복 ID를 확인하세요.");
                        try { questions.add(Question.make(book.id, q)); }
                        catch (IllegalArgumentException e) { throw new IOException(file.getFileName() + ": " + e.getMessage()); }
                    }
                }
            }
        }
        // 문제 번호 순서대로 정렬
        Collections.sort(questions, new Comparator<Question>() {
            @Override
            public int compare(Question a, Question b) {
                return a.id.compareTo(b.id); // 두 문제 번호 비교
            }
        });
        if (books.isEmpty()) throw new IOException("교과서 목록이 비어 있습니다.");
    }
    Book book(String id) { // 교과서 ID로 교과서 찾기
        for (Book b : books) {
            if (b.id.equals(id)) {
                return b;
            }
        }
        return null; // 일치하는 교과서가 없을 때
    }
    // 선택한 범위 문제 찾기
    List<Question> selected(StudyProfile p, String type) {
        List<Question> result = new ArrayList<>();
        List<String> units = Arrays.asList(p.get("units").split(";"));
        for (Question q : questions) { // 문제를 하나씩 확인
            if (q.book.equals(p.get("book")) && units.contains(q.unit) && (type.isEmpty() || q.type.equals(type))) {
                result.add(q); // 선택한 범위에 맞는 문제 추가
            }
        }
        return result;
    }
    // 단원 목록 가져오기
    Map<String, String> units(String book) {
        Map<String, String> result = new TreeMap<>();
        for (Question q : questions) { // 문제를 하나씩 확인
            if (q.book.equals(book)) {
                result.put(q.unit, q.title); // 단원 이름 저장
            }
        }
        return result;
    }
    // 교과서 정보
    static class Book {
        final String id, level, grade, publisher, author;
        Book(String[] r) { id = r[0]; level = r[1]; grade = r[2]; publisher = r[3]; author = r[4]; }
        @Override public String toString() { return author; }
    }
}
