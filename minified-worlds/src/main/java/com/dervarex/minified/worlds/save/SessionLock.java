package com.dervarex.minified.worlds.save;

import com.dervarex.minified.worlds.exceptions.WorldLockedException;

import java.io.Closeable;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import org.apiguardian.api.API;

/**
 * A world's session.lock, the file Minecraft locks while the world is open <br>
 * {@link #isLocked()} can be outdated a moment later, use {@link #acquire(Path)} to acquire the lock (so mc doesn't mess with our stuff)
 */
@API(status = API.Status.STABLE)
public class SessionLock {
    // java only lets a JVM lock a file once, so all handles for a world share one
    private static final Map<Path, Held> HELD = new HashMap<>();

    private final Path file;

    /**
     * Doesn't take the lock, use {@link #acquire(Path)} for that
     * @param path the world folder, or the session.lock file in it
     */
    public SessionLock(Path path) {
        this.file = Files.isDirectory(path) ? path.resolve("session.lock") : path;
    }

    /**
     * Checks if the world is open right now, in Minecraft, in another program or through {@link #acquire(Path)} in this one.
     * @return whether the session.lock is taken, {@code false} if it's missing or can't be opened
     */
    public boolean isLocked() {
        synchronized (HELD) {
            try {
                if (HELD.containsKey(realPath(file))) return true;
                try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) {
                    return lock == null;
                }
            } catch (OverlappingFileLockException e) {
                return true;
            } catch (IOException e) {
                return false;
            }
        }
    }

    // the same world has to end up at the same key, even through a symlink. The file itself may not exist yet
    private static Path realPath(Path file) throws IOException {
        Path absolute = file.toAbsolutePath();
        return absolute.getParent().toRealPath().resolve(absolute.getFileName());
    }

    /**
     * Takes the world's session.lock like Minecraft does, so the game keeps its hands off the world until the handle is closed.
     * Every write in minified-worlds takes it anyway, take it yourself if you keep a world open for longer (an editor, say).
     * Taking it twice in the same program is fine, the lock is given back once every handle is closed. Disk I/O, creates session.lock if it's missing
     * @param worldDirectory the folder with level.dat in it
     * @return the handle, close it to give the lock back
     * @throws WorldLockedException if Minecraft (or something else) has the world open
     * @throws IOException if the lock file can't be opened
     */
    public static Handle acquire(Path worldDirectory) throws IOException {
        Path file = worldDirectory.toAbsolutePath().normalize().resolve("session.lock");
        synchronized (HELD) {
            Path key = realPath(file);
            Held held = HELD.get(key);
            if (held == null) {
                FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                FileLock lock;
                try {
                    lock = channel.tryLock();
                } catch (OverlappingFileLockException e) {
                    channel.close();
                    throw new WorldLockedException(file + " is already locked by this program", file, e);
                } catch (IOException e) {
                    channel.close();
                    throw e;
                }
                if (lock == null) {
                    channel.close();
                    throw new WorldLockedException("The world is open somewhere else, probably in Minecraft (" + file + " is locked)", file, null);
                }
                held = new Held(channel, lock);
                HELD.put(key, held);
            }
            held.handles++;
            return new Handle(key);
        }
    }

    /**
     * Holds the lock until you close it, see {@link #acquire(Path)}
     */
    public static final class Handle implements Closeable {
        private final Path key;
        private boolean closed;

        private Handle(Path key) {
            this.key = key;
        }

        /**
         * Gives the lock back, closing twice doesn't hurt
         * @throws IOException if releasing the lock fails
         */
        @Override
        public void close() throws IOException {
            synchronized (HELD) {
                if (closed) return;
                closed = true;
                Held held = HELD.get(key);
                if (--held.handles > 0) return;
                HELD.remove(key);
                try {
                    held.lock.release();
                } finally {
                    held.channel.close();
                }
            }
        }
    }

    private static final class Held {
        private final FileChannel channel;
        private final FileLock lock;
        private int handles;

        private Held(FileChannel channel, FileLock lock) {
            this.channel = channel;
            this.lock = lock;
        }
    }
}