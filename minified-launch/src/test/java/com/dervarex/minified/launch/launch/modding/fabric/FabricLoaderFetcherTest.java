package com.dervarex.minified.launch.launch.modding.fabric;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FabricLoaderFetcherTest {

    @ParameterizedTest
    @ValueSource(strings = {"1.14.4", "1.21.11"})
    void latestLoaderForAMinecraftVersionHasAProfile(String minecraftVersion) throws Exception {
        String loaderVersion = FabricLoaderFetcher.getLatestLoaderVersion(minecraftVersion);

        assertEquals(
                "fabric-loader-" + loaderVersion + "-" + minecraftVersion,
                FabricLoaderFetcher.getProfileJson(minecraftVersion, loaderVersion).get("id").asString()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.14.4", "1.21.11"})
    void minecraftVersionDoesNotChangeTheLatestLoader(String minecraftVersion) throws Exception {
        assertEquals(FabricLoaderFetcher.getLatestLoaderVersion(), FabricLoaderFetcher.getLatestLoaderVersion(minecraftVersion));
    }
}
