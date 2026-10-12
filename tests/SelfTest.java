import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import com.sun.net.httpserver.HttpServer;

// JUnit 없이 main을 실행해 검사한다. 임시 폴더를 사용하므로 실제 학습 기록은 바뀌지 않는다.
public class SelfTest {
    static int passed;
    static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        passed++; System.out.println("PASS " + message);
    }
    static void fails(Design.Action action, String message) throws Exception {
        boolean failed = false;
        try { action.run(); } catch (Exception e) { failed = true; }
        check(failed, message);
    }
    static StudyProfile profile() {
        StudyProfile p = new StudyProfile(); p.putText("school", "테스트고등학교"); p.putText("book", "sample_high1");
        p.putText("units", "Lesson1;Lesson2"); return p;
    }
    static void core(Path root) throws Exception {
        check(CsvFile.parse("").isEmpty(), "empty CSV");
        check(CsvFile.parse("\uFEFFa,b\r\n1,2\r\n").size() == 2, "BOM and CRLF");
        String[] cells = {"쉼표,예제", "큰\"따옴표", "여러\n줄", "", "한글", "\\"};
        check(Arrays.equals(CsvFile.parse(CsvFile.line(cells)).get(0), cells), "CSV round trip with quotes/newlines/Unicode");
        check(CsvFile.parse("a,b,").get(0).length == 3, "trailing empty CSV field");
        check(CsvFile.parse("\n\r\na,b\n\n").size() == 1, "ignore empty CSV rows");
        fails(() -> CsvFile.parse("\"unclosed"), "reject unclosed CSV quote");
        fails(() -> CsvFile.parse("\"a\"x,b"), "reject text after closing CSV quote");
        Path temp = Files.createTempDirectory("englishsync-core-");
        CsvFile.atomic(temp.resolve("save.txt"), "처음"); CsvFile.atomic(temp.resolve("save.txt"), "두 번째");
        check(Files.readString(temp.resolve("save.txt")).equals("두 번째"), "atomic file overwrite");
        TextbookManager c = new TextbookManager(root); StudyProfile p = profile();
        check(c.selected(p, "").size() == 40, "40 original sample questions");
        check(c.selected(p, "어휘").size() == 20, "20 vocabulary questions");
        check(c.selected(p, "본문").size() == 10, "10 passage questions");
        check(c.selected(p, "문법").size() == 10, "10 grammar questions");
        int stars = 0; for (Question q : c.questions) if (q.book.equals("sample_high1") && q.star) stars++;
        check(stars == 20, "20 starred questions");
        check(c.units("plan_example").isEmpty(), "registered book without data");
        p.putText("units", "Lesson1"); check(c.selected(p, "").size() == 20, "unit filtering");
        p.putText("units", "Lesson1;Lesson2");
        boolean validOptions = true;
        for (Question q : c.questions) {
            for (int i = 0; i < 100; i++) {
                List<String> options = q.choices(c.questions);
                validOptions &= options.size() == 4 && new HashSet<>(options).size() == 4 && options.contains(q.answer);
                for (String option : options) {
                    boolean found = false;
                    for (Question x : c.questions) if (x.book.equals(q.book) && x.unit.equals(q.unit) && x.type.equals(q.type) && x.answer.equals(option)) found = true;
                    validOptions &= found;
                }
            }
        }
        check(validOptions, "4000 choice shuffles: correct answer, uniqueness, same unit/type");
        Question word = c.selected(p, "어휘").get(0), passage = c.selected(p, "본문").get(0), grammar = c.selected(p, "문법").get(0);
        check(word instanceof WordQuestion && word.limit() == 15, "vocabulary inheritance and time limit");
        check(passage instanceof PassageQuestion && passage.limit() == 40, "passage inheritance and time limit");
        check(grammar instanceof GrammarQuestion && grammar.limit() == 25, "grammar inheritance and time limit");
        check(word.choices(Collections.singletonList(word)).size() == 1, "one-choice fallback when distractors are absent");
        check(Question.reason(1, 7.5, 15).equals("기초 암기 부족"), "fast wrong answer");
        check(Question.reason(7.5, 7.5, 15).equals("기초 암기 부족"), "mean boundary");
        check(Question.reason(12, 7.5, 15).equals("개념 미숙"), "slow wrong answer");
        check(Question.reason(15, 7.5, 15).equals("시간 초과"), "exact timeout boundary");
        check(Question.reason(30, 7.5, 15).equals("시간 초과"), "delayed timer event");
        p.putText("exam", LocalDate.now()); check(p.days() == 0 && p.dday().equals("D-Day"), "D-Day zero");
        check(p.target("어휘", 20) == 10 && p.target("본문", 10) == 5, "cram targets");
        p.putText("mode", "전 범위 꼼꼼"); p.putText("exam", LocalDate.now().plusDays(10));
        check(p.target("어휘", 20) == 2 && p.target("문법", 10) == 1, "full-mode daily division");
        p.putText("exam", LocalDate.now()); check(p.target("어휘", 20) == 20, "no divide by zero on exam day");
        check(p.target("어휘", 0) == 0, "empty question type");
        check(StudyProfile.unpack(p.pack()).get("school").equals(p.get("school")), "profile Unicode serialization");
        p.putText("exam", LocalDate.now().minusDays(1)); check(p.days() < 0, "expired exam detection");
        check(p.schoolKey().equals("manual:테스트고등학교"), "manual school grouping");
        p.putText("office", "B10"); p.putText("code", "123"); check(p.schoolKey().equals("B10:123"), "verified school grouping");
        Database.validate("user1", "abcd123".toCharArray()); check(true, "valid membership fields");
        fails(() -> Database.validate("한글", "abcd123".toCharArray()), "reject non-ASCII user ID");
        fails(() -> Database.validate("user1", "abcd".toCharArray()), "password must contain a digit");
        fails(() -> Database.validate("user1", "1234".toCharArray()), "password must contain a letter");
        fails(() -> Database.validate("user1", "a1".toCharArray()), "password minimum length");
        String salt = Database.randomToken(), hash = Database.hash("abcd123".toCharArray(), salt);
        check(hash.equals(Database.hash("abcd123".toCharArray(), salt)), "password hash verification");
        check(!hash.equals(Database.hash("abcd123".toCharArray(), Database.randomToken())), "independent password salts");
        check(!Database.randomToken().equals(Database.randomToken()), "random auto-login tokens");
        ScoreManager scores = new ScoreManager(temp); p = profile(); TextbookManager.Book book = c.book("sample_high1");
        check(scores.add("user1", p, book, 13, 15)[9].equals("86"), "ranking score uses integer truncation");
        scores.add("user1", p, book, 15, 15); scores.add("user2", p, book, 15, 15); scores.add("user3", p, book, 12, 15);
        List<String[]> ranks = scores.local(p, book, true);
        check(ranks.size() == 3, "keep each person's best score");
        check(ranks.get(0)[0].equals("1") && ranks.get(1)[0].equals("1") && ranks.get(2)[0].equals("3"), "competition ranks with ties");
        check(scores.previous("user1", p.scope())[9].equals("100"), "previous score in same scope");
        check(scores.completedToday("user1", p.scope()), "ranking stage completion today");
        check(new ScoreManager(temp).all().size() == 4, "scores persist across new instances");
        check(ScoreManager.mask("user1").equals("u***"), "mask other users");
        StudyProfile other = StudyProfile.unpack(p.pack()); other.putText("grade", "2");
        check(scores.local(other, book, true).isEmpty(), "ranking grade separation");
        other = StudyProfile.unpack(p.pack()); other.putText("school", "다른고등학교");
        check(scores.local(other, book, true).isEmpty(), "school ranking filtering");
        check(scores.local(other, book, false).size() == 3, "publisher ranking across schools");
        String json = OnlineService.json("name", "쉼표,\"\n\\", "score", 86);
        check(json.equals("{\"name\":\"쉼표,\\\"\\u000a\\\\\",\"score\":86}"), "JSON request escaping");
        check(OnlineService.tokenField("{\"access_token\":\"abc.def-ghi_12\"}", "access_token").equals("abc.def-ghi_12"), "auth token field extraction");
        fails(() -> OnlineService.tokenField("{}", "access_token"), "missing token rejected");
        check(OnlineService.xmlRows("<RESULT><CODE>INFO-200</CODE></RESULT>").isEmpty(), "NEIS no-data response");
        fails(() -> OnlineService.xmlRows("<RESULT><CODE>ERROR-300</CODE></RESULT>"), "NEIS error response");
        String date = LocalDate.now().plusDays(3).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
        String xml = "<SchoolSchedule><row><EVENT_NM>중간고사</EVENT_NM><AA_YMD>" + date + "</AA_YMD><ONE_GRADE_EVENT_YN>Y</ONE_GRADE_EVENT_YN><TW_GRADE_EVENT_YN>N</TW_GRADE_EVENT_YN></row></SchoolSchedule>";
        check(OnlineService.nearestExam(OnlineService.xmlRows(xml), 1, LocalDate.now())[0].equals(LocalDate.now().plusDays(3).function toString() { [native code] }()), "nearest future exam");
        check(OnlineService.nearestExam(OnlineService.xmlRows(xml), 2, LocalDate.now()) == null, "NEIS grade-specific exclusion");
        check(OnlineService.nearestExam(OnlineService.xmlRows(xml), 1, LocalDate.now().plusDays(4)) == null, "exclude past exams");
        OnlineService api = new OnlineService(temp); check(!api.ready(), "local use without online configuration");
        fails(() -> api.cloudUrl(), "missing cloud configuration message");
        fails(() -> api.schools("미림"), "missing NEIS key message");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> {
            byte[] body = "한글 응답".getBytes(StandardCharsets.UTF_8); ex.sendResponseHeaders(200, body.length); ex.getResponseBody().write(body); ex.close();
        });
        server.createContext("/fail", ex -> { ex.sendResponseHeaders(503, -1); ex.close(); }); server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            check(api.request(base + "/ok", null, "", "text/plain", false).equals("한글 응답"), "HTTP client UTF-8 response (local mock)");
            fails(() -> api.request(base + "/fail", null, "", "text/plain", false), "HTTP error handling (local mock)");
        } finally { server.stop(0); }
    }
    static void database(Path root) throws Exception {
        Path data = Files.createTempDirectory("englishsync-db-"); TextbookManager c = new TextbookManager(root); Question q = c.selected(profile(), "어휘").get(0);
        try (Database db = new Database(data)) {
            check(db.rows("SELECT name FROM sqlite_master WHERE type='table'").size() == 4, "four SQLite tables");
            db.join("user1", "abcd123".toCharArray()); db.join("user2", "abcd123".toCharArray());
            fails(() -> db.join("user1", "abcd123".toCharArray()), "duplicate membership ID");
            fails(() -> db.login("user1", "wrong123".toCharArray(), false), "incorrect password");
            fails(() -> db.login("' OR 1=1 --", "abcd123".toCharArray(), false), "parameterized login query");
            db.login("user1", "abcd123".toCharArray(), true); check(db.autoLogin().equals("user1"), "automatic login token");
            check(!Files.readString(data.resolve("session.txt")).contains("abcd123"), "session file contains no password");
            db.save("user1", profile()); check(db.profile("user1").scope().equals(profile().scope()), "settings saved in SQLite");
            List<String> options = q.choices(c.questions); double avg = db.average("user1", q);
            check(avg == 7.5, "default average is half the time limit");
            check(db.answer("user1", q, "wrong", 1, avg, options).equals("기초 암기 부족"), "fast mistake saved");
            check(db.rows("SELECT qid FROM mistakes WHERE user=?", "user1").size() == 1, "one mistake per question");
            check(db.answer("user1", q, "wrong", 12, db.average("user1", q), options).equals("개념 미숙"), "mistake updated after retry");
            check(db.answer("user1", q, q.answer, 15, db.average("user1", q), options).equals("시간 초과"), "late correct answer counts as timeout");
            check(db.average("user1", q) == 6.5, "exclude timeouts from mean");
            check(db.answer("user1", q, q.answer, 1, db.average("user1", q), options).isEmpty(), "correct retry");
            check(db.rows("SELECT qid FROM mistakes WHERE user=?", "user1").isEmpty(), "remove corrected mistake");
            check(MainWindow.solved(db.progress("user1"), q), "mastery saved");
            check(db.progress("user2").isEmpty(), "separate user progress");
            db.run("CREATE TRIGGER fail_mistake BEFORE INSERT ON mistakes BEGIN SELECT RAISE(ABORT,'test save failure'); END");
            fails(() -> db.answer("user1", q, "wrong", 1, 2, options), "simulated save failure");
            check(MainWindow.solved(db.progress("user1"), q), "transaction rollback restores mastery");
            db.run("DROP TRIGGER fail_mistake");
            db.run("UPDATE users SET expires=0 WHERE id=?", "user1"); check(db.autoLogin().isEmpty(), "expired session rejected");
        }
        try (Database db = new Database(data)) {
            check(MainWindow.solved(db.progress("user1"), q), "progress persists after reopening DB");
            check(db.profile("user1").scope().equals(profile().scope()), "settings persist after reopening DB");
            db.forget("user1"); check(db.autoLogin().isEmpty(), "logout clears automatic login");
        }
    }
    public static void main(String[] args) throws Exception {
        Path root = Main.root(); core(root);
        if (Arrays.asList(args).contains("--db")) database(root);
        else System.out.println("NOT RUN: native SQLite/JDBC integration (run with --db after installing the driver)");
        System.out.println("TOTAL PASS: " + passed);
    }
}
