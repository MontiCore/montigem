/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
}
