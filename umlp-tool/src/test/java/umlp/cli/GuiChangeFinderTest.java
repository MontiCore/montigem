/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Home is a page that uses ui.Box and Dom.Person.name. */
public class GuiChangeFinderTest {

  private static final Path BOX = Path.of("ui/Box.gui");
  private static final Path HOME = Path.of("app/Home.gui");

  private final GuiRunState previous = createState();
  private final GuiRunState current = createState();
  private final GuiChangeFinder finder = new GuiChangeFinder(previous, current, null);

  @BeforeEach
  public void nothingChanged() throws IOException {
    assertTrue(finder.isPreviousRunUsable());
    assertEquals(List.of(), finder.findChangedModels());
    assertEquals(List.of(), finder.findModelsAffectedBy(BOX));
    assertFalse(finder.isConfigurationChanged());
  }

  @Test
  public void changedContent() throws IOException {
    current.models.get(BOX).contentHash = "new";
    assertEquals(List.of(BOX), finder.findChangedModels());
  }

  @Test
  public void changedSymbols() throws IOException {
    current.models.get(BOX).symbolsHash = "new";
    assertEquals(List.of(HOME), finder.findModelsAffectedBy(BOX));
    assertFalse(finder.isConfigurationChanged());
    current.models.get(HOME).symbolsHash = "new";
    assertTrue(finder.isConfigurationChanged()); // Home is a page, the routes contain it
  }

  @Test
  public void removedModel() throws IOException {
    current.models.remove(BOX);
    assertEquals(List.of(HOME), finder.findChangedModels());
    assertTrue(finder.isConfigurationChanged());
  }

  @Test
  public void changedNameOfAComponent() throws IOException {
    current.models.get(BOX).name = "ui.BOX";
    current.models.get(BOX).symbolsHash = "new";
    assertTrue(finder.isConfigurationChanged()); // the generated import map contains its name
  }

  @Test
  public void movedModel() throws IOException {
    current.models.put(Path.of("other/ui/Box.gui"), current.models.remove(BOX));
    current.models.put(HOME, current.models.remove(HOME)); // keeps the order Box, Home
    assertEquals(List.of(Path.of("other/ui/Box.gui"), HOME), finder.findChangedModels());
    assertTrue(finder.isConfigurationChanged());
  }

  @Test
  public void changedOrder() throws IOException {
    current.models.put(BOX, current.models.remove(BOX));
    assertTrue(finder.isConfigurationChanged());
  }

  @Test
  public void changedDomain() throws IOException {
    current.domainHashes.members.put("Dom.Person.name", "new");
    assertTrue(finder.isPreviousRunUsable());
    assertEquals(List.of(HOME), finder.findChangedModels());
    current.domainHashes.types.put("Dom.Person", "new");
    assertFalse(finder.isPreviousRunUsable());
  }

  private static GuiRunState createState() {
    GuiRunState state = new GuiRunState();
    state.domainHashes.types.put("Dom.Person", "");
    state.domainHashes.members.put("Dom.Person.name", "");
    GuiModelRecord box = new GuiModelRecord();
    box.name = "ui.Box";
    state.models.put(BOX, box);
    GuiModelRecord home = new GuiModelRecord();
    home.name = "app.Home";
    home.isPage = true;
    home.addUsedSymbolName("ui.Box");
    home.addUsedSymbolName("Dom.Person.name");
    state.models.put(HOME, home);
    return state;
  }
}
