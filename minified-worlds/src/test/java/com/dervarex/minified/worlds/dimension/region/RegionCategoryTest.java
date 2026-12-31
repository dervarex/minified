package com.dervarex.minified.worlds.dimension.region;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegionCategoryTest {

    @Test
    void categoriesUseMinecraftsFolderNames() {
        assertEquals("region", RegionCategory.REGION.folderName);
        assertEquals("poi", RegionCategory.POI.folderName);
        assertEquals("entities", RegionCategory.ENTITIES.folderName);
        assertEquals("data", RegionCategory.DATA.folderName);
    }
}
