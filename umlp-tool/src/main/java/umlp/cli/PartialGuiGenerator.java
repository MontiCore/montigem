/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.generating.templateengine.reporting.Reporting;
import de.monticore.guidsl.GUIDSLMill;
import de.monticore.guidsl._ast.ASTGUICompilationUnit;
import de.monticore.guidsl._symboltable.GUIDSLSymbols2Json;
import de.monticore.guidsl._symboltable.IGUIDSLArtifactScope;
import de.monticore.symboltable.serialization.JsonPrinter;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static umlp.UMLPToolOptions.MODULE_CONFIG;
import static umlp.UMLPToolOptions.PARTIAL;
import static umlp.UMLPToolOptions.TMPL_PATH;

/**
 * Generates only the GUI models that a change affects, see {@link GuiChangeFinder}. The outputs are
 * the same as if all models were generated.
 */
public class PartialGuiGenerator {

  protected final GuiPipeline guiPipeline;
  protected final List<?> ownSteps;

  public PartialGuiGenerator(GuiPipeline guiPipeline) {
    this.guiPipeline = guiPipeline;
    this.ownSteps = listSteps();
  }

  public void generate(UMLPPipelineData data, List<Path> modelPaths) throws IOException {
    GuiRunFileHelper fileHelper = new GuiRunFileHelper(data);
    Optional<Path> endangeredInput = fileHelper.findInputInOutputDirs(modelPaths);
    if (endangeredInput.isPresent()) {
      Log.error("0x00038 -partial deletes old outputs, but there is an input in the output folder: "
          + endangeredInput.get());
      return;
    }
    if (hasExtensions(data)) {
      fileHelper.deleteOutputsExcept(Set.of());
      deleteReportsOfRemovedModels(data, modelPaths);
      guiPipeline.generateAll(data, modelPaths);
      return;
    }
    JsonPrinter.disableIndentation(); // so that the hashes of the symbols can be compared
    GuiRun run = new GuiRun(data, fileHelper, GuiRunStateFile.load(stateFile(data)), modelPaths);
    if (!run.changeFinder.isPreviousRunUsable()) {
      run = new GuiRun(data, fileHelper, new GuiRunState(), modelPaths);
    }
    generate(run);
  }

  protected void generate(GuiRun run) throws IOException {
    try (GuiRunRecorder recorder = GuiRunRecorder.start(run.fileHelper)) {
      run.recorder = recorder;
      Reporting.off(); // until the pipeline of the first model starts its own report
      loadDomain(run);
      checkModels(run);
      deleteOldOutputs(run);
      generateModels(run);
      generateConfiguration(run);
      saveState(run);
    }
  }

  /**
   * A module or an app can add steps and templates that we do not know, e.g. one that writes a list
   * of all pages into each page. A new page would then change all others, so they need a full run.
   */
  protected boolean hasExtensions(UMLPPipelineData data) {
    return MODULE_CONFIG.isSelected(data.cmd)
        || TMPL_PATH.isSelected(data.cmd)
        || !listSteps().equals(ownSteps);
  }

  protected List<?> listSteps() {
    return Stream.of(guiPipeline, guiPipeline.modelPipeline, guiPipeline.configurationPipeline)
        .map(p -> List.of(List.copyOf(p.getSteps()), List.copyOf(p.getFinallySteps()))).toList();
  }

  protected Path stateFile(UMLPPipelineData data) {
    return Path.of(PARTIAL.getValue(data.cmd));
  }

  /** The import dom.Person instead of Dom.Person only works if the domain Dom is already loaded. */
  protected void loadDomain(GuiRun run) {
    run.fileHelper.listDomains().forEach(GUIDSLMill.globalScope()::loadFileForModelName);
  }

  /** Before anything is written, so that an error in a model does not cost the old outputs. */
  protected void checkModels(GuiRun run) throws IOException {
    Deque<Path> unchecked = new ArrayDeque<>(run.changeFinder.findChangedModels());
    // an unchanged model keeps its record of the previous run
    run.currentState.models.replaceAll((path, model) ->
        unchecked.contains(path) ? model : run.previousState.models.get(path));
    run.affectedModels.addAll(unchecked);
    while (!unchecked.isEmpty()) {
      Path path = unchecked.remove();
      checkModel(run, path);
      for (Path affected : run.changeFinder.findModelsAffectedBy(path)) {
        if (run.affectedModels.add(affected)) {
          unchecked.add(affected);
        }
      }
    }
    addModelsWithTheSameReport(run);
    addLastModelAndConfiguration(run);
  }

  protected void addAffected(GuiRun run, Path path) throws IOException {
    if (run.affectedModels.add(path)) {
      checkModel(run, path);
    }
  }

  /**
   * ui.Leaf and app.Leaf write the same report, leaf__gui, and only that of the last one stays. If
   * one of them is generated, the other is as well, so that it is the same as after a full run.
   */
  protected void addModelsWithTheSameReport(GuiRun run) throws IOException {
    Set<String> names = new HashSet<>();
    run.affectedModels.forEach(path -> names.add(reportName(path)));
    run.previousState.models.keySet().stream()
        .filter(path -> !run.currentState.models.containsKey(path))
        .forEach(path -> names.add(reportName(path)));
    for (Path path : run.modelPaths) {
      if (names.contains(reportName(path))) {
        addAffected(run, path);
      }
    }
  }

  protected String reportName(Path model) {
    return guiPipeline.getReportingOnModelName(model).toLowerCase(Locale.ROOT);
  }

