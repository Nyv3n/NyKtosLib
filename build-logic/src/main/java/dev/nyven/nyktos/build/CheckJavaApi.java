package dev.nyven.nyktos.build;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Classpath;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;

/**
 * Stops the build when compiled classes use a JDK class, method or field that an older Java release does not
 * have. All problems are listed together, each with class, method and line.
 */
@CacheableTask
public abstract class CheckJavaApi extends DefaultTask {

    /**
     * The folders with the compiled classes to check.
     *
     * @return the class folders
     */
    @Classpath
    public abstract ConfigurableFileCollection getClasses();

    /**
     * The Java release the classes must run on, for example 11.
     *
     * @return the release
     */
    @Input
    public abstract Property<Integer> getRelease();

    /**
     * The JDK whose signature data describes the older release. Not an input of the task: that data does not
     * change with the JDK that carries it.
     *
     * @return the folder of the JDK
     */
    @Internal
    public abstract DirectoryProperty getJdk();

    /**
     * The file the result is written to.
     *
     * @return the report file
     */
    @OutputFile
    public abstract RegularFileProperty getReport();

    /**
     * Runs the check.
     *
     * @throws IOException     if a class file or the signature data cannot be read
     * @throws GradleException if the classes use a newer API
     */
    @TaskAction
    public void check() throws IOException {
        List<byte[]> classFiles = new ArrayList<>();
        for (File file : getClasses().getAsFileTree().matching(it -> it.include("**/*.class"))) {
            classFiles.add(Files.readAllBytes(file.toPath()));
        }

        int release = getRelease().get();
        JdkApi jdk = JdkApi.load(getJdk().get().getAsFile().toPath(), release);
        List<String> problems = NewerApiFinder.find(classFiles, jdk);

        Path report = getReport().get().getAsFile().toPath();
        Files.write(report, problems);
        if (!problems.isEmpty()) {
            throw new GradleException("Java " + release + " does not have:\n  " + String.join("\n  ", problems));
        }
    }
}
