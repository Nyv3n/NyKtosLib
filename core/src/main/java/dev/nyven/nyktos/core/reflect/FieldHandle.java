package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;

/**
 * Reads and writes one field of any object of a class, also a private one. Created by
 * {@link Members#field(String, Class)}.
 *
 * <pre>{@code
 * nextId.get(registry);        // Result<Integer>
 * nextId.set(registry, 100);
 * }</pre>
 *
 * <p>Threads see each other's writes as if they used the field directly: at once if it is {@code volatile}, otherwise
 * only if something else synchronizes them.
 *
 * <p>An object that does not have the field, passed with an unchecked cast, causes a {@link ClassCastException}. So
 * does a value of a wrong type, except for a number that Java converts itself, such as a {@link Short} for an
 * {@code int}.
 *
 * @param <O> the class that has the field
 * @param <V> the type of the field; for a primitive type its wrapper class
 */
public final class FieldHandle<O, V> extends AbstractHandle {

    private final FieldTarget target;

    /**
     * Creates the handle of a field that is not static.
     *
     * @param target the field
     */
    FieldHandle(FieldTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Reads the field, if {@code null} would be a problem.
     *
     * @param object the object that has the field
     * @return the value, or a failure with {@link ReflectErrorCode#NULL_VALUE} that names the field
     */
    @SuppressWarnings("unchecked") // the type was checked when the field was searched
    public Result<V> get(O object) {
        Checks.checkParameterNotNull(object, "object");
        return (Result<V>) target.required(object);
    }

    /**
     * Reads the field, if {@code null} is a normal value. This cannot fail.
     *
     * @param object the object that has the field
     * @return the value, or empty if the field is {@code null}
     */
    @SuppressWarnings("unchecked") // the type was checked when the field was searched
    public Uncertain<V> getUncertain(O object) {
        Checks.checkParameterNotNull(object, "object");
        return (Uncertain<V>) target.read(object);
    }

    /**
     * Writes a value into the field.
     *
     * <p>A {@code final} field that can be written has a trap. If its value is a constant in the source, as in
     * {@code final int limit = 5}, the compiler has copied the 5 to every place that uses it. Those places do not see
     * the new value.
     *
     * @param object the object that has the field
     * @param value  the new value; {@code null} is rejected with an exception, {@link #clear(Object)} writes it
     * @return success, or a failure with {@link ReflectErrorCode#READ_ONLY} if the field cannot be written
     */
    public Result<Unit> set(O object, V value) {
        Checks.checkParameterNotNull(object, "object");
        Checks.checkParameterNotNull(value, "value");
        return target.write(object, value);
    }

    /**
     * Writes {@code null} into the field.
     *
     * @param object the object that has the field
     * @return success, or a failure with {@link ReflectErrorCode#NULL_VALUE} if the type is primitive, otherwise with
     *         {@link ReflectErrorCode#READ_ONLY} if the field cannot be written
     */
    public Result<Unit> clear(O object) {
        Checks.checkParameterNotNull(object, "object");
        return target.write(object, null);
    }

    /**
     * Checks whether the field can be written, for example to notice it when the mod starts.
     *
     * <p>A field that is not {@code final} always can. One that is {@code final} can too, except in a record, a hidden
     * class such as a lambda (on Java 11 it can), or where a newer Java version forbids it.
     *
     * @return whether {@link #set(Object, Object)} can succeed
     */
    public boolean isWritable() {
        return target.setter().present();
    }
}
