/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

public class GuiRunRecorderTest {

  @Test
  public void closeRestoresWhatWasThereBefore() {
    GuiRunRecorder first = GuiRunRecorder.start(null);
    first.close();
    GuiRunRecorder second = GuiRunRecorder.start(null);
    second.close();
    assertSame(first.memberRecorder.previous, second.memberRecorder.previous);
    assertSame(first.fileRecorder.previous, second.fileRecorder.previous);
  }
}
