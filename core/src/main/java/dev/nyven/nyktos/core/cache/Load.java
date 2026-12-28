package dev.nyven.nyktos.core.cache;

import dev.nyven.nyktos.core.result.Uncertain;
import java.util.concurrent.CompletableFuture;
import org.jetbrains.annotations.Nullable;

/**
 * A value that one thread is loading while others may wait for it. This is what the cache stores for a key until the
 * value is there.
 *
 * <p>It is completed with {@code null} if the load failed. The cache then drops it, and every waiting thread tries on
 * its own.
 *
 * @param <V> the type of the value
 */
final class Load<V> extends CompletableFuture<V> {

    /** Not volatile: only the answer for the loading thread itself matters, and that one has written it. */
    private @Nullable Thread loader;

    /** Creates a load that the current thread is going to do. */
    Load() {
        loader = Thread.currentThread();
    }

    /**
     * Waits until the load is finished. An interrupt does not end the wait.
     *
     * @return the value; empty if the load failed
     * @throws IllegalStateException if the current thread itself does this load, because it would wait forever
     */
    Uncertain<V> await() {
        if (loader == Thread.currentThread()) {
            throw new IllegalStateException("A loader asks for the key that it is loading");
        }
        // Does not end with an interrupt, but sets the flag again.
        return Uncertain.of(join());
    }

    /**
     * Ends the load and lets those who wait for it go on.
     *
     * @param value the value, or {@code null} if the load failed
     * @return whether it was not finished before
     */
    @Override
    public boolean complete(@Nullable V value) {
        // The finished load stays in the cache and must not keep the thread in memory.
        loader = null;
        return super.complete(value);
    }
}
