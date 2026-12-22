/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import de.montigem.gradle.common.MGSingleFileTask;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.work.FileChange;
import org.gradle.work.Incremental;
import org.gradle.work.InputChanges;
import umlp.UMLPToolOptions;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

public abstract class CD2GUITask extends MGSingleFileTask {
  
  ConfigurableFileCollection ocl = getProject().getObjects().fileCollection();
  
  @InputFiles
  @org.gradle.api.tasks.Optional
  @PathSensitive(PathSensitivity.RELATIVE)
  @Incremental
  // This Annotation requires custom java-logic to run correctly. See "getStreamOfChanges()"
  public abstract ConfigurableFileCollection getModelDir();
  
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public ConfigurableFileCollection getOcl() {
    return ocl;
  }
  
  /**
   * Options passed on to CD2GUI, e.g. {@code ["NoMetrics", "NoPageInfo"]} or
   * {@code ["ExcludeForm", "Domain.Address"]}. CD2GUI applies each option to the whole diagram.
   * Defaults to {@code montigem.cd2guiOptions} of the frontend plugin.
   */
  @Input
  public abstract ListProperty<String> getCd2guiOptions();

  public CD2GUITask() {
    super("CD2GUITask", null);
    getModelDir().from(getModules());
    getCd2guiOptions().convention(List.of());
  }

  /**
   * @param filePath Path of InputFile
   * @return Arguments that can be used to start CLI-Tool
   */
  @Override
  protected List<String> createArgList(Path filePath, Function<Path, String> handlePath) {
    List<String> result = super.createArgList(filePath, handlePath);
    
    for (File file : this.getModelDir()) {
      result.add("-modelPath");
      result.add(handlePath.apply(file.toPath()));
    }
    
    if(!this.getOcl().isEmpty()) {
      result.add("-ocl");
      for (File file : this.getOcl()) {
        result.add(handlePath.apply(file.toPath()));
      }
    }

    if (!getCd2guiOptions().get().isEmpty()) {
      result.add("-" + UMLPToolOptions.CD2GUI_OPTIONS.getCMD());
      result.addAll(getCd2guiOptions().get());
    }

    result.add("-" + UMLPToolOptions.CD2GUI.getCMD());

    return result;
  }

  @Override
  public boolean isInputFile(File f) {
    return f.getName().endsWith(".umlp");
  }
  
  @Override
  protected Stream<FileChange> getStreamOfChanges(InputChanges inputChanges) {
    Stream<FileChange> result = super.getStreamOfChanges(inputChanges);
    result = Stream.concat(result, StreamSupport.stream(inputChanges.getFileChanges(getModelDir()).spliterator(), false));
    return result;
  }
}
