// 나이스 학교 검색과 Supabase 온라인 랭킹
// 학교 검색, 시험일 조회, 온라인 랭킹 연결
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

    // 나이스 API / Supabase 연결
class OnlineService {
    final Properties config = new Properties();
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    // OnlineService 기능
    OnlineService(Path root) throws IOException {
        Path file = root.resolve("config.properties");
        if (Files.exists(file)) try (Reader r = Files.newBufferedReader(file)) { config.load(r); }
    }
    // Supabase 설정 확인
    boolean ready() { // Supabase 설정 확인
        String url = config.getProperty("supabase.url", ""); // 서버 주소
        String key = config.getProperty("supabase.key", "").trim(); // 인증키
        return !url.isBlank() && !key.isBlank(); // 두 값이 있으면 사용 가능
    }
    // 서버에 요청 보내기
    String request(String url, String body, String token, String accept, boolean cloud) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", cloud ? accept : "*/*")
                .header("User-Agent", "curl/8.0");
        if (cloud) { // Supabase 요청이면
            b.header("apikey", config.getProperty("supabase.key", "").trim()); // 인증키 추가
        }
        if (!token.isEmpty()) { // 로그인 토큰이 있으면
            b.header("Authorization", "Bearer " + token); // 토큰 추가
        }
        if (body != null) { // 보낼 데이터가 있으면
            b.header("Content-Type", "application/json"); // JSON 형식 설정
            b.POST(HttpRequest.BodyPublishers.ofString(body)); // 데이터 전송
        }
        HttpResponse<String> r = client.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() < 200 || r.statusCode() >= 300) {
            throw new IOException("HTTP " + r.statusCode()
                    + "\n서버 응답: " + r.body().substring(0, Math.min(500, r.body().length())));
        }
        return r.body();
    }
    // 검색어 URL 형식으로 바꾸기
    static String enc(String s) { // 검색어를 URL 형식으로 변경
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
    // 나이스 XML 결과 읽기
    static List<Element> xmlRows(String xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setFeature("http://xml.org/sax/features/external-general-entities", false);
        f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        f.setXIncludeAware(false); // 외부 XML 포함 방지
        f.setExpandEntityReferences(false); // 외부 엔티티 확장 방지
        Document doc = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        NodeList codes = doc.getElementsByTagName("CODE");
        for (int i = 0; i < codes.getLength(); i++) {
            String code = codes.item(i).getTextContent();
            if (code.equals("INFO-200")) { // 검색 결과가 없으면
                return new ArrayList<>();
            }
            if (!code.equals("INFO-000")) { // 정상 응답이 아니면
                throw new IOException("나이스 응답 " + code + ": 인증키 또는 요청 조건을 확인하세요.");
            }
        }
        List<Element> rows = new ArrayList<>(); // 검색 결과 목록
        NodeList nodes = doc.getElementsByTagName("row"); // XML의 행 목록
        for (int i = 0; i < nodes.getLength(); i++) { // 결과를 하나씩 확인
            rows.add((Element) nodes.item(i)); // 결과 목록에 추가
        }
        return rows;
    }
    // XML에서 필요한 값 가져오기
    static String field(Element e, String key) {
        NodeList list = e.getElementsByTagName(key); // XML 항목 찾기
        if (list.getLength() == 0) { // 항목이 없으면
            return "";
        } else {
            return list.item(0).getTextContent(); // 항목 내용 가져오기
        }
    }
    // 나이스 결과 여러 페이지 불러오기
    // 나이스 결과 합치기
    List<Element> neis(String service, String query) throws Exception {
        String key = config.getProperty("neis.key", "").trim(); // 설정값 가져오기
        if (key.isEmpty()) { // 인증키가 없으면
            throw new IOException("나이스 인증키가 없습니다.");
        }
        String base = config.getProperty("neis.url", "https://open.neis.go.kr/hub/");
        if (!base.endsWith("/")) { // 주소 끝에 슬래시가 없으면
            base += "/"; // 슬래시 추가
        }
        List<Element> all = new ArrayList<>();
        for (int page = 1; page <= 10; page++) {
            String url = base + service + "?KEY=" + enc(key) + "&Type=xml&pIndex=" + page
                    + "&pSize=100" + query;
            List<Element> rows = xmlRows(request(url, null, "", "application/xml", false));
            all.addAll(rows);
            if (rows.size() < 100) { // 마지막 페이지이면
                break; // 반복 종료
            }
        }
        return all;
    }
    // 중학교 / 고등학교 검색
    List<String[]> schools(String name) throws Exception {
        List<String[]> result = new ArrayList<>();
        for (Element e : neis("schoolInfo", "&SCHUL_NM=" + enc(name))) { // 검색된 학교 하나씩 확인
            if (field(e, "SCHUL_KND_SC_NM").matches("중학교|고등학교")) { // 중학교 또는 고등학교이면
                result.add(new String[]{field(e, "SCHUL_NM"), field(e, "ATPT_OFCDC_SC_CODE"), field(e, "SD_SCHUL_CODE"), field(e, "SCHUL_KND_SC_NM"), field(e, "ORG_RDNMA")}); // 학교 정보 저장
            }
        }
        return result;
    }
    // 학교 시험 일정 찾기
    String[] exam(StudyProfile p) throws Exception {
        if (p.get("code").isEmpty()) throw new IOException("학교 검색 결과에서 학교를 먼저 선택하세요. 직접 날짜 입력도 가능합니다."); // 저장된 값 가져오기
        DateTimeFormatter fmt = DateTimeFormatter.BASIC_ISO_DATE;
        String query = "&ATPT_OFCDC_SC_CODE=" + enc(p.get("office")) + "&SD_SCHUL_CODE=" + enc(p.get("code"))
                + "&AA_FROM_YMD=" + LocalDate.now().format(fmt) + "&AA_TO_YMD=" + LocalDate.now().plusDays(365).format(fmt);
        return nearestExam(neis("SchoolSchedule", query), Integer.parseInt(p.get("grade")), LocalDate.now()); // 저장된 값 가져오기
    }
    // 가장 가까운 시험일 선택
    static String[] nearestExam(List<Element> rows, int grade, LocalDate today) {
        String[] keys = {"ONE_GRADE_EVENT_YN", "TW_GRADE_EVENT_YN", "THREE_GRADE_EVENT_YN"};
        String[] best = null;
        for (Element e : rows) {
            String name = field(e, "EVENT_NM"), day = field(e, "AA_YMD");
            if (field(e, keys[grade - 1]).equals("N") || !name.matches(".*(중간|기말|지필|정기고사).*")) continue;
            try {
                LocalDate date = LocalDate.parse(day, DateTimeFormatter.BASIC_ISO_DATE);
                if (!date.isBefore(today) && (best == null || date.isBefore(LocalDate.parse(best[0])))) best = new String[]{date.toString(), name};
            } catch (java.time.format.DateTimeParseException ignored) { }
        }
        return best;
    }
    // Supabase 주소랑 키 확인
    String cloudUrl() throws IOException {
        if (!ready()) { // 서버 설정이 없으면
            throw new IOException("온라인 랭킹 미설정입니다. config.properties와 sql/supabase.sql 안내를 확인하세요.");
        }
        String url = config.getProperty("supabase.url").trim().replaceAll("/+$", ""); // 설정값 가져오기
        String key = config.getProperty("supabase.key").trim(); // 설정값 가져오기
        if (key.startsWith("sb_secret_") || (key.split("\\.").length == 3 && new String(Base64.getUrlDecoder().decode(key.split("\\.")[1]), StandardCharsets.UTF_8).contains("service_role")))
            throw new IOException("관리자 키는 사용하지 마세요. publishable key 또는 anon key를 넣으세요.");
        URI uri = URI.create(url);
        if (!"https".equals(uri.getScheme()) && !"localhost".equals(uri.getHost()) && !"127.0.0.1".equals(uri.getHost())) throw new IOException("Supabase URL은 https 주소여야 합니다.");
        return url;
    }
    // 인증 응답 중 영문·숫자 기호로만 된 토큰/UUID 필드만 읽는다. 일반 JSON 파서가 아니다.
    // 로그인 토큰 가져오기
    static String tokenField(String json, String key) throws IOException {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([A-Za-z0-9._~+/=\\-]+)\"").matcher(json);
        if (!m.find()) { // 토큰을 찾지 못했으면
            throw new IOException("온라인 인증 응답의 " + key + " 항목을 확인할 수 없습니다.");
        }
        return m.group(1);
    }
    // 보낼 데이터 JSON으로 만들기
    static String json(Object... pairs) {
        StringJoiner j = new StringJoiner(",", "{", "}");
        for (int i = 0; i < pairs.length; i += 2) j.add(quote(pairs[i].toString()) + ":" + (pairs[i + 1] instanceof Number ? pairs[i + 1] : quote(pairs[i + 1].toString()))); // 패널에 항목 추가
        return j.toString();
    }
    // JSON 특수문자 처리
    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
    // Supabase 로그인 / 토큰 갱신
    String authenticate(Database db, String user) throws Exception {
        String base = cloudUrl(); // Supabase 주소 가져오기
        String[] old = db.rows("SELECT cloud_id,cloud_token FROM users WHERE id=?", user).get(0); // 기존 온라인 로그인 정보
        String response = request(base + (old[1].isEmpty() ? "/auth/v1/signup" : "/auth/v1/token?grant_type=refresh_token"),
                old[1].isEmpty() ? "{\"data\":{}}" : json("refresh_token", old[1]), "", "application/json", true);
        String access = tokenField(response, "access_token"), refresh = tokenField(response, "refresh_token");
        String id = tokenField(new String(Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8), "sub");
        UUID.fromString(id);
        if (!old[0].isEmpty() && !old[0].equals(id)) throw new IOException("온라인 계정이 달라졌습니다. 기존 설정을 확인하세요.");
        db.run("UPDATE users SET cloud_id=?,cloud_token=? WHERE id=?", id, refresh, user); return access;
    }
    // 안 올린 점수 업로드
    int sync(Database db, ScoreManager scores, String user) throws Exception {
        String access = authenticate(db, user); // 온라인 로그인
        List<String[]> rows = scores.all(); // 저장된 점수 가져오기
        int count = 0; // 전송한 점수 개수
        for (String[] r : rows) { // 점수 하나씩 확인
            if (!r[1].equals(user) || !r[13].isEmpty()) {
                continue; // 다른 사용자이거나 이미 전송한 점수는 건너뛰기
            }
            request(cloudUrl() + "/rest/v1/rpc/englishsync_submit", json("p_attempt", r[0], "p_nickname", ScoreManager.mask(user), "p_school", r[3], "p_level", r[4], "p_grade", Integer.parseInt(r[5]),
                    "p_publisher", r[6], "p_author", r[7], "p_units", r[8], "p_correct", Integer.parseInt(r[10]), "p_total", Integer.parseInt(r[11])), access, "application/json", true);
            r[13] = "yes"; // 전송 완료 표시
            scores.write(rows); // SQLite에 전송 상태 저장
            count++; // 전송 개수 증가
        }
        return count;
    }
    // 온라인 랭킹 불러오기
    List<String[]> ranking(Database db, String user, StudyProfile p, TextbookManager.Book book, boolean school) throws Exception {
        String access = authenticate(db, user);
        List<String[]> rows = CsvFile.parse(request(cloudUrl() + "/rest/v1/rpc/englishsync_ranking", json("p_scope", school ? "school" : "publisher", "p_value", school ? p.schoolKey() : book.publisher,
                "p_level", p.get("level"), "p_grade", Integer.parseInt(p.get("grade"))), access, "text/csv", true)); // 저장된 값 가져오기
        if (rows.isEmpty() || !Arrays.equals(rows.remove(0), new String[]{"rank", "player_id", "nickname", "score"})) throw new IOException("온라인 랭킹 헤더가 다릅니다. 제공된 SQL을 확인하세요.");
        for (String[] r : rows) { // 랭킹 기록 하나씩 확인
            if (r.length != 4) { // 열 개수가 다르면
                throw new IOException("온라인 랭킹 응답 형식이 다릅니다. 제공된 SQL을 확인하세요.");
            }
        }
        return rows;
    }
}
