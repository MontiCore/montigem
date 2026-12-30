/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.guidsl._ast.ASTGUICompilationUnit;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The data of one run of the {@link PartialGuiGenerator}. */
public class GuiRun {

  protected final UMLPPipelineData data;
  protected final GuiRunFileHelper fileHelper;
  protected final List<Path> modelPaths;
  protected final GuiRunState previousState;
  protected final GuiRunState currentState = new GuiRunState();
  protected GuiRunRecorder recorder;
  protected final GuiChangeFinder changeFinder;
  protected final Set<Path> affectedModels = new HashSet<>();
  protected boolean isConfigurationAffected;
  /** Of all models, but only if the configuration is affected. */
  protected final List<ASTGUICompilationUnit> asts = new ArrayList<>();

  /** @param previousState an empty state, if all models must be generated */
  public GuiRun(UMLPPipelineData data, GuiRunFileHelper fileHelper, GuiRunState previousState,
                List<Path> modelPaths) throws IOException {
    this.data = data;
    this.fileHelper = fileHelper;
    this.modelPaths = modelPaths;
    this.previousState = previousState;
    this.changeFinder = new GuiChangeFinder(previousState, currentState, fileHelper);
    currentState.otherInputsHash = fileHelper.hashOtherInputs(modelPaths);
    currentState.outputsHash = fileHelper.hashOutputs();
    currentState.domainHashes = fileHelper.hashDomain();
    for (Path path : modelPaths) {
      GuiModelRecord model = new GuiModelRecord();
      model.contentHash = fileHelper.hashModel(path);
      currentState.models.put(path, model);
    }
  }
}
