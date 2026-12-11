package ma2fustrumo;

import arcbasis._ast.ASTArcComponentType;
import com.google.common.base.Preconditions;
import de.monticore.cd2pojo.CD2PojoTool;
import de.monticore.symbols.compsymbols._symboltable.ComponentTypeSymbol;
import de.monticore.tagging.tags.TagsMill;
import de.se_rwth.commons.logging.Log;
import ma2fustrumo.pojo.SimpleFunction;
import montiarc.MontiArcMill;
import montiarc.MontiArcTool;
import montiarc._ast.ASTMACompilationUnit;
import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class MA2FuStruMoTool extends MontiArcTool {
  private static final Pattern PACKAGE_DECLARATION = Pattern.compile(
      "(?m)^\\s*package\\s+(\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*" +
      "(?:\\s*\\.\\s*\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*)*)\\s*;");

  protected SimpleFunction result;

  public static void main(String[] args) {
    Preconditions.checkNotNull(args);
    MA2FuStruMoTool tool = new MA2FuStruMoTool();
    tool.init();
    tool.run(args);
  }

  @Override
  public void init() {
    TagsMill.reset();
    TagsMill.init();
    super.init();
  }

  @Override
  public Options addStandardOptions(Options options) {
    Preconditions.checkNotNull(options);
    options.addOption(Option
                          .builder("main")
                          .longOpt("--main")
                          .hasArg()
                          .desc("Sets the main component of the montiarc model.")
                          .get());
    return super.addStandardOptions(options);
  }

  @Override
  protected void doRun(CommandLine commandLine) {
    Preconditions.checkArgument(!commandLine.hasOption("h"));
    Preconditions.checkArgument(!commandLine.hasOption("v"));
    Preconditions.checkArgument(commandLine.hasOption("i"));
    Preconditions.checkNotNull(commandLine);

    if (!commandLine.hasOption("main")) {
      Log.error("Main component not defined. Use '-main' to set the main component.");
      this.printHelp();
      return;
    }

    String[] inputModelPaths = commandLine.hasOption("i")
        ? splitPathEntries(commandLine.getOptionValues("i"))
        : new String[0];
    String[] symbolPaths = commandLine.hasOption("path")
        ? splitPathEntries(commandLine.getOptionValues("path"))
        : new String[0];
    String mainComponent = commandLine.getOptionValue("main");
    String prettyPrintPath = commandLine.hasOption("pp")
        ? Optional.of(commandLine.getOptionValue("pp")).orElse("")
        : null;
    String symbolOutputPath = commandLine.getOptionValue("s");
    String reportPath = commandLine.getOptionValue("r");
    boolean enableClass2Mc = commandLine.hasOption("c2mc");
    boolean disableVariableComponents = commandLine.hasOption("novar");

    this.doRun(
        inputModelPaths,
        symbolPaths,
        mainComponent,
        prettyPrintPath,
        symbolOutputPath,
        reportPath,
        enableClass2Mc,
        disableVariableComponents
    );
  }

  protected void doRun(String[] inputModelPaths,
                       String[] symbolPaths,
                       String mainComponent,
                       String prettyPrintPath,
                       String symbolOutputPath,
                       String reportPath,
                       boolean enableClass2Mc,
                       boolean disableVariableComponents) {
    Preconditions.checkNotNull(inputModelPaths);
    Preconditions.checkNotNull(mainComponent);
    Preconditions.checkNotNull(symbolPaths);
    Preconditions.checkArgument(inputModelPaths.length > 0);

    MontiArcMill.globalScope().clear();
    MontiArcMill.globalScope().init();
    this.initBuiltInSymbols(enableClass2Mc);
    this.initGlobalScope(symbolPaths);
    String[] tagPathEntries = Stream.concat(
            Arrays.stream(inputModelPaths),
            Arrays.stream(symbolPaths)
        )
        .distinct()
        .toArray(String[]::new);
    this.compileWithTags(
        inputModelPaths,
        mainComponent,
        prettyPrintPath,
        symbolOutputPath,
        reportPath,
        enableClass2Mc,
        disableVariableComponents,
        tagPathEntries
    );
  }

  /**
   * Parses all MontiArc component models found in the specified input files
   * and directories and checks context-condition. Optionally pretty-prints
   * the models, serializes their symbol table, generates reports,
   * and translates the models to java code.
   * <p>
   * Class2MC (c2mc) can be enabled to import symbols from the Java runtime
   * environment (Java RTE). Context-condition checking for variable components
   * can be skipped (novar) to improve performance.
   *
   * @param inputModelPaths Array of file and directory paths that form the model path,
   *                        i.e., the paths that contain the MontiArc models to be compiled.
   *                        At least one path must be provided.
   * @param mainComponent Sets the main component of the MontiArc model.
   * @param prettyPrintPath Path to the directory where pretty-printed models should be stored.
   *                        If {@code null}, pretty-printing is disabled.
   *                        If empty, models are printed to standard output.
   * @param symbolOutputPath Path to the directory where the symbol table should be serialized.
   *                         If {@code null}, symbol table serialization is disabled.
   * @param reportPath Path to the directory where reports should be stored.
   *                   If {@code null}, report generation is disabled.
   * @param enableClass2Mc Enables importing of Java symbols via Class2MC.
   * @param disableVariableComponents Disables context-condition checking for variable
   *                                  components to improve performance.
   * @return A collection of the abstract syntax trees (ASTs) of the parsed
   * input models found in the given model paths.
   */
  public Set<ASTMACompilationUnit> compile(String[] inputModelPaths,
                                           String mainComponent,
                                           String prettyPrintPath,
                                           String symbolOutputPath,
                                           String reportPath,
                                           boolean enableClass2Mc,
                                           boolean disableVariableComponents) {
    return compileWithTags(
        inputModelPaths,
        mainComponent,
        prettyPrintPath,
        symbolOutputPath,
        reportPath,
        enableClass2Mc,
        disableVariableComponents,
        inputModelPaths
    );
  }

  protected Set<ASTMACompilationUnit> compileWithTags(String[] inputModelPaths,
                                                      String mainComponent,
                                                      String prettyPrintPath,
                                                      String symbolOutputPath,
                                                      String reportPath,
                                                      boolean enableClass2Mc,
                                                      boolean disableVariableComponents,
                                                      String[] tagPathEntries) {
    Preconditions.checkNotNull(inputModelPaths);
    Preconditions.checkNotNull(mainComponent);
    Preconditions.checkArgument(inputModelPaths.length > 0);

    TagLoader.load(tagPathEntries);
    try {
      Set<ASTMACompilationUnit> compilationUnits = super.compile(
          inputModelPaths,
          prettyPrintPath,
          symbolOutputPath,
          reportPath,
          enableClass2Mc,
          disableVariableComponents
      );
      this.generate(mainComponent);
      return compilationUnits;
    } finally {
      TagLoader.clear();
    }
  }

  public void generate(String mainComponent) {
    Preconditions.checkNotNull(mainComponent);
    Optional<ComponentTypeSymbol> mainType =
        MontiArcMill.globalScope().resolveComponentType(mainComponent);
    if (mainType.isEmpty()) {
      Log.error("Main component not found in model path.");
    } else if (mainType.get().isPresentAstNode()) {
      doTransform(mainType);
    } else {
      Log.error("AST node of main component is missing.");
    }
  }

  /**
   * Converts an in-memory MontiArc model. Call {@link #init()} before executing.
   * Symbols and tags are loaded from {@code symbolDir}.
   */
  public void execute(String source, Path symbolDir, String mainFunctionFqn, boolean useClass2MC) {
    Preconditions.checkNotNull(source);
    executeSources(List.of(source), symbolDir, mainFunctionFqn, useClass2MC);
  }

  /**
   * Converts multiple in-memory MontiArc models together. Call {@link #init()} before executing.
   * Symbols and tags are loaded from {@code symbolDir}.
   */
  public void executeSources(List<String> sources,
                             Path symbolDir,
                             String mainFunctionFqn,
                             boolean useClass2MC) {
    Preconditions.checkNotNull(sources);
    Preconditions.checkArgument(!sources.isEmpty());
    sources.forEach(Preconditions::checkNotNull);
    Preconditions.checkNotNull(symbolDir);
    Preconditions.checkNotNull(mainFunctionFqn);
    result = null;
    MontiArcMill.globalScope().clear();
    MontiArcMill.globalScope().init();
    this.initBuiltInSymbols(useClass2MC);
    this.initGlobalScope(symbolDir);
    try {
      TagLoader.load(new String[]{symbolDir.toString()});
      Set<ASTMACompilationUnit> compilationUnits = sources.stream().map(source -> {
        try {
          return MontiArcMill
              .parser()
              .parse_String(source)
              .orElseThrow(() -> new IllegalArgumentException("Failed to parse MontiArc source."));
        } catch (IOException e) {
          throw new IllegalArgumentException("Failed to parse MontiArc source.", e);
        }
      }).collect(Collectors.toSet());
      this.runAfterParserCoCos(compilationUnits);
      this.defaultImportTrafo(compilationUnits, useClass2MC);
      this.runAfterParsingTrafos(compilationUnits);
      this.createSymbolTable(compilationUnits);
      this.runSymbolTablePhase2(compilationUnits);
      this.runAfterSymbolTablePhase2Trafos(compilationUnits);
      this.runSymbolTablePhase3(compilationUnits);
      compilationUnits.forEach(this::runDefaultCoCos);
      this.runAdditionalCoCos(compilationUnits, true);
      this.generate(mainFunctionFqn);
    } finally {
      TagLoader.clear();
    }
  }

  /**
   * Converts named in-memory MontiCore model files. Class diagrams are compiled to symbols
   * before MontiArc components are compiled; tag files are loaded by the regular tag loader.
   */
  public void executeSourceFiles(List<InMemorySourceFile> sourceFiles,
                                 Path symbolDir,
                                 String mainFunctionFqn,
                                 boolean useClass2MC) {
    Preconditions.checkNotNull(sourceFiles);
    Preconditions.checkArgument(!sourceFiles.isEmpty());
    sourceFiles.forEach(Preconditions::checkNotNull);
    Preconditions.checkNotNull(symbolDir);
    Preconditions.checkNotNull(mainFunctionFqn);
    result = null;

    Path temporaryDirectory;
    try {
      temporaryDirectory = Files.createTempDirectory("ma2fustrumo-");
    } catch (IOException e) {
      throw new IllegalStateException("Could not create temporary model directory.", e);
    }

    try {
      Path classDiagramSymbols = Files.createDirectory(temporaryDirectory.resolve("symbols"));
      List<String> montiArcInputPaths = new ArrayList<>();
      List<String> classDiagramInputPaths = new ArrayList<>();
      List<String> tagPathEntries = new ArrayList<>();
      int sourceIndex = 0;
      for (InMemorySourceFile sourceFile : sourceFiles) {
        String extension = getSupportedExtension(sourceFile.name());
        String fileName = getSafeFileName(sourceFile.name(), extension);
        Path sourceDirectory = Files.createDirectory(temporaryDirectory.resolve("source-" +
                                                                                sourceIndex++));
        String packageName = getPackageName(sourceFile.content());
        Path packageDirectory = sourceDirectory;
        if (!packageName.isEmpty()) {
          for (String packagePart : packageName.split("\\.")) {
            packageDirectory = packageDirectory.resolve(packagePart);
          }
          Files.createDirectories(packageDirectory);
        }
        Path stagedSource = packageDirectory.resolve(fileName);
        Files.writeString(stagedSource, sourceFile.content());
        if (extension.equals(".arc")) {
          montiArcInputPaths.add(sourceDirectory.toString());
        } else if (extension.equals(".cd")) {
          classDiagramInputPaths.add(sourceDirectory.toString());
        } else {
          tagPathEntries.add(sourceDirectory.toString());
        }
      }
      Preconditions.checkArgument(!montiArcInputPaths.isEmpty(),
                                  "At least one .arc source file is required.");

      if (!classDiagramInputPaths.isEmpty()) {
        CD2PojoTool classDiagramTool = new CD2PojoTool();
        classDiagramTool.init();
        classDiagramTool.run(new String[]{
            "-i",
            String.join(File.pathSeparator, classDiagramInputPaths),
            "-s",
            classDiagramSymbols.toString(),
            "-ct",
            "cd2pojo.init.CD2Java"
        });
        this.init();
      }

      MontiArcMill.globalScope().clear();
      MontiArcMill.globalScope().init();
      this.initBuiltInSymbols(useClass2MC);
      String[] symbolPaths = !classDiagramInputPaths.isEmpty() ?
          new String[]{symbolDir.toString(), classDiagramSymbols.toString()} :
          new String[]{symbolDir.toString()};
      this.initGlobalScope(symbolPaths);
      String[] allTagPathEntries = Stream
          .concat(tagPathEntries.stream(), Arrays.stream(symbolPaths))
          .distinct()
          .toArray(String[]::new);
      this.compileWithTags(montiArcInputPaths.toArray(String[]::new),
                           mainFunctionFqn,
                           null,
                           null,
                           null,
                           useClass2MC,
                           false,
                           allTagPathEntries);
    } catch (IOException e) {
      throw new IllegalStateException("Could not stage in-memory model files.", e);
    } finally {
      deleteTemporaryDirectory(temporaryDirectory);
    }
  }

  private static String getSupportedExtension(String fileName) {
    int fileNameStart = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1;
    int extensionStart = fileName.lastIndexOf('.');
    Preconditions.checkArgument(extensionStart > fileNameStart,
                                "Source files must have an extension.");
    String extension = fileName.substring(extensionStart).toLowerCase(Locale.ROOT);
    Preconditions.checkArgument(Set.of(".arc", ".cd", ".tags").contains(extension),
                                "Unsupported source file extension '%s'; expected .arc, .cd, or " +
                                ".tags.",
                                extension);
    return extension;
  }

  private static String getSafeFileName(String fileName, String extension) {
    int fileNameStart = Math.max(fileName.lastIndexOf('/'), fileName.lastIndexOf('\\')) + 1;
    int extensionStart = fileName.lastIndexOf('.');
    return fileName.substring(fileNameStart, extensionStart) + extension;
  }

  private static String getPackageName(String source) {
    Matcher matcher = PACKAGE_DECLARATION.matcher(source);
    return matcher.find() ? matcher.group(1).replaceAll("\\s*\\.\\s*", ".") : "";
  }

  private static void deleteTemporaryDirectory(Path directory) {
    try (Stream<Path> paths = Files.walk(directory)) {
      paths.sorted(Comparator.reverseOrder()).forEach(path -> {
        try {
          Files.deleteIfExists(path);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
    } catch (IOException e) {
      throw new UncheckedIOException("Could not delete temporary model directory.", e);
    }
  }

  protected void doTransform(Optional<ComponentTypeSymbol> mainType) {
    MA2FuStruMoTransformer transformer = new MA2FuStruMoTransformer();
    result = transformer.transform((ASTArcComponentType) mainType.orElseThrow().getAstNode());
  }

  public SimpleFunction getResult() {
    return result;
  }
}
