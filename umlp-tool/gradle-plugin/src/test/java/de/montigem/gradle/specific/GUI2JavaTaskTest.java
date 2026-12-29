/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import de.montigem.gradle.MockInputChanges;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GUI2JavaTaskTest {

  @TempDir
  Path dir;

  private GUI2JavaTask task;
  private File model;
  private File otherModel;
  private File handWritten;
  private File style;
  private File modelStyle;
  private File imported;

  @BeforeEach
  void createTask() throws IOException {
    model = write("gui/app/Home.gui");
    otherModel = write("generated/app/Item.gui"); // only an input, not in the model path
    handWritten = write("java/app/Home.java");
    style = write("gui/app/Home.scss");
    modelStyle = write("gui/app/Item.scss"); // only in the model path
    imported = write("imports/app/Item.java");
    Project project = ProjectBuilder.builder().withProjectDir(dir.toFile()).build();
    task = project.getTasks().register("gui2java", GUI2JavaTask.class).get();
    task.getInput().from(dir.resolve("gui"), otherModel);
    task.getModelDir().from(dir.resolve("gui"));
    task.getHandWrittenCodeDir().from(handWritten, style);
    task.getImportsDir().from(dir.resolve("imports"));
    task.getSymbolPath().from(write("symbols/Dom.umlpsym"));
    task.getIncrementalSymbolPath().from(write("more/Dom.umlpsym"));
    task.getTSlib().set("lib");
    task.getOutputDir().set(dir.resolve("out").toFile());
  }

  @Test
  void changesThatRunTheTool() {
    task.getPartial().set(true);
    assertEquals(Set.of(model), task.getModelFiles().getFiles());
    assertTrue(task.shouldRunAgain(new MockInputChanges().modified(model)));
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(handWritten)));
    assertFalse(task.shouldRunAgain(new MockInputChanges().modified(handWritten)));
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(style)));
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(imported)));
    assertTrue(task.shouldRunAgain(
        new MockInputChanges().modified(dir.resolve("symbols/Dom.umlpsym").toFile())));
    assertTrue(task.shouldRunAgain(
        new MockInputChanges().modified(dir.resolve("more/Dom.umlpsym").toFile())));
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(otherModel)));
    assertTrue(task.shouldRunAgain(new MockInputChanges().removed(modelStyle)));
    assertFalse(task.shouldRunAgain(new MockInputChanges().modified(modelStyle)));
    assertFalse(task.shouldRunAgain(new MockInputChanges().modified(style)));
    assertFalse(task.shouldRunAgain(new MockInputChanges().modified(imported)));
  }

  @Test
  void onlySomeHandWrittenFilesNeedAFullRun() throws IOException {
    task.getReportDir().set(dir.resolve("reports").toFile());
    for (String model : List.of("home__gui", "item__gui")) {
      File report = write("reports/" + model + "/IncGenGradleCheck.txt");
      Files.writeString(report.toPath(), "gen:java/app/Home.java\n");
    }
    File unrelated = write("java/app/Unrelated.java");
    task.getHandWrittenCodeDir().from(unrelated);
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(handWritten)));
    assertFalse(task.shouldRunAgain(new MockInputChanges().added(unrelated)));
    task.getPartial().set(true);
    assertTrue(task.shouldRunAgain(new MockInputChanges().added(unrelated)));
  }

  @Test
  void aHandWrittenStyleReplacesAGeneratedOne() throws IOException {
    task.getPartial().set(true);
    task.getModelDir().from(dir.resolve("dtgui"));
    List<String> before = task.getFilePathsInOtherFolders().get();
    File generated = write("dtgui/app/Cockpit.scss");
    assertEquals(List.of("dtgui/app/Cockpit.scss"), task.getFilePathsInOtherFolders().get());
    Files.delete(generated.toPath());
    write("gui/app/Cockpit.scss");
    assertEquals(before, task.getFilePathsInOtherFolders().get());
  }

  @Test
  void aFullRunOnlyHasThePathsOfWebAndImportedFiles() throws IOException {
    File other = write("gui/app/notes.md");
    assertEquals(Set.of(model, other), task.getModelFiles().getFiles());
    assertEquals(Set.of(), task.getWebFiles().getFiles());
    assertEquals(Set.of(), task.getImportedFiles().getFiles());
    assertEquals(List.of("gui/app/Home.scss", "gui/app/Item.scss", "imports/app/Item.java"),
        task.getFilePathsInOtherFolders().get().stream().sorted().toList());
    task.getPartial().set(true);
    assertEquals(Set.of(model), task.getModelFiles().getFiles());
    assertEquals(Set.of(style, modelStyle), task.getWebFiles().getFiles());
    assertEquals(Set.of(imported), task.getImportedFiles().getFiles());
    assertEquals(List.of(), task.getFilePathsInOtherFolders().get());
  }

  @Test
  void onlyAPartialRunKeepsTheOutputs() throws IOException {
    File output = write("out/Home.java");
    File symbols = write("sym/Home.guisym");
    task.getSymbolOutDir().set(dir.resolve("sym").toFile());
    task.getPartial().set(true);
    task.cleanOutputs();
    assertTrue(output.exists());
    assertTrue(symbols.exists());
    assertTrue(task.createArgList(Path::toString).contains(task.getStateFile().toString()));
    task.getPartial().set(false);
    task.cleanOutputs();
    assertFalse(output.exists());
    assertFalse(symbols.exists());
    assertFalse(task.createArgList(Path::toString).contains(task.getStateFile().toString()));
  }

  private File write(String file) throws IOException {
    Files.createDirectories(dir.resolve(file).getParent());
    return Files.writeString(dir.resolve(file), "").toFile();
  }
}
