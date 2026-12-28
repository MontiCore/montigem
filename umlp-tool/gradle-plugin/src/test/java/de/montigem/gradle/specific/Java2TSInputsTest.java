/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.file.FileTree;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Only files that JSweet reads are inputs, a changed application.properties must not start it again
 */
class Java2TSInputsTest {

  @TempDir
  Path sources;

  Project project;
  Task sourceGenerator;

  @BeforeEach
  void setUp() throws IOException {
    for (String file : Set.of("Person.java", "PersonHelper.ts", "application.properties")) {
      Files.writeString(sources.resolve(file), "");
    }
    project = ProjectBuilder.builder().build();
    sourceGenerator = project.getTasks().create("sourceGenerator");
  }

  @Test
  void umlpJava2tsReadsJavaAndTypeScript() {
    UMLPJava2TSTask task = project.getTasks().create("umlpJava2ts", UMLPJava2TSTask.class);
    task.getInput().from(project.files(sources).builtBy(sourceGenerator));

    assertEquals(Set.of("Person.java", "PersonHelper.ts"), names(task.getInputSources()));
    assertEquals(Set.of(sourceGenerator), task.getTaskDependencies().getDependencies(task));
  }

  @Test
  void guiJava2tsReadsOnlyJavaOfExcludedSources() {
    GUIJava2TSTask task = project.getTasks().create("guiJava2ts", GUIJava2TSTask.class);
    task.getExcludeTranspileFiles().from(project.files(sources).builtBy(sourceGenerator));

    assertEquals(Set.of("Person.java"), names(task.getExcludedJavaFiles()));
    assertEquals(Set.of(sourceGenerator), task.getTaskDependencies().getDependencies(task));
  }

  private Set<String> names(FileTree files) {
    return files.getFiles().stream().map(File::getName).collect(Collectors.toSet());
  }
}
