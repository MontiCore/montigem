/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SetupModuleWorkspaceTaskTest {

  @TempDir
  Path projectDir;

  @Test
  void expandsLibraryTemplateAndOverrideUsingLocalAndInheritedGradleProperties() throws IOException {
    Project root = ProjectBuilder.builder().withProjectDir(projectDir.toFile()).build();
    root.getExtensions().getExtraProperties().set("mg_version", "7.10.1-SNAPSHOT");
    root.getExtensions().getExtraProperties().set("module_description", "workspace description");
    Path frontend = Files.createDirectory(projectDir.resolve("frontend"));
    Project workspace = ProjectBuilder.builder().withParent(root).withName("frontend")
        .withProjectDir(frontend.toFile()).build();
    Path library = Files.createDirectory(frontend.resolve("library"));
    Project project = ProjectBuilder.builder().withParent(workspace).withName("library")
        .withProjectDir(library.toFile()).build();
    project.getExtensions().getExtraProperties().set("module_description", "A \"quoted\" path\\file");
    Path template = Files.writeString(library.resolve("package.json"), """
        {
          "description": "${module_description}",
          "peerDependencies": {
            "@umlp/editor": "g-${mg_version}",
            "@umlp/cad": "g-7.10.0"
          }
        }
        """);
    Path override = Files.writeString(library.resolve("package.override.json"), """
        {
          "peerDependencies": {
            "@montigem/dashboard": "g-${mg_version}",
            "@umlp/cad": null
          }
        }
        """);
    SetupModuleWorkspaceTask task = createTask(project, template);
    task.getPackageOverride().fileValue(override.toFile());
    task.createLinks();

    JsonObject manifest = JsonParser.parseString(
        Files.readString(task.getPackageJson().get().getAsFile().toPath())).getAsJsonObject();
    assertEquals("A \"quoted\" path\\file", manifest.get("description").getAsString());
    JsonObject dependencies = manifest.getAsJsonObject("peerDependencies");
    assertEquals("g-7.10.1-SNAPSHOT", dependencies.get("@umlp/editor").getAsString());
    assertEquals("g-7.10.1-SNAPSHOT", dependencies.get("@montigem/dashboard").getAsString());
    assertFalse(dependencies.has("@umlp/cad"));
    assertTrue(Files.readString(template).contains("${mg_version}"));
  }

  @Test
  void reportsUnknownPropertyWithSourceFile() throws IOException {
    Project project = ProjectBuilder.builder().withProjectDir(projectDir.toFile()).build();
    Path template = Files.writeString(projectDir.resolve("package.json"), """
        {"version": "${missing_version}"}
        """);
    SetupModuleWorkspaceTask task = createTask(project, template);

    GradleException failure = assertThrows(GradleException.class, task::createLinks);
    assertTrue(failure.getMessage().contains("Unknown Gradle property 'missing_version' in " + template));
  }

  private SetupModuleWorkspaceTask createTask(Project project, Path template) {
    SetupModuleWorkspaceTask task = project.getTasks().register(
        "setupModuleWorkspace", SetupModuleWorkspaceTask.class).get();
    task.getPackageTemplate().fileValue(template.toFile());
    task.getWorkspace().set(project.getLayout().getBuildDirectory().dir("npmWorkspace"));
    task.getRequiredLinkTarget().set(project.getLayout().getBuildDirectory().dir("dist"));
    return task;
  }
}
