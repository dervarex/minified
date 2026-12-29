package com.dervarex.minified.auth.encryption;

import com.dervarex.minified.auth.events.encryption.CreateMasterKeyEvent;
import com.dervarex.minified.auth.events.encryption.LoadEncryptedSessionEvent;
import com.dervarex.minified.auth.events.encryption.MigrateEncryptedSessionEvent;
import com.dervarex.minified.auth.events.encryption.SaveEncryptedSessionEvent;
import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.utils.json.JsonObject;
import com.dervarex.minified.utils.json.JsonParser;
import org.apiguardian.api.API;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Encrypts and decrypts the saved session
 * <p>
 * Sessions are written as {@code v2:} followed by Base64 of {@code IV (12 bytes) || AES-256-GCM ciphertext + tag}.
 * Since {@code :} isn't part of the Base64 alphabet, that prefix can never show up in a legacy file.
 * <p>
 * Files from before v4.1.0 (AES/ECB, no prefix) can still be read and get rewritten in the new format on load.
 * That fallback will be <b>removed</b> in v5.0.0, see {@link com.dervarex.minified.auth.SessionMigration} for upgrading
 * from older versions directly to v5.
 */
@API(status = API.Status.INTERNAL, consumers = {"com.dervarex.minified.auth.*"})
public class Encryptor {

