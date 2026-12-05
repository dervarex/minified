package com.dervarex.minified.launch.profile;

import com.dervarex.minified.launch.launch.modding.Loader;
import org.apiguardian.api.API;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.Objects;

/**
 * What a profile file says about itself, this can read it without building the whole profile. Get it with
 * {@link ProfileFactory#peek(Path)}, for example to pick the instance folder before calling
 * {@link ProfileFactory#loadProfile(Path, ProfileEnvironment)}
 * It's faster if you only need a quick overview
 *
 * @param formatVersion the format version of the file, see {@link ProfileFactory#FORMAT_VERSION}
 * @param metadata      the metadata, files without a {@code profile} section get new metadata with a random id
 * @param loader        the loader, can be null if the profile has none
 * @param hasPaths      whether the file has its own paths, false for profiles from {@link ProfileFactory#export(Profile, Path)}
 */
@API(status = API.Status.STABLE)
public record ProfilePreview(
        int formatVersion,
        ProfileMetadata metadata,
        @Nullable
        Loader loader,
        boolean hasPaths
) {
    /**
     * Checks that the metadata is set
     */
    public ProfilePreview {
        Objects.requireNonNull(metadata, "metadata");
    }

    /**
     * {@return the Minecraft version of the loader, null if the profile has no loader}
     */
    public @Nullable String mcVersion() {
        return loader != null ? loader.mcVersion() : null;
    }

    /**
     * {@return whether the profile needs a {@link ProfileEnvironment} to load}
     */
    public boolean needsEnvironment() {
        return !hasPaths;
    }
}
