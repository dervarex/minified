package com.dervarex.minified.auth;

import com.dervarex.minified.utils.json.JsonObject;
import com.dervarex.minified.utils.json.JsonParser;
import net.raphimc.minecraftauth.MinecraftAuth;
import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession;

/**
 * Turns MinecraftAuth sessions into our JSON and back.
 * MinecraftAuth only reads and writes sessions as Gson objects, this is the only place that should know about Gson
 */
final class SessionConverter {
    private SessionConverter() {}

    static JsonObject toJson(StepFullJavaSession.FullJavaSession session) {
        return JsonParser.parse(MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(session).toString()).asObject();
    }

    static StepFullJavaSession.FullJavaSession fromJson(JsonObject json) {
        return MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.fromJson(
                com.google.gson.JsonParser.parseString(json.toJson()).getAsJsonObject());
    }
}
