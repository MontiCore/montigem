/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Changes of hand-written files, imports, outputs and the state, and extensions of the tool. */
public class PartialGuiFilesTest extends AbstractPartialGuiTest {

  @Test
  public void handWrittenFiles() throws IOException {
    write("java/ui/Box.java", "");
    assertEquals(Set.of("Box", "Home"), runAndCompareWithFullRun());
    write("java/ui/Box.java", "changed");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    write("java/ui/Unknown.java", "");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    write("gui/app/Home.scss", "");
    assertEquals(Set.of("Home"), runAndCompareWithFullRun());
    write("gui/app/Home.ts", "");
    assertEquals(Set.of("Home", "routes"), runAndCompareWithFullRun());
    write("gui/AppGemConfig.ts", "");
    assertEquals(Set.of("routes"), runAndCompareWithFullRun());
    delete("java/ui/Box.java", "gui/app/Home.scss", "gui/app/Home.ts", "gui/AppGemConfig.ts");
    assertEquals(Set.of("Box", "Home", "routes"), runAndCompareWithFullRun());
  }

  /** Windows also finds BOX.java for ui/Box.java, but the generators do not accept it. */
  @Test
  public void handWrittenFileWithAWrongCase() throws IOException {
    write("java/ui/BOX.java", "");
    runAndCompareWithFullRun();
    moveIfExists("java/ui/BOX.java", "renamed");
    moveIfExists("renamed", "java/ui/Box.java");
    assertEquals(Set.of("Box", "Home"), runAndCompareWithFullRun());
  }

  @Test
  public void linkedHandWrittenCode() throws IOException {
    Path target = Files.createDirectories(dir.resolve("elsewhere"));
    try {
      Files.createSymbolicLink(dir.resolve("java/ui"), target);
    } catch (IOException e) {
      Assumptions.abort("Windows needs the right to create links");
    }
    write("elsewhere/Box.java", "");
    assertEquals(Set.of("Box", "Home"), runAndCompareWithFullRun());
  }

  @Test
  public void importedFiles() throws IOException {
    write("imports/ui/LeafComponent.ts", "");
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
    write("imports/ui/LeafComponent.ts", "// changed");
    write("imports/ui/None.ts", "");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    delete("imports/ui/LeafComponent.ts");
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
  }

  @Test
  public void everythingAfterChangedOutputs() throws IOException {
    Path file = listOutputs().get(0);
    Files.writeString(file, "edited");
    assertEquals(ALL, runAndCompareWithFullRun());
    Files.delete(file);
    assertEquals(ALL, runAndCompareWithFullRun());
    write("out/Stale.java", "");
    assertEquals(ALL, runAndCompareWithFullRun());
    assertFalse(Files.exists(dir.resolve("out/Stale.java")));
  }

  @Test
  public void everythingWithAnUnusableState() throws IOException {
    write("state", "damaged");
    assertEquals(ALL, runAndCompareWithFullRun());
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  @Test
  public void everythingWithAddedSteps() throws IOException {
    extension = pipeline -> pipeline.configurationPipeline.register(data -> true);
    edit("gui/ui/Leaf.gui", "{ }", "{ /* c */ }");
    assertEquals(ALL, runAndCompareWithFullRun());
  }
}
