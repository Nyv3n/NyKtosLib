package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;

/**
 * Reads and writes one static field, also a private one. Created by {@link Members#staticField(String, Class)}.
 *
 * <p>The first use initializes the class that declares the field, as in Java. Everything said about threads and wrong
 * types at {@link FieldHandle} is true here too.
 *
 * @param <V> the type of the field; for a primitive type its wrapper class
 */
public final class StaticFieldHandle<V> extends AbstractHandle {

    private final FieldTarget target;

    /**
     * Creates the handle of a static field.
     *
     * @param target the field
     */
    StaticFieldHandle(FieldTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Reads the field, if {@code null} would be a problem.
     *
     * @return the value, or a failure with {@link ReflectErrorCode#NULL_VALUE} that names the field
     */
    @SuppressWarnings("unchecked") // the type was checked when the field was searched
    public Result<V> get() {
        return (Result<V>) target.required(null);
    }

    /**
     * Reads the field, if {@code null} is a normal value. This cannot fail.
     *
     * @return the value, or empty if the field is {@code null}
     */
    @SuppressWarnings("unchecked") // the type was checked when the field was searched
    public Uncertain<V> getUncertain() {
        return (Uncertain<V>) target.read(null);
    }

    /**
     * Writes a value into the field.
     *
     * @param value the new value; {@code null} is rejected with an exception, {@link #clear()} writes it
     * @return success, or a failure with {@link ReflectErrorCode#READ_ONLY} if the field is {@code final}
     */
    public Result<Unit> set(V value) {
        Checks.checkParameterNotNull(value, "value");
        return target.write(null, value);
    }

    /**
     * Writes {@code null} into the field.
     *
     * @return success, or a failure with {@link ReflectErrorCode#NULL_VALUE} if the type is primitive, otherwise with
     *         {@link ReflectErrorCode#READ_ONLY} if the field is {@code final}
     */
    public Result<Unit> clear() {
        return target.write(null, null);
    }

    /**
     * Checks whether the field can be written, for example to notice it when the mod starts.
     *
     * @return {@code false} if the field is {@code final}; Java 11 would allow to write it, but newer versions do not
     */
    public boolean isWritable() {
        return target.setter().present();
    }
}
