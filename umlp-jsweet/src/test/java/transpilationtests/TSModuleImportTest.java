/* (c) https://github.com/MontiCore/monticore */
package transpilationtests;

import org.jsweet.transpiler.JSweetTranspiler;
import org.jsweet.transpiler.SourceFile;
import org.jsweet.transpiler.util.ConsoleTranspilationHandler;
import org.jsweet.transpiler.util.ErrorCountTranspilationHandler;
import org.junit.jupiter.api.Test;
import util.TranspilerSetupUtil;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.jsweet.transpiler.SourceFile.getSourceFiles;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Imports of types whose package declares a {@code @TSModule} (src/test/resources/java/tsmodule):
 * <ul>
 *   <li>{@code tsmodule.lib}: {@code @TSModule("@test/lib")}</li>
 *   <li>{@code tsmodule.domain}: {@code @TSModule(internal = ROOT_RELATIVE, root = "@dom")}</li>
 *   <li>{@code tsmodule.app}: a consumer of both, without annotation</li>
 * </ul>
 */
public class TSModuleImportTest {

  protected static final Path SOURCES = Paths.get("src/test/resources/java/tsmodule");

  protected static final String[] FILES = {
      "lib/package-info.java", "lib/LibType.java", "lib/sub/LibHelper.java",
      "domain/package-info.java", "domain/Person.java", "domain/commands/SetName.java",
      "app/AppUser.java"
  };

  /**
   * Consumers import from the npm module, or root-relatively if the module has no name.
   * The scope of a module includes the subpackages of the annotated package.
   */
  @Test
  public void consumersImportFromTheModule() throws Exception {
    String appUser = transpile("tsModuleConfig.json", "tsmodule").get("AppUser");

    assertTrue(appUser.contains("import { LibType } from '@test/lib';"), appUser);
    assertTrue(appUser.contains("import { LibHelper } from '@test/lib';"), appUser);
    assertTrue(appUser.contains("import { Person } from '@dom/Person';"), appUser);
    assertTrue(appUser.contains("import { SetName } from '@dom/commands/SetName';"), appUser);
  }

  /**
   * Within its module, a type is never imported from the module itself: root-relatively for
   * {@code ROOT_RELATIVE}, else as decided by the other adapters.
   */
  @Test
  public void typesWithinTheModuleImportEachOtherAsDeclared() throws Exception {
    Map<String, String> ts = transpile("tsModuleConfig.json", "tsmodule");

    String setName = ts.get("SetName");
    assertTrue(setName.contains("import { Person } from '@dom/Person';"), setName);

    String libType = ts.get("LibType");
    assertTrue(libType.contains("import { LibHelper } from './sub/LibHelper';"), libType);
    assertFalse(libType.contains("'@test/lib'"), libType);
  }

  /**
   * With srcDirs, types whose files belong to the current build are imported file-relatively,
   * also from consumers (a library never imports from its own npm package), except for types
   * imported root-relatively within their module.
   */
  @Test
  public void typesOfThisBuildAreImportedFileRelativelyUnlessRootRelative() throws Exception {
    Map<String, String> ts = transpile("tsModuleConfigWithSrcDirs.json", "tsmoduleSrcDirs");

    String appUser = ts.get("AppUser");
    assertTrue(appUser.contains("import { LibType } from './../lib/LibType';"), appUser);
    assertTrue(appUser.contains("import { Person } from './../domain/Person';"), appUser);

    String libType = ts.get("LibType");
    assertTrue(libType.contains("import { LibHelper } from './sub/LibHelper';"), libType);

    String setName = ts.get("SetName");
    assertTrue(setName.contains("import { Person } from '@dom/Person';"), setName);
  }

  /**
   * Transpiles the test sources with the given config.
   *
   * @return the generated TypeScript code per simple class name
   */
  protected Map<String, String> transpile(String config, String outDir) throws IOException {
    JSweetTranspiler transpiler = TranspilerSetupUtil.getTranspilerFromConfigFile(
        new File("src/test/resources/jsweetconfigs/" + config),
        new File("build/transpile/" + outDir));
    ErrorCountTranspilationHandler handler =
        new ErrorCountTranspilationHandler(new ConsoleTranspilationHandler());
    SourceFile[] sourceFiles = getSourceFiles(
        Arrays.stream(FILES).map(f -> SOURCES.resolve(f).toFile()).toArray(File[]::new));
    transpiler.transpile(handler, new HashSet<>(), sourceFiles);
    assertEquals(0, handler.getErrorCount());

    Map<String, String> ts = new HashMap<>();
    for (SourceFile sourceFile : sourceFiles) {
      String name = sourceFile.getJavaFile().getName().replace(".java", "");
      if (!name.equals("package-info")) {
        ts.put(name, Files.readString(sourceFile.getTsFile().toPath()));
      }
    }
    return ts;
  }
}
