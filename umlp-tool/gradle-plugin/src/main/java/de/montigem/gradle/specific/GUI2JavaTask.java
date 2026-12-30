/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import de.monticore.io.FileReaderWriter;
import de.montigem.gradle.common.LinkSafeFiles;
import de.montigem.gradle.common.MGAllFilesTask;
import de.montigem.gradle.common.RelativePaths;
import de.se_rwth.commons.logging.Log;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.IgnoreEmptyDirectories;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.LocalState;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.util.PatternSet;
import org.gradle.work.ChangeType;
import org.gradle.work.FileChange;
import org.gradle.work.Incremental;
import org.gradle.work.InputChanges;
import umlp.UMLPToolOptions;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Generates Java and web files from the GUI models.
 * <p>
 * How Gradle treats a change: if all changed inputs are {@code @Incremental}, it keeps the outputs
 * and asks {@link #shouldRunAgain}. After any other change it deletes them, and the tool generates
 * everything.
 */
// cacheable because the generated imports of HWC files are relative, all inputs must stay relocatable
@CacheableTask
public abstract class GUI2JavaTask extends MGAllFilesTask {

  /** Gradle property for {@link #getPartial()}, can be set in gradle.properties. */
  public static final String PARTIAL_PROPERTY = "umlp.partial";

  protected static final String[] MODEL_FILES =
      {"**/*.gui", "**/*sym", "**/*.tags", "**/*import.map", "**/*.class", "**/*.jar"};
  protected static final String[] WEB_FILES = {"**/*.ts", "**/*.html", "**/*.scss", "**/*.css"};

  public GUI2JavaTask() {
    super("GUI2JavaTask");
    getModelFiles().from(getPartial().map(partial -> getModelDir().getAsFileTree().matching(
        partial ? new PatternSet().include(MODEL_FILES) : new PatternSet().exclude(WEB_FILES))));
    getWebFiles().from(getPartial().map(partial -> partial ? List.of(findWebFiles()) : List.of()));
    dependsOn(getImportsDir());
    getImportedFiles().from(getPartial().map(
        partial -> partial ? List.of(getImportsDir().getAsFileTree()) : List.of()));
    getPartial().convention(getProject().getProviders().gradleProperty(PARTIAL_PROPERTY)
        .map(Boolean::valueOf).orElse(false));
  }

  protected FileCollection findWebFiles() {
    return getModelDir().getAsFileTree().matching(s -> s.include(WEB_FILES));
  }

  /** True if a run only generates the models that a change affects. Default: false. */
  @Input
  public abstract Property<Boolean> getPartial();

  @LocalState
  public File getStateFile() {
    return new File(getTemporaryDir(), "guiRunState.txt");
  }

  // @Internal: only the files in getModelFiles() and getWebFiles() count
  @Internal
  public abstract ConfigurableFileCollection getModelDir();

  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  @Incremental
  public abstract ConfigurableFileCollection getModelFiles();

  // Hand-written web files next to the models. Empty without partial generation, because only their
  // paths matter, see getFilePathsInOtherFolders().
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  @Incremental
  public abstract ConfigurableFileCollection getWebFiles();

  // Gradle does not notice if a file moves from one folder of getModelDir() to another, e.g. if a
  // hand-written ui/Box.scss replaces a generated one. The same holds for getImportsDir().
  // So the paths of the files in all folders but the first are an input.
  // Without partial generation, the paths in all folders are an input.
  @Input
  public Provider<List<String>> getFilePathsInOtherFolders() {
    List<File> firstDirs = getPartial().get() ? Stream.of(getModelDir(), getImportsDir())
        .flatMap(dirs -> dirs.getFiles().stream().limit(1)).toList() : List.of();
    File projectDir = getProjectLayout().getProjectDirectory().getAsFile();
    return findWebFiles().plus(getImportsDir().getAsFileTree())
        .filter(file -> firstDirs.stream().noneMatch(dir -> file.toPath().startsWith(dir.toPath())))
        .getElements().map(files -> RelativePaths.of(projectDir, files));
  }

  @Inject
  protected abstract ProjectLayout getProjectLayout();

  // the same as in the super class, but @Incremental: the tool finds what uses a changed symbol
  @Override
  @InputFiles
  @org.gradle.api.tasks.Optional
  @PathSensitive(PathSensitivity.NAME_ONLY)
  @Incremental
  public abstract ConfigurableFileCollection getSymbolPath();

  // @Internal: only the files in getImportedFiles() count
  @Internal
  public abstract ConfigurableFileCollection getImportsDir();

  // The generator only checks which files exist in the imports path, see TSImportHelper.
  // Empty without partial generation, because Gradle reports an error if a task that generates some
  // of these files is not declared.
  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  @IgnoreEmptyDirectories
  @Incremental
  public abstract ConfigurableFileCollection getImportedFiles();

  @Override
  @TaskAction
  public void run(InputChanges inputChanges) throws IOException {
    if (!inputChanges.isIncremental()) { // e.g. --rerun-tasks, or a new version of the tool
      Files.deleteIfExists(getStateFile().toPath());
    }
    super.run(inputChanges);
  }

  @Override
  protected boolean shouldRunAgain(InputChanges inputChanges) {
    return hasChange(inputChanges, getModelFiles())
        || hasChangedModels(inputChanges)
        || hasChange(inputChanges, getSymbolPath())
        || hasChange(inputChanges, getIncrementalSymbolPath())
        || hasRelevantHandWrittenFiles(inputChanges)
        || hasNewOrRemovedFiles(inputChanges, getWebFiles())
        || hasNewOrRemovedFiles(inputChanges, getImportedFiles());
  }

  protected boolean hasChange(InputChanges inputChanges, FileCollection files) {
    return inputChanges.getFileChanges(files).iterator().hasNext();
  }

  /** Models can also be outside of the model path. The other files in getInput() do not matter. */
  protected boolean hasChangedModels(InputChanges inputChanges) {
    for (FileChange change : inputChanges.getFileChanges(getInput())) {
      if (isInputFile(change.getFile())) {
        return true;
      }
    }
    return false;
  }

  /** In a full run, only the files that the last run looked for (see its reports) matter. */
  protected boolean hasRelevantHandWrittenFiles(InputChanges inputChanges) {
    return getPartial().get() ? hasNewOrRemovedFiles(inputChanges, getHandWrittenCodeDir())
        : super.shouldRunAgain(inputChanges);
  }

  /** The tool only looks which hand-written files exist, so their content does not matter. */
  protected boolean hasNewOrRemovedFiles(InputChanges inputChanges, FileCollection files) {
    for (FileChange change : inputChanges.getFileChanges(files)) {
      if (change.getChangeType() != ChangeType.MODIFIED) {
        return true;
      }
    }
    return false;
  }

  /** The tool deletes the outputs that are not valid any more. */
  @Override
  protected void cleanOutputs() throws IOException {
    if (!getPartial().get()) {
      super.cleanOutputs();
      if (getSymbolOutDir().isPresent()) {
        LinkSafeFiles.deleteContents(getSymbolOutDir().get().getAsFile().toPath());
      }
    }
  }

  @OutputDirectory
  @org.gradle.api.tasks.Optional
  public abstract DirectoryProperty getSymbolOutDir();

  @Input
  @org.gradle.api.tasks.Optional
  public abstract ListProperty<String> getDomain();

  @Input
  @org.gradle.api.tasks.Optional
  public abstract ListProperty<String> getGuiCreateModels();

  @InputFile
  @org.gradle.api.tasks.Optional
  @PathSensitive(PathSensitivity.NONE)
  public abstract RegularFileProperty getGuiCreateModelsAsFile();

  @Input
  @org.gradle.api.tasks.Optional
  public abstract Property<Boolean> getGUIGenTSFunctionality();

  @Input
  @org.gradle.api.tasks.Optional
  public abstract Property<Boolean> getGUIGenJSweet();

  @Input
  @org.gradle.api.tasks.Optional
  public abstract Property<String> getTSlib();

  /**
   * @param f file which should be checked
   * @return if file should be used as input for UMLPTool
   */
  @Override
  public boolean isInputFile(File f) {
    return f.getName().endsWith(".gui");
  }

  protected List<String> createArgList(Function<Path, String> handlePath) {
    if((!getDomain().isPresent() || getDomain().get().isEmpty()) && !getTSlib().isPresent()) {
      Log.error("You either have to set the domain or TSLib.");
    }

    List<String> result = super.createArgList(handlePath);

    for (var dir : this.getModelDir()) {
      result.add("-mp");
      result.add(handlePath.apply(dir.toPath()));
    }

    if (this.getSymbolOutDir().isPresent()) {
      result.add("-s");
      result.add(handlePath.apply(getSymbolOutDir().getAsFile().get().toPath()));
    }

    if (getPartial().get()) {
      result.add("-" + UMLPToolOptions.PARTIAL.getCMD());
      result.add(getStateFile().getAbsolutePath());
    }

    for (var symDir : this.getSymbolPath()) {
      result.add("-path");
      result.add(symDir.getAbsolutePath());
    }

    for (var importDir : this.getImportsDir()) {
      result.add("-" + UMLPToolOptions.IMPORTS_PATH.getCMD());
      result.add(importDir.getAbsolutePath());
    }

    if (this.getDomain().isPresent() && !this.getDomain().get().isEmpty()) {
      result.add("-" + UMLPToolOptions.DOMAIN.getCMD());
      result.addAll(this.getDomain().get());
    }

    if (this.getGuiCreateModels().isPresent() && !this.getGuiCreateModels().get().isEmpty()) {
      result.add("-" + UMLPToolOptions.GUI_CREATE.getCMD());
      result.addAll(this.getGuiCreateModels().get());
    }

    //Do not put arguments in between here!

    if (this.getGuiCreateModelsAsFile().isPresent()) {
      if (!this.getGuiCreateModelsAsFile().getAsFile().get().exists())
        throw new IllegalArgumentException("File of argument guiCreateModelsAsFile does not exist");

      List<String> createModels = List.of(
          FileReaderWriter.readFromFile(this.getGuiCreateModelsAsFile().getAsFile().get().toPath()).split("\n")
      );
      if (!getGuiCreateModels().isPresent() || (this.getGuiCreateModels().isPresent() && this.getGuiCreateModels().get().isEmpty())) {
        result.add("-" + UMLPToolOptions.GUI_CREATE.getCMD());
      }
      result.addAll(createModels);
    }

    if (this.getGUIGenTSFunctionality().isPresent()) {
      result.add("-" + UMLPToolOptions.GUI_GEN_TS_FUNC.getCMD());
      result.add(this.getGUIGenTSFunctionality().get() + "");
    }

    if (this.getGUIGenJSweet().isPresent()) {
      result.add("-" + UMLPToolOptions.GUI_GEN_JSWEET.getCMD());
      result.add(this.getGUIGenJSweet().get() + "");
    }

    if (this.getTSlib().isPresent()) {
      result.add("-" + UMLPToolOptions.GUI_GEN_FOR_TS_LIB.getCMD());
      result.add(getTSlib().get());
    }

    return result;
  }
}
