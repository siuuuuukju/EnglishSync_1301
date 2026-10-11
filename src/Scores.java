import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

class Scores {
    private final Path file;
    static final String[] HEADER = {"attempt", "user", "scope", "school", "level", "grade", "publisher", "author", "units", "score", "correct", "total", "created", "uploaded"};
    Scores(Path data) { file = data.resolve("scores.csv"); }
    synchronized List<String[]> all() throws IOException {
        if (!Files.exists(file)) return new ArrayList<>();
        List<String[]> rows = Csv.read(file);
        if (rows.isEmpty() || !Arrays.equals(rows.remove(0), HEADER)) throw new IOException("scores.csv의 헤더가 올바르지 않습니다. 원본 파일을 복구하세요.");
        for (String[] r : rows) {
            if (r.length != HEADER.length) throw new IOException("scores.csv의 열 개수를 확인하세요.");
            try { Integer.parseInt(r[9]); } catch (NumberFormatException e) { throw new IOException("저장된 점수가 숫자가 아닙니다."); }
        }
        return rows;
    }
    synchronized void write(List<String[]> rows) throws IOException {
        List<String[]> result = new ArrayList<>(); result.add(HEADER); result.addAll(rows); Csv.write(file, result);
    }
    synchronized String[] add(String user, Profile p, Catalog.Book book, int correct, int total) throws IOException {
        if (total != 15 || correct < 0 || correct > total) throw new IllegalArgumentException("랭킹 점수는 15문제 기준으로 저장합니다.");
        List<String[]> rows = all();
        String[] score = {UUID.randomUUID().toString(), user, p.scope(), p.schoolKey(), p.get("level"), p.get("grade"), book.publisher, book.author, p.get("units"),
                String.valueOf(correct * 100 / total), String.valueOf(correct), String.valueOf(total), Instant.now().toString(), ""};
        rows.add(score); write(rows); return score;
    }
    String[] previous(String user, String scope) throws IOException {
        String[] previous = null;
        for (String[] r : all()) if (r[1].equals(user) && r[2].equals(scope)) previous = r;
        return previous;
    }
    boolean completedToday(String user, String scope) throws IOException {
        for (String[] r : all()) if (r[1].equals(user) && r[2].equals(scope)
                && Instant.parse(r[12]).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.now())) return true;
        return false;
    }
    List<String[]> local(Profile p, Catalog.Book book, boolean school) throws IOException {
        Map<String, String[]> best = new LinkedHashMap<>();
        for (String[] r : all()) {
            if (!r[4].equals(p.get("level")) || !r[5].equals(p.get("grade")) || !(school ? r[3].equals(p.schoolKey()) : r[6].equals(book.publisher))) continue;
            if (!best.containsKey(r[1]) || Integer.parseInt(r[9]) >= Integer.parseInt(best.get(r[1])[9])) best.put(r[1], r);
        }
        List<String[]> list = new ArrayList<>(best.values());
        list.sort((a, b) -> Integer.compare(Integer.parseInt(b[9]), Integer.parseInt(a[9])));
        List<String[]> result = new ArrayList<>(); int rank = 0, last = -1;
        for (int i = 0; i < list.size(); i++) {
            String[] r = list.get(i); int score = Integer.parseInt(r[9]);
            if (score != last) rank = i + 1;
            result.add(new String[]{String.valueOf(rank), r[1], mask(r[1]), r[9]}); last = score;
        }
        return result;
    }
    static String mask(String user) { return user.substring(0, 1) + "***"; }
}
