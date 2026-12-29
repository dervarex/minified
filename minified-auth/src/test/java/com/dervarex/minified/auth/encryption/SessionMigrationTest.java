package com.dervarex.minified.auth.encryption;

import com.dervarex.minified.auth.SessionMigration;
import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.utils.json.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.SecretKey;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionMigrationTest {

    @TempDir
    Path baseDir;

    private final EventBus eventBus = EventBus.global();

    @Test
    void migrate_withoutMasterKey_doesNothing() throws Exception {
        SessionMigration.Result result = SessionMigration.migrate(baseDir, eventBus);

        assertTrue(result.migrated().isEmpty());
        assertTrue(result.successful());
        assertFalse(Files.exists(baseDir.resolve("master.key")), "migration must never create a key");
    }

    @Test
    void migrate_rewritesLegacySessionsAndKeepsCurrentOnes() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(baseDir.resolve("master.key"), eventBus);
        Path sessionsDir = Files.createDirectories(baseDir.resolve("sessions"));

        JsonObject session = new JsonObject();
        session.put("token", "value");
        Path latest = baseDir.resolve("session.enc");
        Path legacy = sessionsDir.resolve("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.enc");
        Path current = sessionsDir.resolve("bbbbbbbbbbbbbbbbbbbbbbbbbbb.enc");
        Path broken = sessionsDir.resolve("ccccccccccccccccccccccccccccc.enc");
        EncryptorTest.writeLegacy(latest, session, key);
        EncryptorTest.writeLegacy(legacy, session, key);
        Encryptor.saveEncryptedSession(session, key, current, eventBus);
        Files.writeString(broken, "!!! this here is not valid base64 !!!");
        byte[] currentBefore = Files.readAllBytes(current);

        SessionMigration.Result result = SessionMigration.migrate(baseDir, eventBus);

        assertEquals(2, result.migrated().size());
        assertTrue(result.migrated().contains(latest));
        assertTrue(result.migrated().contains(legacy));
        assertEquals(1, result.failed().size());
        assertTrue(result.failed().containsKey(broken));
        assertEquals(new String(currentBefore), Files.readString(current), "current files must not be rewritten");
        assertEquals(session, Encryptor.loadEncryptedSession(legacy, key, eventBus));
    }
}
