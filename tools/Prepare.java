import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.jar.*;

// 실행 준비 도구. 프로그램 본체가 아니며, 라이브러리를 처음 한 번 준비할 때만 사용한다.
public class Prepare {
    public static void main(String[] args) throws Exception {
        Path root = Path.of("").toAbsolutePath(), lib = root.resolve("lib"); Files.createDirectories(lib);
        String[][] files = {
                {"org/xerial/sqlite-jdbc/3.53.4.0", "sqlite-jdbc-3.53.4.0.jar"},
                {"org/slf4j/slf4j-api/1.7.36", "slf4j-api-1.7.36.jar"},
                {"org/slf4j/slf4j-nop/1.7.36", "slf4j-nop-1.7.36.jar"}
        };
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
        for (String[] item : files) {
            Path file = lib.resolve(item[1]);
            if (!Files.isRegularFile(file)) {
                Path cached = Path.of(System.getProperty("user.home"), ".m2", "repository", item[0], item[1]);
                if (Files.isRegularFile(cached)) Files.copy(cached, file);
                else {
                    System.out.println("Downloading " + item[1] + " (internet needed once)...");
                    URI url = URI.create("https://repo.maven.apache.org/maven2/" + item[0] + "/" + item[1]);
                    Path temp = lib.resolve(item[1] + ".part");
                    try {
                        HttpResponse<Path> r = client.send(HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(2)).build(), HttpResponse.BodyHandlers.ofFile(temp));
                        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode() + ": " + url);
                        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                    } finally { Files.deleteIfExists(temp); }
                }
            }
            try (JarFile jar = new JarFile(file.toFile())) {
                if (!jar.entries().hasMoreElements()) throw new IOException("Invalid library: " + file);
            }
            if (item[1].startsWith("sqlite")) {
                String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
                if (!sha.equals("bcb1f51e36f940867e83342f9efbf5968ac44a6bef4d397bb4af7b17b45cd2fb"))
                    throw new IOException("SQLite library checksum does not match the official release. Remove " + file + " and download the official file again.");
            }
            System.out.println("OK " + item[1]);
        }
    }
}
