package dev.nyven.nyktos.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The classes and members of one older Java release, read from the signature data every JDK carries for
 * {@code javac --release}. The older JDK itself is not needed.
 */
final class JdkApi {

    private final Map<String, ClassInfo> classes;

    private JdkApi(Map<String, ClassInfo> classes) {
        this.classes = classes;
    }

    /**
     * Loads the API of a Java release.
     *
     * @param jdkHome the folder of a JDK that is newer than the release
     * @param release the Java release, for example 11
     * @return the API of the release
     * @throws IOException if the JDK has no signature data for the release
     */
    static JdkApi load(Path jdkHome, int release) throws IOException {
        Path signatures = jdkHome.resolve("lib").resolve("ct.sym");
        if (!Files.isRegularFile(signatures)) {
            throw new IOException("No signature data in the JDK at " + jdkHome);
        }

        // An entry is named "<releases>/<module>/<class>.sig", with one letter or digit per release: 9, A, B, ...
        String releaseLetter = Integer.toString(release, 36).toUpperCase(Locale.ROOT);
        Map<String, ClassInfo> classes = new HashMap<>();
        try (ZipFile zip = new ZipFile(signatures.toFile())) {
            for (ZipEntry entry : Collections.list(zip.entries())) {
                String[] parts = entry.getName().split("/", 3);
                if (parts.length == 3 && parts[2].endsWith(".sig") && parts[0].contains(releaseLetter)) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        ClassInfo info = ClassInfo.read(in.readAllBytes());
                        classes.put(info.name(), info);
                    }
                }
            }
        }
        if (!classes.containsKey("java/lang/Object")) {
            throw new IOException("The JDK at " + jdkHome + " has no signature data for Java " + release);
        }
        return new JdkApi(classes);
    }

    /**
     * Finds a class of the release.
     *
     * @param name the internal name, for example {@code java/util/List}
     * @return the class, or empty if the release does not have it
     */
    Optional<ClassInfo> find(String name) {
        return Optional.ofNullable(classes.get(name));
    }

    /**
     * Tells whether a class belongs to the JDK, in any release.
     *
     * @param name the internal name of the class
     * @return whether it is a JDK class
     */
    static boolean isJdkClass(String name) {
        return name.startsWith("java/") || name.startsWith("javax/") || name.startsWith("jdk/");
    }
}
