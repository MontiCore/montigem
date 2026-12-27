/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.Test;
import umlp.UMLPTool;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GuiRunFileHelperTest extends AbstractPartialGuiTest {

  @Test
  public void inputsInTheOutputFolderAreNotDeleted() throws IOException {
    write("out/input/Dom.umlpsym", "");
    assertThrows(Throwable.class, () -> runTool("-partial", dir.resolve("state").toString(),
        "-path", dir.resolve("out/input").toString()));
    assertTrue(Files.exists(dir.resolve("out/input/Dom.umlpsym")));
  }

  @Test
  public void inputsInALinkedOutputFolderAreNotDeleted() throws Exception {
    write("source/input/Dom.umlpsym", "");
    FileUtils.deleteDirectory(dir.resolve("out").toFile());
    GuiArtifactScopeTest.createLink(dir.resolve("out"), dir.resolve("source"));
    assertThrows(Throwable.class, () -> runTool("-partial", dir.resolve("state").toString(),
        "-path", dir.resolve("source/input").toString()));
    assertTrue(Files.exists(dir.resolve("source/input/Dom.umlpsym")));
  }

  @Test
  public void filesBehindALinkAreNotDeleted() throws Exception {
    write("source/Mine.java", "");
    GuiArtifactScopeTest.createLink(dir.resolve("out/linked"), dir.resolve("source"));
    Files.delete(dir.resolve("state"));
    runPartially();
    assertTrue(Files.exists(dir.resolve("source/Mine.java")));
    assertTrue(Files.exists(dir.resolve("out/linked/Mine.java")));
    assertTrue(Files.exists(dir.resolve("state")));
  }

  @Test
  public void aJarInTheModelPathIsAnInput() throws IOException {
    String before = hashOtherInputsWithJar("a");
    assertEquals(before, hashOtherInputsWithJar("a"));
    assertNotEquals(before, hashOtherInputsWithJar("b"));
  }

  @Test
  public void symbolsWithoutAFolder() throws IOException {
    List<String> args = new ArrayList<>(
        List.of(createArguments("-partial", dir.resolve("state").toString())));
    args.remove(dir.resolve("sym").toString());
    Files.delete(dir.resolve("state"));
    new UMLPTool().run(args.toArray(new String[0]));
    assertTrue(Files.exists(dir.resolve("state")));
  }

  private String hashOtherInputsWithJar(String text) throws IOException {
    Path jar = dir.resolve("models.jar");
    try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
      ZipEntry entry = new ZipEntry("import.txt");
      entry.setTime(0);
      zip.putNextEntry(entry);
      zip.write(text.getBytes());
    }
    runTool("-partial", dir.resolve("state").toString(), "-mp", jar.toString());
    return GuiRunStateFile.load(dir.resolve("state")).otherInputsHash;
  }
}
