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
import java.util.regex.Pattern;

import static org.jsweet.transpiler.SourceFile.getSourceFiles;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A for-each loop over domain objects in a method with observer registration parameters must register the observer
 * on its loop variable, else a cached Angular binding does not refresh when one of the iterated objects changes.
 */
public class ObserverLoopVariableTest {

  @Test
  public void loopVariablesOfDomainTypeGetTheObserver() throws Exception {
    File input = Paths.get("src/test/resources/java/observer/ObserverLoopVariable.java").toFile();
    JSweetTranspiler transpiler = TranspilerSetupUtil.getGUITranspiler();
    ErrorCountTranspilationHandler handler = new ErrorCountTranspilationHandler(new ConsoleTranspilationHandler());
    SourceFile[] sourceFiles = getSourceFiles(input);
    transpiler.transpile(handler, sourceFiles);
    assertEquals(0, handler.getErrorCount());

    String ts = Files.readString(sourceFiles[0].getTsFile().toPath());
    // first statement of the loop body, with the JS keyword renamed like in the loop header
    assertEquals(1, count(ts, "for await\\(let item of [^\\n]*\\{\\s*__regObsToDomainObj\\(item\\);"));
    assertEquals(1, count(ts, "for await\\(let __function of [^\\n]*\\{\\s*__regObsToDomainObj\\(__function\\);"));
    // no domain type, no observer parameters
    assertEquals(0, count(ts, "__regObsToDomainObj\\(name\\)"));
    assertEquals(0, count(ts, "__regObsToDomainObj\\(other\\)"));
  }

  private static long count(String text, String regex) {
    return Pattern.compile(regex).matcher(text).results().count();
  }
}