  /**
   * The generators for the configuration use what the pipeline of the last model has set up, and
   * replace the report of this model. So one is never generated without the other.
   */
  protected void addLastModelAndConfiguration(GuiRun run) throws IOException {
    Path lastModel = run.modelPaths.get(run.modelPaths.size() - 1);
    run.isConfigurationAffected = run.changeFinder.isConfigurationChanged()
        || run.affectedModels.contains(lastModel);
    if (run.isConfigurationAffected) {
      addAffected(run, lastModel);
      // the routes have replaced the report of the model that was the last one before
      Optional<Path> previousLastModel = run.previousState.models.keySet().stream()
          .reduce((first, second) -> second).filter(run.currentState.models::containsKey);
      if (previousLastModel.isPresent()) {
        addAffected(run, previousLastModel.get());
      }
      run.recorder.recordFor(run.currentState.configuration);
      // loads all models, also the unchanged ones: the routes contain every page
      for (Path path : run.modelPaths) {
        run.asts.add(run.data.tool.createAstWithSymtab(path).getKey());
      }
    }
  }

  protected void checkModel(GuiRun run, Path path) throws IOException {
    GuiModelRecord model = new GuiModelRecord();
    run.recorder.recordFor(model);
    run.currentState.models.put(path, model);
    model.contentHash = run.fileHelper.hashModel(path);
    var astWithScope = run.data.tool.createAstWithSymtab(path);
    ASTGUICompilationUnit ast = astWithScope.getKey();
    model.name = ast.getComponentQName();
    checkNameIsUnique(run, path, model);
    run.data.tool.runDefaultCoCos(ast);
    IGUIDSLArtifactScope scope = astWithScope.getValue();
    model.isPage = ast.getGUIComponentDeclaration().isPage();
    model.symbolsHash = GuiRunFileHelper.hash(new GUIDSLSymbols2Json().serialize(scope));
    addSearchedNames(model, scope);
  }

  /** UMLPTool only checks the models that it loads, not the unchanged ones. */
  protected void checkNameIsUnique(GuiRun run, Path path, GuiModelRecord model) {
    run.currentState.models.forEach((otherPath, other) -> {
      if (other != model && other.name.equals(model.name)) {
        Log.error("0x00037 " + model.name + " is declared in " + path + " and " + otherPath);
      }
    });
  }

  protected void addSearchedNames(GuiModelRecord model, IGUIDSLArtifactScope scope) {
    ((LookupRecordingArtifactScope) scope).getSearchedNames().forEach(model::addUsedSymbolName);
  }

  /** Without a state, the next run generates all models if this one fails from now on. */
  protected void deleteOldOutputs(GuiRun run) throws IOException {
    Files.deleteIfExists(stateFile(run.data));
    Set<Path> keptFiles = new HashSet<>();
    run.currentState.models.forEach((path, model) -> {
      if (!run.affectedModels.contains(path)) {
        keptFiles.addAll(model.outputFiles);
      }
    });
    if (!run.isConfigurationAffected) {
      run.currentState.configuration = run.previousState.configuration;
      keptFiles.addAll(run.currentState.configuration.outputFiles);
    }
    run.fileHelper.deleteOutputsExcept(keptFiles);
    deleteReportsOfRemovedModels(run.data, run.modelPaths);
  }

  protected void deleteReportsOfRemovedModels(UMLPPipelineData data, List<Path> modelPaths)
      throws IOException {
    Set<String> names = new HashSet<>();
    modelPaths.forEach(path -> names.add(reportName(path)));
    File[] reports = data.reportDir.listFiles((dir, name) -> name.endsWith("__gui"));
    for (File report : reports == null ? new File[0] : reports) {
      if (!names.contains(report.getName())) {
        FileUtils.deleteDirectory(report);
      }
    }
  }

  protected void generateModels(GuiRun run) {
    for (Path path : run.modelPaths) {
      if (run.affectedModels.contains(path)) {
        GuiModelRecord model = run.currentState.models.get(path);
        run.recorder.recordFor(model);
        GuiPipeline.Data modelData = new CheckedModel(run, path);
        guiPipeline.modelPipeline.doWork(modelData);
        addSearchedNames(model, modelData.getSymbolTable());
      }
    }
  }

  protected void generateConfiguration(GuiRun run) {
    if (run.isConfigurationAffected) {
      run.recorder.recordFor(run.currentState.configuration);
      guiPipeline.generateConfiguration(run.data, run.asts);
    } else {
      Reporting.off(); // else GuiPipeline would write one for the configuration
    }
  }

  protected void saveState(GuiRun run) throws IOException {
    Set<Path> recordedFiles = new HashSet<>(run.currentState.configuration.outputFiles);
    run.currentState.models.values().forEach(model -> recordedFiles.addAll(model.outputFiles));
    // if a file is not recorded, the next run could not delete it, so it needs a full run
    if (Log.getFindings().stream().noneMatch(Finding::isError)
        && recordedFiles.containsAll(run.fileHelper.listOutputs())) {
      run.currentState.outputsHash = run.fileHelper.hashOutputs();
      GuiRunStateFile.save(run.currentState, stateFile(run.data));
    }
  }

  protected static class CheckedModel extends GuiPipeline.Data {
    public CheckedModel(GuiRun run, Path path) {
      super(run.data, path);
    }

    @Override
    public boolean isChecked() {
      return true;
    }
  }
}
