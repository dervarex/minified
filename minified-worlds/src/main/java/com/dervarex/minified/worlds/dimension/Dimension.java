package com.dervarex.minified.worlds.dimension;

import com.dervarex.minified.utils.nbt.RegionFile;
import com.dervarex.minified.utils.nbt.tag.NbtCompound;
import com.dervarex.minified.worlds.chunk.Chunk;
import com.dervarex.minified.worlds.dimension.data.ChunkTicket;
import com.dervarex.minified.worlds.dimension.data.Raids;
import com.dervarex.minified.worlds.dimension.data.WorldBorder;
import com.dervarex.minified.worlds.dimension.region.RegionCategory;
import com.dervarex.minified.worlds.entity.EntityData;
import com.dervarex.minified.worlds.poi.PoiData;
import com.dervarex.minified.worlds.save.SessionLock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.apiguardian.api.API;

/**
 * Represents a Base Minecraft World.
 * Extended by {@link Overworld}, {@link Nether} and {@link End}
 * If anyone would need a CustomDimension (modded worlds maybe?), we could do that, but I'm keeping it simple for now <br>
 * Keeps region files open, {@link #close()} it when you're done
 */
@API(status = API.Status.STABLE)
public sealed class Dimension permits Overworld, Nether, End {
    private DimensionType type;
    private Versioned<ChunkTicket[]> chunkTickets;
    private Raids raids;
    private Versioned<WorldBorder> worldBorder;
    private final Path worldFolder;
    private final Map<Long, RegionFile> regionFiles = new HashMap<>();
    private final Map<Long, RegionFile> poiFiles = new HashMap<>();
    private final Map<Long, RegionFile> entityFiles = new HashMap<>();
    /**
     * A value together with the DataVersion of the file it was read from
     * @param dataVersion the DataVersion of the file
     * @param data the value
     * @param <T> the type of the value
     */
    public record Versioned<T>(int dataVersion, T data) {}

    /**
     * Opens a dimension of a world.
     * @param worldFolder the world's folder, the one with the level.dat in it
     * @param type which dimension this is
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Dimension(Path worldFolder, DimensionType type) {
        this.worldFolder = worldFolder;
        this.type = type;
    }

    /**
     * Opens a dimension of a world.
     * @param worldFolder the world's folder, the one with the level.dat in it
     * @param type which dimension this is
     * @deprecated use {@link #Dimension(Path, DimensionType)}
     */
    @Deprecated(forRemoval = true)
    public Dimension(File worldFolder, DimensionType type) {
        this(worldFolder.toPath(), type);
    }

    /**
     * Like {@link #Dimension(Path, DimensionType)}, but here we're building the {@link DimensionType} Object ourselves using the folders name
     * @param dimensionFolder the dimension's folder, like dimensions/minecraft/the_nether
     * @throws IllegalArgumentException if the folder isn't a vanilla dimension
     */
    @API(status = API.Status.EXPERIMENTAL)
    public Dimension(Path dimensionFolder) {
        this.type = DimensionType.fromFolder(dimensionFolder);
        if (type == null) {
            throw new IllegalArgumentException(dimensionFolder + " isn't a vanilla dimension folder");
        }
        this.worldFolder = dimensionFolder.toAbsolutePath().getParent().getParent().getParent();
    }

    /**
     * Opens a dimension from its own folder
     * @param dimensionFolder the dimension's folder, like dimensions/minecraft/the_nether
     * @throws IllegalArgumentException if the folder isn't a vanilla dimension
     * @deprecated use {@link #Dimension(Path)}
     */
    @Deprecated(forRemoval = true)
    public Dimension(File dimensionFolder) {
        this(dimensionFolder.toPath());
    }

    private static long regionKey(int regionX, int regionZ) {
        return ((long) regionX << 32) | (regionZ & 0xFFFFFFFFL);
    }

    /**
     * Finds the folder of one kind of region file, like {@code dimensions/minecraft/overworld/region}
     * @param category which kind of region files
     * @return the folder, it may not exist yet
     */
    protected Path dimensionFolder(RegionCategory category) {
        return worldFolder.resolve("dimensions").resolve("minecraft").resolve(type.dimensionName).resolve(category.folderName);
    }

