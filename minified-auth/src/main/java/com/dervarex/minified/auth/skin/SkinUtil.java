package com.dervarex.minified.auth.skin;

import com.dervarex.minified.auth.user.MinecraftAccount;
import com.dervarex.minified.utils.ApiEndpoints;
import com.dervarex.minified.utils.exceptions.HttpException;
import com.dervarex.minified.utils.http.HttpUtil;
import com.dervarex.minified.utils.json.JsonArray;
import com.dervarex.minified.utils.json.JsonObject;
import com.dervarex.minified.utils.json.JsonParser;
import com.dervarex.minified.utils.json.JsonValue;
import org.apiguardian.api.API;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

/**
 * Utilities for fetching the skin (and cape) of a Minecraft account using Mojang's session servers.
 */
@API(status = API.Status.STABLE, since = "v3.2.0")
public final class SkinUtil {

    private SkinUtil() {}

    /**
     * Fetches the skin currently used by the given account.
     *
     * @param account the account to look up
     * @return the player's {@link Skin}, or {@code null} if the account has no skin set
     * @throws IOException   if the request could not be made
     * @throws HttpException if the session server responded with an error
     */
    public static Skin fetchSkin(MinecraftAccount account) throws IOException, HttpException {
        return fetchSkin(account.getMinecraftUUID().getUndashed());
    }

    /**
     * Fetches the skin currently used by the player with the given UUID
     *
     * @param uuid the player's UUID
     * @return the resolved {@link Skin}, or {@code null} if the account has no skin set
     * @throws IOException   if the request could not be made
     * @throws HttpException if the session server responded with an error
     */
    public static Skin fetchSkin(UUID uuid) throws IOException, HttpException {
        return fetchSkin(uuid.toString().replace("-", ""));
    }

    /**
     * Fetches the skin currently used by the player with the given UUID
     *
     * @param uuid the player's UUID (can be dashed or undashed)
     * @return the resolved {@link Skin}, or {@code null} if the account has no skin set,
     * no matching profile was found, or the profile carries no readable texture data
     * @throws IOException   if the request could not be made
     * @throws HttpException if the session server responded with an error
     */
    public static Skin fetchSkin(String uuid) throws IOException, HttpException {
        String undashed = uuid.replace("-", "");
        String json = HttpUtil.get(ApiEndpoints.PROFILE_ENDPOINT + undashed + "?unsigned=false");
        JsonObject profile = JsonParser.parse(json).asObject();
        JsonArray properties = profile.getArray("properties");
        if (properties == null) return null;

        for (JsonValue element : properties) {
            JsonObject property = element.asObject();
            if (!"textures".equals(property.getString("name"))) continue;

            return parseTexturesProperty(property.getString("value"));
        }
        return null;
    }

    private static Skin parseTexturesProperty(String base64Value) {
        String decoded = new String(Base64.getDecoder().decode(base64Value), StandardCharsets.UTF_8);
        JsonObject textures = JsonParser.parse(decoded).asObject().getObject("textures");
        if (textures == null) return null;

        JsonObject skin = textures.getObject("SKIN");
        if (skin == null || !skin.has("url")) return null;

        SkinModel model = SkinModel.CLASSIC;
        if (skin.has("metadata")) {
            JsonObject metadata = skin.getObject("metadata");
            if (metadata.has("model")) {
                model = SkinModel.fromString(metadata.getString("model"));
            }
        }

        JsonObject cape = textures.getObject("CAPE");
        String capeUrl = (cape != null && cape.has("url")) ? cape.getString("url") : null;

        return new Skin(skin.getString("url"), model, capeUrl);
    }

    /**
     * {@return the model Minecraft gives the account when it has no skin}
     *
     * @param account the account
     */
    public static SkinModel getDefaultModel(MinecraftAccount account) {
        return SkinModel.getDefault(account.getMinecraftUUID().getDashed());
    }

    /**
     * {@return the model Minecraft gives the player when it has no skin}
     *
     * @param uuid the player's UUID
     */
    public static SkinModel getDefaultModel(UUID uuid) {
        return SkinModel.getDefault(uuid);
    }
}
