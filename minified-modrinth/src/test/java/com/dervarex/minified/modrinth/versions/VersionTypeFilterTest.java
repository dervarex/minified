package com.dervarex.minified.modrinth.versions;

import com.dervarex.minified.modrinth.Modrinth;
import com.dervarex.minified.modrinth.VersionSearchOptions;
import com.sun.net.httpserver.HttpExchange;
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

import static org.junit.jupiter.api.Assertions.*;

class VersionTypeFilterTest {
    private static final String VERSIONS = """
            [{"id":"alpha","version_type":"alpha"},{"id":"beta","version_type":"beta"},
             {"id":"release2","version_type":"release"},{"id":"release1","version_type":"release"}]""";

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private VersionsClient versions;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/project/modmenu/version", exchange -> {
            requests.add(String.valueOf(exchange.getRequestURI().getQuery()));
            respond(exchange, VERSIONS);
        });
        server.createContext("/version_files/update", exchange -> {
            requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, "{}");
        });
        server.start();
        versions = Modrinth.connect("http://localhost:" + server.getAddress().getPort()).versions();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void letsModrinthFilterASingleType() {
        versions.getLatest("modmenu", types(VersionType.RELEASE).build());

        assertEquals(List.of("version_type=release&limit=1"), requests);
    }

    @Test
    void sendsNoTypeByDefault() {
        versions.getByProject("modmenu");
        versions.latestFromHashes(types().build(), "a".repeat(40));

        assertTrue(requests.stream().noneMatch(request -> request.contains("version_type")));
    }

    @Test
    void filtersSeveralTypesBeforePaging() {
        VersionSearchOptions.Builder options = types(VersionType.RELEASE, VersionType.BETA);

        assertEquals("beta", versions.getLatest("modmenu", options.build()).getId());
        assertEquals(List.of("beta", "release2", "release1"), ids(options.build()));
        assertEquals(List.of("release2"), ids(options.offset(1).limit(1).build()));
        // a limit there would cut off versions before they are filtered
        assertTrue(requests.stream().noneMatch(request -> request.contains("limit") || request.contains("offset")));
    }

    @Test
    void sendsEveryTypeWithHashes() {
        versions.latestFromHashes(types(VersionType.RELEASE, VersionType.BETA).build(), "a".repeat(40));

        assertTrue(requests.getFirst().contains("\"version_types\":[\"release\",\"beta\"]"), requests.getFirst());
    }

    private List<String> ids(VersionSearchOptions options) {
        return versions.getByProject("modmenu", options).stream().map(Version::getId).toList();
    }

    private static VersionSearchOptions.Builder types(VersionType... types) {
        return VersionSearchOptions.builder().versionTypes(types);
    }

    private static void respond(HttpExchange exchange, String response) throws IOException {
        byte[] body = response.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
