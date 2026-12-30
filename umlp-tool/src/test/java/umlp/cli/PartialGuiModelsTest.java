/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.se_rwth.commons.logging.MCFatalError;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Changes of the GUI models. */
public class PartialGuiModelsTest extends AbstractPartialGuiTest {

  @Test
  public void recordOfAModel() throws IOException {
    GuiModelRecord box = GuiRunStateFile.load(dir.resolve("state")).models
        .get(dir.resolve("gui/ui/Box.gui"));
    assertEquals("ui.Box", box.name);
    assertFalse(box.isPage);
    assertTrue(box.usedSymbolNames.contains("ui.leaf"));
    assertFalse(box.usedSymbolNames.contains("app.home"));
    assertTrue(box.realPathsOfSearchedFiles.containsKey("ui/Box.java"));
    assertTrue(box.outputFiles.contains(dir.resolve("sym/ui/Box.guisym")));
  }

  @Test
  public void bodyOnlyGeneratesTheModel() throws IOException {
    edit("gui/ui/Leaf.gui", "{ }", "{ /* c */ }");
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
  }

  @Test
  public void changedParameters() throws IOException {
    edit("gui/ui/Leaf.gui", "text)", "text, int n = 1)");
    assertEquals(Set.of("Leaf", "Box", "Other"), runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "n = 1", "n = 2");
    // the symbols of a component do not contain default values
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "int n = 2", "String n = \"\"");
    assertEquals(Set.of("Leaf", "Box", "Other"), runAndCompareWithFullRun());
    edit("gui/app/Home.gui", "Home()", "Home(int id = 3)");
    assertEquals(Set.of("Home", "routes"), runAndCompareWithFullRun());
  }

  @Test
  public void usedOnlyInANestedArgument() throws IOException {
    write("gui/ui/Twig.gui", "package ui;\ncomponent Twig(List<GUIViewElement> items) { }\n");
    edit("gui/app/Home.gui", "ui.Box;", "ui.Leaf;\nimport ui.Twig;");
    edit("gui/app/Home.gui", "@Box(title = \"x\")",
        "@Twig(items = [@Twig(items = [@Leaf(text = \"x\")])])");
    assertEquals(Set.of("Twig", "Home", "routes"), runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "text)", "text, int n = 1)");
    assertEquals(Set.of("Leaf", "Box", "Other", "Home"), runAndCompareWithFullRun());
  }

  @Test
  public void pageAndComponent() throws IOException {
    edit("gui/app/Other.gui", "page Other", "component Other");
    assertEquals(Set.of("Other", "routes"), runAndCompareWithFullRun());
    edit("gui/app/Other.gui", "component Other", "page Other");
    assertEquals(Set.of("Other", "routes"), runAndCompareWithFullRun());
  }

  @Test
  public void deleteAndAdd() throws IOException {
    String other = Files.readString(dir.resolve("gui/app/Other.gui"));
    delete("gui/app/Other.gui");
    assertEquals(Set.of("routes"), runAndCompareWithFullRun());
    assertFalse(readOutputs().keySet().stream().anyMatch(f -> f.contains("Other")));
    write("gui/app/Other.gui", other);
    assertEquals(Set.of("Other", "routes"), runAndCompareWithFullRun());
  }

  @Test
  public void renameAndMove() throws IOException {
    moveIfExists("gui/ui/Leaf.gui", "gui/ui/Twig.gui");
    edit("gui/ui/Twig.gui", "Leaf", "Twig");
    edit("gui/ui/Box.gui", "Leaf", "Twig");
    edit("gui/app/Other.gui", "Leaf", "Twig");
    assertEquals(Set.of("Twig", "Box", "Other", "routes"), runAndCompareWithFullRun());
    moveIfExists("gui/ui/Twig.gui", "gui/app/Twig.gui");
    edit("gui/app/Twig.gui", "package ui", "package app");
    edit("gui/ui/Box.gui", "ui.Twig", "app.Twig");
    edit("gui/app/Other.gui", "ui.Twig", "app.Twig");
    assertEquals(Set.of("Twig", "Box", "Other", "routes"), runAndCompareWithFullRun());
  }

  /** Windows keeps the old name of a file or folder that is written again. */
  @Test
  public void renameOfCaseOnly() throws IOException {
    renameCase("gui/app/Home.gui", "gui/app/HOme.gui");
    edit("gui/app/HOme.gui", "Home", "HOme");
    // runAndCompareWithFullRun does not know HOme, and counts its files as routes
    assertEquals(Set.of("routes"), runAndCompareWithFullRun());
    assertEquals(Set.of(), runAndCompareWithFullRun());
    renameCase("gui/ui", "gui/uI");
    for (String file : List.of("uI/Leaf", "uI/Box", "app/HOme", "app/Other")) {
      String text = Files.readString(dir.resolve("gui/" + file + ".gui"));
      write("gui/" + file + ".gui",
          text.replace("package ui", "package uI").replace("import ui", "import uI"));
    }
    assertEquals(Set.of("Leaf", "Box", "Other", "routes"), runAndCompareWithFullRun());
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  protected void renameCase(String from, String to) throws IOException {
    moveIfExists(from, "renamed"); // a direct move does nothing if only the case differs
    moveIfExists("renamed", to);
  }

  @Test
  public void sameNameInTwoPackages() throws IOException {
    write("gui/tools/Leaf.gui", "package tools;\ncomponent Leaf(int n) { }\n");
    assertEquals(Set.of("Leaf", "routes"), runAndCompareWithFullRun());
    edit("gui/app/Other.gui", "ui.Leaf", "tools.Leaf");
    edit("gui/app/Other.gui", "text = \"y\"", "n = 1");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
    delete("gui/tools/Leaf.gui");
    edit("gui/app/Other.gui", "tools.Leaf", "ui.Leaf");
    edit("gui/app/Other.gui", "n = 1", "text = \"y\"");
    // tools.Leaf and ui.Leaf write the same report, so ui.Leaf must write it again
    assertEquals(Set.of("Leaf", "Other", "routes"), runAndCompareWithFullRun());
  }

  /** The path of app/ui/Leaf.gui also ends with ui/Leaf.gui. */
  @Test
  public void aPackageAtTheEndOfAnother() throws IOException {
    write("gui/app/ui/Leaf.gui", "package app.ui;\ncomponent Leaf(int n) { }\n");
    assertEquals(Set.of("Leaf", "routes"), runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "{ }", "{ /* c */ }");
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
  }

  @Test
  public void aNameThatWasNotFoundBefore() throws IOException {
    edit("gui/app/Other.gui", "ui.Leaf;", "ui.Leaf;\nimport ui.Twig;");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
    write("gui/ui/Twig.gui", "package ui;\ncomponent Twig() { }\n");
    assertEquals(Set.of("Twig", "Other", "routes"), runAndCompareWithFullRun());
    delete("gui/ui/Twig.gui");
    assertEquals(Set.of("Other", "routes"), runAndCompareWithFullRun());
  }

  @Test
  public void importWithAWrongCase() throws IOException {
    edit("gui/app/Home.gui", "ui.Box;", "ui.Box;\nimport ui.LEAF;");
    assertEquals(Set.of("Home"), runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "text)", "text, int n = 1)");
    assertEquals(Set.of("Leaf", "Box", "Other", "Home"), runAndCompareWithFullRun());
  }

  @Test
  public void theSameModelInTwoFolders() throws Throwable {
    write("gen/ui/Twig.gui", "package ui;\ncomponent Twig(int n) { }\n");
    assertEquals(Set.of("Twig", "routes"), runAndCompareWithFullRun());
    Map<String, String> before = readOutputs();
    write("gui/ui/Twig.gui", "package ui;\ncomponent Twig(String text) { }\n");
    String printed = capturePrints(
        () -> assertThrows(MCFatalError.class, this::runPartially));
    assertTrue(printed.contains("0x00037 ui.Twig"), printed);
    assertEquals(before, readOutputs());
    delete("gui/ui/Twig.gui");
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  /** Home uses ui.Twig, but there are two files for it. MontiCore reports 0xA1294. */
  @Test
  public void aModelUsesAComponentWithTwoFiles() throws IOException {
    write("gui/ui/Twig.gui", "package ui;\ncomponent Twig() { }\n");
    write("gen/ui/Twig.gui", "package ui;\ncomponent Twig() { }\n");
    edit("gui/app/Home.gui", "ui.Box;", "ui.Box;\nimport ui.Twig;");
    edit("gui/app/Home.gui", "{\n", "{\n  t@Twig();\n");
    assertThrows(MCFatalError.class, this::runPartially);
    assertThrows(MCFatalError.class, this::runTool);
  }

  @Test
  public void theSymbolsInTheOutputFolder() throws IOException {
    symbolDir = "out/symbols";
    moveIfExists("sym", "oldSym");
    assertEquals(ALL, runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "{ }", "{ /* c */ }");
    assertEquals(Set.of("Leaf"), runAndCompareWithFullRun());
  }

  /** The frontends of modules run gui2java without an output folder for symbols. */
  @Test
  public void withoutSymbolFiles() throws IOException {
    isWritingSymbols = false;
    for (var file : GuiRunFileHelper.listFiles(dir.resolve("sym"))) {
      Files.delete(file);
    }
    assertEquals(ALL, runAndCompareWithFullRun());
    edit("gui/ui/Leaf.gui", "text)", "text, int n = 1)");
    assertEquals(Set.of("Leaf", "Box", "Other"), runAndCompareWithFullRun());
    delete("gui/app/Other.gui");
    assertEquals(Set.of("routes"), runAndCompareWithFullRun());
  }
}