    private Encryptor() {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    /** Marks a session file written in the current format, also used as AAD so nobody can swap header */
    static final String FORMAT_PREFIX = "v2:";
    private static final byte[] PREFIX_BYTES = FORMAT_PREFIX.getBytes(StandardCharsets.US_ASCII);

    /**
     * Loads the master key, if it already exists, or creates a new one and saves it to disk.
     *
     * @param keyFile the file to check for
     * @param eventBus the EventBus to post a {@link CreateMasterKeyEvent} to when a new key is created
     * @return the SecretKey that will be used to encrypt and decrypt the refreshtoken
     * @throws IOException when the key file can't be read or written
     * @throws GeneralSecurityException when the JVM can't generate an AES key, or the existing key file doesn't hold a valid AES key
     */
    public static SecretKey loadOrCreateMasterKey(Path keyFile, EventBus eventBus) throws IOException, GeneralSecurityException {
        if (Files.exists(keyFile)) {
            byte[] rawKey = Files.readAllBytes(keyFile);
            if (rawKey.length != 16 && rawKey.length != 24 && rawKey.length != 32) {
                throw new InvalidKeyException("Master key in " + keyFile + " has an invalid length of " + rawKey.length + " bytes");
            }
            SecureFiles.restrictToOwner(keyFile);
            return new SecretKeySpec(rawKey, "AES");
        } else {
            eventBus.post(new CreateMasterKeyEvent(keyFile));
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(256, RANDOM);
            SecretKey key = keyGen.generateKey();
            SecureFiles.write(keyFile, key.getEncoded());
            return key;
        }
    }

    /**
     * Encrypts the session json and saves it to disk.
     * <p>
     * The session can be loaded again with {@link #loadEncryptedSession(Path, SecretKey, EventBus)}
     *
     * @param sessionJson the JSON object of the Session
     * @param masterKey   the SecretKey to encrypt and decrypt the session
     * @param sessionFile the File to save the Session to
     * @param eventBus    the EventBus for posting the {@link SaveEncryptedSessionEvent} to
     * @throws IOException when writing to the file fails
     * @throws GeneralSecurityException when encrypting fails, for example because the master key is invalid
     */
    public static void saveEncryptedSession(JsonObject sessionJson, SecretKey masterKey, Path sessionFile, EventBus eventBus) throws IOException, GeneralSecurityException {
        SecureFiles.write(sessionFile, encrypt(sessionJson.toString().getBytes(StandardCharsets.UTF_8), masterKey));
        eventBus.post(new SaveEncryptedSessionEvent(sessionFile));
    }

    /**
     * Loads the encrypted session from disk and returns the decrypted json object.
     * <p>
     * Sessions in the legacy format get migrated to the current one and a {@link MigrateEncryptedSessionEvent} is posted.
     *
     * @param sessionFile the file where it will load the session from
     * @param masterKey   the master key, used to decrypt the file
     * @param eventBus    the EventBus to post a {@link LoadEncryptedSessionEvent} to
     * @return the decrypted session as a JsonObject, or null if no session file exists
     * @throws IOException when the file can't be read
     * @throws GeneralSecurityException when decrypting fails, usually because the file is corrupt, was modified or was saved with another master key
     * @throws IllegalArgumentException when the file isn't valid Base64
     * @throws com.dervarex.minified.utils.json.JsonParseException when the decrypted content isn't valid JSON
     */
    public static JsonObject loadEncryptedSession(Path sessionFile, SecretKey masterKey, EventBus eventBus) throws IOException, GeneralSecurityException {
        if (!Files.exists(sessionFile)) {
            return null;
        }
        byte[] raw = Files.readAllBytes(sessionFile);
        JsonObject session;
        if (isCurrentFormat(raw)) {
            session = parse(new String(decrypt(raw, masterKey), StandardCharsets.UTF_8));
        } else {
            session = parse(decryptLegacy(raw, masterKey));
            SecureFiles.write(sessionFile, encrypt(session.toString().getBytes(StandardCharsets.UTF_8), masterKey));
            eventBus.post(new MigrateEncryptedSessionEvent(sessionFile));
        }
        SecureFiles.restrictToOwner(sessionFile);
        eventBus.post(new LoadEncryptedSessionEvent(sessionFile));
        return session;
    }

    /**
     * Migrates a session
     *
     * @param sessionFile the session file to migrate
     * @param masterKey   the master key the file was encrypted with
     * @param eventBus    the EventBus to post a {@link MigrateEncryptedSessionEvent} to
     * @return true if the file was migrated, false if it doesn't exist or already is in the current format
     * @throws IOException when the file can't be read or written
     * @throws GeneralSecurityException when decrypting fails, usually because the file is corrupt or was saved with another master key
     */
    public static boolean migrateSession(Path sessionFile, SecretKey masterKey, EventBus eventBus) throws IOException, GeneralSecurityException {
        if (!Files.exists(sessionFile)) return false;
        byte[] raw = Files.readAllBytes(sessionFile);
        if (isCurrentFormat(raw)) {
            SecureFiles.restrictToOwner(sessionFile);
            return false;
        }
        JsonObject session = parse(decryptLegacy(raw, masterKey));
        SecureFiles.write(sessionFile, encrypt(session.toString().getBytes(StandardCharsets.UTF_8), masterKey));
        eventBus.post(new MigrateEncryptedSessionEvent(sessionFile));
        return true;
    }

    static boolean isCurrentFormat(byte[] raw) {
        return raw.length >= PREFIX_BYTES.length
                && Arrays.equals(raw, 0, PREFIX_BYTES.length, PREFIX_BYTES, 0, PREFIX_BYTES.length);
    }

    private static byte[] encrypt(byte[] plaintext, SecretKey key) throws GeneralSecurityException {
        byte[] iv = new byte[IV_LENGTH];
        RANDOM.nextBytes(iv);
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
        cipher.updateAAD(PREFIX_BYTES);
        byte[] ciphertext = cipher.doFinal(plaintext);

        byte[] payload = ByteBuffer.allocate(iv.length + ciphertext.length).put(iv).put(ciphertext).array();
        byte[] encoded = Base64.getEncoder().encode(payload);
        return ByteBuffer.allocate(PREFIX_BYTES.length + encoded.length).put(PREFIX_BYTES).put(encoded).array();
    }

    private static byte[] decrypt(byte[] raw, SecretKey key) throws GeneralSecurityException {
        byte[] payload = Base64.getDecoder().decode(Arrays.copyOfRange(raw, PREFIX_BYTES.length, raw.length));
        if (payload.length < IV_LENGTH + TAG_LENGTH_BITS / 8) {
            throw new GeneralSecurityException("Encrypted session is too short");
        }
        Cipher cipher = Cipher.getInstance(TRANSFORMATION);
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, payload, 0, IV_LENGTH));
        cipher.updateAAD(PREFIX_BYTES);
        return cipher.doFinal(payload, IV_LENGTH, payload.length - IV_LENGTH);
    }

    /**
     * Decrypts a session saved before v4.1.0, which used AES/ECB and the platform charset.
     *
     * @deprecated only here to migrate old sessions, will be removed in v5.0.0
     */
    @Deprecated(forRemoval = true, since = "v4.2.0")
    private static String decryptLegacy(byte[] raw, SecretKey key) throws GeneralSecurityException {
        byte[] encrypted = Base64.getDecoder().decode(raw);
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, key);
        return new String(cipher.doFinal(encrypted), Charset.defaultCharset());
    }

    private static JsonObject parse(String json) {
        return JsonParser.parse(json).asObject();
    }
}
