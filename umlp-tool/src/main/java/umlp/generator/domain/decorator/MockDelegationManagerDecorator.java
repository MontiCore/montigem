/* (c) https://github.com/MontiCore/monticore */
package umlp.generator.domain.decorator;

import de.monticore.cdbasis._ast.ASTCDClass;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import de.monticore.generating.templateengine.StringHookPoint;
import de.monticore.symbols.basicsymbols._symboltable.DiagramSymbol;

import java.util.ArrayList;
import java.util.LinkedHashSet;

/**
 * The mock counterpart of {@link DelegationManagerDecorator} and {@link ClientDelegationManagerDecorator}:
 * for each CD that the domain extends (e.g., the domain of a module), it generates a mock manager that extends the
 * mock of the extended CD and knows the subclasses of the domain, e.g.,
 * {@code TestModule4ItTestModuleMock extends TestModuleMock}: {@code TestModuleManager.getPersonList()} also
 * contains the {@code Visitor}s of {@code ItTestModule}.
 * <p>
 * {@code <Domain>Mock.init()} initializes these mocks (cf. {@link ManagerMockDecorator}). They take their gemIds
 * from the mock of the domain, so the gemIds of the objects of all domains are unique, as they are with a database.
 */
public class MockDelegationManagerDecorator extends ClientDelegationManagerDecorator {

  public MockDelegationManagerDecorator(GlobalExtensionManagement glex) {
    super(glex);
  }

  /**
   * @return the name of the mock that delegates for the extended CD, e.g., TestModule4ItTestModuleMock
   */
  public static String getDelegationMockName(String extendedCDName, String domainName) {
    return extendedCDName + "4" + domainName + ManagerMockDecorator.SUFFIX;
  }

  @Override
  protected String getDelegationManagerName(DiagramSymbol parentCD) {
    return getDelegationMockName(parentCD.getName(), this.origCDName);
  }

  @Override
  protected String getSuperManagerName(DiagramSymbol parentCD) {
    return parentCD.getName() + ManagerMockDecorator.SUFFIX;
  }

  @Override
  protected ASTCDClass createManagerClasses(DiagramSymbol parentCD, LinkedHashSet<DiagramSymbol> extendingCDs) {
    ASTCDClass delegationManagerClass = super.createManagerClasses(parentCD, extendingCDs);

    // mocks are not transpiled (cf. ManagerMockDecorator)
    glex.replaceTemplate("cd2java.Annotations", delegationManagerClass,
        new StringHookPoint("@jsweet.lang.Erased"));

    // one gemId counter for the objects of all domains
    getCD4C().addMethod(delegationManagerClass, "umlp.delegationmanager.MockDelegatedGetFreeGemId",
        this.origCDName + ManagerDecorator.SUFFIX);

    return delegationManagerClass;
  }

  @Override
  protected void addManagerInit(ASTCDClass delegationManagerClass, String extendedCDName,
                                String delegationManagerName) {
    getCD4C().addMethod(delegationManagerClass, getInitTemplate(), extendedCDName, delegationManagerName,
        new ArrayList<>());
  }

  @Override
  protected String getInitTemplate() {
    return "umlp.managermock.Init";
  }
}
