/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import com.google.common.hash.Hashing;
import de.se_rwth.commons.Names;
import org.apache.commons.cli.Option;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static umlp.UMLPToolOptions.DOMAIN;
import static umlp.UMLPToolOptions.INPUT;
import static umlp.UMLPToolOptions.SYMTAB;

/**
 * Finds the files that the GUI generators read and write. What a run remembers of them is in
 * {@link GuiModelRecord}.
 */
public class GuiRunFileHelper {

  protected final UMLPPipelineData data;
  /** With hand-written and imported files. The generators only look which of them exist. */
  protected final List<Path> searchedDirs = new ArrayList<>();
  protected final Map<String, String> realPaths = new HashMap<>();
  protected final List<Path> outputDirs = new ArrayList<>();

  public GuiRunFileHelper(UMLPPipelineData data) {
    this.data = data;
    searchedDirs.addAll(data.hwcPath.getEntries());
    searchedDirs.addAll(data.importsPath.getEntries());
    outputDirs.add(data.outDir.toPath().toAbsolutePath().normalize());
    String symbolDir = SYMTAB.getValue(data.cmd);
    if (symbolDir != null && !symbolDir.isEmpty()) { // null for -s without a folder
      outputDirs.add(Path.of(symbolDir).toAbsolutePath().normalize());
    }
  }

  /**
   * @param name of a hand-written or imported file, e.g. ui/Box.java
   * @return the real paths of the files with this name as one text, only to compare it with the
   *     previous run
   */
  public String findRealPaths(String name) throws IOException {
    String result = realPaths.get(name);
    if (result == null) {
      result = "";
      for (Path dir : searchedDirs) {
        Path file = dir.resolve(name);
        result += (Files.exists(file) ? file.toRealPath() : "") + "|";
      }
      realPaths.put(name, result);
    }
    return result;
  }

  /**
   * Must happen before each model. A file that another model has looked for before would come from
   * the cache, and nobody would record it.
   */
  public void clearSearchCaches() {
    // MCPath clears its caches when an entry is removed, even if it has no such entry
    Path none = Path.of("none");
    data.hwcPath.removeEntry(none);
    data.importsPath.removeEntry(none);
  }

  public String hashModel(Path model) throws IOException {
    // with its name, because for Windows, Home.gui and HOme.gui are the same path
    return hash(model + hashContent(model));
  }

  /** Hash of the options and all other inputs. If it changes, all models are generated again. */
  public String hashOtherInputs(Collection<Path> models) throws IOException {
    StringBuilder text = new StringBuilder();
    for (Option option : data.cmd.getOptions()) {
      if (!option.getOpt().equals(INPUT.getCMD())) {
        text.append(option.getOpt()).append(option.getValuesList()).append('\n');
      }
    }
    Set<Path> separatelyHashedFiles = new HashSet<>();
    models.forEach(model -> separatelyHashedFiles.add(model.toAbsolutePath().normalize()));
    listDomains().forEach(domain -> separatelyHashedFiles.addAll(listSymbolFiles(domain)));
    for (Path file : listInputs()) {
      if (!separatelyHashedFiles.contains(file)) {
        text.append(file).append(hashContent(file)).append('\n');
      }
    }
    return hash(text.toString());
  }

  protected List<Path> listInputs() throws IOException {
    List<Path> result = new ArrayList<>();
    for (Path entry : data.importedSymbolPath.getEntries()) { // contains the model path as well
      List<Path> files = listFiles(entry);
      if (Files.isDirectory(entry) && data.modelPath.getEntries().contains(entry)) {
        files.removeIf(file -> !isModelFile(file)); // hand-written, e.g. Home.scss
      }
      result.addAll(files);
    }
    // jars, whose content is not visible in findRealPaths()
    result.addAll(searchedDirs.stream().filter(Files::isRegularFile).toList());
    return result;
  }

  protected boolean isModelFile(Path file) {
    String name = file.toString();
    return Stream.of(".gui", "sym", ".tags", "import.map", ".class").anyMatch(name::endsWith);
  }

  public DomainSymbolHashes hashDomain() throws IOException {
    DomainSymbolHashes result = new DomainSymbolHashes();
    for (String domain : listDomains()) {
      for (Path file : listSymbolFiles(domain)) {
        result.addDomain(domain, Files.readString(file));
      }
    }
    return result;
  }

  public List<String> listDomains() {
    return DOMAIN.isSelected(data.cmd)
        ? List.of(data.cmd.getOptionValues(DOMAIN.getCMD())) : List.of();
  }

  protected List<Path> listSymbolFiles(String domain) {
    String name = Names.getPathFromPackage(domain) + ".umlpsym";
    return data.importedSymbolPath.getEntries().stream()
        .map(entry -> entry.toAbsolutePath().normalize().resolve(name))
        .filter(Files::isRegularFile).toList();
  }

  /** Without the files behind a link: they belong to another folder and must not be deleted. */
  public List<Path> listOutputs() throws IOException {
    List<Path> result = new ArrayList<>();
    for (Path dir : outputDirs) {
      for (Path file : listFiles(dir)) {
        if (file.toRealPath().startsWith(dir.toRealPath())) {
          result.add(file);
        }
      }
    }
    return result.stream().distinct().toList(); // one folder can be in the other
  }

  /** Hash of the sizes and times of the files, not of their contents. */
  public String hashOutputs() throws IOException {
    StringBuilder text = new StringBuilder();
    for (Path file : listOutputs()) {
      text.append(file).append('|').append(Files.size(file)).append('|')
          .append(Files.getLastModifiedTime(file)).append('\n');
    }
    return hash(text.toString());
  }

  public Optional<Path> findInputInOutputDirs(Collection<Path> models) throws IOException {
    List<Path> inputs = new ArrayList<>(models);
    inputs.addAll(data.importedSymbolPath.getEntries());
    inputs.addAll(searchedDirs);
    for (Path input : inputs) {
      for (Path dir : outputDirs) {
        if (withoutLinks(input).startsWith(withoutLinks(dir))) {
          return Optional.of(input);
        }
      }
    }
    return Optional.empty();
  }

  protected static Path withoutLinks(Path path) throws IOException {
    return Files.exists(path) ? path.toRealPath() : path.toAbsolutePath().normalize();
  }

  /**
   * Must happen before new files are written. If a package is renamed from ui to UI, Windows would
   * write the new file UI/Box.java into the old folder ui.
   */
  public void deleteOutputsExcept(Set<Path> keptFiles) throws IOException {
    for (Path file : listOutputs()) {
      if (!keptFiles.contains(file)) {
        Files.delete(file);
        Path dir = file.getParent();
        while (!outputDirs.contains(dir) && dir.toFile().delete()) { // false if it is not empty
          dir = dir.getParent();
        }
      }
    }
  }

  /** Follows links, as Gradle does. If the entry is a file, the result is this file. */
  public static List<Path> listFiles(Path entry) throws IOException {
    if (!Files.exists(entry)) {
      return new ArrayList<>();
    }
    Path path = entry.toAbsolutePath().normalize();
    try (Stream<Path> files = Files.walk(path, FileVisitOption.FOLLOW_LINKS)) {
      return new ArrayList<>(files.filter(Files::isRegularFile).sorted().toList());
    }
  }

  protected static String hashContent(Path file) throws IOException {
    return Hashing.sha256().hashBytes(Files.readAllBytes(file)).toString();
  }

  public static String hash(String text) {
    return Hashing.sha256().hashString(text, StandardCharsets.UTF_8).toString();
  }
}
