package com.dervarex.minified.auth;

import com.dervarex.minified.auth.encryption.Encryptor;
import com.dervarex.minified.auth.events.LoginStateChangeListener;
import com.dervarex.minified.auth.events.login.DeviceCodeLoginFailedEvent;
import com.dervarex.minified.auth.events.login.SessionRefreshFailedEvent;
import com.dervarex.minified.auth.exceptions.AuthInitException;
import com.dervarex.minified.auth.exceptions.LoginFailedException;
import com.dervarex.minified.auth.exceptions.NoConnectionLoginFailedException;
import com.dervarex.minified.auth.user.User;
import com.dervarex.minified.events.Event;
import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.utils.exceptions.NoConnectionException;
import com.dervarex.minified.utils.network.NetworkUtil;
import com.dervarex.minified.utils.os.OS;
import com.dervarex.minified.utils.os.XdgDirs;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.lenni0451.commons.httpclient.HttpClient;
import net.raphimc.minecraftauth.MinecraftAuth;
import net.raphimc.minecraftauth.step.java.StepMCProfile;
import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession;
import net.raphimc.minecraftauth.step.msa.StepMsaDeviceCode;
import org.apiguardian.api.API;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Logs users in with their Microsoft account and saves the session encrypted
 */
public class AuthManager {

    private AuthManager() {}

    private static final Map<String, User> session = new ConcurrentHashMap<>();
    private static final Gson GSON = new Gson();
    private static final List<LoginStateChangeListener> listeners = new CopyOnWriteArrayList<>();
    private static Path BASE_DIR;
    private static Path KEY_FILE;
    private static Path SESSION_FILE;
    private static Path SESSIONS_DIR;
    private static EventBus eventBus;
    private static SecretKey masterKey;
    private static volatile LoginState loginState = new LoginState();
    private static volatile CountDownLatch codeReadyLatch = null;
    /** The login started by {@link #startDeviceCodeLoginAsync()} / {@link #startDeviceCodeLogin}, if any. */
    private static RunningLogin runningLogin;

    /**
     * Initializes the auth manager using the given directory.
     *
     * @param baseDir  the directory where the key and session files will be stored.
     * @param eventBus the event bus to push event updates to
     * @throws AuthInitException if the directory can't be created or the master key can't be loaded or created
     * @deprecated use {@link #init(Path)} and subscribe on {@link EventBus#global()}
     */
    @Deprecated(forRemoval = true, since = "v4.2.0")
    @API(status = API.Status.STABLE)
    public static void init(Path baseDir, EventBus eventBus) {
        AuthManager.eventBus = eventBus != null ? eventBus : EventBus.global();
        BASE_DIR = baseDir;
        SESSION_FILE = BASE_DIR.resolve("session.enc");
        SESSIONS_DIR = BASE_DIR.resolve("sessions");
        KEY_FILE = BASE_DIR.resolve("master.key");
        prepareKeyDirectories();
    }

    /**
     * Like {@link #init(Path, EventBus)}, but posting to {@link EventBus#global()}
     *
     * @param baseDir the directory where the key and session files will be stored
     * @throws AuthInitException if the directory can't be created or the master key can't be loaded or created
     */
    @API(status = API.Status.STABLE)
    public static void init(Path baseDir) {
        init(baseDir, EventBus.global());
    }

    /**
     * Initializes the auth manager using the default application data directory.
     * <p>
     * It is recommended to use {@code init(Path baseDir)} instead
     * if you want full control over the storage location.
     *
     * @param launcherName the launcher name used to create the application directory
     * @param eventBus     the event bus to push event updates to
     * @throws AuthInitException if the directory can't be created or the master key can't be loaded or created
     * @deprecated use {@link #init(String)} and subscribe on {@link EventBus#global()}
     */
    @Deprecated(forRemoval = true, since = "v4.2.0")
    @API(status = API.Status.STABLE)
    public static void init(String launcherName, EventBus eventBus) {
        AuthManager.eventBus = eventBus != null ? eventBus : EventBus.global();
        OS os = OS.getCurrentOS();

        Path dataDir = switch (os) {
            case MACOS -> Path.of(System.getProperty("user.home"), "Library", "Application Support");
            case WINDOWS -> {
                String appData = System.getenv("APPDATA");
                yield appData != null && !appData.isBlank()
                        ? Path.of(appData)
                        : Path.of(System.getProperty("user.home"), "AppData", "Roaming");
            }
            case LINUX, UNKNOWN -> XdgDirs.dataHome();
        };
        BASE_DIR = dataDir.resolve(launcherName);
        SESSION_FILE = BASE_DIR.resolve("session.enc");
        SESSIONS_DIR = BASE_DIR.resolve("sessions");
        KEY_FILE = BASE_DIR.resolve("master.key");
        prepareKeyDirectories();
    }

