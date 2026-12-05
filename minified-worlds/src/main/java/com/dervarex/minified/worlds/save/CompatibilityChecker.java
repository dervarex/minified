package com.dervarex.minified.worlds.save;

import com.dervarex.minified.utils.nbt.Parser;
import com.dervarex.minified.utils.nbt.tag.NbtCompound;
import com.dervarex.minified.worlds.exceptions.FailedToLoadWorldException;
import com.dervarex.minified.worlds.exceptions.InvalidWorldException;
import com.dervarex.minified.worlds.save.data.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class CompatibilityChecker {
    public int minDataVersion = 4786; // 26.1

    /**
     * Check whether minified-worlds supports the given world. <br>
     * Minified-worlds supports versions >= 26.1 (dataversion 4786).
     * @param directory the directory the world sits in
     * @return true if the world is supported by minified-worlds, false otherwise
     */
    public boolean isSupported(Path directory) {
        if (!Files.isDirectory(directory)) {
            throw new InvalidWorldException("World directory does not exist or is not a directory: " + directory, directory);
        }

        Path levelDatPath = directory.resolve("level.dat");

        if (!Files.exists(levelDatPath)) {
            throw new InvalidWorldException("World directory does not contain level.dat file: " + directory, directory);
        }

        try {
            NbtCompound data = Parser.readFile(levelDatPath.toFile()).getCompound("Data");
            if (data.has("DataVersion")) {
                return data.getInt("DataVersion") >= minDataVersion;
            } else {
                return false; // before 1.9, there was no such thing as a dataversion, so we assume it's a version before 1.9 (level.dat existed, but without a dataversion)
            }
        } catch (IOException e) {
            throw new FailedToLoadWorldException("Failed to load the world in " + directory, directory, e);
        }
    }
}
