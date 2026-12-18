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

/**
 * The loop variable of a for-each loop over map entries has the nested type Map.Entry.
 * In TypeScript, Map is a type and not a namespace, so Map.Entry must not be printed
 * (TS2702: 'Map' only refers to a type, but is being used as a namespace here).
 */
public class ForEachMapEntryTest {

  @Test
  public void mapEntryLoopVariablesDoNotUseMapAsNamespace() throws Exception {
    File input = Paths.get("src/test/resources/java/map/ForEachMapEntry.java").toFile();
    JSweetTranspiler transpiler = TranspilerSetupUtil.getGUITranspiler();
    ErrorCountTranspilationHandler handler = new ErrorCountTranspilationHandler(new ConsoleTranspilationHandler());
    SourceFile[] sourceFiles = getSourceFiles(input);
    transpiler.transpile(handler, new HashSet<>(), sourceFiles);
    assertEquals(0, handler.getErrorCount());

    String ts = Files.readString(sourceFiles[0].getTsFile().toPath());
    assertFalse(ts.contains("Map.Entry"), ts);
  }
}
