package transpilationtests;

import org.jsweet.transpiler.SourceFile;
import org.jsweet.transpiler.util.ConsoleTranspilationHandler;
import org.jsweet.transpiler.util.ErrorCountTranspilationHandler;
import org.junit.jupiter.api.Test;
import util.TranspilerSetupUtil;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;

import static org.jsweet.transpiler.SourceFile.getSourceFiles;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TestNativeBrowserConstructorTranspilation {

  @Test
  public void testNativeBrowserConstructorIsNotRewritten() throws Exception {
    File input = Paths
        .get("src/test/resources/java/nativeinterop/FileReaderInstantiation.java")
        .toFile();
    ErrorCountTranspilationHandler handler =
        new ErrorCountTranspilationHandler(new ConsoleTranspilationHandler());

    SourceFile[] files = getSourceFiles(input);
    TranspilerSetupUtil.getGUITranspiler().transpile(handler, files);

    assertEquals(0, handler.getErrorCount());
    String transpiledContent = Files.readString(Paths.get(files[0].getTsFile().getPath()));
    assertTrue(transpiledContent.contains("new FileReader()"));
    assertFalse(transpiledContent.contains("__FileReaderConstructor"));
  }
}
