package org.cangnova.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.SetProperty;
import org.gradle.api.tasks.DisableCachingByDefault;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.TaskAction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@DisableCachingByDefault(because = "Validates CI test project metadata during each build.")
public abstract class VerifyCiTestGroups extends DefaultTask {
    @Input
    public abstract MapProperty<String, String> getProjectDomains();

    @Input
    public abstract ListProperty<String> getTestProjectPaths();

    @Input
    public abstract SetProperty<String> getKnownDomains();

    @TaskAction
    public void verifyAssignments() {
        Map<String, String> projectDomains = getProjectDomains().get();
        List<String> testProjects = getTestProjectPaths().get();
        Set<String> knownDomains = getKnownDomains().get();

        List<String> unassigned = testProjects.stream()
                .filter(projectPath -> !projectDomains.containsKey(projectPath))
                .sorted()
                .collect(Collectors.toList());
        List<String> invalid = new ArrayList<>();
        projectDomains.forEach((projectPath, domain) -> {
            if (!knownDomains.contains(domain)) {
                invalid.add(projectPath + "=" + domain);
            }
        });
        invalid.sort(String::compareTo);

        if (!unassigned.isEmpty() || !invalid.isEmpty()) {
            throw new GradleException(
                    "Invalid CI test domain assignments. Unassigned test projects: " + unassigned
                            + "; unknown domains: " + invalid
            );
        }
    }
}
