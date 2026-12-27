/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GuiRunStateFileTest {

  @TempDir
  Path dir;

  @Test
  public void saveAndLoad() throws IOException {
    Path file = dir.resolve("new/state");
    GuiRunStateFile.save(createState(), file);
    GuiRunState state = GuiRunStateFile.load(file);
    assertEquals("inputs", state.otherInputsHash);
    assertEquals("outputs", state.outputsHash);
    assertEquals(Map.of("Dom.Person", "t"), state.domainHashes.types);
    assertEquals(Map.of("Dom.Person.name", "m"), state.domainHashes.members);
    GuiModelRecord box = state.models.get(Path.of("gui/ui/Box.gui"));
    assertEquals("ui.Box", box.name);
    assertTrue(box.isPage);
    assertEquals("content", box.contentHash);
    assertEquals("symbols", box.symbolsHash);
    assertEquals(Set.of("ui", "ui.leaf"), box.usedSymbolNames);
    assertEquals(Set.of(Path.of("out/ui/Box.java")), box.outputFiles);
    assertEquals(Map.of("ui/Box.java", "|"), box.realPathsOfSearchedFiles);
    assertEquals(Set.of(Path.of("out/routes.ts")), state.configuration.outputFiles);
  }

  @Test
  public void aDamagedFileIsNoState() throws IOException {
    Path file = dir.resolve("state");
    assertTrue(GuiRunStateFile.load(file).models.isEmpty());
    GuiRunStateFile.save(createState(), file);
    String text = Files.readString(file);
    for (String damaged : List.of("", "x", text.substring(0, text.length() / 2),
        text.replace("Box", "Bax"))) {
      Files.writeString(file, damaged);
      assertTrue(GuiRunStateFile.load(file).models.isEmpty());
    }
    Files.write(file, new byte[]{(byte) 0xff, (byte) 0xfe, 0});
    assertTrue(GuiRunStateFile.load(file).models.isEmpty());
  }

  private static GuiRunState createState() {
    GuiRunState state = new GuiRunState();
    state.otherInputsHash = "inputs";
    state.outputsHash = "outputs";
    state.domainHashes.types.put("Dom.Person", "t");
    state.domainHashes.members.put("Dom.Person.name", "m");
    GuiModelRecord box = new GuiModelRecord();
    box.name = "ui.Box";
    box.isPage = true;
    box.contentHash = "content";
    box.symbolsHash = "symbols";
    box.addUsedSymbolName("ui.Leaf");
    box.outputFiles.add(Path.of("out/ui/Box.java"));
    box.realPathsOfSearchedFiles.put("ui/Box.java", "|");
    state.models.put(Path.of("gui/ui/Box.gui"), box);
    state.configuration.outputFiles.add(Path.of("out/routes.ts"));
    return state;
  }
}
