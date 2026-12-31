package com.dervarex.minified.worlds.dimension;

import java.io.File;
import java.nio.file.Path;
import org.apiguardian.api.API;

/**
 * Which vanilla dimension type the {@link Dimension} is
 */
@API(status = API.Status.STABLE)
public enum DimensionType {
    Overworld("overworld"),
    Nether("the_nether"),
    End("the_end");

    protected final String dimensionName;

    DimensionType(String dimensionName) {
        this.dimensionName = dimensionName;
    }

    /**
     * @param dimensionFolder the dimension's folder
     * @return {@link DimensionType} based on the folder name, null if it isn't from vanilla
     */
    @API(status = API.Status.EXPERIMENTAL)
    public static DimensionType fromFolder(Path dimensionFolder) {
        Path name = dimensionFolder.getFileName(); // null for a root like /
        for (DimensionType type : values()) {
            if (name != null && type.dimensionName.equalsIgnoreCase(name.toString())) {
                return type;
            }
        }
        return null;
    }

    /**
     * @param dimensionFolder the dimension's folder
     * @return {@link DimensionType} based on the folder name, null if it isn't from vanilla
     * @deprecated use {@link #fromFolder(Path)}
     */
    @Deprecated(forRemoval = true)
    public static DimensionType fromFolder(File dimensionFolder) {
        return fromFolder(dimensionFolder.toPath());
    }
}