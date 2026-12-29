module minified.minified.auth.main {
    exports com.dervarex.minified.auth;
    exports com.dervarex.minified.auth.user;
    exports com.dervarex.minified.auth.skin;
    exports com.dervarex.minified.auth.events;
    exports com.dervarex.minified.auth.events.encryption;
    exports com.dervarex.minified.auth.events.login;
    exports com.dervarex.minified.auth.exceptions;

    requires transitive minified.minified.utils.main;
    requires transitive minified.minified.events.main;

    requires com.google.gson; // for SessionConverter
    requires httpclient;
    requires MinecraftAuth;

    requires transitive org.apiguardian.api;
    requires static org.jetbrains.annotations;
}