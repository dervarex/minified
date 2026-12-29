package com.dervarex.minified.launch.profile;

import com.dervarex.minified.modrinth.Modrinth;
import com.dervarex.minified.modrinth.projects.Environment;
import com.dervarex.minified.modrinth.versions.Version;
import com.dervarex.minified.modrinth.versions.VersionFile;
import org.apiguardian.api.API;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Turns Modrinth versions into {@link ProfileFile}s and finds the download URLs of files you already have
 * <pre>{@code
 * Version sodium = modrinth.versions().getLatest("AANobbMI", List.of("1.21.11"), List.of("fabric"));
 * ProfileFile file = ModrinthProfileFiles.fromVersion(sodium);
 * }</pre>
 */
@API(status = API.Status.STABLE)
public final class ModrinthProfileFiles {
    private ModrinthProfileFiles() {}

    /**
     * Creates an entry for the primary file of a version, the directory is guessed from the loaders of the version:
     * {@code shaderpacks} for shader loaders, {@code resourcepacks} for resource packs and {@code mods} for everything else
     *
     * @param version the version
     * @return the entry, with the hashes, size, download URL, sides and source of the version
     * @throws IllegalArgumentException if the version has no files
     */
    public static ProfileFile fromVersion(Version version) {
        return fromVersion(version, directoryFor(version.getLoaders()));
    }

    /**
     * Creates an entry for the primary file of a version
     *
     * @param version   the version
     * @param directory where the file goes, relative to the game directory, for example {@code mods}
     * @return the entry, with the hashes, size, download URL, sides and source of the version
     * @throws IllegalArgumentException if the version has no files
     */
    public static ProfileFile fromVersion(Version version, String directory) {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(directory, "directory");
        VersionFile file = version.getPrimaryFile();
        if (file == null) {
            throw new IllegalArgumentException("Version " + version.getId() + " has no files");
        }

        String folder = directory.endsWith("/") ? directory.substring(0, directory.length() - 1) : directory;
        ProfileFile.Builder builder = ProfileFile.builder(folder.isEmpty() ? file.getFilename() : folder + "/" + file.getFilename())
                .name(version.getName())
                .hashes(file.getHashes())
                .size(file.getSize() > 0 ? file.getSize() : -1)
                .client(client(version.getEnvironment()))
                .server(server(version.getEnvironment()))
                .source(ProfileFileSource.modrinth(version.getProjectId(), version.getId()));
        if (file.getUrl() != null && !file.getUrl().isBlank()) {
            builder.download(file.getUrl());
        }
        return builder.build();
    }

    /**
     * Looks up the files without download URLs on Modrinth by their hashes and adds the URLs it finds, so a profile with
     * files from {@link ProfileFile#fromFile} can be shared (if it's manually downloaded from modrinth)
     * <pre>{@code
     * Profile shareable = ModrinthProfileFiles.fillDownloads(profile, Modrinth.connect());
     * ProfileFactory.export(shareable, Path.of("survival.json"));
     * }</pre>
     *
     * @param profile  the profile
     * @param modrinth the Modrinth to ask
     * @return a copy of the profile with the URLs that were found
     * @throws com.dervarex.minified.modrinth.exceptions.ModrinthException if a request to Modrinth fails
     */
    @API(status = API.Status.EXPERIMENTAL)
    public static Profile fillDownloads(Profile profile, Modrinth modrinth) {
        Objects.requireNonNull(profile, "profile");
        Objects.requireNonNull(modrinth, "modrinth");

        // one request can only look up one kind of hash, but multiple of those then
        Map<String, String> urls = new HashMap<>();
        for (String algorithm : List.of("sha512", "sha1")) {
            String[] hashes = profile.files().stream()
                    .filter(file -> file.downloads().isEmpty() && algorithm.equals(lookupAlgorithm(file)))
                    .map(file -> hash(file.hashes(), algorithm))
                    .distinct()
                    .toArray(String[]::new);
            if (hashes.length > 0) {
                addUrls(urls, modrinth.versions().fromHashes(hashes), algorithm);
            }
        }

        return profile.withFiles(profile.files().stream().map(file -> withDownload(file, urls)).toList());
    }

    private static void addUrls(Map<String, String> urls, List<Version> versions, String algorithm) {
        for (Version version : versions) {
            for (VersionFile file : version.getFiles()) {
                String hash = hash(file.getHashes(), algorithm);
                if (hash != null && file.getUrl() != null && !file.getUrl().isBlank()) {
                    urls.putIfAbsent(hash, file.getUrl());
                }
            }
        }
    }

    private static ProfileFile withDownload(ProfileFile file, Map<String, String> urls) {
        String algorithm = lookupAlgorithm(file);
        if (!file.downloads().isEmpty() || algorithm == null) {
            return file;
        }
        String url = urls.get(hash(file.hashes(), algorithm));
        return url == null ? file : file.toBuilder().download(url).build();
    }

    private static String lookupAlgorithm(ProfileFile file) {
        if (hash(file.hashes(), "sha512") != null) {
            return "sha512";
        }
        return hash(file.hashes(), "sha1") != null ? "sha1" : null;
    }

    // null if the hash is missing or has the wrong length, Modrinth seems to use lowercase hashes
    private static String hash(Map<String, String> hashes, String algorithm) {
        String hash = hashes.get(algorithm);
        int length = algorithm.equals("sha512") ? 128 : 40;
        return hash == null || hash.length() != length ? null : hash.toLowerCase(Locale.ROOT);
    }

    private static String directoryFor(List<String> loaders) {
        if (loaders.contains("iris") || loaders.contains("optifine") || loaders.contains("canvas")) {
            return "shaderpacks";
        }
        // "vanilla" is the shader loader for core shaders, those are resource packs
        if (loaders.contains("minecraft") || loaders.contains("vanilla")) {
            return "resourcepacks";
        }
        return "mods";
    }

    private static SideRequirement client(Environment environment) {
        if (environment == null) {
            return SideRequirement.REQUIRED;
        }
        return switch (environment) {
            case SERVER_ONLY, DEDICATED_SERVER_ONLY -> SideRequirement.UNSUPPORTED;
            case SERVER_ONLY_CLIENT_OPTIONAL, CLIENT_OR_SERVER, CLIENT_OR_SERVER_PREFERS_BOTH -> SideRequirement.OPTIONAL;
            default -> SideRequirement.REQUIRED;
        };
    }

    private static SideRequirement server(Environment environment) {
        if (environment == null) {
            return SideRequirement.REQUIRED;
        }
        return switch (environment) {
            case CLIENT_ONLY, SINGLEPLAYER_ONLY -> SideRequirement.UNSUPPORTED;
            case CLIENT_ONLY_SERVER_OPTIONAL, CLIENT_OR_SERVER, CLIENT_OR_SERVER_PREFERS_BOTH -> SideRequirement.OPTIONAL;
            default -> SideRequirement.REQUIRED;
        };
    }
}
