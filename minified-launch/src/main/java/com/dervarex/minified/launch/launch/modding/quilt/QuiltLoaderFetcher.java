package com.dervarex.minified.launch.launch.modding.quilt;

import com.dervarex.minified.launch.exceptions.loader.NoLoadersFoundException;
import com.dervarex.minified.launch.exceptions.version.FailedToFetchVersionsException;
import com.dervarex.minified.utils.ApiEndpoints;
import com.dervarex.minified.utils.exceptions.HttpException;
import com.dervarex.minified.utils.http.HttpUtil;
import com.dervarex.minified.utils.json.JsonArray;
import com.dervarex.minified.utils.json.JsonObject;
import com.dervarex.minified.utils.json.JsonParser;
import com.dervarex.minified.utils.json.JsonValue;
import org.apiguardian.api.API;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Fetches Quilt loader versions and profile JSONs
 */
@API(status = API.Status.STABLE)
public class QuiltLoaderFetcher {

    /**
     * How many of the newest loader versions are tried before giving up on that
     */
    private static final int MAX_PROFILE_ATTEMPTS = 5;

    private QuiltLoaderFetcher() {}

    /**
     * {@return the latest Quilt loader version for the Minecraft version that has a profile JSON}
     *
     * <p>The Quilt meta API sometimes lists loader versions for a Minecraft version without having
     * a profile JSON for them (don't ask me why), so if the latest one has no profile, the next one is used.
     *
     * @param minecraftVersion minecraft version
     * @throws NoLoadersFoundException if Quilt lists no loaders for it, or none of the newest have a profile
     * @throws Exception if a request fails
     */
    @API(status = API.Status.STABLE)
    public static String getLatestLoaderVersion(
            String minecraftVersion
    ) throws Exception {
        return findLatestLoader(minecraftVersion).version();
    }

    private record LoaderProfile(String version, JsonObject profile) {}

    private static LoaderProfile findLatestLoader(String minecraftVersion) throws Exception {
        List<String> candidates = sortLoaderVersions(fetchLoaderVersions(minecraftVersion));

        NoLoadersFoundException lastMissing = null;
        for (String version : candidates.subList(0, Math.min(MAX_PROFILE_ATTEMPTS, candidates.size()))) {
            try {
                return new LoaderProfile(version, getProfileJson(minecraftVersion, version));
            } catch (NoLoadersFoundException e) {
                lastMissing = e;
            }
        }

        throw new NoLoadersFoundException(
                "None of the newest Quilt loaders for Minecraft " + minecraftVersion + " have a profile JSON",
                "QUILT",
                lastMissing
        );
    }

    private static List<String> fetchLoaderVersions(String minecraftVersion) throws Exception {
        JsonArray loaders;
        try {
            loaders = JsonParser
                    .parse(HttpUtil.get(
                            ApiEndpoints.QUILT_LOADER_META_URL + "/" + minecraftVersion
                    ))
                    .asArray();
        } catch (HttpException e) {
            if (e.getStatusCode() == 404) {
                throw new NoLoadersFoundException("No Quilt loaders found for Minecraft " + minecraftVersion, "QUILT", e);
            }
            throw e;
        }

        if (loaders.size() == 0) {
            throw new NoLoadersFoundException(
                    "No Quilt loaders found for Minecraft "
                            + minecraftVersion,
                    "QUILT"
            );
        }

        List<String> versions = new ArrayList<>();
        for (JsonValue loaderValue : loaders) {
            JsonObject loader = loaderValue.asObject();

            if (!loader.has("loader")) {
                throw new FailedToFetchVersionsException(
                        "Invalid Quilt loader response",
                        "QUILT"
                );
            }

            versions.add(loader
                    .get("loader")
                    .asObject()
                    .get("version")
                    .asString());
        }

        return versions;
    }

