package org.cangnova.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.DisableCachingByDefault;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

@DisableCachingByDefault(because = "Validates XML reports produced by prerequisite test tasks.")
public abstract class RequireTestResultsTask extends DefaultTask {
    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract ConfigurableFileCollection getTestResultDirectories();

    @Input
    public abstract Property<String> getSuiteDescription();

    @TaskAction
    public void verifyTestResults() {
        long testCaseCount = 0;
        for (File directory : getTestResultDirectories()) {
            if (!directory.exists()) {
                continue;
            }
            try (Stream<Path> files = Files.walk(directory.toPath())) {
                testCaseCount += files
                        .filter(path -> Files.isRegularFile(path))
                        .filter(path -> path.getFileName().toString().endsWith(".xml"))
                        .mapToLong(RequireTestResultsTask::countTestCases)
                        .sum();
            } catch (IOException exception) {
                throw new GradleException("Cannot read test reports under " + directory, exception);
            }
        }

        if (testCaseCount == 0) {
            throw new GradleException(getSuiteDescription().get() + " discovered no test cases.");
        }
    }

    private static long countTestCases(Path report) {
        try {
            String xml = Files.readString(report);
            return xml.split("<testcase(?:\\s|>)", -1).length - 1;
        } catch (IOException exception) {
            throw new GradleException("Cannot read test report " + report, exception);
        }
    }
}
