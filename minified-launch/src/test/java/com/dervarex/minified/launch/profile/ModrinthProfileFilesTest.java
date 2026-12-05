package com.dervarex.minified.launch.profile;

import com.dervarex.minified.modrinth.Modrinth;
import com.dervarex.minified.modrinth.versions.Version;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModrinthProfileFilesTest {
    private HttpServer server;
    private Modrinth modrinth;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/version/", exchange -> {
            String id = exchange.getRequestURI().getPath().substring("/version/".length());
            String json = switch (id) {
                case "sodium" -> version(id, "client_only", "[\"fabric\",\"quilt\"]", FILE);
                case "shader" -> version(id, null, "[\"iris\"]", FILE);
                case "pack" -> version(id, "client_and_server", "[\"minecraft\"]", FILE);
                case "server" -> version(id, "server_only_client_optional", "[\"fabric\"]", FILE);
                default -> version(id, "client_and_server", "[\"fabric\"]", "");
            };
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
        modrinth = Modrinth.connect("http://localhost:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void copiesTheModrinthDataOfAMod() {
        ProfileFile file = ModrinthProfileFiles.fromVersion(get("sodium"));

        assertEquals("mods/file.jar", file.path());
        assertEquals("Version sodium", file.name());
        assertEquals(Map.of("sha1", "abc", "sha512", "def"), file.hashes());
        assertEquals(List.of("https://cdn.modrinth.com/file.jar"), file.downloads());
        assertEquals(1234, file.size());
        assertEquals(SideRequirement.REQUIRED, file.client());
        assertEquals(SideRequirement.UNSUPPORTED, file.server());
        assertEquals(ProfileFileSource.modrinth("project", "sodium"), file.source());
    }

    @Test
    void guessesTheDirectoryFromTheLoaders() {
        assertEquals("shaderpacks/file.jar", ModrinthProfileFiles.fromVersion(get("shader")).path());
        assertEquals("resourcepacks/file.jar", ModrinthProfileFiles.fromVersion(get("pack")).path());
    }

    @Test
    void theDirectoryCanBeSetByHand() {
        assertEquals("config/extra/file.jar", ModrinthProfileFiles.fromVersion(get("sodium"), "config/extra/").path());
    }

    @Test
    void mapsTheEnvironmentToSides() {
        ProfileFile server = ModrinthProfileFiles.fromVersion(get("server"));
        assertEquals(SideRequirement.OPTIONAL, server.client());
        assertEquals(SideRequirement.REQUIRED, server.server());

        ProfileFile unknown = ModrinthProfileFiles.fromVersion(get("shader"));
        assertEquals(SideRequirement.REQUIRED, unknown.client());
        assertEquals(SideRequirement.REQUIRED, unknown.server());
    }

    @Test
    void versionsWithoutFilesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ModrinthProfileFiles.fromVersion(get("empty")));
    }

    private Version get(String id) {
        return modrinth.versions().get(id);
    }

    private static final String FILE = """
            {"url":"https://cdn.modrinth.com/file.jar","filename":"file.jar","primary":true,"size":1234,
             "hashes":{"sha1":"abc","sha512":"def"}}""";

    private static String version(String id, String environment, String loaders, String files) {
        return """
                {"id":"%s","project_id":"project","name":"Version %s","version_number":"1.0.0",
                 "environment":%s,"loaders":%s,"game_versions":["1.21.11"],"dependencies":[],"files":[%s]}"""
                .formatted(id, id, environment == null ? "null" : "\"" + environment + "\"", loaders, files);
    }
}
