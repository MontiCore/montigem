/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.gradle.common.GradleLog;
import de.se_rwth.commons.logging.MCFatalError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import umlp.UMLPTool;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class GuiArtifactScopeTest {

  @TempDir
  Path dir;

  @BeforeEach
  public void resetLog() {
    GradleLog.init();
  }

  /** a.Home loads ui.Leaf first. The path of app/ui/Leaf.gui also ends with ui/Leaf.gui. */
  @Test
  public void twoModelsWithTheSameNameAndSimilarPackages() throws IOException {
    List<String> args = new ArrayList<>(write("gui/a/Home.gui",
        "package a;\nimport ui.Leaf;\npage Home() {\n  l@Leaf(text = \"x\");\n}\n"));
    args.addAll(write("gui/app/ui/Leaf.gui", "package app.ui;\ncomponent Leaf(int n) { }\n"));
    args.addAll(write("gui/ui/Leaf.gui", "package ui;\ncomponent Leaf(String text) { }\n"));
    run(args);
    assertTrue(Files.exists(dir.resolve("out/ui/LeafTOP.java"))
        || Files.exists(dir.resolve("out/ui/Leaf.java")));
    assertTrue(Files.exists(dir.resolve("out/app/ui/LeafTOP.java"))
        || Files.exists(dir.resolve("out/app/ui/Leaf.java")));
  }

  @Test
  public void theSameModelInTwoFolders() throws IOException {
    List<String> args = new ArrayList<>(
        write("gui/ui/Leaf.gui", "package ui;\ncomponent Leaf(String text) { }\n"));
    args.addAll(write("gen/ui/Leaf.gui", "package ui;\ncomponent Leaf(int n) { }\n"));
    PrintStream out = System.out;
    PrintStream err = System.err;
    ByteArrayOutputStream printed = new ByteArrayOutputStream();
    System.setOut(new PrintStream(printed));
    System.setErr(System.out);
    try {
      assertThrows(MCFatalError.class, () -> run(args));
    } finally {
      System.setOut(out);
      System.setErr(err);
    }
    String message = printed.toString();
    assertTrue(message.contains("0x00037 ui.Leaf"), message);
    assertTrue(message.contains(dir.resolve("gui/ui/Leaf.gui").toString()), message);
    assertTrue(message.contains(dir.resolve("gen/ui/Leaf.gui").toString()), message);
  }

  /** Home loads Leaf from the folder gui. The option -i has the path of the link to this folder. */
  @Test
  public void theSameFileThroughALink() throws Exception {
    List<String> args = new ArrayList<>(write("gui/a/Home.gui",
        "package a;\nimport ui.Leaf;\npage Home() {\n  l@Leaf(text = \"x\");\n}\n"));
    write("gui/ui/Leaf.gui", "package ui;\ncomponent Leaf(String text) { }\n");
    createLink(dir.resolve("link"), dir.resolve("gui"));
    args.addAll(List.of("-i", dir.resolve("link/ui/Leaf.gui").toString()));
    run(args);
    assertTrue(Files.exists(dir.resolve("out/ui/LeafTOP.java"))
        || Files.exists(dir.resolve("out/ui/Leaf.java")));
  }

  /** On Windows a junction, like CreateSymlinkTask. It needs no special right. */
  static void createLink(Path link, Path target) throws Exception {
    if (File.separatorChar == '\\') {
      assertEquals(0, new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(),
          target.toString()).start().waitFor());
    } else {
      Files.createSymbolicLink(link, target);
    }
  }

  private void run(List<String> models) {
    List<String> args = new ArrayList<>(List.of("-tslib", "lib",
        "-o", dir.resolve("out").toString(), "-r", dir.resolve("reports").toString(),
        "-mp", dir.resolve("gui").toString(), dir.resolve("gen").toString(), "-path"));
    args.addAll(Arrays.asList(
        System.getProperty("guidsl-default-types").split(File.pathSeparator)));
    args.addAll(models);
    new UMLPTool().run(args.toArray(new String[0]));
  }

  private List<String> write(String file, String text) throws IOException {
    Files.createDirectories(dir.resolve(file).getParent());
    return List.of("-i", Files.writeString(dir.resolve(file), text).toString());
  }
}
