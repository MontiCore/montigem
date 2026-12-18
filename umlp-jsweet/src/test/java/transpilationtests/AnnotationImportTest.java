/* (c) https://github.com/MontiCore/monticore */
package transpilationtests;

import org.jsweet.transpiler.JSweetTranspiler;
import org.jsweet.transpiler.SourceFile;
import org.jsweet.transpiler.util.ConsoleTranspilationHandler;
import org.jsweet.transpiler.util.ErrorCountTranspilationHandler;
import org.junit.jupiter.api.Test;
import util.TranspilerSetupUtil;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;

import static org.jsweet.transpiler.SourceFile.getSourceFiles;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Annotations are not transpiled, so they must not be imported relatively from their Java source
 * (found via srcDirs), but from the module given by their @AnnotationModule.
 */
public class AnnotationImportTest {

  @Test
  public void annotationModuleWinsOverRelativeImportOfTheJavaSource() throws Exception {
    File input = Paths.get("src/test/resources/java/annotationimport/HostListenerUser.java").toFile();
    File annotation = Paths.get("src/test/resources/java/annotationimport/HostListener.java").toFile();
    JSweetTranspiler transpiler = TranspilerSetupUtil.getTranspilerFromConfigFile(
        new File("src/test/resources/jsweetconfigs/guiConfigWithSrcDirs.json"),
        new File("build/transpile/annotationimportout"));
    ErrorCountTranspilationHandler handler = new ErrorCountTranspilationHandler(new ConsoleTranspilationHandler());
    SourceFile[] sourceFiles = getSourceFiles(input, annotation);
    transpiler.transpile(handler, new HashSet<>(), sourceFiles);
    assertEquals(0, handler.getErrorCount());

    String ts = Files.readString(sourceFiles[0].getTsFile().toPath());
    assertTrue(ts.contains("import { HostListener } from '@angular/core';"), ts);
    assertFalse(ts.contains("'./HostListener'"), ts);
  }
}