    /**
     * Like {@link #init(String, EventBus)}, but posting to {@link EventBus#global()}
     *
     * @param launcherName the launcher name used to create the application directory
     * @throws AuthInitException if the directory can't be created or the master key can't be loaded or created
     */
    @API(status = API.Status.STABLE)
    public static void init(String launcherName) {
        init(launcherName, EventBus.global());
    }

    /**
     * {@return the EventBus auth events are posted to, {@link EventBus#global()} before init}
     */
    @API(status = API.Status.STABLE, since = "v4.2.0")
    public static EventBus getEventBus() {
        return eventBus != null ? eventBus : EventBus.global();
    }

    private static void post(Event event) {
        getEventBus().post(event);
    }

    private static void prepareKeyDirectories() {
        try {
            if (!Files.exists(BASE_DIR)) Files.createDirectories(BASE_DIR);
            masterKey = Encryptor.loadOrCreateMasterKey(KEY_FILE, eventBus);
        } catch (Exception e) {
            // without the master key no session can be saved or loaded, better fail now than on the first login
            throw new AuthInitException("Failed to initialize the AuthManager in " + BASE_DIR, e);
        }
        try {
            // TODO v5.0.0: remove, together with the legacy decryption in Encryptor
            SessionMigration.migrate(BASE_DIR, eventBus);
        } catch (Exception ignored) {
            // a session that can't be migrated also can't be loaded
        }
    }

    /**
     * Starts the device-code login flow and blocks until the login completes.
     * <p>
     * While this method is running, the device verification URL and user code are published to
     * the shared {@link #loginState} as soon as they are issued by the provider. This allows a
     * UI thread to call {@link #getLoginState()} (or {@link #getLoginStateJson()}) and display
     * the URL/code before {@code login()} returns.
     * <p>
     * Typical use: call {@link #startDeviceCodeLoginAsync()} from UI code and poll the state.
     * Use this blocking method only in special cases where a background thread is guaranteed,
     * and you explicitly want a synchronous result.
     * <p>
     * Example:
     * <pre>{@code
     * new Thread(AuthManager::login).start();
     * while (true) {
     * LoginState state = AuthManager.getLoginState();
     * if (state.userCode != null && state.verificationUri != null) {
     * System.out.println(state.verificationUri + " -> " + state.userCode);
     * break;
     * }
     * try { Thread.sleep(100); } catch (InterruptedException ignored) {}
     * }
     * }</pre>
     *
     * @throws NoConnectionLoginFailedException if there is no internet connection
     * @throws LoginFailedException if the login failed for any other reason
     * @return the logged-in user
     */
    @API(status = API.Status.STABLE)
    public static User login() {
        HttpClient httpClient = MinecraftAuth.createHttpClient();
        try {
            NetworkUtil.ensureOnline("DeviceCodeLogin");
            StepFullJavaSession.FullJavaSession javaSession =
                    MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.getFromInput(httpClient,
                            new StepMsaDeviceCode.MsaDeviceCodeCallback(msa -> {
                                // expose code & URLs immediately
                                loginState.userCode = msa.getUserCode();
                                loginState.verificationUri = msa.getVerificationUri();
                                loginState.directVerificationUri = msa.getDirectVerificationUri();
                                loginState.status = LoginStatus.PENDING;
                                loginState.message = "Waiting for user to authorize in browser";
                                notifyStateChanged();
                            }));

            User user = persistSession(javaSession);
            loginState.status = LoginStatus.SUCCESS;
            loginState.username = user.username();
            loginState.message = "Login successful";
            notifyStateChanged();
            return user;
        } catch (NoConnectionException nce) {
            loginState.status = LoginStatus.ERROR;
            loginState.message = nce.getMessage();
            notifyStateChanged();
            throw new NoConnectionLoginFailedException(nce.toUserFriendlyMessage(), nce);
        } catch (Exception e) {
            loginState.status = LoginStatus.ERROR;
            loginState.message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            notifyStateChanged();
            throw new LoginFailedException("Login failed", e);
        }
    }

