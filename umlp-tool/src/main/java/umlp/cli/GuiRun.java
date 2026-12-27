/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** The data of one run of the {@link PartialGuiGenerator}. */
public class GuiRun {

  protected final UMLPPipelineData data;
  protected final GuiRunFileHelper fileHelper;
  protected final List<Path> modelPaths;
  protected final GuiRunState currentState = new GuiRunState();
  protected GuiRunRecorder recorder;

  public GuiRun(UMLPPipelineData data, GuiRunFileHelper fileHelper, List<Path> modelPaths)
      throws IOException {
    this.data = data;
    this.fileHelper = fileHelper;
    this.modelPaths = modelPaths;
    currentState.otherInputsHash = fileHelper.hashOtherInputs(modelPaths);
    for (Path path : modelPaths) {
      GuiModelRecord model = new GuiModelRecord();
      model.contentHash = fileHelper.hashModel(path);
      currentState.models.put(path, model);
    }
  }
}
