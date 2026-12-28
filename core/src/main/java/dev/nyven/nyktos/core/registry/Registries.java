package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.functional.consumer.Consumer;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Error;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Creates all registries and removes everything a mod has added to any of them.
 *
 * <p>There is one object of this class per running library. Code that offers an extension point creates its registry
 * here, keeps the {@link Registry.Managed} for itself, and hands out less:
 *
 * <pre>{@code
 * Registry.Managed<String, Reward> rewards = registries.create(owner, "rewards");
 *
 * Registry.Use<String, Reward> forShop = rewards.registration(shop); // for one mod
 * Registry<String, Reward> forAll = rewards.view();                  // only reading
 * }</pre>
 */
public final class Registries {

    private final Consumer<? super Error> failureHandler;

    /** Held by every write to any of the registries, and while their listeners run. */
    private final ReentrantLock lock = new ReentrantLock();

    /** Every registry that is not closed. Guarded by the lock. */
    private final MutableList<ConcurrentRegistry<?, ?>> registries = Lists.of();

    /**
     * Creates the place for all registries of a running library.
     *
     * @param failureHandler gets an error with the code {@link RegistryErrorCode#LISTENER_FAILED} when a listener of a
     *                       registry throws; it names the registry, and its owner is the owner of the listener. The
     *                       handler runs on the thread that writes, like the listener, and must not write to that
     *                       registry either; it gets the same {@link IllegalStateException}. What it throws is
     *                       ignored, except a {@link VirtualMachineError} that is no {@link StackOverflowError}
     */
    public Registries(Consumer<? super Error> failureHandler) {
        this.failureHandler = Checks.checkParameterNotNull(failureHandler, "failureHandler");
    }

    /**
     * Creates an empty registry. It belongs to a mod: when that mod is removed, the registry is emptied and closed.
     * Listeners of other mods are told about each entry that goes then.
     *
     * @param owner the mod that offers the extension point
     * @param name  the name for messages; two registries may have the same
     * @param <K>   the type of the keys, with a working {@code equals}, {@code hashCode} and {@code toString}
     * @param <V>   the type of the values; the registry never calls a method of a value
     * @return the registry with all rights
     * @throws IllegalArgumentException if {@code name} is empty
     */
    public <K, V> Registry.Managed<K, V> create(OwnerId owner, String name) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(name, "name");
        ConcurrentRegistry<K, V> registry = new ConcurrentRegistry<>(owner, name, failureHandler, lock);
        lock.lock();
        try {
            registries.add(registry);
        } finally {
            lock.unlock();
        }
        return registry;
    }

    /**
     * Removes everything of a mod from all registries: first its listeners, then its entries, in each registry the
     * newest first, then the registries it has created. Afterwards no registry refers to an object the mod has added.
     *
     * <p>Every {@link Registry.Use} of the mod is closed first, so a thread of the old mod that still runs cannot add
     * anything with it. After a reload, the mod gets a new one for the same id. Such a thread can still call
     * {@link #create(OwnerId, String)} or {@link Registry.Managed#registration(OwnerId)}, so whoever unloads mods must
     * not let it reach them. Does nothing for an unknown mod.
     *
     * <p>A fatal error of a listener, see {@link Registry.Use#observe(Consumer)}, stops the removal halfway. Calling
     * this again finishes it.
     *
     * @param owner the mod
     * @throws IllegalStateException if it is called by a listener of one of these registries
     */
    public void removeAll(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        // Only listeners and the failure handler run while the lock is held, so whoever has it already is one of them.
        if (lock.isHeldByCurrentThread()) {
            throw new IllegalStateException("A listener of a registry must not remove a mod");
        }
        lock.lock();
        try {
            // Copies, because a listener may create a registry meanwhile.
            registries.immutable().forEach(registry -> registry.detach(owner));
            registries.immutable().forEach(registry -> registry.removeAll(owner));
            for (ConcurrentRegistry<?, ?> own : registries.filter(registry -> registry.creator().equals(owner))) {
                own.close();
                registries.remove(own);
            }
        } finally {
            lock.unlock();
        }
    }
}
