// 실전 테스트 점수 기록과 조회
// 실전 테스트 점수 저장, 로컬 랭킹 관리
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

    // 실전 점수 CSV 저장 / 로컬 랭킹
class ScoreManager {
    private final Path file;
    static final String[] HEADER = {"attempt", "user", "scope", "school", "level", "grade", "publisher", "author", "units", "score", "correct", "total", "created", "uploaded"};
    ScoreManager(Path data) { file = data.resolve("scores.csv"); }
    // 저장된 점수 불러오기
    synchronized List<String[]> all() throws IOException {
        if (!Files.exists(file)) return new ArrayList<>();
        List<String[]> rows = CsvFile.read(file);
        if (rows.isEmpty() || !Arrays.equals(rows.remove(0), HEADER)) throw new IOException("scores.csv의 헤더가 올바르지 않습니다. 원본 파일을 복구하세요.");
        for (String[] r : rows) {
            if (r.length != HEADER.length) throw new IOException("scores.csv의 열 개수를 확인하세요.");
            try { Integer.parseInt(r[9]); } catch (NumberFormatException e) { throw new IOException("저장된 점수가 숫자가 아닙니다."); }
        }
        return rows;
    }
    // 점수 CSV 저장
    synchronized void write(List<String[]> rows) throws IOException {
        List<String[]> result = new ArrayList<>(); // 저장할 점수 목록
        result.add(HEADER); // CSV 제목 줄 추가
        result.addAll(rows); // 점수 기록 추가
        CsvFile.write(file, result); // CSV 파일에 저장
    }
    // 실전 테스트 점수 추가
    synchronized String[] add(String user, StudyProfile p, TextbookManager.Book book, int correct, int total) throws IOException {
        if (total != 15 || correct < 0 || correct > total) throw new IllegalArgumentException("랭킹 점수는 15문제 기준으로 저장합니다.");
        List<String[]> rows = all();
        String[] score = {UUID.randomUUID().toString(), user, p.scope(), p.schoolKey(), p.get("level"), p.get("grade"), book.publisher, book.author, p.get("units"),
                String.valueOf(correct * 100 / total), String.valueOf(correct), String.valueOf(total), Instant.now().toString(), ""};
        rows.add(score); // 새 점수 추가
        write(rows); // 점수 파일 저장
        return score; // 저장한 점수 가져오기
    }
    // 이전 점수 찾기
    String[] previous(String user, String scope) throws IOException {
        String[] previous = null;
        for (String[] r : all()) { // 점수 기록 하나씩 확인
            if (r[1].equals(user) && r[2].equals(scope)) {
                previous = r; // 같은 사용자와 시험 범위의 기록 저장
            }
        }
        return previous;
    }
    // 오늘 테스트 했는지 확인
    boolean completedToday(String user, String scope) throws IOException {
        for (String[] r : all()) { // 저장된 점수 하나씩 확인
            if (r[1].equals(user) && r[2].equals(scope)
                    && Instant.parse(r[12]).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.now())) {
                return true; // 오늘 같은 범위로 테스트한 기록 있음
            }
        }
        return false;
    }
    // 학교별 / 출판사별 순위 계산
    List<String[]> local(StudyProfile p, TextbookManager.Book book, boolean school) throws IOException {
        Map<String, String[]> best = new LinkedHashMap<>();
        for (String[] r : all()) {
            boolean sameGroup; // 같은 랭킹 그룹인지 확인
            if (school) {
                sameGroup = r[3].equals(p.schoolKey()); // 학교별 랭킹
            } else {
                sameGroup = r[6].equals(book.publisher); // 출판사별 랭킹
            }
            if (!r[4].equals(p.get("level")) || !r[5].equals(p.get("grade")) || !sameGroup) {
                continue; // 조건에 맞지 않으면 다음 기록 확인
            }
            if (!best.containsKey(r[1]) || Integer.parseInt(r[9]) >= Integer.parseInt(best.get(r[1])[9])) {
                best.put(r[1], r); // 사용자별 가장 높은 점수 저장
            }
        }
        List<String[]> list = new ArrayList<>(best.values());
        list.sort((a, b) -> Integer.compare(Integer.parseInt(b[9]), Integer.parseInt(a[9])));
        List<String[]> result = new ArrayList<>(); int rank = 0, last = -1;
        for (int i = 0; i < list.size(); i++) {
            String[] r = list.get(i); int score = Integer.parseInt(r[9]); // 값 가져오기
            if (score != last) rank = i + 1;
            result.add(new String[]{String.valueOf(rank), r[1], mask(r[1]), r[9]}); // 순위 결과 추가
            last = score; // 이전 점수 기억
        }
        return result;
    }
    // 아이디 일부 가리기
    static String mask(String user) { return user.substring(0, 1) + "***"; }
}
