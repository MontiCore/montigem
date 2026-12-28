/* (c) https://github.com/MontiCore/monticore */
package umlp.generator;

import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.cdbasis._ast.ASTCDPackage;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import org.junit.jupiter.api.Test;
import umlp.AbstractUMLPTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

public class AbstractDecoratorTest extends AbstractUMLPTest {

  @Test
  public void testGetPackageCreatesPackageOnce() {
    ASTCDCompilationUnit cd = parse("gui/Domain.umlp");
    int packages = cd.getCDDefinition().getCDPackagesList().size();
    AbstractDecorator decorator = new AbstractDecorator(new GlobalExtensionManagement()) {
      @Override
      public void transform(ASTCDCompilationUnit origCD, ASTCDCompilationUnit decoratedCD) {
      }
    };

    ASTCDPackage created = decorator.getPackage(cd, cd, "commands");

    assertSame(created, decorator.getPackage(cd, cd, "commands"));
    assertEquals(packages + 1, cd.getCDDefinition().getCDPackagesList().size());
  }
}
