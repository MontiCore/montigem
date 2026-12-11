/* (c) https://github.com/MontiCore/monticore */
package umlp.decorator.domain;

import de.monticore.cd.methodtemplates.CD4C;
import de.monticore.cd4code.CD4CodeMill;
import de.monticore.cd4codebasis._ast.ASTCDMethod;
import de.monticore.cdbasis._ast.ASTCDClass;
import de.monticore.cdinterfaceandenum._ast.ASTCDInterface;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import org.junit.jupiter.api.Test;
import umlp.generator.AbstractDecorator;
import umlp.generator.domain.decorator.DiagramObserverDecorator;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The observers of a class diagram that extends other class diagrams (e.g., of modules): TransitiveExtension imports
 * Extension.*, which imports Base.* and Other.Bar
 */
public class DiagramObserverDecoratorExtensionTest extends DecoratorTest {

  @Override
  protected AbstractDecorator getDecorator(GlobalExtensionManagement glex) {
    return new DiagramObserverDecorator(glex);
  }

  @Override
  protected String getModel() {
    return "cdimports/TransitiveExtension.umlp";
  }

  @Override
  protected List<String> getImportedModels() {
    return List.of("cdimports/Base.umlp", "cdimports/Other.umlp", "cdimports/Extension.umlp");
  }

  @Test
  public void checkObserverObservesOwnDomainOnly() {
    ASTCDInterface ast = getInterfaceByName("TransitiveExtensionObserver");
    assertAll(
            () -> assertFalse(ast.isPresentCDExtendUsage(), "no super interfaces"),
            () -> assertEquals(List.of("notifyQuxAdded", "notifyQuxDeleted", "maybeNotifyQuxAdded",
                    "maybeNotifyQuxDeleted", "getScope"),
                ast.getCDMethodList().stream().map(ASTCDMethod::getName).toList())
    );
  }

  @Test
  public void checkFullObserverExtendsObserversOfAllExtendedCDs() {
    ASTCDInterface ast = getInterfaceByName("TransitiveExtensionFullObserver");
    assertAll(
            () -> assertEquals(List.of("TransitiveExtensionObserver", "ExtensionObserver", "BaseObserver",
                    "OtherObserver"),
                ast.getCDExtendUsage().getSuperclassList().stream()
                    .map(t -> CD4CodeMill.prettyPrint(t, false)).toList()),
            // overrides the default getScope methods of the super interfaces
            () -> assertEquals(List.of("getScope"),
                ast.getCDMethodList().stream().map(ASTCDMethod::getName).toList())
    );
  }

  @Test
  public void checkEmptyFullObserverImplementsNotifyMethodsOfAllExtendedCDs() {
    ASTCDClass ast = getClassByName("EmptyTransitiveExtensionFullObserver");
    assertAll(
            () -> hasSuperInterface(ast, "TransitiveExtensionFullObserver"),
            () -> assertEquals(List.of("notifyQuxAdded", "notifyQuxDeleted", "notifyBazAdded", "notifyBazDeleted",
                    "notifyFooAdded", "notifyFooDeleted", "notifyBarAdded", "notifyBarDeleted"),
                ast.getCDMethodList().stream().map(ASTCDMethod::getName).toList()),
            // classes of extended CDs are imported, not qualified (JSweet)
            () -> assertEquals("Baz", CD4CodeMill.prettyPrint(
                getMethod(ast, "notifyBazAdded").getCDParameter(0).getMCType(), false)),
            () -> assertEquals("Foo", CD4CodeMill.prettyPrint(
                getMethod(ast, "notifyFooAdded").getCDParameter(0).getMCType(), false)),
            () -> assertEquals("Bar", CD4CodeMill.prettyPrint(
                getMethod(ast, "notifyBarAdded").getCDParameter(0).getMCType(), false)),
            () -> assertTrue(getImports(ast).containsAll(List.of("extension.Baz", "base.Foo", "other.Bar")),
                "imports " + getImports(ast))
    );
  }

  protected List<String> getImports(ASTCDClass ast) {
    return CD4C.getInstance().getImportList(ast).stream()
        .map(i -> i.getMCQualifiedName().getQName()).toList();
  }

  @Test
  public void testGeneratedCode() {
    generateAndCheckCode(getInterfaceByName("TransitiveExtensionObserver"));
    generateAndCheckCode(getInterfaceByName("TransitiveExtensionFullObserver"));
    generateAndCheckCode(getClassByName("EmptyTransitiveExtensionFullObserver"));
  }

  protected ASTCDMethod getMethod(ASTCDClass ast, String name) {
    return ast.getCDMethodList().stream().filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
  }
}
