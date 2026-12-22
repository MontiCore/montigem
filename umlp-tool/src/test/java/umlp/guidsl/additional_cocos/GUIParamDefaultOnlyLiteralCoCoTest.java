/* (c) https://github.com/MontiCore/monticore */
package umlp.guidsl.additional_cocos;

import de.monticore.guidsl.GUIDSLMill;
import de.se_rwth.commons.logging.Log;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import umlp.generator.gui.AbstractGUITest;
import umlp.generator.gui.coco.GUIParamDefaultOnlyLiteralCoCo;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GUIParamDefaultOnlyLiteralCoCoTest extends AbstractGUITest {

  @ParameterizedTest
  @ValueSource(strings = {"int maxLength = -1", "double min = -1.5", "int size = 1", "int size"})
  void acceptsLiteralOrMissingDefault(String parameter) throws IOException {
    check(parameter);
    assertEquals(0, Log.getErrorCount());
  }

  @ParameterizedTest
  @ValueSource(strings = {"int size = -limit", "int size = 1 - 2", "boolean flag = -true"})
  void rejectsUnsupportedDefaults(String parameter) throws IOException {
    check(parameter);
    assertEquals(1, Log.getErrorCount());
  }

  private void check(String parameter) throws IOException {
    var param = GUIDSLMill.parser().parse_StringGUIParam(parameter).orElseThrow();
    assertEquals(0, Log.getErrorCount());
    new GUIParamDefaultOnlyLiteralCoCo().check(param);
  }
}
