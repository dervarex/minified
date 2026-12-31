package com.dervarex.minified.java;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JavaPlatformTest {
    @Test
    void majorVersionIsReasonable() {
        assertTrue(JavaPlatform.majorVersion() >= 8);
    }

    @Test
    void theCurrentVersionIsAtLeastItself() {
        int current = JavaPlatform.majorVersion();
        assertTrue(JavaPlatform.isAtLeast(current));
    }

    @Test
    void theCurrentVersionIsAtLeastAnOlderOne() {
        int current = JavaPlatform.majorVersion();
        if (current > 0) {
            assertTrue(JavaPlatform.isAtLeast(current - 1));
        }
    }

    @Test
    void theCurrentVersionIsNotAtLeastANewerOne() {
        int current = JavaPlatform.majorVersion();
        assertFalse(JavaPlatform.isAtLeast(current + 1));
    }
}

