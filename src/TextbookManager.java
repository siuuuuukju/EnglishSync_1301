// 교과서와 단원별 문제 불러오기
import java.io.*;
import java.nio.file.*;
import java.util.*;

    // 교과서 문제 불러오기
class TextbookManager { // 클래스 정의
    final List<Book> books = new ArrayList<>(); // 목록 만들기
    final List<Question> questions = new ArrayList<>(); // 목록 만들기
    TextbookManager(Path root) throws IOException { // 교과서와 문제 데이터 불러오기
        List<String[]> rows = CsvFile.read(root.resolve("textbooks.csv")); // CSV 파일 내용 읽기
        Set<String> ids = new HashSet<>(), bookIds = new HashSet<>(); // 중복 확인할 목록 만들기
        for (int i = 1; i < rows.size(); i++) { // 목록을 하나씩 확인
            String[] r = rows.get(i); // 문자열 배열에 저장
            if (r.length != 5 || !r[0].matches("[A-Za-z0-9_-]+") || !bookIds.add(r[0])) // 조건 확인
                throw new IOException("textbooks.csv " + (i + 1) + "행: 열 개수 또는 교과서 ID를 확인하세요.");
            Book book = new Book(r); books.add(book); // 교과서 정보 만들기
            Path dir = root.resolve("textbook_data").resolve(book.id); // 파일 경로 설정
            if (!Files.isDirectory(dir)) continue; // 조건 확인
            try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, "*.csv")) { // 폴더에서 CSV 파일 찾기
                for (Path file : files) { // 목록을 하나씩 확인
                    List<String[]> data = CsvFile.read(file); // CSV 파일 내용 읽기
                    for (int j = 1; j < data.size(); j++) { // 목록을 하나씩 확인
                        String[] q = data.get(j); // 문자열 배열에 저장
                        if (q.length != 8 || !q[0].matches("[A-Za-z0-9_-]+") || !q[1].matches("[A-Za-z0-9_-]+") // 조건 확인
                                || q[4].isBlank() || q[5].isBlank() || q[6].isBlank() || !ids.add(book.id + ":" + q[0]))
                            throw new IOException(file.getFileName() + " " + (j + 1) + "행: 빈 값, 열 개수, 중복 ID를 확인하세요.");
                        try { questions.add(Question.make(book.id, q)); } // 문제 객체 만들기
                        catch (IllegalArgumentException e) { throw new IOException(file.getFileName() + ": " + e.getMessage()); }
                    }
                }
            }
        }
        // 문제 번호 순서대로 정렬
        Collections.sort(questions, new Comparator<Question>() { // 문제 정렬
            @Override
            public int compare(Question a, Question b) {
                return a.id.compareTo(b.id); // 두 문제 번호 비교
            }
        }); // 문제 번호 기준 정렬
        if (books.isEmpty()) throw new IOException("교과서 목록이 비어 있습니다."); // 조건 확인
    }
    Book book(String id) { // 교과서 ID로 교과서 찾기
        for (Book b : books) { // 목록을 하나씩 확인
            if (b.id.equals(id)) { // 조건 확인
                return b; // 결과 가져오기
            }
        }
        return null; // 일치하는 교과서가 없을 때
    }
    // 선택한 범위 문제 찾기
    List<Question> selected(StudyProfile p, String type) { // 목록 변수 만들기
        List<Question> result = new ArrayList<>(); // 목록 만들기
        List<String> units = Arrays.asList(p.get("units").split(";")); // 목록 변수 만들기
        for (Question q : questions) { // 문제를 하나씩 확인
            if (q.book.equals(p.get("book")) && units.contains(q.unit) && (type.isEmpty() || q.type.equals(type))) { // 조건 확인
                result.add(q); // 선택한 범위에 맞는 문제 추가
            }
        }
        return result; // 결과 가져오기
    }
    // 단원 목록 가져오기
    Map<String, String> units(String book) { // 단원 정보 목록 만들기
        Map<String, String> result = new TreeMap<>(); // 단원 정보 목록 만들기
        for (Question q : questions) { // 문제를 하나씩 확인
            if (q.book.equals(book)) { // 조건 확인
                result.put(q.unit, q.title); // 단원 이름 저장
            }
        }
        return result; // 결과 가져오기
    }
    // 교과서 정보
    static class Book { // 클래스 정의
        final String id, level, grade, publisher, author; // 교과서 정보
        Book(String[] r) { id = r[0]; level = r[1]; grade = r[2]; publisher = r[3]; author = r[4]; } // 문자열 배열에 저장
        @Override public String toString() { return author; }
    }
}
