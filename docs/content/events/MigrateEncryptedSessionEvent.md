---
title: MigrateEncryptedSessionEvent
description: Fired after a session saved in the old format was re-encrypted in the current one.
---

## When it fires

Before v4.1.0, sessions were encrypted with AES in ECB mode, which has no IV and no integrity check. Since v4.1.0 they use AES-256-GCM with a random IV per save, so the same session never encrypts to the same bytes and a modified file fails to load instead of being read silently.

Old sessions are still readable and get rewritten in the new format, firing this event once per file:

* when `AuthManager.init(...)` runs, for `session.enc` and every file in `sessions/`, and
* when an old file is loaded through `AuthManager.loginWithSavedSession(...)` or `loadSavedSession(...)` (only if it wasn't migrated on init already).

After the first start with v4.1.0 or newer, you normally won't see this event again.

:::caution
v5.0.0 drops support for the old format. If your launcher updates users from v4.0.x or older directly to v5, run `SessionMigration.migrate(baseDir)`, or `java -cp <minified-auth-4.x.jar and its dependencies> com.dervarex.minified.auth.SessionMigration <baseDir>`, with a 4.x version first, otherwise those users have to log in again.
:::
