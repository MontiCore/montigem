/* (c) https://github.com/MontiCore/monticore */
package umlp.decorator.domain;

import com.github.javaparser.ast.body.TypeDeclaration;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import org.junit.jupiter.api.Test;
import umlp.generator.AbstractDecorator;
import umlp.generator.domain.decorator.DomainClassDecorator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LongDefaultsTest extends DecoratorTest {

  @Override
  protected String getModel() {
    return "de/monticore/LongDefaults.umlp";
  }

  @Override
  protected AbstractDecorator getDecorator(GlobalExtensionManagement glex) {
    return new DomainClassDecorator(glex, hwPath, List.of());
  }

  @Test
  void generatesLongLiteralsForBoxedLongFields() {
    var counter = generateAndCheckCode(getClassByName("Counter")).getType(0);
    assertEquals("-1L", initializer(counter, "_negative"));
    assertEquals("42L", initializer(counter, "_positive"));
    assertEquals("+1L", initializer(counter, "_signed"));
    assertEquals("-1L", initializer(counter, "_explicit"));
    assertEquals("-1", initializer(counter, "_unchanged"));
  }

  private String initializer(TypeDeclaration<?> type, String field) {
    return type.getFieldByName(field).orElseThrow().getVariable(0)
        .getInitializer().orElseThrow().toString().toUpperCase();
  }
}
