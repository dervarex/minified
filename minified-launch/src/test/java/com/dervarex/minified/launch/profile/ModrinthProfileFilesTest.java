package com.dervarex.minified.launch.profile;

import com.dervarex.minified.launch.launch.LaunchConfiguration;
import com.dervarex.minified.launch.launch.modding.vanilla.VanillaLoader;
import com.dervarex.minified.modrinth.Modrinth;
import com.dervarex.minified.modrinth.exceptions.ModrinthApiException;
import com.dervarex.minified.modrinth.versions.Version;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModrinthProfileFilesTest {
    private HttpServer server;
    private Modrinth modrinth;
    private final List<String> lookups = new ArrayList<>();
    private String lookupAnswer = "{}";
    private int lookupStatus = 200;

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
        server.createContext("/version_files", exchange -> {
            lookups.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] body = lookupAnswer.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(lookupStatus, body.length);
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

    @Test
    void fillsTheDownloadOfTheMatchingFile() {
        lookupAnswer = "{\"" + SHA512 + "\":" + version("v", null, "[\"fabric\"]", FILE + ","
                + versionFile("https://cdn.modrinth.com/extra.jar", SHA1, SHA512)) + "}";
        ProfileFile local = ProfileFile.builder("mods/renamed.jar")
                .hash("sha1", SHA1).hash("sha512", SHA512.toUpperCase()).size(42).enabled(false).build();
        ProfileFile unknown = ProfileFile.builder("mods/private.jar").hash("sha512", "c".repeat(128)).build();

        Profile filled = ModrinthProfileFiles.fillDownloads(profile(local, unknown), modrinth);

        assertEquals(List.of(local.toBuilder().download("https://cdn.modrinth.com/extra.jar").build(), unknown), filled.files());
        assertEquals(1, lookups.size());
        assertTrue(lookups.getFirst().contains("\"algorithm\":\"sha512\""));
        assertTrue(lookups.getFirst().contains(SHA512));
    }

    @Test
    void looksUpSha1HashesSeparately() {
        lookupAnswer = "{\"" + SHA1 + "\":" + version("v", null, "[\"fabric\"]",
                versionFile("https://cdn.modrinth.com/old.jar", SHA1, SHA512)) + "}";
        ProfileFile onlySha1 = ProfileFile.builder("mods/old.jar").hash("sha1", SHA1).build();
        ProfileFile sha512 = ProfileFile.builder("mods/new.jar").hash("sha512", "c".repeat(128)).build();

        Profile filled = ModrinthProfileFiles.fillDownloads(profile(onlySha1, sha512), modrinth);

        assertEquals(List.of("https://cdn.modrinth.com/old.jar"), filled.files().getFirst().downloads());
        assertEquals(List.of(), filled.files().getLast().downloads());
        assertEquals(2, lookups.size());
        assertTrue(lookups.getFirst().contains("\"algorithm\":\"sha512\""));
        assertFalse(lookups.getFirst().contains(SHA1));
        assertTrue(lookups.getLast().contains("\"algorithm\":\"sha1\""));
    }

    @Test
    void sendsNothingIfThereIsNothingToLookUp() {
        List<ProfileFile> files = List.of(
                ProfileFile.builder("mods/a.jar").hash("sha512", SHA512).download("https://example.com/a.jar").build(),
                ProfileFile.builder("mods/b.jar").hash("sha256", "d".repeat(64)).build(),
                ProfileFile.builder("mods/c.jar").build());

        assertEquals(files, ModrinthProfileFiles.fillDownloads(profile(files.toArray(ProfileFile[]::new)), modrinth).files());
        assertEquals(List.of(), lookups);
    }

    @Test
    void failedLookupsAreNotSwallowed() {
        lookupStatus = 500;
        Profile profile = profile(ProfileFile.builder("mods/a.jar").hash("sha512", SHA512).build());

        assertThrows(ModrinthApiException.class, () -> ModrinthProfileFiles.fillDownloads(profile, modrinth));
    }

    private static Profile profile(ProfileFile... files) {
        LaunchConfiguration configuration = new LaunchConfiguration.Builder()
                .launcherName("Test")
                .launcherVersion("1.0.0")
                .jarFile(Path.of("instance/client.jar"))
                .librariesDirectory(Path.of("libraries"))
                .assetsDirectory(Path.of("assets"))
                .loader(new VanillaLoader("1.21.11"))
                .build();
        return new Profile(ProfileMetadata.builder().name("Test").build(), configuration, List.of(files));
    }

    private static String versionFile(String url, String sha1, String sha512) {
        return """
                {"url":"%s","filename":"extra.jar","primary":false,"size":42,
                 "hashes":{"sha1":"%s","sha512":"%s"}}""".formatted(url, sha1, sha512);
    }

    private static final String SHA1 = "a".repeat(40);
    private static final String SHA512 = "b".repeat(128);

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
