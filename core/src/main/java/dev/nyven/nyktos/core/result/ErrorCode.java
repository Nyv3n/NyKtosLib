package dev.nyven.nyktos.core.result;

/**
 * Says which kind of problem an {@link Error} is, so that programs can react to it.
 *
 * <p>A mod declares its codes as an enum, which already has the method {@link #name()}:
 *
 * <pre>{@code
 * enum ShopError implements ErrorCode { UNKNOWN_ITEM, SOLD_OUT }
 * }</pre>
 *
 * <p>Codes are compared with {@code equals}. Codes of two enums are never equal, even if they have the same name.
 *
 * @see StandardErrorCode
 */
public interface ErrorCode {

    /**
     * Returns the name that is printed with the error.
     *
     * @return the name, for example {@code SOLD_OUT}
     */
    String name();
}