    /**
     * Serializes, encrypts and stores the session,
     * <p>
     * then creates and caches the corresponding User instance.
     */
    private static User persistSession(StepFullJavaSession.FullJavaSession javaSession) throws Exception {
        JsonObject serialized = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(javaSession);
        // session.enc is the most recent login, so we don't break the backwards compatibility of v3.2.0 and before
        Encryptor.saveEncryptedSession(serialized, masterKey, SESSION_FILE, eventBus);

        User user = toUser(javaSession, serialized);
        Files.createDirectories(SESSIONS_DIR);
        Encryptor.saveEncryptedSession(serialized, masterKey, sessionFile(user.getMinecraftUUID().getDashed()), eventBus);
        session.put(user.getMinecraftUUID().getDashed().toString(), user);
        return user;
    }

    private static User toUser(StepFullJavaSession.FullJavaSession javaSession, JsonObject serialized) {
        StepMCProfile.MCProfile profile = javaSession.getMcProfile();
        return new User(profile.getId(),
                profile.getName(),
                profile.getMcToken().getAccessToken(),
                serialized);
    }

    private static Path sessionFile(UUID uuid) {
        return SESSIONS_DIR.resolve(uuid.toString().replace("-", "") + ".enc");
    }

    /**
     * Starts the device-code login flow on a background thread and returns immediately.
     * <p>
     * Typical use: call this from UI code, then poll {@link #getLoginState()} (or JSON) to
     * show the verification URL and user code while the login is pending.
     * Use {@link #login()} only in special cases where a synchronous, blocking call on a
     * dedicated background thread is preferred.
     * <p>
     * Note: despite the name, this waits up to two seconds for the code to arrive, so the returned state usually
     * contains it already. Don't call it on a UI thread; {@link #startDeviceCodeLogin(Consumer)} returns right away.
     *
     * @return the initial login state as JSON, usually {@code STARTING} or {@code PENDING}
     */
    @API(status = API.Status.STABLE)
    public static String startDeviceCodeLoginAsync() {
        RunningLogin login;
        synchronized (AuthManager.class) {
            // Already in progress?
            if (loginState.status == LoginStatus.PENDING || loginState.status == LoginStatus.STARTING) {
                return GSON.toJson(loginState);
            }
            login = prepareDeviceCodeLogin();
        }
        launch(login);

        try {
            // gives the code a moment to arrive, so the returned state already has it most of the time
            login.codeReady().await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return GSON.toJson(loginState);
    }

    /**
     * Starts the device-code login flow on a background thread and returns right away. Performs network I/O
     * (Microsoft, Xbox, Minecraft services) and disk I/O (saving the encrypted session) on that thread.
     * <p>
     * {@code onCode} is called once, as soon as Microsoft has issued the code, with a snapshot of the state:
     * {@link LoginState#userCode}, {@link LoginState#verificationUri} and {@link LoginState#directVerificationUri}
     * are set. Use it to show the code or open the browser. It runs on the login thread.
     * <p>
     * If a login started by this method is already running, its future is returned and {@code onCode} is called
     * for it too (right away if the code is already known).
     * <pre>{@code
     * AuthManager.startDeviceCodeLogin(state -> openBrowser(state.directVerificationUri))
     *         .thenAccept(user -> System.out.println("Hi " + user.username()));
     * }</pre>
     *
     * @param onCode called with the state once the code is there
     * @return completes with the logged-in user; fails with {@link NoConnectionLoginFailedException} without an
     * internet connection, with {@link LoginFailedException} for any other failure, or with
     * {@link IllegalStateException} if a login started differently ({@link #login()},
     * {@link #startDeviceCodeLoginAsync()}) is still running
     */
    @API(status = API.Status.EXPERIMENTAL)
    public static CompletableFuture<User> startDeviceCodeLogin(Consumer<LoginState> onCode) {
        Objects.requireNonNull(onCode, "onCode");
        RunningLogin login;
        boolean joined;
        LoginState codeAlreadyOut = null;
        synchronized (AuthManager.class) {
            boolean busy = loginState.status == LoginStatus.PENDING || loginState.status == LoginStatus.STARTING;
            if (busy && runningLogin != null && runningLogin.state() == loginState) {
                login = runningLogin;
                joined = true;
            } else if (busy) {
                return CompletableFuture.failedFuture(new IllegalStateException("Another login is already running"));
            } else {
                login = prepareDeviceCodeLogin();
                joined = false;
            }
            if (login.state().status == LoginStatus.PENDING || login.state().status == LoginStatus.SUCCESS) {
                codeAlreadyOut = new LoginState(login.state()); // no need to wait for it
            } else {
                login.codeCallbacks().add(onCode);
            }
        }
        if (codeAlreadyOut != null) {
            runCodeCallback(onCode, codeAlreadyOut); // app code runs outside the lock
        }
        if (!joined) {
            launch(login);
        }
        return login.result();
    }

    /**
     * Like {@link #startDeviceCodeLogin(Consumer)}, for when the code is shown through
     * {@link #addStateChangeListener(LoginStateChangeListener) listeners} or {@link #getLoginState()} instead.
     *
     * @return completes with the logged-in user, see {@link #startDeviceCodeLogin(Consumer)}
     */
    @API(status = API.Status.EXPERIMENTAL)
    public static CompletableFuture<User> startDeviceCodeLogin() {
        return startDeviceCodeLogin(state -> {
        });
    }

    /** A device-code login started by {@link #startDeviceCodeLoginAsync()} or {@link #startDeviceCodeLogin}. */
    private record RunningLogin(LoginState state, CountDownLatch codeReady, CompletableFuture<User> result,
                                List<Consumer<LoginState>> codeCallbacks) {
    }

    /** Sets up a new login as the current one. Caller holds the class lock. */
    private static RunningLogin prepareDeviceCodeLogin() {
        LoginState state = new LoginState();
        state.status = LoginStatus.STARTING;
        state.message = "Starting device code login";
        loginState = state;
        codeReadyLatch = new CountDownLatch(1);
        runningLogin = new RunningLogin(state, codeReadyLatch, new CompletableFuture<>(), new CopyOnWriteArrayList<>());
        return runningLogin;
    }

    /** Announces the login and runs it on its own thread. */
    private static void launch(RunningLogin login) {
        notifyStateChanged(login.state());
        new Thread(() -> runDeviceCodeLogin(login), "DeviceCodeLoginThread").start();
    }

    private static void runDeviceCodeLogin(RunningLogin login) {
        LoginState currentState = login.state();
        HttpClient httpClient = MinecraftAuth.createHttpClient();
        try {
            NetworkUtil.ensureOnline("DeviceCodeLoginAsync");
            StepFullJavaSession.FullJavaSession javaSession = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.getFromInput(
                    httpClient,
                    new StepMsaDeviceCode.MsaDeviceCodeCallback(msa -> {
                        // expose code & URLs immediately
                        currentState.userCode = msa.getUserCode();
                        currentState.verificationUri = msa.getVerificationUri();
                        currentState.directVerificationUri = msa.getDirectVerificationUri();
                        currentState.status = LoginStatus.PENDING;
                        currentState.message = "Waiting for user to authorize in browser";
                        notifyStateChanged(currentState);
                        List<Consumer<LoginState>> callbacks;
                        synchronized (AuthManager.class) {
                            callbacks = List.copyOf(login.codeCallbacks());
                            login.codeCallbacks().clear();
                        }
                        for (Consumer<LoginState> callback : callbacks) {
                            runCodeCallback(callback, new LoginState(currentState));
                        }
                        login.codeReady().countDown();
                    })
            );

            User user = persistSession(javaSession);

            currentState.status = LoginStatus.SUCCESS;
            currentState.username = user.username();
            currentState.message = "Login successful";
            notifyStateChanged(currentState);
            login.codeReady().countDown();
            login.result().complete(user);
        } catch (NoConnectionException nce) {
            currentState.status = LoginStatus.ERROR;
            currentState.message = nce.getMessage();
            notifyStateChanged(currentState);
            login.codeReady().countDown();
            login.result().completeExceptionally(new NoConnectionLoginFailedException(nce.toUserFriendlyMessage(), nce));
        } catch (Exception e) {
            currentState.status = LoginStatus.ERROR;
            currentState.message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            notifyStateChanged(currentState);
            post(new DeviceCodeLoginFailedEvent(e));
            login.codeReady().countDown();
            login.result().completeExceptionally(new LoginFailedException("Login failed", e));
        }
    }
    private static void runCodeCallback(Consumer<LoginState> callback, LoginState snapshot) {
        try {
            callback.accept(snapshot);
        } catch (RuntimeException e) {
            report(e);
        }
    }

    /** Hands an exception from app code to the thread's uncaught exception handler (prints it by default). */
    private static void report(RuntimeException e) {
        Thread thread = Thread.currentThread();
        thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
    }

    /**
     * {@return the current login state as JSON}
     */
    @API(status=API.Status.STABLE)
    public static synchronized String getLoginStateJson() {
        return GSON.toJson(loginState);
    }

    /**
     * Returns a thread safe snapshot of the current {@link LoginState}.
     * <p>
     * Safe to be called from any thread (e.g. UI polling loops).
     *
     * @return a copy of the current login state.
     */
    @API(status = API.Status.STABLE)
    public static synchronized LoginState getLoginState() {
        return new LoginState(loginState);
    }

    /**
     * Refreshes the login state.
     */
    @API(status = API.Status.STABLE)
    public static synchronized void resetLoginState() {
        loginState = new LoginState();
        codeReadyLatch = null;
        runningLogin = null;
        notifyStateChanged();
    }

    /**
     * Attempts to load a saved session from disk, refreshes it if possible, and returns the corresponding User.
     *
     * @return the logged-in user, or nul if no valid session could be found.
     */
    @API(status = API.Status.STABLE)
    public static User loginWithSavedSession() {
        try {
            JsonObject saved = Encryptor.loadEncryptedSession(SESSION_FILE, masterKey, eventBus);
            if (saved == null) return null;

            HttpClient httpClient = MinecraftAuth.createHttpClient();

            StepFullJavaSession.FullJavaSession loaded =
                    MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(saved);

            StepFullJavaSession.FullJavaSession refreshed =
                    MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.refresh(httpClient, loaded);

            // Refresh saved token if it has changed
            return persistSession(refreshed);
        } catch (Exception e) {
            post(new SessionRefreshFailedEvent(null, e));
            return null;
        }
    }

    /**
     * Lists every account that has a saved session. Every successful login saves one, next to the
     * single session used by {@link #loginWithSavedSession()}
     *
     * @return the UUIDs of all accounts with a saved session, no order
     * @throws IOException if the session directory exists but can't be read
     */
    @API(status = API.Status.STABLE, since = "v3.2.1")
    public static List<UUID> getSavedAccounts() throws IOException {
        List<UUID> accounts = new ArrayList<>();
        if (!Files.isDirectory(SESSIONS_DIR)) return accounts;
        try (Stream<Path> files = Files.list(SESSIONS_DIR)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".enc")) continue;
                accounts.add(parseUndashed(name.substring(0, name.length() - ".enc".length())));
            }
        }
        return accounts;
    }

    /**
     * Loads the saved session of one account and refreshes it, like {@link #loginWithSavedSession()} does
     * for the most recent one
     *
     * @param uuid the account to log in with
     * @return the logged-in user, or null if there is no saved session for it, or it could not be refreshed
     */
    @API(status = API.Status.STABLE, since = "v3.2.1")
    public static User loginWithSavedSession(UUID uuid) {
        try {
            JsonObject saved = Encryptor.loadEncryptedSession(sessionFile(uuid), masterKey, eventBus);
            if (saved == null) return null;

            HttpClient httpClient = MinecraftAuth.createHttpClient();
            StepFullJavaSession.FullJavaSession refreshed = MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.refresh(
                    httpClient,
                    MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(saved)
            );
            return persistSession(refreshed);
        } catch (Exception e) {
            post(new SessionRefreshFailedEvent(uuid, e));
            return null;
        }
    }

    /**
     * Loads the saved session of one account without refreshing it, for when there is no network.
     * The access token may have expired, that's fine for singleplayer but online servers will refuse it.
     * Will not work if disk is on fire, though we're already working on a fire extinguisher
     *
     * @param uuid the account to load
     * @return the user from the saved session, or null if there is none
     * @throws LoginFailedException if the session file exists but can't be decrypted or read
     */
    @API(status = API.Status.STABLE, since = "v3.2.1")
    public static User loadSavedSession(UUID uuid) {
        try {
            JsonObject saved = Encryptor.loadEncryptedSession(sessionFile(uuid), masterKey, eventBus);
            if (saved == null) return null;
            User user = toUser(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(saved), saved);
            session.put(user.getMinecraftUUID().getDashed().toString(), user);
            return user;
        } catch (Exception e) {
            throw new LoginFailedException("Failed to read the saved session of " + uuid, e);
        }
    }

    /**
     * Forgets an account: deletes its saved session, and {@code session.enc} too if that one belongs to it
     *
     * @param uuid the account to remove
     * @return true if a saved session was deleted
     * @throws IOException if a session file can't be deleted
     */
    @API(status = API.Status.STABLE, since = "v3.2.1")
    public static boolean removeSavedSession(UUID uuid) throws IOException {
        session.remove(uuid.toString());
        boolean removed = Files.deleteIfExists(sessionFile(uuid));
        if (Files.exists(SESSION_FILE)) {
            try {
                JsonObject latest = Encryptor.loadEncryptedSession(SESSION_FILE, masterKey, eventBus);
                if (latest != null && uuid.equals(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(latest).getMcProfile().getId())) {
                    removed |= Files.deleteIfExists(SESSION_FILE);
                }
            } catch (IOException e) {
                throw e;
            } catch (Exception e) {
                throw new IOException("Failed to read " + SESSION_FILE, e);
            }
        }
        return removed;
    }

    private static UUID parseUndashed(String undashed) {
        return UUID.fromString(undashed.replaceFirst(
                "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)",
                "$1-$2-$3-$4-$5"));
    }

    /**
     * {@return true if a session is saved in the directory given to init}
     * <p>
     * Doesn't check if the session is still valid
     */
    @API(status = API.Status.STABLE)
    public static boolean hasSessionSaved() {
        return SESSION_FILE.toFile().exists();
    }

    /**
     * {@return the logged-in user, or null if nobody is logged in}
     * <p>
     * Doesn't check if the session is still valid
     */
    @API(status = API.Status.STABLE)
    public static User getUser() {
        return session.values().stream().findFirst().orElse(null);
    }

    /**
     * Adds a listener that gets called on every login state change
     *
     * @param listener the listener to add
     */
    @API(status = API.Status.STABLE)
    public static void addStateChangeListener(LoginStateChangeListener listener) {
        listeners.add(listener);
    }

    /**
     * Removes a listener added with {@link #addStateChangeListener(LoginStateChangeListener)}
     *
     * @param listener the listener to remove
     */
    @API(status = API.Status.STABLE)
    public static void removeStateChangeListener(LoginStateChangeListener listener) {
        listeners.remove(listener);
    }

    private static void notifyStateChanged() {
        notifyStateChanged(loginState);
    }

    static void notifyStateChanged(LoginState state) {
        for (LoginStateChangeListener listener : listeners) {
            try {
                listener.onStateChanged(new LoginState(state));
            } catch (RuntimeException e) {
                report(e);
            }
        }
    }

    /**
     * Where the login currently is
     */
    public enum LoginStatus {
        /** No login running */
        IDLE,
        /** The login thread started, but there's no code yet */
        STARTING,
        /** Waiting for the user to enter the code */
        PENDING,
        /** Logged in */
        SUCCESS,
        /** The login failed, see {@link LoginState#message} */
        ERROR
    }
}