/* (c) https://github.com/MontiCore/monticore */
package umlp.decorator.domain;

import de.monticore.cdbasis._ast.ASTCDClass;
import de.monticore.cdinterfaceandenum._ast.ASTCDInterface;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import org.junit.jupiter.api.Test;
import umlp.generator.AbstractDecorator;
import umlp.generator.domain.decorator.DiagramObserverDecorator;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class DiagramObserverDecoratorTest extends DecoratorTest {

  @Override
  protected AbstractDecorator getDecorator(GlobalExtensionManagement glex) {
    return new DiagramObserverDecorator(glex);
  }

  @Test
  public void check() {
    ASTCDInterface ast = getInterfaceByName("A"+DiagramObserverDecorator.SUFFIX);
    assertAll(
            // check no of methods and attributes
            () -> assertEquals(0, ast.getCDAttributeList().size(), "number of attributes"),
            () -> assertEquals(41, ast.getCDMethodList().size(), "number of methods"),
            // A does not extend another class diagram
            () -> assertFalse(ast.isPresentCDExtendUsage(), "no super interfaces"),

            // check methods
            () -> existsMethod(ast, "notifyFooAdded"),
            () -> existsMethod(ast, "notifyFooDeleted"),
            () -> existsMethod(ast, "notifyBarAdded"),
            () -> existsMethod(ast, "notifyBarDeleted")
    );
  }

  @Test
  public void checkFullObserver() {
    ASTCDInterface ast = getInterfaceByName(DiagramObserverDecorator.getFullObserverName("A"));
    assertAll(
            // A does not extend another class diagram: only its own observer
            () -> hasSuperInterface(ast, DiagramObserverDecorator.getObserverName("A")),
            () -> assertEquals(1, ast.getCDExtendUsage().sizeSuperclass(), "number of super interfaces"),
            () -> assertEquals(1, ast.getCDMethodList().size(), "number of methods"),
            () -> existsMethod(ast, "getScope")
    );
  }

  @Test
  public void checkEmptyImpl() {
    ASTCDClass ast = getClassByName(DiagramObserverDecorator.getEmptyFullObserverName("A"));
    assertAll(
            () -> hasSuperInterface(ast, DiagramObserverDecorator.getFullObserverName("A")),
            // only the notify methods: maybeNotify and getScope are default methods of the interface
            () -> assertEquals(0, ast.getCDAttributeList().size(), "number of attributes"),
            () -> assertEquals(20, ast.getCDMethodList().size(), "number of methods"),
            () -> existsMethod(ast, "notifyFooAdded"),
            () -> existsMethod(ast, "notifyFooDeleted"),
            () -> existsMethod(ast, "notifyBarAdded"),
            () -> existsMethod(ast, "notifyBarDeleted")
    );
  }

  @Test
  public void testGeneratedCode() {
    generateAndCheckCode(getInterfaceByName("A"+DiagramObserverDecorator.SUFFIX));
    generateAndCheckCode(getInterfaceByName(DiagramObserverDecorator.getFullObserverName("A")));
    generateAndCheckCode(getClassByName(DiagramObserverDecorator.getEmptyFullObserverName("A")));
  }

}
