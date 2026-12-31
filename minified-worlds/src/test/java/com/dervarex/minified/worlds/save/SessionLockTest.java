package com.dervarex.minified.worlds.save;

import com.dervarex.minified.worlds.exceptions.WorldLockedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static org.junit.jupiter.api.Assertions.*;

class SessionLockTest {

    @Test
    void isNotLockedWhenNobodyHoldsTheFile(@TempDir Path dir) throws IOException {
        Path lockFile = dir.resolve("session.lock");
        Files.write(lockFile, new byte[0]);

        SessionLock lock = new SessionLock(lockFile);

        assertFalse(lock.isLocked());
    }

    @Test
    void isLockedWhenAnotherChannelHoldsTheFile(@TempDir Path dir) throws IOException {
        Path lockFile = dir.resolve("session.lock");
        Files.write(lockFile, new byte[0]);

        try (FileChannel holder = FileChannel.open(lockFile, StandardOpenOption.WRITE)) {
            FileLock heldLock = holder.lock();
            try {
                SessionLock lock = new SessionLock(lockFile);
                assertTrue(lock.isLocked());
            } finally {
                heldLock.release();
            }
        }
    }

    @Test
    void isNotLockedWhenTheFileIsMissing(@TempDir Path dir) {
        Path missing = dir.resolve("does-not-exist.lock");
        SessionLock lock = new SessionLock(missing);
        assertFalse(lock.isLocked());
    }

    @Test
    void acquireKeepsEveryoneElseOut(@TempDir Path world) throws IOException {
        Path lockFile = world.resolve("session.lock");

        try (SessionLock.Handle handle = SessionLock.acquire(world)) {
            assertTrue(new SessionLock(lockFile).isLocked());
        }
        assertFalse(new SessionLock(lockFile).isLocked());
    }

    @Test
    void acquireCanBeNested(@TempDir Path world) throws IOException {
        Path lockFile = world.resolve("session.lock");
        SessionLock.Handle outer = SessionLock.acquire(world);
        SessionLock.Handle inner = SessionLock.acquire(world);

        inner.close();
        inner.close(); // closing twice must not steal the outer one's lock
        assertTrue(new SessionLock(lockFile).isLocked());

        outer.close();
        assertFalse(new SessionLock(lockFile).isLocked());
    }

    @Test
    void acquireFailsWhileTheGameHasTheWorld(@TempDir Path world) throws IOException {
        Path lockFile = world.resolve("session.lock");
        Files.write(lockFile, new byte[0]);

        try (FileChannel game = FileChannel.open(lockFile, StandardOpenOption.WRITE); FileLock held = game.lock()) {
            WorldLockedException e = assertThrows(WorldLockedException.class, () -> SessionLock.acquire(world));
            assertEquals(lockFile.toAbsolutePath().normalize(), e.getLockFile());
        }
        SessionLock.acquire(world).close();
    }

    @Test
    void isLockedTakesTheWorldFolderToo(@TempDir Path world) throws IOException {
        SessionLock lock = new SessionLock(world);
        assertFalse(lock.isLocked());

        try (SessionLock.Handle handle = SessionLock.acquire(world)) {
            assertTrue(lock.isLocked());
        }
        assertFalse(lock.isLocked());
    }

    @Test
    void isLockedSeesAnotherProcess(@TempDir Path world) throws Exception {
        SessionLock lock = new SessionLock(world);
        Process holder = otherProcess("hold", world);
        try {
            assertEquals("holding", holder.inputReader().readLine());

            assertTrue(lock.isLocked());
            assertTrue(new SessionLock(world.resolve("session.lock")).isLocked());
            assertThrows(WorldLockedException.class, () -> SessionLock.acquire(world));
        } finally {
            holder.destroyForcibly().waitFor();
        }
        assertFalse(lock.isLocked());
    }

    @Test
    void isLockedDoesNotGiveOurLockAway(@TempDir Path dir) throws Exception {
        Path world = Files.createDirectory(dir.resolve("world"));

        try (SessionLock.Handle handle = SessionLock.acquire(world)) {
            assertTrue(new SessionLock(world).isLocked());
            assertEquals("true", checkInOtherProcess(world));
        }
        assertEquals("false", checkInOtherProcess(world));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS) // symlinks need extra permissions there... why microsoft??
    void symlinkedWorldIsTheSameWorld(@TempDir Path dir) throws Exception {
        Path world = Files.createDirectory(dir.resolve("world"));
        Path link = Files.createSymbolicLink(dir.resolve("link"), world);

        try (SessionLock.Handle handle = SessionLock.acquire(world)) {
            assertTrue(new SessionLock(link).isLocked());
            SessionLock.acquire(link).close();
            assertEquals("true", checkInOtherProcess(world));
        }
    }

    private static String checkInOtherProcess(Path world) throws Exception {
        Process process = otherProcess("check", world);
        String result = process.inputReader().readLine();
        process.waitFor();
        return result;
    }

    private static Process otherProcess(String action, Path world) throws IOException {
        return new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"),
                OtherProcess.class.getName(), action, world.toString()
        ).redirectError(ProcessBuilder.Redirect.INHERIT).start();
    }

    /** A second JVM, file locks behave differently inside a single one */
    static class OtherProcess {
        public static void main(String[] args) throws Exception {
            Path world = Path.of(args[1]);
            if (args[0].equals("check")) {
                System.out.println(new SessionLock(world).isLocked());
                return;
            }
            SessionLock.acquire(world);
            System.out.println("holding");
            System.in.read(); // until the test kills us, or dies itself
        }
    }
}
