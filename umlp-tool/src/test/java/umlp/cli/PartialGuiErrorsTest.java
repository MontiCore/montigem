/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.symboltable.resolving.ResolvedSeveralEntriesForSymbolException;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An error keeps the outputs of the last run, and is printed only once. */
public class PartialGuiErrorsTest extends AbstractPartialGuiTest {

  @Test
  public void aModelStillUsesARenamedParameter() throws Throwable {
    edit("gui/ui/Box.gui", "String title", "String head");
    assertRunFailsWithOneError();
    edit("gui/ui/Box.gui", "text = title", "text = head");
    assertRunFailsWithOneError();
    edit("gui/app/Home.gui", "title =", "head =");
    assertEquals(Set.of("Box", "Home"), runAndCompareWithFullRun());
  }

  @Test
  public void aModelStillUsesARenamedComponent() throws Throwable {
    moveIfExists("gui/ui/Leaf.gui", "gui/ui/Twig.gui");
    edit("gui/ui/Twig.gui", "Leaf", "Twig");
    edit("gui/ui/Box.gui", "Leaf", "Twig");
    assertRunFailsWithOneError();
    assertRunFailsWithOneError();
    edit("gui/app/Other.gui", "Leaf", "Twig");
    assertEquals(Set.of("Twig", "Box", "Other", "routes"), runAndCompareWithFullRun());
  }

  @Test
  public void aModelStillUsesARemovedComponent() throws Throwable {
    write("gui/tools/Leaf.gui", "package tools;\ncomponent Leaf(int n) { }\n");
    edit("gui/app/Other.gui", "ui.Leaf", "tools.Leaf");
    edit("gui/app/Other.gui", "text = \"y\"", "n = 1");
    assertEquals(Set.of("Leaf", "Other", "routes"), runAndCompareWithFullRun());
    delete("gui/tools/Leaf.gui");
    assertRunFailsWithOneError();
  }

  @Test
  public void aSyntaxError() throws Throwable {
    edit("gui/ui/Leaf.gui", "{ }", "{ @@@ }");
    edit("gui/app/Home.gui", "\"x\"", "\"z\"");
    assertRunFailsWithOneError();
    assertRunFailsWithOneError();
    edit("gui/ui/Leaf.gui", "@@@ ", "");
    assertEquals(Set.of("Home"), runAndCompareWithFullRun());
  }

  @Test
  public void aSecondComponentForTheSameName() throws IOException {
    Map<String, String> before = readOutputs();
    write("gui/app/Leaf.gui", "package app;\ncomponent Leaf(String text, int n = 1) { }\n");
    // app.Other imports ui.Leaf, so its Leaf can be app.Leaf or ui.Leaf
    assertThrows(ResolvedSeveralEntriesForSymbolException.class, this::runPartially);
    assertEquals(before, readOutputs());
    delete("gui/app/Leaf.gui");
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  @Test
  public void errorsThatDoNotStopTheRun() throws Throwable {
    isFailQuick = false;
    coCo = ast -> Log.error("0xA0001 error of " + ast.getGUIComponentDeclaration().getName());
    edit("gui/ui/Leaf.gui", "{ }", "{ /* c */ }");
    String printed = capturePrints(this::runPartially);
    assertTrue(printed.contains("error of Leaf"), printed);
    assertFalse(printed.contains("error of Home"), printed);
    assertFalse(Files.exists(dir.resolve("state")));
  }
}
