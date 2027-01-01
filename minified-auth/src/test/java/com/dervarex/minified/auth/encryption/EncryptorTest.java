package com.dervarex.minified.auth.encryption;

import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.utils.json.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class EncryptorTest {

    @TempDir
    Path tempDir;

    private Path keyFile;
    private Path sessionFile;
    private EventBus eventBus;

    @BeforeEach
    void setUp() {
        keyFile = tempDir.resolve("master.key");
        sessionFile = tempDir.resolve("session.enc");
        eventBus = EventBus.global();
    }

    @Test
    void missingMasterKeysAreCreated() throws Exception {
        assertFalse(Files.exists(keyFile));

        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        assertNotNull(key);
        assertEquals("AES", key.getAlgorithm());
        assertEquals(32, key.getEncoded().length, "AES-256 key must be 32 bytes");
        assertTrue(Files.exists(keyFile), "key file must be created");
        assertArrayEquals(key.getEncoded(), Files.readAllBytes(keyFile),
                "written key bytes must match returned key");
    }

    @Test
    void existingMasterKeysAreLoaded() throws Exception {
        byte[] existing = new byte[32];
        for (int i = 0; i < existing.length; i++) {
            existing[i] = (byte) i;
        }
        Files.write(keyFile, existing);

        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        assertNotNull(key);
        assertEquals("AES", key.getAlgorithm());
        assertArrayEquals(existing, key.getEncoded());
    }

    @Test
    void existingMasterKeysAreNotOverwritten() throws Exception {
        byte[] existing = new byte[32];
        Files.write(keyFile, existing);

        Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        assertArrayEquals(existing, Files.readAllBytes(keyFile),
                "existing key file must not be overwritten");
    }

    @Test
    void savedSessionsArePrefixedAndUnreadable() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "super-secret-value");

        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        assertTrue(Files.exists(sessionFile));
        String raw = Files.readString(sessionFile);
        assertTrue(raw.startsWith(Encryptor.FORMAT_PREFIX));
        byte[] decoded = payload(sessionFile);

        assertTrue(decoded.length > 0, "decoded payload must not be empty");
        assertFalse(new String(decoded).contains("super-secret-value"),
                "plaintext must not be recoverable from raw decoded bytes");
    }

    @Test
    void savingAgainReplacesTheOldSession() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject first = new JsonObject();
        first.put("v", "first");
        Encryptor.saveEncryptedSession(first, key, sessionFile, eventBus);

        JsonObject second = new JsonObject();
        second.put("v", "second");
        Encryptor.saveEncryptedSession(second, key, sessionFile, eventBus);

        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, key, eventBus);
        assertEquals("second", loaded.get("v").asString());
    }

    @Test
    void missingSessionsAreNull() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        assertFalse(Files.exists(sessionFile));
        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, key, eventBus);

        assertNull(loaded, "missing session file must produce null, not an exception");
    }

    // Roundtrips

    @Test
    void sessionsCanBeReadWithTheKeyFromDisk() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject session = new JsonObject();
        session.put("x", "y");
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        // reload the key from disk
        SecretKey reloaded = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, reloaded, eventBus);

        assertEquals(session, loaded);
    }

    @Test
    void nestedAndUnicodeContentSurvivesSavingAndLoading() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject session = new JsonObject();
        JsonObject nested = new JsonObject();
        nested.put("a", 1);
        nested.put("b", true);
        nested.put("c", 3.14);
        session.put("nested", nested);
        session.put("unicode", "héllo wörld 日本語 🎉"); // yes, this is intentional, it's to see if those characters work too
        session.putNull("nullValue");

        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);
        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, key, eventBus);

        assertEquals(session, loaded);
        assertEquals("héllo wörld 日本語 🎉", loaded.get("unicode").asString());
        assertEquals(1, loaded.getObject("nested").get("a").asInt());
        assertTrue(loaded.getObject("nested").get("b").asBoolean());
    }

    @Test
    void emptySessionsSurviveSavingAndLoading() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject session = new JsonObject();
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, key, eventBus);
        assertNotNull(loaded);
        assertEquals(0, loaded.size());
    }

    @Test
    void largeSessionsSurviveSavingAndLoading() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject session = new JsonObject();
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 10_000; i++) {
            big.append("abcdefghij");
        }
        session.put("blob", big.toString());

        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);
        JsonObject loaded = Encryptor.loadEncryptedSession(sessionFile, key, eventBus);

        assertEquals(big.toString(), loaded.get("blob").asString());
    }

    // Should error

    @Test
    void refusesToLoadWithTheWrongKey() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "value");
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        KeyGenerator keyGen = KeyGenerator.getInstance("AES");
        keyGen.init(256, new SecureRandom());
        SecretKey otherKey = keyGen.generateKey();

        assertThrows(Exception.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, otherKey, eventBus));
    }

    @Test
    void rejectsInvalidBase64() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        Files.write(sessionFile, (Encryptor.FORMAT_PREFIX + "!!! this is not valid base64 !!!").getBytes());

        assertThrows(IllegalArgumentException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    @Test
    void rejectsValidBase64ThatIsGarbage() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        writePayload(sessionFile, "too short".getBytes());

        assertThrows(GeneralSecurityException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    @Test
    void rejectsTruncatedSessions() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        JsonObject session = new JsonObject();
        session.put("token", "value");
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        // cut the ciphertext in half
        byte[] decoded = payload(sessionFile);
        byte[] truncated = new byte[decoded.length / 2];
        System.arraycopy(decoded, 0, truncated, 0, truncated.length);
        writePayload(sessionFile, truncated);

        assertThrows(Exception.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    @Test
    void rejectsModifiedSessions() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "value");
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);

        byte[] decoded = payload(sessionFile);
        decoded[decoded.length / 2] ^= 1;
        writePayload(sessionFile, decoded);

        assertThrows(GeneralSecurityException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    // GCM

    @Test
    void theSameSessionNeverEncryptsToTheSameBytes() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "value");

        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);
        byte[] first = Files.readAllBytes(sessionFile);
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);
        byte[] second = Files.readAllBytes(sessionFile);

        assertFalse(Arrays.equals(first, second), "the same session must not encrypt to the same bytes twice");
    }

    // Permissions

    @Test
    void onlyTheOwnerCanAccessCreatedFiles() throws Exception {
        assumeTrue(isPosix());
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        Encryptor.saveEncryptedSession(new JsonObject(), key, sessionFile, eventBus);

        assertEquals(OWNER_ONLY, Files.getPosixFilePermissions(keyFile));
        assertEquals(OWNER_ONLY, Files.getPosixFilePermissions(sessionFile));
    }

    @Test
    void existingMasterKeysGetTighterPermissions() throws Exception {
        assumeTrue(isPosix());
        Files.write(keyFile, new byte[32]);
        Files.setPosixFilePermissions(keyFile, PosixFilePermissions.fromString("rw-r--r--"));

        Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        assertEquals(OWNER_ONLY, Files.getPosixFilePermissions(keyFile));
    }

    @Test
    void rejectsMasterKeysWithTheWrongLength() throws Exception {
        Files.write(keyFile, new byte[7]);

        assertThrows(GeneralSecurityException.class, () -> Encryptor.loadOrCreateMasterKey(keyFile, eventBus));
    }

    // Format

    @Test
    void rejectsSessionsWithAnotherPrefix() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "value");
        Encryptor.saveEncryptedSession(session, key, sessionFile, eventBus);
        Files.writeString(sessionFile, "v9:" + Files.readString(sessionFile).substring(Encryptor.FORMAT_PREFIX.length()));

        assertThrows(GeneralSecurityException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    @Test
    void rejectsEmptySessionFiles() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        Files.write(sessionFile, new byte[0]);

        assertThrows(GeneralSecurityException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
    }

    @Test
    void rejectsLegacySessionsWithoutTouchingThem() throws Exception {
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);
        JsonObject session = new JsonObject();
        session.put("token", "legacy-value");
        writeLegacy(sessionFile, session, key);
        byte[] before = Files.readAllBytes(sessionFile);

        assertThrows(GeneralSecurityException.class,
                () -> Encryptor.loadEncryptedSession(sessionFile, key, eventBus));
        assertArrayEquals(before, Files.readAllBytes(sessionFile));
    }

    // Helpers

    private static final Set<PosixFilePermission> OWNER_ONLY =
            EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);

    private boolean isPosix() {
        return tempDir.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    private static byte[] payload(Path file) throws Exception {
        String raw = Files.readString(file);
        return Base64.getDecoder().decode(raw.substring(Encryptor.FORMAT_PREFIX.length()));
    }

    private static void writePayload(Path file, byte[] payload) throws Exception {
        Files.writeString(file, Encryptor.FORMAT_PREFIX + Base64.getEncoder().encodeToString(payload));
    }

    /** Writes a session the way versions before v4.1.0 did */
    private static void writeLegacy(Path file, JsonObject session, SecretKey key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        Files.write(file, Base64.getEncoder().encode(cipher.doFinal(session.toString().getBytes())));
    }
}
