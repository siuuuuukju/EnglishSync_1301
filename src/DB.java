import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

    // SQLite 연결과 회원·설정·진행률·오답의 네 테이블을 관리한다.
class DB implements AutoCloseable {
    private final Connection con;
    private final Path session;
    DB(Path data) throws Exception {
        Files.createDirectories(data); session = data.resolve("session.txt");
        Class.forName("org.sqlite.JDBC");
        con = DriverManager.getConnection("jdbc:sqlite:" + data.resolve("englishsync.db"));
        run("PRAGMA foreign_keys=ON"); run("PRAGMA busy_timeout=5000");
        run("CREATE TABLE IF NOT EXISTS users (id TEXT PRIMARY KEY, hash TEXT NOT NULL, salt TEXT NOT NULL, token TEXT DEFAULT '', expires INTEGER DEFAULT 0, cloud_id TEXT DEFAULT '', cloud_token TEXT DEFAULT '')");
        run("CREATE TABLE IF NOT EXISTS settings (user TEXT PRIMARY KEY REFERENCES users(id), value TEXT NOT NULL)");
        run("CREATE TABLE IF NOT EXISTS progress (user TEXT REFERENCES users(id), qid TEXT, type TEXT, done INTEGER, day TEXT, seconds REAL, attempts INTEGER, PRIMARY KEY(user,qid))");
        run("CREATE TABLE IF NOT EXISTS mistakes (user TEXT REFERENCES users(id), qid TEXT, reason TEXT, seconds REAL, average REAL, chosen TEXT, choices TEXT, PRIMARY KEY(user,qid))");
    }
    // INSERT·UPDATE·DELETE 같은 SQL 명령을 실행한다.
    synchronized void run(String sql, Object... values) {
        try (PreparedStatement st = con.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) st.setObject(i + 1, values[i]);
            st.execute();
        } catch (SQLException e) { throw new IllegalStateException("DB 저장 오류: " + e.getMessage(), e); }
    }
    // SELECT 결과를 문자열 배열 목록으로 반환한다.
    synchronized List<String[]> rows(String sql, Object... values) {
        try (PreparedStatement st = con.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) st.setObject(i + 1, values[i]);
            List<String[]> rows = new ArrayList<>();
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    String[] row = new String[rs.getMetaData().getColumnCount()];
                    for (int i = 0; i < row.length; i++) row[i] = Objects.toString(rs.getString(i + 1), "");
                    rows.add(row);
                }
            }
            return rows;
        } catch (SQLException e) { throw new IllegalStateException("DB 조회 오류: " + e.getMessage(), e); }
    }
    // 회원 아이디와 비밀번호가 입력 규칙에 맞는지 검사한다.
    static void validate(String id, char[] password) {
        if (!id.matches("[A-Za-z0-9]{1,20}")) throw new IllegalArgumentException("아이디는 영문·숫자 1~20자로 입력하세요. 한/영 키도 확인하세요.");
        if (!new String(password).matches("(?=.*[A-Za-z])(?=.*[0-9])[A-Za-z0-9]{4,64}"))
            throw new IllegalArgumentException("비밀번호는 영문과 숫자를 모두 포함한 4~64자입니다. 기호와 한글은 사용할 수 없습니다.");
    }
    // 보안용 무작위 토큰을 생성한다.
    static String randomToken() {
        byte[] bytes = new byte[32]; new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    // 비밀번호 원문 대신 검증용 해시를 계산한다.
    static String hash(char[] password, String salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, Base64.getUrlDecoder().decode(salt), 600000, 256);
        try { return Base64.getEncoder().encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded()); }
        finally { spec.clearPassword(); }
    }
    // 자동 로그인 토큰의 해시값을 계산한다.
    static String tokenHash(String token) throws Exception {
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    // 중복 아이디를 확인하고 새 회원을 저장한다.
    void join(String id, char[] password) throws Exception {
        validate(id, password);
        if (!rows("SELECT id FROM users WHERE id=?", id).isEmpty()) throw new IllegalArgumentException("이미 사용 중인 아이디입니다.");
        String salt = randomToken(); run("INSERT INTO users(id,hash,salt) VALUES(?,?,?)", id, hash(password, salt), salt);
    }
    // 저장된 비밀번호 해시와 비교해 로그인하고 자동 로그인을 설정한다.
    void login(String id, char[] password, boolean remember) throws Exception {
        List<String[]> users = rows("SELECT hash,salt FROM users WHERE id=?", id);
        if (users.isEmpty() || !MessageDigest.isEqual(users.get(0)[0].getBytes(), hash(password, users.get(0)[1]).getBytes()))
            throw new IllegalArgumentException("아이디 또는 비밀번호가 맞지 않습니다.");
        forget(id);
        if (remember) {
            String token = randomToken();
            run("UPDATE users SET token=?,expires=? WHERE id=?", tokenHash(token), Instant.now().plusSeconds(604800).getEpochSecond(), id);
            Csv.atomic(session, id + "\n" + token);
            try { Files.setPosixFilePermissions(session, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------")); }
            catch (UnsupportedOperationException ignored) { }
        }
    }
    // 세션 파일과 DB의 토큰·만료 시간을 확인한다.
    String autoLogin() throws Exception {
        if (!Files.exists(session)) return "";
        List<String> lines = Files.readAllLines(session);
        if (lines.size() == 2) {
            List<String[]> found = rows("SELECT id FROM users WHERE id=? AND token=? AND expires>?", lines.get(0), tokenHash(lines.get(1)), Instant.now().getEpochSecond());
            if (!found.isEmpty()) return found.get(0)[0];
        }
        Files.deleteIfExists(session); return "";
    }
    // 자동 로그인 정보를 지우고 로그아웃한다.
    void forget(String user) throws IOException {
        run("UPDATE users SET token='',expires=0 WHERE id=?", user); Files.deleteIfExists(session);
    }
    // 사용자별 저장된 학습 설정을 읽는다.
    Profile profile(String user) throws IOException {
        List<String[]> rows = rows("SELECT value FROM settings WHERE user=?", user);
        return rows.isEmpty() ? new Profile() : Profile.unpack(rows.get(0)[0]);
    }
    // 학교·시험일·학습 모드 등의 설정을 저장한다.
    void save(String user, Profile p) throws IOException {
        run("INSERT INTO settings VALUES(?,?) ON CONFLICT(user) DO UPDATE SET value=excluded.value", user, p.pack());
    }
    // 사용자의 문제별 진행 상태를 읽는다.
    Map<String, String[]> progress(String user) {
        Map<String, String[]> result = new HashMap<>();
        for (String[] row : rows("SELECT qid,done,day FROM progress WHERE user=?", user)) result.put(row[0], row);
        return result;
    }
    // 같은 유형 문제의 평균 풀이 시간을 계산한다.
    double average(String user, Question q) {
        String[] r = rows("SELECT COALESCE(SUM(seconds),0),COALESCE(SUM(attempts),0) FROM progress WHERE user=? AND type=?", user, q.type).get(0);
        return Double.parseDouble(r[1]) == 0 ? q.limit() / 2.0 : Double.parseDouble(r[0]) / Double.parseDouble(r[1]);
    }
    // 정오답, 진행률, 오답노트는 한 트랜잭션으로 함께 저장한다.
    // 정답 여부와 풀이 시간, 오답 기록을 하나의 트랜잭션으로 저장한다.
    synchronized String answer(String user, Question q, String chosen, double seconds, double average, List<String> choices) throws SQLException {
        seconds = Math.max(0, Math.min(seconds, q.limit()));
        boolean correct = seconds < q.limit() && chosen.equals(q.answer);
        String reason = correct ? "" : Question.reason(seconds, average, q.limit());
        con.setAutoCommit(false);
        try {
            run("INSERT INTO progress VALUES(?,?,?,?,?,?,?) ON CONFLICT(user,qid) DO UPDATE SET done=excluded.done,day=excluded.day,seconds=progress.seconds+excluded.seconds,attempts=progress.attempts+excluded.attempts",
                    user, q.id, q.type, correct ? 1 : 0, correct ? LocalDate.now().toString() : "", seconds < q.limit() ? seconds : 0, seconds < q.limit() ? 1 : 0);
            if (correct) run("DELETE FROM mistakes WHERE user=? AND qid=?", user, q.id);
            else run("INSERT INTO mistakes VALUES(?,?,?,?,?,?,?) ON CONFLICT(user,qid) DO UPDATE SET reason=excluded.reason,seconds=excluded.seconds,average=excluded.average,chosen=excluded.chosen,choices=excluded.choices",
                    user, q.id, reason, seconds, average, chosen, Csv.line(choices.toArray(new String[0])));
            con.commit(); return reason;
        } catch (RuntimeException | SQLException e) { con.rollback(); throw e; }
        finally { con.setAutoCommit(true); }
    }
    @Override public void close() throws SQLException { con.close(); }
}
