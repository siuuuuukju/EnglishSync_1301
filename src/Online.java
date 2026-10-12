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

    // 나이스 학교·학사일정 API와 Supabase 인증·점수·랭킹 통신을 담당한다.
class Online {
    final Properties config = new Properties();
    private final HttpClient client = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    Online(Path root) throws IOException {
        Path file = root.resolve("config.properties");
        if (Files.exists(file)) try (Reader r = Files.newBufferedReader(file)) { config.load(r); }
    }
    // Supabase 연결 주소와 공개 키가 설정됐는지 확인한다.
    boolean ready() { return !config.getProperty("supabase.url", "").isBlank() && !config.getProperty("supabase.key", "").trim().isBlank(); }
    // HTTP 요청을 보내고 실패 상태코드면 오류를 알린다.
    String request(String url, String body, String token, String accept, boolean cloud) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", cloud ? accept : "*/*")
                .header("User-Agent", "curl/8.0");
        if (cloud) b.header("apikey", config.getProperty("supabase.key", "").trim());
        if (!token.isEmpty()) b.header("Authorization", "Bearer " + token);
        if (body != null) b.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
        HttpResponse<String> r = client.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() < 200 || r.statusCode() >= 300) {
            throw new IOException("HTTP " + r.statusCode()
                    + "\n서버 응답: " + r.body().substring(0, Math.min(500, r.body().length())));
        }
        return r.body();
    }
    // URL에 넣을 검색어·인증키를 안전하게 인코딩한다.
    static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    // 나이스 XML 응답의 상태코드를 확인하고 row 목록을 추출한다.
    static List<Element> xmlRows(String xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        f.setFeature("http://xml.org/sax/features/external-general-entities", false);
        f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        f.setXIncludeAware(false); f.setExpandEntityReferences(false);
        Document doc = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        NodeList codes = doc.getElementsByTagName("CODE");
        for (int i = 0; i < codes.getLength(); i++) {
            String code = codes.item(i).getTextContent();
            if (code.equals("INFO-200")) return new ArrayList<>();
            if (!code.equals("INFO-000")) throw new IOException("나이스 응답 " + code + ": 인증키 또는 요청 조건을 확인하세요.");
        }
        List<Element> rows = new ArrayList<>(); NodeList nodes = doc.getElementsByTagName("row");
        for (int i = 0; i < nodes.getLength(); i++) rows.add((Element) nodes.item(i));
        return rows;
    }
    // XML 한 행에서 원하는 항목의 값을 읽는다.
    static String field(Element e, String key) {
        NodeList list = e.getElementsByTagName(key); return list.getLength() == 0 ? "" : list.item(0).getTextContent();
    }
    // 나이스 API에서 한 페이지씩 받아 학교/학사일정 데이터를 모은다.
    // 나이스 API를 페이지별로 호출해 결과를 합친다.
    List<Element> neis(String service, String query) throws Exception {
        String key = config.getProperty("neis.key", "").trim();
        if (key.isEmpty()) throw new IOException("나이스 인증키가 없습니다.");
        String base = config.getProperty("neis.url", "https://open.neis.go.kr/hub/");
        if (!base.endsWith("/")) base += "/";
        List<Element> all = new ArrayList<>();
        for (int page = 1; page <= 10; page++) {
            String url = base + service + "?KEY=" + enc(key) + "&Type=xml&pIndex=" + page
                    + "&pSize=100" + query;
            List<Element> rows = xmlRows(request(url, null, "", "application/xml", false));
            all.addAll(rows);
            if (rows.size() < 100) break;
        }
        return all;
    }
    // 학교 이름으로 검색한 결과에서 중·고등학교만 추린다.
    List<String[]> schools(String name) throws Exception {
        List<String[]> result = new ArrayList<>();
        for (Element e : neis("schoolInfo", "&SCHUL_NM=" + enc(name)))
            if (field(e, "SCHUL_KND_SC_NM").matches("중학교|고등학교")) result.add(new String[]{field(e, "SCHUL_NM"), field(e, "ATPT_OFCDC_SC_CODE"), field(e, "SD_SCHUL_CODE"), field(e, "SCHUL_KND_SC_NM"), field(e, "ORG_RDNMA")});
        return result;
    }
    // 선택한 학교의 향후 학사일정을 조회한다.
    String[] exam(Profile p) throws Exception {
        if (p.get("code").isEmpty()) throw new IOException("학교 검색 결과에서 학교를 먼저 선택하세요. 직접 날짜 입력도 가능합니다.");
        DateTimeFormatter fmt = DateTimeFormatter.BASIC_ISO_DATE;
        String query = "&ATPT_OFCDC_SC_CODE=" + enc(p.get("office")) + "&SD_SCHUL_CODE=" + enc(p.get("code"))
                + "&AA_FROM_YMD=" + LocalDate.now().format(fmt) + "&AA_TO_YMD=" + LocalDate.now().plusDays(365).format(fmt);
        return nearestExam(neis("SchoolSchedule", query), Integer.parseInt(p.get("grade")), LocalDate.now());
    }
    // 학년과 날짜에 맞는 가장 가까운 시험 일정을 찾는다.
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
    // Supabase 주소와 공개용 키의 안전성을 확인한다.
    String cloudUrl() throws IOException {
        if (!ready()) throw new IOException("온라인 랭킹 미설정입니다. config.properties와 sql/supabase.sql 안내를 확인하세요.");
        String url = config.getProperty("supabase.url").trim().replaceAll("/+$", "");
        String key = config.getProperty("supabase.key").trim();
        if (key.startsWith("sb_secret_") || (key.split("\\.").length == 3 && new String(Base64.getUrlDecoder().decode(key.split("\\.")[1]), StandardCharsets.UTF_8).contains("service_role")))
            throw new IOException("관리자 키는 사용하지 마세요. publishable key 또는 anon key를 넣으세요.");
        URI uri = URI.create(url);
        if (!"https".equals(uri.getScheme()) && !"localhost".equals(uri.getHost()) && !"127.0.0.1".equals(uri.getHost())) throw new IOException("Supabase URL은 https 주소여야 합니다.");
        return url;
    }
    // 인증 응답 중 영문·숫자 기호로만 된 토큰/UUID 필드만 읽는다. 일반 JSON 파서가 아니다.
    // 인증 JSON 응답에서 필요한 토큰 문자열을 찾는다.
    static String tokenField(String json, String key) throws IOException {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([A-Za-z0-9._~+/=\\-]+)\"").matcher(json);
        if (!m.find()) throw new IOException("온라인 인증 응답의 " + key + " 항목을 확인할 수 없습니다.");
        return m.group(1);
    }
    // API에 보낼 JSON 객체 문자열을 만든다.
    static String json(Object... pairs) {
        StringJoiner j = new StringJoiner(",", "{", "}");
        for (int i = 0; i < pairs.length; i += 2) j.add(quote(pairs[i].toString()) + ":" + (pairs[i + 1] instanceof Number ? pairs[i + 1] : quote(pairs[i + 1].toString())));
        return j.toString();
    }
    // 문자열의 특수문자를 JSON 규칙에 맞게 바꾼다.
    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }
    // Supabase 익명 로그인 또는 토큰 갱신을 처리한다.
    String authenticate(DB db, String user) throws Exception {
        String base = cloudUrl(); String[] old = db.rows("SELECT cloud_id,cloud_token FROM users WHERE id=?", user).get(0);
        String response = request(base + (old[1].isEmpty() ? "/auth/v1/signup" : "/auth/v1/token?grant_type=refresh_token"),
                old[1].isEmpty() ? "{\"data\":{}}" : json("refresh_token", old[1]), "", "application/json", true);
        String access = tokenField(response, "access_token"), refresh = tokenField(response, "refresh_token");
        String id = tokenField(new String(Base64.getUrlDecoder().decode(access.split("\\.")[1]), StandardCharsets.UTF_8), "sub");
        UUID.fromString(id);
        if (!old[0].isEmpty() && !old[0].equals(id)) throw new IOException("온라인 계정이 달라졌습니다. 기존 설정을 확인하세요.");
        db.run("UPDATE users SET cloud_id=?,cloud_token=? WHERE id=?", id, refresh, user); return access;
    }
    // 아직 업로드하지 않은 로컬 점수를 Supabase에 전송한다.
    int sync(DB db, Scores scores, String user) throws Exception {
        String access = authenticate(db, user); List<String[]> rows = scores.all(); int count = 0;
        for (String[] r : rows) if (r[1].equals(user) && r[13].isEmpty()) {
            request(cloudUrl() + "/rest/v1/rpc/englishsync_submit", json("p_attempt", r[0], "p_nickname", Scores.mask(user), "p_school", r[3], "p_level", r[4], "p_grade", Integer.parseInt(r[5]),
                    "p_publisher", r[6], "p_author", r[7], "p_units", r[8], "p_correct", Integer.parseInt(r[10]), "p_total", Integer.parseInt(r[11])), access, "application/json", true);
            r[13] = "yes"; scores.write(rows); count++;
        }
        return count;
    }
    // 학교별 또는 출판사별 온라인 순위를 조회한다.
    List<String[]> ranking(DB db, String user, Profile p, Catalog.Book book, boolean school) throws Exception {
        String access = authenticate(db, user);
        List<String[]> rows = Csv.parse(request(cloudUrl() + "/rest/v1/rpc/englishsync_ranking", json("p_scope", school ? "school" : "publisher", "p_value", school ? p.schoolKey() : book.publisher,
                "p_level", p.get("level"), "p_grade", Integer.parseInt(p.get("grade"))), access, "text/csv", true));
        if (rows.isEmpty() || !Arrays.equals(rows.remove(0), new String[]{"rank", "player_id", "nickname", "score"})) throw new IOException("온라인 랭킹 헤더가 다릅니다. 제공된 SQL을 확인하세요.");
        for (String[] r : rows) if (r.length != 4) throw new IOException("온라인 랭킹 응답 형식이 다릅니다. 제공된 SQL을 확인하세요.");
        return rows;
    }
}
