/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.gradle.common.GradleLog;
import de.monticore.guidsl._ast.ASTGUICompilationUnit;
import de.se_rwth.commons.logging.Log;
import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import umlp.UMLPTool;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the tool on small models. Every partial run must leave the same outputs as a full run.
 * Box and Other use Leaf, Home uses Box. Home and Other are pages.
 */
public abstract class AbstractPartialGuiTest {

  protected static final List<String> MODELS =
      List.of("Leaf", "Box", "Home", "Other", "Twig", "Last");
  protected static final Set<String> ALL = Set.of("Leaf", "Box", "Home", "Other", "routes");

  protected Consumer<GuiPipeline> extension = pipeline -> { };
  protected Consumer<ASTGUICompilationUnit> coCo = ast -> { };
  protected boolean isFailQuick = true;
  protected boolean isWritingSymbols = true;
  protected String symbolDir = "sym";
  protected List<String> domains = List.of();
  protected List<String> moduleArguments = List.of();

  @TempDir
  protected Path dir;

  @BeforeEach
  public void createModels() throws IOException {
    write("gui/ui/Leaf.gui", "package ui;\ncomponent Leaf(String text) { }\n");
    write("gui/ui/Box.gui", "package ui;\nimport ui.Leaf;\n"
        + "component Box(String title) {\n  l@Leaf(text = title);\n}\n");
    write("gui/app/Home.gui", "package app;\nimport ui.Box;\n"
        + "page Home() {\n  b@Box(title = \"x\");\n}\n");
    write("gui/app/Other.gui", "package app;\nimport ui.Leaf;\n"
        + "page Other() {\n  l@Leaf(text = \"y\");\n}\n");
    write("gui/z/Last.gui", "package z;\ncomponent Last() { }\n");
    write("java/none/None.java", "");
    write("imports/none/None.ts", "");
    assertEquals(ALL, runAndCompareWithFullRun());
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  @AfterEach
  public void resetLog() {
    GradleLog.init();
  }

  /** @return the models that the partial run has generated, without the last one */
  protected Set<String> runAndCompareWithFullRun() throws IOException {
    Map<Path, FileTime> times = new TreeMap<>();
    for (Path file : listOutputs()) {
      times.put(file, Files.getLastModifiedTime(file));
    }
    runPartially();
    Set<String> generated = new TreeSet<>();
    for (Path file : listOutputs()) {
      if (!Files.getLastModifiedTime(file).equals(times.get(file))
          && !file.startsWith(dir.resolve(symbolDir))) {
        String name = file.getFileName().toString();
        generated.add(MODELS.stream().filter(name::startsWith).findFirst().orElse("routes"));
      }
    }
    // the last model is always generated together with the routes
    assertTrue(!generated.remove("Last") || generated.contains("routes"));
    Map<String, String> outputs = readOutputs();
    Map<String, String> reports = readReports();
    // the full run needs the same folders, because the generated imports contain their paths
    moveIfExists("out", "outPartial");
    moveIfExists("sym", "symPartial");
    moveIfExists("reports", "reportsPartial");
    runTool();
    assertEquals(readOutputs(), outputs);
    assertEquals(readReports(), reports);
    FileUtils.deleteDirectory(dir.resolve("out").toFile());
    FileUtils.deleteDirectory(dir.resolve("sym").toFile());
    FileUtils.deleteDirectory(dir.resolve("reports").toFile());
    moveIfExists("outPartial", "out");
    moveIfExists("symPartial", "sym");
    moveIfExists("reportsPartial", "reports");
    return generated;
  }

  protected void runPartially() throws IOException {
    runTool("-partial", dir.resolve("state").toString());
  }

  protected void runTool(String... more) throws IOException {
    GradleLog.init();
    Log.enableFailQuick(isFailQuick);
    new UMLPTool() {
      @Override
      public void invokeModuleSystemForToolConfig(UMLPPipelineData data,
                                                  UMLPToolPipeline pipeline) {
        extension.accept(pipeline.getGuiPipeline().orElseThrow());
      }

      @Override
      public void runDefaultCoCos(ASTGUICompilationUnit ast) {
        super.runDefaultCoCos(ast);
        coCo.accept(ast);
      }
    }.run(createArguments(more));
  }

  protected String[] createArguments(String... more) throws IOException {
    List<String> args = new ArrayList<>(List.of("-tslib", "lib",
        "-o", dir.resolve("out").toString(), "-r", dir.resolve("reports").toString(),
        "-mp", dir.resolve("gui").toString(), dir.resolve("gen").toString(),
        "-ip", dir.resolve("imports").toString(),
        "-hwc", dir.resolve("gui").toString(), dir.resolve("java").toString()));
    if (isWritingSymbols) {
      args.addAll(List.of("-s", dir.resolve(symbolDir).toString()));
    }
    args.add("-path");
    String defaultTypes = System.getProperty("guidsl-default-types");
    args.addAll(Arrays.asList(defaultTypes.split(File.pathSeparator)));
    if (!domains.isEmpty()) {
      args.addAll(List.of(dir.resolve("domain").toString(), "-dm"));
      args.addAll(domains);
    }
    args.addAll(moduleArguments);
    args.addAll(Arrays.asList(more));
    List<Path> models = GuiRunFileHelper.listFiles(dir.resolve("gui"));
    models.addAll(GuiRunFileHelper.listFiles(dir.resolve("gen")));
    for (Path model : models) {
      if (model.toString().endsWith(".gui")) {
        args.addAll(List.of("-i", model.toString()));
      }
    }
    return args.toArray(new String[0]);
  }

  protected void write(String file, String text) throws IOException {
    Files.createDirectories(dir.resolve(file).getParent());
    Files.writeString(dir.resolve(file), text);
  }

  protected void edit(String file, String from, String to) throws IOException {
    String text = Files.readString(dir.resolve(file));
    assertTrue(text.contains(from));
    write(file, text.replace(from, to));
  }

  protected void delete(String... files) throws IOException {
    for (String file : files) {
      Files.delete(dir.resolve(file));
    }
  }

  protected void moveIfExists(String from, String to) throws IOException {
    if (Files.exists(dir.resolve(from))) {
      Files.move(dir.resolve(from), dir.resolve(to));
    }
  }

  protected List<Path> listOutputs() throws IOException {
    List<Path> result = GuiRunFileHelper.listFiles(dir.resolve("out"));
    result.addAll(GuiRunFileHelper.listFiles(dir.resolve("sym")));
    return result;
  }

  protected Map<String, String> readOutputs() throws IOException {
    Map<String, String> result = new TreeMap<>();
    for (Path file : listOutputs()) {
      result.put(dir.relativize(file).toString(), Files.readString(file));
    }
    return result;
  }

  /**
   * Without addresses of objects, which differ in every run, and without the input files: a file is
   * opened only once, so only the first model that uses it lists it.
   */
  protected Map<String, String> readReports() throws IOException {
    Map<String, String> result = new TreeMap<>();
    for (Path file : GuiRunFileHelper.listFiles(dir.resolve("reports"))) {
      result.put(dir.relativize(file).toString(), Files.readString(file)
          .replaceAll("(?s)=+ Input files =.*?(?=\n=)", "")
          .replaceAll("@[0-9a-f]+\\b", "#"));
    }
    return result;
  }

  protected void assertRunFailsWithOneError() throws Throwable {
    Map<String, String> before = readOutputs();
    String printed = capturePrints(
        () -> assertThrows(Throwable.class, this::runPartially));
    assertEquals(1, printed.lines().filter(l -> l.contains("[ERROR]")).count(), printed);
    assertEquals(before, readOutputs());
  }

  protected static String capturePrints(Executable action) throws Throwable {
    PrintStream out = System.out;
    PrintStream err = System.err;
    ByteArrayOutputStream printed = new ByteArrayOutputStream();
    System.setOut(new PrintStream(printed));
    System.setErr(System.out);
    try {
      action.execute();
    } finally {
      System.setOut(out);
      System.setErr(err);
    }
    return printed.toString();
  }
}
