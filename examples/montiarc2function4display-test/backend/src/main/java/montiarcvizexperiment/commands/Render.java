package montiarcvizexperiment.commands;

import ma2fustrumo.InMemorySourceFile;
import ma2fustrumo.SimpleMontiArc2Function4DisplayConverter;
import mc.fenix.functiondisplay.functionstructure4fenix.Function4Display;
import montiarcvizexperiment.MontiArcVizExperimentManager;
import umlp.backendrte.command.SimpleResult;
import umlp.backendrte.common.LoadingState;
import umlp.jsweet.extension.annotation.BackendOnly;
import umlp.jsweet.extension.annotation.BackendOnlyModes;

import java.util.List;

public class Render extends RenderTOP {

  public Render(long dataGemId) {
    super(dataGemId);
  }

  @BackendOnly(BackendOnlyModes.THROW_ERROR)
  @Override
  public SimpleResult<Function4Display> doAction() {
    var data = MontiArcVizExperimentManager.renderDataOpt(getDataGemId());
    if (data.isEmpty()) {
      return replyFail(LoadingState.EMPTY);
    }
    if (!data.get().isValid()) {
      String errors = "Enter a main function name and at least one source file.";
      if (!data.get().getErrors().equals(errors)) {
        data.get().setErrors(errors);
      }
      return replyFail(LoadingState.EMPTY);
    }

    var mainFunctionName = data.get().getMainFunctionName();
    var sourceFiles = data.get().getSourceFileList();
    var sources = sourceFiles != null && !sourceFiles.isEmpty() ?
        sourceFiles
        .stream()
        .map(sourceFile -> new InMemorySourceFile(sourceFile.getName(), sourceFile.getContent()))
        .toList() :
        List.of(new InMemorySourceFile("Main.arc", data.get().getSrc()));

    var converter = new SimpleMontiArc2Function4DisplayConverter(
        "../frontend/build/cd2pojo_symbols");
    try {
      var mainFunction = converter.convertSourceFiles(mainFunctionName, sources);
      if (!data.get().getErrors().isEmpty()) {
        data.get().setErrors("");
      }
      return replySuccess(mainFunction);
    } catch (RuntimeException e) {
      String errors = String.join("\n", converter.getErrors());
      if (errors.isEmpty()) {
        errors = "Could not render the MontiArc model: " + e.getMessage();
      }
      if (!data.get().getErrors().equals(errors)) {
        data.get().setErrors(errors);
      }
      return replyFail(LoadingState.EMPTY);
    }
  }

}
