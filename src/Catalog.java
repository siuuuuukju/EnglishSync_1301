import java.io.*;
import java.nio.file.*;
import java.util.*;

class Catalog {
    final List<Book> books = new ArrayList<>();
    final List<Question> questions = new ArrayList<>();
    Catalog(Path root) throws IOException {
        List<String[]> rows = Csv.read(root.resolve("textbooks.csv"));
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
                    List<String[]> data = Csv.read(file);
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
        questions.sort(Comparator.comparing(q -> q.id));
        if (books.isEmpty()) throw new IOException("교과서 목록이 비어 있습니다.");
    }
    Book book(String id) { for (Book b : books) if (b.id.equals(id)) return b; return null; }
    List<Question> selected(Profile p, String type) {
        List<Question> result = new ArrayList<>();
        List<String> units = Arrays.asList(p.get("units").split(";"));
        for (Question q : questions)
            if (q.book.equals(p.get("book")) && units.contains(q.unit) && (type.isEmpty() || q.type.equals(type))) result.add(q);
        return result;
    }
    Map<String, String> units(String book) {
        Map<String, String> result = new TreeMap<>();
        for (Question q : questions) if (q.book.equals(book)) result.put(q.unit, q.title);
        return result;
    }
    static class Book {
        final String id, level, grade, publisher, author;
        Book(String[] r) { id = r[0]; level = r[1]; grade = r[2]; publisher = r[3]; author = r[4]; }
        @Override public String toString() { return author; }
    }
}
