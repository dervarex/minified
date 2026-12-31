package com.dervarex.minified.worlds.dimension;

import java.io.File;
import java.nio.file.Path;
import org.apiguardian.api.API;

/**
 * The Overworld
 */
@API(status = API.Status.STABLE)
public final class Overworld extends Dimension {

    /**
     * Opens the Overworld
     * @param worldFolder the world's folder
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Overworld(Path worldFolder) {
        super(worldFolder, DimensionType.Overworld);
    }

    /**
     * Opens the Overworld
     * @param worldFolder the world's folder
     * @deprecated use {@link #Overworld(Path)}
     */
    @Deprecated(forRemoval = true)
    public Overworld(File worldFolder) {
        this(worldFolder.toPath());
    }
}