    /**
     * The Quilt meta API does not return the loader versions sorted, so we need to do that
     *
     * @param versions loader versions, for example {@code 0.30.1} or {@code 0.31.0-beta.4}
     * @return the newest stable version, or the newest pre-release if there is no stable version
     */
    @API(status = API.Status.INTERNAL, consumers = {"com.dervarex.minified.launch.*"})
    public static String selectLatestLoaderVersion(List<String> versions) {
        List<String> sorted = sortLoaderVersions(versions);
        if (sorted.isEmpty()) {
            throw new IllegalArgumentException("No loader versions given");
        }
        return sorted.get(0);
    }

    /**
     * Sorts loader versions in the order they should be tried in
     *
     * @param versions loader versions, for example {@code 0.30.1} or {@code 0.31.0-beta.4}
     * @return stable versions from newest to oldest, followed by pre-releases from newest to oldest
     */
    @API(status = API.Status.INTERNAL, consumers = {"com.dervarex.minified.launch.*"})
    public static List<String> sortLoaderVersions(List<String> versions) {
        Comparator<String> newestFirst = ((Comparator<String>) QuiltLoaderFetcher::compareLoaderVersions).reversed();

        return versions.stream()
                .distinct()
                .sorted(Comparator.comparing((String version) -> version.contains("-")).thenComparing(newestFirst))
                .toList();
    }

    private static int compareLoaderVersions(String a, String b) {
        String[] aParts = a.split("-", 2);
        String[] bParts = b.split("-", 2);

        int result = compareDotted(aParts[0], bParts[0]);
        if (result != 0) {
            return result;
        }

        // a release is newer than its pre-releases (0.30.1 > 0.30.1-beta.4)
        if (aParts.length != bParts.length) {
            return aParts.length < bParts.length ? 1 : -1;
        }

        return aParts.length == 1 ? 0 : compareDotted(aParts[1], bParts[1]);
    }

    private static int compareDotted(String a, String b) {
        String[] aParts = a.split("\\.");
        String[] bParts = b.split("\\.");

        for (int i = 0; i < Math.max(aParts.length, bParts.length); i++) {
            String aPart = i < aParts.length ? aParts[i] : "0";
            String bPart = i < bParts.length ? bParts[i] : "0";

            int result = aPart.matches("\\d+") && bPart.matches("\\d+")
                    ? Long.compare(Long.parseLong(aPart), Long.parseLong(bPart))
                    : aPart.compareTo(bPart);

            if (result != 0) {
                return result;
            }
        }

        return 0;
    }

    /**
     * {@return the profile JSON of the Quilt loader for the Minecraft version}
     *
     * @param minecraftVersion minecraft version
     * @param loaderVersion quilt loader version
     * @throws NoLoadersFoundException if Quilt doesn't have the loader for the Minecraft version
     * @throws Exception if the request fails
     */
    @API(status = API.Status.STABLE)
    public static JsonObject getProfileJson(
            String minecraftVersion,
            String loaderVersion
    ) throws Exception {

        String url =
                ApiEndpoints.QUILT_LOADER_META_URL
                        + "/"
                        + minecraftVersion
                        + "/"
                        + loaderVersion
                        + "/profile/json";

        try {
            return JsonParser
                    .parse(HttpUtil.get(url))
                    .asObject();
        } catch (HttpException e) {
            if (e.getStatusCode() == 404) {
                throw new NoLoadersFoundException("No Quilt loader " + loaderVersion + " for Minecraft " + minecraftVersion, "QUILT", e);
            }
            throw e;
        }
    }

    /**
     * {@return the profile JSON of the latest Quilt loader for the Minecraft version that has one}
     *
     * @param minecraftVersion minecraft version
     * @throws NoLoadersFoundException if Quilt lists no loaders for it, or none of the newest have a profile
     * @throws Exception if a request fails
     */
    @API(status = API.Status.STABLE)
    public static JsonObject getLatestProfile(
            String minecraftVersion
    ) throws Exception {
        return findLatestLoader(minecraftVersion).profile();
    }
}
