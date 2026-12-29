package com.dervarex.minified.auth;

import com.dervarex.minified.auth.encryption.Encryptor;
import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.utils.json.JsonObject;
import net.raphimc.minecraftauth.MinecraftAuth;
import net.raphimc.minecraftauth.step.java.StepMCProfile.MCProfile;
import net.raphimc.minecraftauth.step.java.StepMCToken.MCToken;
import net.raphimc.minecraftauth.step.java.StepPlayerCertificates.PlayerCertificates;
import net.raphimc.minecraftauth.step.java.session.StepFullJavaSession.FullJavaSession;
import net.raphimc.minecraftauth.step.msa.MsaCodeStep.MsaCode;
import net.raphimc.minecraftauth.step.msa.StepMsaToken.MsaToken;
import net.raphimc.minecraftauth.step.xbl.StepXblDeviceToken.XblDeviceToken;
import net.raphimc.minecraftauth.step.xbl.StepXblSisuAuthentication.XblSisuTokens;
import net.raphimc.minecraftauth.step.xbl.StepXblTitleToken.XblTitleToken;
import net.raphimc.minecraftauth.step.xbl.StepXblUserToken.XblUserToken;
import net.raphimc.minecraftauth.step.xbl.StepXblXstsToken.XblXstsToken;
import net.raphimc.minecraftauth.step.xbl.session.StepFullXblSession.FullXblSession;
import net.raphimc.minecraftauth.step.xbl.session.StepInitialXblSession.InitialXblSession;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.crypto.SecretKey;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SessionConverterTest {
    private static final long EXPIRES = 1_798_538_400_123L;

    @TempDir
    Path tempDir;

    @Test
    void keepsEverythingMinecraftAuthSaved() throws Exception {
        FullJavaSession session = session();

        JsonObject json = SessionConverter.toJson(session);

        assertEquals(gson(session), com.google.gson.JsonParser.parseString(json.toJson()));
        assertEquals(gson(session), gson(SessionConverter.fromJson(json)));
        assertEquals("Nötch \"</>  ", SessionConverter.fromJson(json).getMcProfile().getName()); // not a typo, this was intentional
        assertEquals(EXPIRES, SessionConverter.fromJson(json).getMcProfile().getMcToken().getExpireTimeMs());
    }

    @Test
    void survivesSavingAndLoading() throws Exception {
        FullJavaSession session = session();
        EventBus eventBus = EventBus.global();
        SecretKey key = Encryptor.loadOrCreateMasterKey(tempDir.resolve("master.key"), eventBus);
        Path file = tempDir.resolve("session.enc");

        Encryptor.saveEncryptedSession(SessionConverter.toJson(session), key, file, eventBus);

        assertEquals(gson(session), gson(SessionConverter.fromJson(Encryptor.loadEncryptedSession(file, key, eventBus))));
    }

    private static com.google.gson.JsonObject gson(FullJavaSession session) {
        return MinecraftAuth.JAVA_DEVICE_CODE_LOGIN.toJson(session);
    }

    private static FullJavaSession session() throws Exception {
        KeyPair ec = keys("EC", 256);
        KeyPair rsa = keys("RSA", 2048);
        InitialXblSession initial = new InitialXblSession(
                new MsaToken(EXPIRES, "msa-access", "msa-refresh", new MsaCode(null)),
                new XblDeviceToken((ECPublicKey) ec.getPublic(), (ECPrivateKey) ec.getPrivate(), UUID.randomUUID(), EXPIRES, "device", "device-id"));
        XblUserToken user = new XblUserToken(EXPIRES, "user", "hash", initial);
        XblTitleToken title = new XblTitleToken(EXPIRES, "title", "title-id", initial);
        XblXstsToken xsts = new XblXstsToken(EXPIRES, "xsts", "hash", Map.of("gtg", "Gamertag"), new FullXblSession(user, title));
        MCToken token = new MCToken("mc-access", "Bearer", EXPIRES, new XblSisuTokens(user, title, xsts, initial));
        return new FullJavaSession(
                new MCProfile(UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5"), "Nötch \"</>  ", "https://example.com/skin?a=1&b=2", token),
                new PlayerCertificates(EXPIRES, (RSAPublicKey) rsa.getPublic(), (RSAPrivateKey) rsa.getPrivate(), new byte[]{1, 2}, new byte[]{3, 4}, token));
    }

    private static KeyPair keys(String algorithm, int size) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance(algorithm);
        generator.initialize(size);
        return generator.generateKeyPair();
    }
}
