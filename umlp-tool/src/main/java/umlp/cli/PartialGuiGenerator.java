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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static umlp.UMLPToolOptions.PARTIAL;

/**
 * Generates the GUI models, and stores in a file what each of them uses and generates.
 */
public class PartialGuiGenerator {

  protected final GuiPipeline guiPipeline;

  public PartialGuiGenerator(GuiPipeline guiPipeline) {
    this.guiPipeline = guiPipeline;
  }

  public void generate(UMLPPipelineData data, List<Path> modelPaths) throws IOException {
    GuiRunFileHelper fileHelper = new GuiRunFileHelper(data);
    Optional<Path> endangeredInput = fileHelper.findInputInOutputDirs(modelPaths);
    if (endangeredInput.isPresent()) {
      Log.error("0x00038 -partial deletes old outputs, but there is an input in the output folder: "
          + endangeredInput.get());
      return;
    }
    JsonPrinter.disableIndentation(); // so that the hashes of the symbols can be compared
    generate(new GuiRun(data, fileHelper, modelPaths));
  }

  protected void generate(GuiRun run) throws IOException {
    try (GuiRunRecorder recorder = GuiRunRecorder.start(run.fileHelper)) {
      run.recorder = recorder;
      deleteOldOutputs(run);
      generateModels(run);
      generateConfiguration(run);
      saveState(run);
    }
  }

  protected Path stateFile(UMLPPipelineData data) {
    return Path.of(PARTIAL.getValue(data.cmd));
  }

  protected void deleteOldOutputs(GuiRun run) throws IOException {
    Files.deleteIfExists(stateFile(run.data));
    run.fileHelper.deleteOutputsExcept(Set.of());
  }

  protected void generateModels(GuiRun run) {
    for (Path path : run.modelPaths) {
      GuiModelRecord model = run.currentState.models.get(path);
      run.recorder.recordFor(model);
      GuiPipeline.Data modelData = new GuiPipeline.Data(run.data, path);
      guiPipeline.modelPipeline.doWork(modelData);
      IGUIDSLArtifactScope scope = modelData.getSymbolTable();
      model.name = modelData.getAst().getComponentQName();
      model.isPage = modelData.getAst().getGUIComponentDeclaration().isPage();
      model.symbolsHash = GuiRunFileHelper.hash(new GUIDSLSymbols2Json().serialize(scope));
      ((LookupRecordingArtifactScope) scope).getSearchedNames().forEach(model::addUsedSymbolName);
    }
  }

  protected void generateConfiguration(GuiRun run) {
    run.recorder.recordFor(run.currentState.configuration);
    List<ASTGUICompilationUnit> asts = new ArrayList<>();
    for (Path path : run.modelPaths) {
      asts.add(run.data.tool.createAstWithSymtab(path).getKey());
    }
    guiPipeline.generateConfiguration(run.data, asts);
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
}
