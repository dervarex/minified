package com.dervarex.minified.auth;

import com.dervarex.minified.auth.encryption.Encryptor;
import com.dervarex.minified.auth.events.encryption.MigrateEncryptedSessionEvent;
import com.dervarex.minified.events.EventBus;
import org.apiguardian.api.API;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Migrates saved sessions from the legacy encryption (AES/ECB, before v4.1.0) to the current one (AES/GCM)
 * and restricts the key and session files to the current user.
 * <p>
 * {@link AuthManager#init(Path)} does this automatically.
 * v5.0.0 won't be able to read legacy sessions anymore though, so a launcher that upgrades users from
 * v4.0.x or older directly to v5 should run this from a jar later than 4.1 but earlier than 5.0 first, either by calling {@link #migrate(Path)},
 * or from the cmd:
 * <pre>{@code java -cp minified-auth-4.x.jar:<dependencies> com.dervarex.minified.auth.SessionMigration <baseDir>}</pre>
 */
@API(status = API.Status.STABLE, since = "v4.1.0")
public final class SessionMigration {

    private SessionMigration() {}

    /**
     * The outcome of a migration
     *
     * @param migrated the session files that were rewritten in the current format
     * @param failed   the session files that couldn't be migrated, with the reason
     */
    public record Result(List<Path> migrated, Map<Path, Exception> failed) {
        /**
         * {@return true if no session file failed to migrate}
         */
        public boolean successful() {
            return failed.isEmpty();
        }
    }

    /**
     * Like {@link #migrate(Path, EventBus)}, posting to {@link EventBus#global()}
     *
     * @param baseDir the directory given to {@link AuthManager#init(Path)}
     * @return which files were migrated and which failed
     * @throws IOException when the master key or the sessions directory can't be read
     * @throws GeneralSecurityException when the master key is invalid
     */
    public static Result migrate(Path baseDir) throws IOException, GeneralSecurityException {
        return migrate(baseDir, EventBus.global());
    }

    /**
     * Migrates {@code session.enc} and every session in {@code sessions/} inside the given directory.
     * Files already in the current format are left alone, apart from tightening their permissions.
     * Does nothing if there is no {@code master.key}.
     *
     * @param baseDir  the directory given to {@link AuthManager#init(Path)}
     * @param eventBus the EventBus to post {@link MigrateEncryptedSessionEvent}s to
     * @return which files were migrated and which failed
     * @throws IOException when the master key or the sessions directory can't be read
     * @throws GeneralSecurityException when the master key is invalid
     */
    public static Result migrate(Path baseDir, EventBus eventBus) throws IOException, GeneralSecurityException {
        Path keyFile = baseDir.resolve("master.key");
        if (!Files.exists(keyFile)) {
            return new Result(List.of(), Map.of());
        }
        // only loads, never creates a key here, since the file exists
        SecretKey key = Encryptor.loadOrCreateMasterKey(keyFile, eventBus);

        List<Path> files = new ArrayList<>();
        files.add(baseDir.resolve("session.enc"));
        Path sessionsDir = baseDir.resolve("sessions");
        if (Files.isDirectory(sessionsDir)) {
            try (Stream<Path> stream = Files.list(sessionsDir)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".enc")).forEach(files::add);
            }
        }

        List<Path> migrated = new ArrayList<>();
        Map<Path, Exception> failed = new LinkedHashMap<>();
        for (Path file : files) {
            try {
                if (Encryptor.migrateSession(file, key, eventBus)) migrated.add(file);
            } catch (Exception e) {
                failed.put(file, e);
            }
        }
        return new Result(Collections.unmodifiableList(migrated), Collections.unmodifiableMap(failed));
    }

    /**
     * Command line entry point for launchers, takes the base directory as the only argument.
     * Exits with 0 on success, 1 if any session couldn't be migrated and 2 on wrong usage.
     *
     * @param args the base directory
     */
    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: SessionMigration <baseDir>");
            System.exit(2);
        }
        try {
            Result result = migrate(Path.of(args[0]));
            result.migrated().forEach(p -> System.out.println("Migrated " + p));
            result.failed().forEach((p, e) -> System.err.println("Failed to migrate " + p + ": " + e));
            System.exit(result.successful() ? 0 : 1);
        } catch (Exception e) {
            System.err.println("Migration failed: " + e);
            System.exit(1);
        }
    }
}
