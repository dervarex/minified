package com.dervarex.minified.auth.events.encryption;

import com.dervarex.minified.events.Event;

import java.nio.file.Path;
import org.apiguardian.api.API;

/**
 * Gets fired right after a session saved in the legacy format (before v4.1.0) was re-encrypted in the current one
 *
 * @param SessionFile the session file that was migrated
 */
@API(status = API.Status.STABLE, since = "v4.2.0")
public record MigrateEncryptedSessionEvent(Path SessionFile) implements Event {
}