    /**
     * @param cache cache to grab the RegionFile out of, if the RegionFile isn't cached we'll parse and cache it here
     * @param category region category, can be entities, poi or region
     * @param regionX Region X Coordinates
     * @param regionZ Region Z Coordinates
     * @return the RegionFile, or null if it does not exist
     * @throws IOException If any file does not exist, permissions are missing or something else happens that falls under the IOException
     */
    private RegionFile getRegionFile(Map<Long, RegionFile> cache, RegionCategory category, int regionX, int regionZ) throws IOException {
        long key = regionKey(regionX, regionZ);
        RegionFile existing = cache.get(key);
        if (existing != null) return existing;
        Path file = dimensionFolder(category).resolve("r." + regionX + "." + regionZ + ".mca");
        if (!Files.exists(file)) return null;
        RegionFile opened = RegionFile.open(file.toFile());
        cache.put(key, opened);
        return opened;
    }

    /**
     * Like {@link getRegionFile}, but for writing: if the region file doesn't exist yet
     * (e.g. writing into a not generated region), it's created instead of
     * returning null.
     */
    private RegionFile getOrCreateRegionFile(Map<Long, RegionFile> cache, RegionCategory category, int regionX, int regionZ) throws IOException {
        long key = regionKey(regionX, regionZ);
        RegionFile existing = cache.get(key);
        if (existing != null) return existing;
        Path file = dimensionFolder(category).resolve("r." + regionX + "." + regionZ + ".mca");
        RegionFile opened = Files.exists(file) ? RegionFile.open(file.toFile()) : RegionFile.create(file.toFile());
        cache.put(key, opened);
        return opened;
    }

    /**
     * Reads a chunk's raw NBT from its region file
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the chunk's NBT, null if the chunk hasn't been generated yet
     * @throws IOException if the region file can't be read
     */
    public NbtCompound readChunkData(int chunkX, int chunkZ) throws IOException {
        RegionFile region = getRegionFile(regionFiles, RegionCategory.REGION, chunkX >> 5, chunkZ >> 5);
        return region == null ? null : region.readChunk(chunkX, chunkZ);
    }

    /**
     * Reads a chunk's POI NBT
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the POI NBT, null if the chunk has none
     * @throws IOException if the region file can't be read
     */
    public NbtCompound readPoiData(int chunkX, int chunkZ) throws IOException {
        RegionFile poi = getRegionFile(poiFiles, RegionCategory.POI, chunkX >> 5, chunkZ >> 5);
        return poi == null ? null : poi.readChunk(chunkX, chunkZ);
    }

    /**
     * Reads a chunk's raw entity NBT from the entities folder
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the entity NBT, null if the chunk has none
     * @throws IOException if the region file can't be read
     */
    public NbtCompound readEntityData(int chunkX, int chunkZ) throws IOException {
        RegionFile entities = getRegionFile(entityFiles, RegionCategory.ENTITIES, chunkX >> 5, chunkZ >> 5);
        return entities == null ? null : entities.readChunk(chunkX, chunkZ);
    }

    /**
     * Like {@link #readChunkData}, but wrapped in a {@link Chunk} for simplified
     * access compared to raw NBT.
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the chunk, null if it hasn't been generated yet
     * @throws IOException if the region file can't be read
     */
    public Chunk readChunk(int chunkX, int chunkZ) throws IOException {
        NbtCompound raw = readChunkData(chunkX, chunkZ);
        return raw == null ? null : new Chunk(raw);
    }

    /**
     * Like {@link #readPoiData}, but wrapped in a {@link PoiData} for simplified
     * access compared to raw NBT.
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the POI data, null if the chunk has none
     * @throws IOException if the region file can't be read
     */
    public PoiData readPoi(int chunkX, int chunkZ) throws IOException {
        NbtCompound raw = readPoiData(chunkX, chunkZ);
        return raw == null ? null : new PoiData(raw);
    }

    /**
     * Like {@link #readEntityData}, but wrapped in an {@link EntityData} for simplified
     * access compared to raw NBT.
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @return the entities, null if the chunk has none
     * @throws IOException if the region file can't be read
     */
    public EntityData readEntities(int chunkX, int chunkZ) throws IOException {
        NbtCompound raw = readEntityData(chunkX, chunkZ);
        return raw == null ? null : new EntityData(raw);
    }

