package com.dervarex.minified.modrinth.versions;

import com.dervarex.minified.modrinth.Modrinth;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FilesFromHashesTest {
    private static final String SHA1 = "a".repeat(40);
    private static final String SHA512 = "b".repeat(128);
    private static final String UNKNOWN = "c".repeat(128);

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private VersionsClient versions;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/version_files", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(request);
            String hash = request.contains("\"algorithm\":\"sha1\"") ? SHA1 : SHA512;
            byte[] body = (request.contains(hash) ? "{\"" + hash + "\":" + VERSION + "}" : "{}").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        versions = Modrinth.connect("http://localhost:" + server.getAddress().getPort()).versions();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void findsTheFileWithTheHashInsteadOfThePrimaryOne() {
        assertEquals("extra.jar", versions.filesFromHashes(SHA512).get(SHA512).getFilename());
    }

    @Test
    void looksUpEachKindOfHashSeparately() {
        Map<String, VersionFile> files = versions.filesFromHashes(SHA1, UNKNOWN, SHA512);

        assertEquals(List.of(SHA1, SHA512), List.copyOf(files.keySet()));
        assertEquals(2, requests.size());
        assertTrue(requests.getFirst().contains("\"algorithm\":\"sha512\""));
        assertFalse(requests.getFirst().contains(SHA1));
        assertTrue(requests.getLast().contains("\"algorithm\":\"sha1\""));
        assertFalse(requests.getLast().contains(SHA512));
    }

    @Test
    void keepsTheHashesAsTheyWerePassed() {
        String upper = SHA512.toUpperCase();

        assertEquals(List.of(upper), List.copyOf(versions.filesFromHashes(upper).keySet()));
        assertTrue(requests.getFirst().contains(SHA512));
    }

    @Test
    void sendsNothingWithoutUsableHashes() {
        assertEquals(Map.of(), versions.filesFromHashes());
        assertEquals(Map.of(), versions.filesFromHashes("too-short"));
        assertEquals(List.of(), requests);
    }

    private static final String VERSION = """
            {"id":"v","project_id":"project","name":"Version","version_number":"1.0.0","files":[
             {"url":"https://cdn.modrinth.com/main.jar","filename":"main.jar","primary":true,"size":1,
              "hashes":{"sha1":"%s","sha512":"%s"}},
             {"url":"https://cdn.modrinth.com/extra.jar","filename":"extra.jar","primary":false,"size":2,
              "hashes":{"sha1":"%s","sha512":"%s"}}]}""".formatted("d".repeat(40), "d".repeat(128), SHA1, SHA512);
}
