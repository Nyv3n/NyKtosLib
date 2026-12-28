package dev.nyven.nyktos.core.logging;

/**
 * Writes {@link Level#WARN} and {@link Level#ERROR} records to {@link System#err}, as {@link LogRecord#toString()} and
 * then the stack trace. Used if there is no platform listener or if it fails.
 */
final class StandardErrorListener implements LogListener {

    private boolean announce;

    /**
     * Creates the listener.
     *
     * @param announce whether to write once, before the first record it writes, that there is no platform
     */
    StandardErrorListener(boolean announce) {
        this.announce = announce;
    }

    @Override
    public void accept(LogRecord record) {
        if (!record.level().isAtLeast(Level.WARN)) {
            return;
        }
        String text = record + record.cause().map(cause -> "\n" + cause.stackTrace().stripTrailing()).orElse("");
        synchronized (this) {
            if (announce) {
                announce = false;
                System.err.println("There is no platform log. Only warnings and errors are written, and only here.");
            }
            System.err.println(text);
        }
    }
}