    /**
     * Serializes and writes a chunk's current data to its region file, creating
     * the region file if it doesn't exist. The chunk's coordinates
     * (chunk.chunkX()/chunkZ()) determine where it's written.
     * Also makes Minecraft rebuild the pois (beds, job sites, ...) of every section {@link Chunk#setBlock} touched
     * Takes the world's {@link SessionLock} while writing
     * @param chunk the chunk to write
     * @throws IOException if writing fails, or Minecraft has the world open right now
     */
    public void saveChunkData(Chunk chunk) throws IOException {
        try (SessionLock.Handle lock = SessionLock.acquire(worldFolder)) {
            RegionFile region = getOrCreateRegionFile(regionFiles, RegionCategory.REGION, chunk.chunkX() >> 5, chunk.chunkZ() >> 5);
            region.writeChunk(chunk.chunkX(), chunk.chunkZ(), chunk.raw());
            invalidatePoi(chunk);
        }
    }

    // Minecraft blindly trusts poi sections marked as valid, so we tell it they aren't anymore
    private void invalidatePoi(Chunk chunk) throws IOException {
        if (chunk.editedSections().isEmpty()) return;
        NbtCompound poi = readPoiData(chunk.chunkX(), chunk.chunkZ());
        if (poi == null || !poi.has("Sections")) return;

        NbtCompound poiSections = poi.getCompound("Sections");
        boolean changed = false;
        for (int sectionY : chunk.editedSections()) {
            if (poiSections.get(String.valueOf(sectionY)).orElse(null) instanceof NbtCompound section) {
                section.setBoolean("Valid", false);
                changed = true;
            }
        }
        if (changed) savePoiData(chunk.chunkX(), chunk.chunkZ(), poi);
    }

    /**
     * Converts and writes POI (point of interest) data for the given chunk to its
     * region file, creating the file if it doesn't exist yet.
     * Takes the world's {@link SessionLock} while writing
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @param poiData the POI NBT to write
     * @throws IOException if writing fails, or Minecraft has the world open right now
     */
    public void savePoiData(int chunkX, int chunkZ, NbtCompound poiData) throws IOException {
        try (SessionLock.Handle lock = SessionLock.acquire(worldFolder)) {
            RegionFile poi = getOrCreateRegionFile(poiFiles, RegionCategory.POI, chunkX >> 5, chunkZ >> 5);
            poi.writeChunk(chunkX, chunkZ, poiData);
        }
    }

    /**
     * Like {@link #savePoiData(int, int, NbtCompound)}, but takes a {@link PoiData}
     * instead of requiring a .raw() call.
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @param poiData the POI data to write
     * @throws IOException if writing fails, or Minecraft has the world open right now
     */
    public void savePoiData(int chunkX, int chunkZ, PoiData poiData) throws IOException {
        savePoiData(chunkX, chunkZ, poiData.raw());
    }

    /**
     * Converts and writes Entity data for the given chunk to its
     * region file, creating the file if it doesn't exist yet.
     * Takes the world's {@link SessionLock} while writing
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @param entityData the entity NBT to write
     * @throws IOException if writing fails, or Minecraft has the world open right now
     */
    public void saveEntityData(int chunkX, int chunkZ, NbtCompound entityData) throws IOException {
        try (SessionLock.Handle lock = SessionLock.acquire(worldFolder)) {
            RegionFile entities = getOrCreateRegionFile(entityFiles, RegionCategory.ENTITIES, chunkX >> 5, chunkZ >> 5);
            entities.writeChunk(chunkX, chunkZ, entityData);
        }
    }

    /**
     * Like {@link #saveEntityData(int, int, NbtCompound)}, but takes an
     * {@link EntityData} instead of requiring a .raw() call.
     * @param chunkX the chunk's x, in chunks, so the block x divided by 16
     * @param chunkZ the chunk's z, in chunks, so the block z divided by 16
     * @param entityData the entities to write
     * @throws IOException if writing fails, or Minecraft has the world open right now
     */
    public void saveEntityData(int chunkX, int chunkZ, EntityData entityData) throws IOException {
        saveEntityData(chunkX, chunkZ, entityData.raw());
    }

    /**
     * Closes all RegionFiles
     * @throws IOException if a region file can't be closed
     */
    public void close() throws IOException {
        for (RegionFile r : regionFiles.values()) r.close();
        for (RegionFile r : poiFiles.values()) r.close();
        for (RegionFile r : entityFiles.values()) r.close();
    }
}