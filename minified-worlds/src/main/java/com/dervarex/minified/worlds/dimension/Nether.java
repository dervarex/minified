package com.dervarex.minified.worlds.dimension;

import java.io.File;
import java.nio.file.Path;
import org.apiguardian.api.API;

/**
 * The Nether
 */
@API(status = API.Status.STABLE)
public final class Nether extends Dimension {
    /**
     * Opens the Nether
     * @param worldFolder the world's folder
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Nether(Path worldFolder) {
        super(worldFolder, DimensionType.Nether);
    }

    /**
     * Opens the Nether
     * @param worldFolder the world's folder
     * @deprecated use {@link #Nether(Path)}
     */
    @Deprecated(forRemoval = true)
    public Nether(File worldFolder) {
        this(worldFolder.toPath());
    }
}
