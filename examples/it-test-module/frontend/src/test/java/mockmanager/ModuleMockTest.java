/* (c) https://github.com/MontiCore/monticore */
package mockmanager;

import ittestmodule.ItTestModuleManager;
import ittestmodule.TestModule4ItTestModuleMock;
import ittestmodule.Visitor;
import ittestmodule.test_infrastructure.ItTestModuleMockTestSetup;
import org.junit.jupiter.api.Test;
import testmodule.Person;
import testmodule.TestModuleManager;
import umlp.test_rte.ClientSetup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The mock manager of an app (ItTestModuleMock) initializes the manager of its module like the database manager
 * (ItTestModuleManagerImpl) does: with a mock that knows the subclasses of the app (Visitor extends Person).
 */
public class ModuleMockTest extends ItTestModuleMockTestSetup {

  public ModuleMockTest() {
    super(ClientSetup.of(1));
  }

  /**
   * The manager of the module is the delegating mock, not the plain mock of the module
   */
  @Test
  public void initializesMockOfModule() {
    getBackend().activate();
    assertInstanceOf(TestModule4ItTestModuleMock.class, TestModuleManager.getSingleton());
  }

  /**
   * The manager of the module also returns the objects of app classes that extend module classes
   */
  @Test
  public void moduleManagerKnowsSubclassesOfApp() {
    getBackend().activate();
    Visitor visitor = ItTestModuleManager.visitorBuilder().name("Grace").visits(1).build().get();

    assertTrue(TestModuleManager.getPersonList().stream().anyMatch(p -> p.getGemId() == visitor.getGemId()),
        "The persons do not contain the visitor");
    assertTrue(TestModuleManager.personOpt(visitor.getGemId()).isPresent(),
        "The visitor is not found as a person");
  }

  /**
   * The objects of the module and of the app get different gemIds, as they do with a database
   */
  @Test
  public void gemIdsAreUniqueAcrossDomains() {
    getBackend().activate();
    Person person = TestModuleManager.personBuilder().name("Ada").build().get();
    Visitor visitor = ItTestModuleManager.visitorBuilder().name("Grace").visits(1).build().get();

    assertNotEquals(person.getGemId(), visitor.getGemId(), "The person and the visitor have the same gemId");
    assertEquals("Ada", TestModuleManager.personOpt(person.getGemId()).get().getName());
    assertEquals("Grace", TestModuleManager.personOpt(visitor.getGemId()).get().getName());
  }
}
