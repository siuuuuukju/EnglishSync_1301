// 실전 테스트 점수 기록과 조회
// 실전 테스트 점수 저장, 로컬 랭킹 관리
import java.io.*; // 파일 오류 처리
import java.nio.file.*; // 기존 점수 파일 위치 확인
import java.time.*; // 점수 기록 날짜
import java.util.*; // 점수 목록 관리

    // 실전 테스트 점수 SQLite 저장 / 로컬 랭킹
class ScoreManager {
    private final Path databaseFile; // SQLite 파일 위치
    static final String[] HEADER = {"attempt", "user", "scope", "school", "level", "grade", "publisher", "author", "units", "score", "correct", "total", "created", "uploaded"};

    ScoreManager(Path data) throws IOException { // 실전 테스트 점수 저장 준비
        databaseFile = data.resolve("englishsync.db"); // 기존 회원정보와 같은 SQLite 파일
        try {
            Files.createDirectories(data); // 데이터 폴더 생성
            try (java.sql.Connection con = connect();
                 java.sql.Statement st = con.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS test_scores (" +
                        "attempt TEXT PRIMARY KEY, user_id TEXT, scope TEXT, school TEXT, " +
                        "level TEXT, grade TEXT, publisher TEXT, author TEXT, units TEXT, " +
                        "score INTEGER, correct INTEGER, total INTEGER, created TEXT, uploaded TEXT)");
            }
            migrate(data.resolve("scores.csv")); // 기존 CSV 점수 한 번만 가져오기
        } catch (java.sql.SQLException e) {
            throw new IOException("점수 DB 준비 오류: " + e.getMessage(), e);
        }
    }

    private java.sql.Connection connect() throws java.sql.SQLException { // SQLite 연결
        return java.sql.DriverManager.getConnection("jdbc:sqlite:" + databaseFile);
    }

    // 예전에 CSV에 저장한 점수도 유지
    private void migrate(Path oldFile) throws IOException {
        if (!Files.exists(oldFile)) return; // 예전 CSV가 없으면 넘어가기
        List<String[]> oldRows = CsvFile.read(oldFile); // 예전 점수 읽기
        if (oldRows.isEmpty() || !Arrays.equals(oldRows.remove(0), HEADER)) {
            throw new IOException("기존 scores.csv 제목 줄을 확인하세요.");
        }
        try (java.sql.Connection con = connect()) {
            for (String[] row : oldRows) { // 예전 점수를 하나씩 확인
                if (row.length != HEADER.length) throw new IOException("기존 점수 열 개수를 확인하세요.");
                insert(con, row, true); // 같은 기록이 있으면 중복 저장하지 않기
            }
        } catch (java.sql.SQLException e) {
            throw new IOException("기존 점수 이동 오류: " + e.getMessage(), e);
        }
    }

    // 점수 한 개를 SQLite에 저장
    private void insert(java.sql.Connection con, String[] row, boolean ignore) throws java.sql.SQLException {
        String sql = "INSERT " + (ignore ? "OR IGNORE " : "") + "INTO test_scores VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (java.sql.PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < row.length; i++) { // 14개 항목 저장
                if (i == 9 || i == 10 || i == 11) {
                    ps.setInt(i + 1, Integer.parseInt(row[i])); // 점수와 문제 수는 숫자로 저장
                } else {
                    ps.setString(i + 1, row[i]); // 나머지는 문자열로 저장
                }
            }
            ps.executeUpdate(); // 점수 저장
        }
    }

    // 저장된 점수 전체 불러오기
    synchronized List<String[]> all() throws IOException {
        List<String[]> result = new ArrayList<>(); // 점수 목록
        try (java.sql.Connection con = connect();
             java.sql.PreparedStatement ps = con.prepareStatement("SELECT * FROM test_scores ORDER BY rowid");
             java.sql.ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { // 점수를 하나씩 읽기
                String[] row = new String[HEADER.length]; // 점수 14개 항목
                for (int i = 0; i < row.length; i++) {
                    row[i] = rs.getString(i + 1); // DB에서 값 가져오기
                }
                result.add(row); // 점수 목록에 추가
            }
        } catch (java.sql.SQLException e) {
            throw new IOException("점수 조회 오류: " + e.getMessage(), e);
        }
        return result;
    }

    // 온라인 전송 여부 등 점수 기록 수정
    synchronized void write(List<String[]> rows) throws IOException {
        try (java.sql.Connection con = connect()) {
            con.setAutoCommit(false); // 모든 기록을 같이 수정
            try {
                try (java.sql.Statement st = con.createStatement()) {
                    st.executeUpdate("DELETE FROM test_scores"); // 이전 점수 목록 비우기
                }
                for (String[] row : rows) { // 수정된 점수 저장
                    insert(con, row, false);
                }
                con.commit(); // 저장 확정
            } catch (Exception e) {
                con.rollback(); // 오류가 나면 이전 상태 유지
                throw new IOException("점수 수정 오류: " + e.getMessage(), e);
            }
        } catch (java.sql.SQLException e) {
            throw new IOException("점수 DB 오류: " + e.getMessage(), e);
        }
    }

    // 실전 테스트 점수 추가
    synchronized String[] add(String user, StudyProfile p, TextbookManager.Book book, int correct, int total) throws IOException {
        if (total != 15 || correct < 0 || correct > total) {
            throw new IllegalArgumentException("랭킹 점수는 15문제 기준으로 저장합니다.");
        }
        String[] score = {UUID.randomUUID().toString(), user, p.scope(), p.schoolKey(),
                p.get("level"), p.get("grade"), book.publisher, book.author, p.get("units"),
                String.valueOf(correct * 100 / total), String.valueOf(correct),
                String.valueOf(total), Instant.now().toString(), ""}; // 저장할 점수 정보
        try (java.sql.Connection con = connect()) {
            insert(con, score, false); // SQLite에 점수 추가
        } catch (java.sql.SQLException e) {
            throw new IOException("점수 저장 오류: " + e.getMessage(), e);
        }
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
            String[] r = list.get(i); // 현재 랭킹 기록
            int score = Integer.parseInt(r[9]); // 현재 점수
            if (score != last) rank = i + 1;
            result.add(new String[]{String.valueOf(rank), r[1], mask(r[1]), r[9]}); // 순위 결과 추가
            last = score; // 이전 점수 기억
        }
        return result;
    }
    // 아이디 일부 가리기
    static String mask(String user) { return user.substring(0, 1) + "***"; }
}
