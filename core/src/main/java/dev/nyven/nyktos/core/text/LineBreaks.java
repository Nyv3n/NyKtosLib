package dev.nyven.nyktos.core.text;

import dev.nyven.nyktos.core.Checks;
import org.jetbrains.annotations.ApiStatus;

/** Keeps a text on one line, for example an error in a log. */
@ApiStatus.Internal
public final class LineBreaks {

    private LineBreaks() {
    }

    /**
     * Writes every line break of a text as the two characters {@code \n}, so that the text stays on one line. A line
     * break is a line feed, a carriage return, or both of them in the order {@code \r\n}.
     *
     * @param text the text
     * @return the text without line breaks
     */
    public static String escape(String text) {
        Checks.checkParameterNotNull(text, "text");
        return text.replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
    }
}
