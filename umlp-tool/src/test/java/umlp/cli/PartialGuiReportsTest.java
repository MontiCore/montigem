/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertFalse;

/** Changes that only matter for the reports. */
public class PartialGuiReportsTest extends AbstractPartialGuiTest {

  @Test
  public void theReportOfARemovedModelIsDeleted() throws IOException {
    delete("gui/app/Other.gui");
    runAndCompareWithFullRun();
    assertFalse(Files.exists(dir.resolve("reports/other__gui")));
  }

  /**
   * The routes replace the report of the last model. With Twig, z.Last is not the last one any more
   * and needs its own report.
   */
  @Test
  public void aNewLastModel() throws IOException {
    write("gui/z/Twig.gui", "package z;\ncomponent Twig() { }\n");
    runAndCompareWithFullRun();
    delete("gui/z/Twig.gui");
    runAndCompareWithFullRun();
  }

  /** Both models write the report twig__gui. Without the second one, it belongs to the first. */
  @Test
  public void aRemovedModelWithTheSameReport() throws IOException {
    write("gui/a/Twig.gui", "package a;\ncomponent Twig() { }\n");
    write("gui/b/Twig.gui", "package b;\ncomponent Twig() { }\n");
    write("gui/z/Bud.gui", "package z;\ncomponent Bud() { }\n");
    runAndCompareWithFullRun();
    delete("gui/b/Twig.gui");
    runAndCompareWithFullRun();
  }
}
