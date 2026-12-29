package com.dervarex.minified.auth;

import com.dervarex.minified.utils.json.JsonObject;
import org.apiguardian.api.API;

/**
 * Current login state
 */
@API(status = API.Status.STABLE)
public class LoginState {

    /** Where the login currently is */
    public volatile AuthManager.LoginStatus status = AuthManager.LoginStatus.IDLE;

    /** Current message from the backend, can be shown to the user */
    public volatile String message = "";
    /** Code for the login on Microsoft's site */
    public volatile String userCode = null;
    /** Link to Microsoft's site where the user needs to enter the {@link #userCode} */
    public volatile String verificationUri = null;
    /** Same as {@link #verificationUri}, but with the code pre-entered */
    public volatile String directVerificationUri = null;
    /** The username, once logged in */
    public volatile String username = null;

    /**
     * {@return whether a login is running right now} ({@code STARTING} or {@code PENDING}), e.g. to disable a
     * "Log in" button meanwhile
     */
    @API(status = API.Status.EXPERIMENTAL)
    public boolean inProgress() {
        AuthManager.LoginStatus current = status;
        return current == AuthManager.LoginStatus.STARTING || current == AuthManager.LoginStatus.PENDING;
    }

    /**
     * Creates an idle login state
     */
    public LoginState() {}

    /**
     * Copies another login state
     *
     * @param other the state to copy
     */
    public LoginState(LoginState other) {
        this.status = other.status;
        this.message = other.message;
        this.userCode = other.userCode;
        this.verificationUri = other.verificationUri;
        this.directVerificationUri = other.directVerificationUri;
        this.username = other.username;
    }

    // fields that are null are left out
    String toJson() {
        JsonObject json = new JsonObject();
        put(json, "status", status == null ? null : status.name());
        put(json, "message", message);
        put(json, "userCode", userCode);
        put(json, "verificationUri", verificationUri);
        put(json, "directVerificationUri", directVerificationUri);
        put(json, "username", username);
        return json.toJson();
    }

    private static void put(JsonObject json, String key, String value) {
        if (value != null) {
            json.put(key, value);
        }
    }
}
