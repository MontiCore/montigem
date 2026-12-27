/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import com.google.common.hash.Hashing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds the files that the GUI generators read and write. What a run remembers of them is in
 * {@link GuiModelRecord}.
 */
public class GuiRunFileHelper {

  protected final UMLPPipelineData data;
  /** With hand-written and imported files. The generators only look which of them exist. */
  protected final List<Path> searchedDirs = new ArrayList<>();
  protected final Map<String, String> realPaths = new HashMap<>();

  public GuiRunFileHelper(UMLPPipelineData data) {
    this.data = data;
    searchedDirs.addAll(data.hwcPath.getEntries());
    searchedDirs.addAll(data.importsPath.getEntries());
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

  public static String hash(String text) {
    return Hashing.sha256().hashString(text, StandardCharsets.UTF_8).toString();
  }
}
