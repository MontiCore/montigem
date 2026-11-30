/* (c) https://github.com/MontiCore/monticore */
package umlp.jsweet.extension.imports;

import org.jsweet.transpiler.JSweetContext;
import org.jsweet.transpiler.extension.PrinterAdapter;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * File-relative import paths of the types whose files belong to the current build, i.e., lie in
 * the source directories of the JSweet config ({@code srcDirs}), either already transpiled
 * ({@code .ts}) or still to be transpiled ({@code .java}).
 */
public class RelativePaths {

  protected final PrinterAdapter adapter;

  public RelativePaths(PrinterAdapter adapter) {
    this.adapter = adapter;
  }

  /**
   * The file-relative path from the package {@code importerQ} to the type {@code importedQName},
   * if its file belongs to the current build.
   */
  public Optional<String> find(String importerQ, String importedQName) {
    Optional<String> tsPath = getRelativePath(importerQ, importedQName);
    if (tsPath.isPresent()) {
      return tsPath;
    }
    return predictRelativePath(importerQ, importedQName);
  }

  /**
   * The path to the TypeScript file of the type, if it exists in the source directories.
   */
  public Optional<String> getRelativePath(String importerQ, String importedQName) {
    String importerPath = getContext().options.getTsOutputDir().getAbsolutePath()
        + "/" + importerQ.replace('.', '/');
    String relativePath = importedQName.replace('.', '/') + ".ts";
    Path importer = Paths.get(importerPath);
    for (String path : getLocalPaths()) {
      Path srcPath = Paths.get(path);
      Path p = srcPath.resolve(relativePath);
      if (Files.exists(p)) {
        return Optional.of("./" + importer.relativize(p).normalize()
            .toString()
            .replaceAll("\\\\", "/")
            .replaceAll("\\.ts", "")
        );
      } else if(srcPath.isAbsolute() && srcPath.endsWith(relativePath)) { // We assume the srcPath is the file we want to import
        return Optional.of("./" + importer.relativize(srcPath).normalize()
            .toString()
            .replaceAll("\\\\", "/")
            .replaceAll("\\.ts", "")
        );
      }
    }
    return Optional.empty();
  }

  /**
   * The path to the TypeScript file the Java file of the type will be transpiled to, if the Java
   * file exists in the source directories.
   */
  public Optional<String> predictRelativePath(String importerQ, String importedQName) {
    String relativePath = importedQName.replace('.', '/') + ".java";
    for (String path : getLocalPaths()) {
      Path p = Paths.get(path).resolve(relativePath);
      if (Files.exists(p)) {
        String[] importedParts = importedQName.split("\\.");
        String importedSimpleName;
        String[] importedQualifier;
        if (importedParts.length == 0) {
          return Optional.empty();
        }
        else if (importedParts.length == 1) {
          importedQualifier = new String[0];
          importedSimpleName = importedParts[importedParts.length - 1];
        }
        else {
          importedQualifier = Arrays.copyOf(importedParts, importedParts.length - 1);
          importedSimpleName = importedParts[importedParts.length - 1];
        }
        String[] importerQualifier = importerQ.split("\\.");

        int commonLength = 0;
        while (commonLength < importedQualifier.length
            && commonLength < importerQualifier.length
            && importedQualifier[commonLength].equals(importerQualifier[commonLength])) {
          commonLength++;
        }

        StringBuilder pathSB = new StringBuilder("./");

        // Add ".." for each extra level in importer
        for (int i = commonLength; i < importerQualifier.length; i++) {
          pathSB.append("../");
        }

        // Add remaining parts from imported
        for (int i = commonLength; i < importedQualifier.length; i++) {
          pathSB.append(importedQualifier[i]);
          pathSB.append('/');
        }
        pathSB.append(importedSimpleName);
        return Optional.of(pathSB.toString());
      }
    }
    return Optional.empty();
  }

  protected List<String> getLocalPaths() {
    List<String> res = new ArrayList<>();
    if (getContext().options.getConfiguration().containsKey("srcDirs")) {
      List<?> absolutePaths = (List<?>) getContext().options.getConfiguration().get("srcDirs");
      for (Object absolutePath : absolutePaths) {
        if (absolutePath instanceof String) {
          res.add((String) absolutePath);
        }
      }
    }
    return res;
  }

  protected JSweetContext getContext() {
    return adapter.getContext();
  }
}
