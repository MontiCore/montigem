/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle.specific;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.FileSystemOperations;
import org.gradle.api.file.RegularFile;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectories;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.OutputFiles;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

public abstract class SetupModuleWorkspaceTask extends CreateSymlinkTask {

  @InputFile
  public abstract RegularFileProperty getPackageTemplate();

  @Optional
  @InputFile
  public abstract RegularFileProperty getPackageOverride();

  @InputFiles
  public abstract ConfigurableFileCollection getWorkspaceFiles();

  @InputFiles
  @PathSensitive(PathSensitivity.RELATIVE)
  public abstract ConfigurableFileCollection getSourceDirectories();

  @Inject
  protected abstract FileSystemOperations getFileSystemOperations();

  @Input
  public abstract MapProperty<String, String> getGradleProperties();

  @Optional
  @InputFile
  public abstract RegularFileProperty getPackageLock();

  @Internal
  public abstract DirectoryProperty getWorkspace();

  @Internal
  public abstract DirectoryProperty getRequiredLinkTarget();

  @OutputFiles
  public List<File> getCopiedWorkspaceFiles() {
    return getWorkspaceFiles().getFiles().stream()
        .map(file -> getWorkspace().file(file.getName()).get().getAsFile())
        .toList();
  }

  @OutputDirectories
  public List<File> getStagedSourceDirectories() {
    return getSourceDirectories().getFiles().stream()
        .map(source -> getWorkspace().dir(source.getName()).get().getAsFile())
        .toList();
  }

  @OutputFile
  public Provider<RegularFile> getPackageJson() {
    return getWorkspace().file("package.json");
  }

  public SetupModuleWorkspaceTask() {
    getGradleProperties().convention(getProject().provider(() -> FrontendJson.properties(getProject())));
    getOutputs().upToDateWhen(task -> getRequiredLinkTarget().get().getAsFile().isDirectory()
        && (!getPackageLock().isPresent() || getWorkspace().file("package-lock.json").get().getAsFile().isFile()));
  }

  @Override
  @TaskAction
  protected void createLinks() {
    try {
      Path workspace = getWorkspace().get().getAsFile().toPath();
      Map<String, String> properties = getGradleProperties().get();
      JsonElement manifest = FrontendJson.read(getPackageTemplate().get().getAsFile().toPath(), properties);
      if (getPackageOverride().isPresent()) {
        manifest = FrontendJson.merge(manifest,
            FrontendJson.read(getPackageOverride().get().getAsFile().toPath(), properties));
      }

      Files.createDirectories(workspace);
      for (File file : getWorkspaceFiles()) {
        Files.copy(file.toPath(), workspace.resolve(file.getName()), StandardCopyOption.REPLACE_EXISTING);
      }
      // Sass resolves package imports from the real stylesheet path, which must be inside the npm workspace.
      for (File source : getSourceDirectories()) {
        getFileSystemOperations().sync(spec -> {
          spec.from(source);
          spec.into(workspace.resolve(source.getName()).toFile());
        });
      }
      if (getPackageLock().isPresent()) {
        // Seed npm from the source lockfile, retaining npm's updated lock on subsequent builds.
        Path sourceLock = getPackageLock().get().getAsFile().toPath();
        Path stagedLock = workspace.resolve("package-lock.json");
        Path seed = workspace.resolve(".package-lock.seed.json");
        if (!Files.isRegularFile(stagedLock) || !Files.isRegularFile(seed) || Files.mismatch(sourceLock, seed) != -1) {
          Files.copy(sourceLock, stagedLock, StandardCopyOption.REPLACE_EXISTING);
          Files.copy(sourceLock, seed, StandardCopyOption.REPLACE_EXISTING);
        }
      }
      Files.createDirectories(getRequiredLinkTarget().get().getAsFile().toPath());
      super.createLinks();
      String json = new GsonBuilder().setPrettyPrinting().create().toJson(manifest) + "\n";
      Path packageJson = getPackageJson().get().getAsFile().toPath();
      if (!Files.exists(packageJson) || !Files.readString(packageJson).equals(json)) {
        Files.writeString(packageJson, json);
      }
    } catch (IOException e) {
      throw new GradleException("Could not prepare the module npm workspace", e);
    }
  }
}
