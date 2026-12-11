/* (c) https://github.com/MontiCore/monticore */
package home;

import ittestmodule.ItTestModuleManager;
import ittestmodule.Visitor;
import ittestmodule.test_infrastructure.ItTestModuleMockTestSetup;
import org.junit.jupiter.api.Test;
import testmodule.Person;
import testmodule.TestModuleManager;
import umlp.test_rte.ClientSetup;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A page with a list of a module class (List&lt;Person&gt;) must be notified
 * when an object of the class is added or deleted, like a page with a list of an app class (List&lt;Visitor&gt;).
 * This holds for changes made by the client that shows the page and for changes made by another client.
 * Each test for the module class has a control for the app class.
 * <p>
 * In Java, notifyPersonsObservers() is empty (JSweet adds the Angular updates), so the tests count its calls.
 */
public class PersonListPageTest extends ItTestModuleMockTestSetup {

  public PersonListPageTest() {
    super(ClientSetup.of(2));
  }

  /**
   * A page that counts how often its lists are reported as changed
   */
  static class CountingPersonListPage extends PersonListPage {
    int personsChanged = 0;
    int visitorsChanged = 0;

    @Override
    public void notifyPersonsObservers() {
      super.notifyPersonsObservers();
      personsChanged++;
    }

    @Override
    public void notifyVisitorsObservers() {
      super.notifyVisitorsObservers();
      visitorsChanged++;
    }
  }

  /**
   * Opens the page on the active client
   */
  protected CountingPersonListPage openPage() {
    CountingPersonListPage page = new CountingPersonListPage();
    page.init();
    return page;
  }

  // ---------------------------------------------------------------------------------------------
  // changes made by the client that shows the page
  // ---------------------------------------------------------------------------------------------

  /**
   * Control: the page is notified about added objects of an app class
   */
  @Test
  public void notifiedAboutAddedVisitor() {
    getClients(0).activate();
    CountingPersonListPage page = openPage();
    int before = page.visitorsChanged;

    ItTestModuleManager.visitorBuilder().name("Grace").visits(1).build();

    assertTrue(ItTestModuleManager.getVisitorList().stream().anyMatch(v -> "Grace".equals(v.getName())),
        "The visitor was not created");
    assertTrue(page.visitorsChanged > before, "The page was not notified about the added visitor");
  }

  /**
   * The page is notified about added objects of a module class
   */
  @Test
  public void notifiedAboutAddedPerson() {
    getClients(0).activate();
    CountingPersonListPage page = openPage();
    int before = page.personsChanged;

    TestModuleManager.personBuilder().name("Ada").build();

    // the person exists, ...
    assertTrue(TestModuleManager.getPersonList().stream().anyMatch(p -> "Ada".equals(p.getName())),
        "The person was not created");
    // ... but the page must be notified as well
    assertTrue(page.personsChanged > before, "The page was not notified about the added person: it does not "
        + "observe TestModuleManager");
  }

  /**
   * Control: the page is notified about deleted objects of an app class
   */
  @Test
  public void notifiedAboutDeletedVisitor() {
    getClients(0).activate();
    Visitor visitor = ItTestModuleManager.visitorBuilder().name("Grace").visits(1).build().get();
    CountingPersonListPage page = openPage();
    int before = page.visitorsChanged;

    ItTestModuleManager.deleteVisitor(visitor.getGemId());

    assertFalse(ItTestModuleManager.getVisitorList().stream().anyMatch(v -> "Grace".equals(v.getName())),
        "The visitor was not deleted");
    assertTrue(page.visitorsChanged > before, "The page was not notified about the deleted visitor");
  }

  /**
   * The page is notified about deleted objects of a module class
   */
  @Test
  public void notifiedAboutDeletedPerson() {
    getClients(0).activate();
    Person person = TestModuleManager.personBuilder().name("Ada").build().get();
    CountingPersonListPage page = openPage();
    int before = page.personsChanged;

    TestModuleManager.deletePerson(person.getGemId());

    assertFalse(TestModuleManager.getPersonList().stream().anyMatch(p -> "Ada".equals(p.getName())),
        "The person was not deleted");
    assertTrue(page.personsChanged > before, "The page was not notified about the deleted person");
  }

  // ---------------------------------------------------------------------------------------------
  // changes made by another client (they reach the page via the server)
  // ---------------------------------------------------------------------------------------------

  /**
   * Control: the page is notified about objects of an app class that another client adds and deletes
   */
  @Test
  public void notifiedAboutVisitorOfOtherClient() {
    getClients(0).activate();
    CountingPersonListPage page = openPage();
    int beforeAdd = page.visitorsChanged;

    getClients(1).activate();
    Visitor visitor = ItTestModuleManager.visitorBuilder().name("Grace").visits(1).build().get();

    getClients(0).activate();
    assertTrue(ItTestModuleManager.visitorOpt(visitor.getGemId()).isPresent(),
        "The visitor of the other client is unknown");
    assertTrue(page.visitorsChanged > beforeAdd,
        "The page was not notified about the visitor added by the other client");
    int beforeDelete = page.visitorsChanged;

    getClients(1).activate();
    ItTestModuleManager.deleteVisitor(visitor.getGemId());

    getClients(0).activate();
    assertTrue(page.visitorsChanged > beforeDelete,
        "The page was not notified about the visitor deleted by the other client");
  }

  /**
   * The page is notified about objects of a module class that another client adds and deletes
   */
  @Test
  public void notifiedAboutPersonOfOtherClient() {
    getClients(0).activate();
    CountingPersonListPage page = openPage();
    int beforeAdd = page.personsChanged;

    getClients(1).activate();
    Person person = TestModuleManager.personBuilder().name("Ada").build().get();

    getClients(0).activate();
    assertTrue(TestModuleManager.personOpt(person.getGemId()).isPresent(),
        "The person of the other client is unknown");
    assertTrue(page.personsChanged > beforeAdd,
        "The page was not notified about the person added by the other client");
    int beforeDelete = page.personsChanged;

    getClients(1).activate();
    TestModuleManager.deletePerson(person.getGemId());

    getClients(0).activate();
    assertTrue(page.personsChanged > beforeDelete,
        "The page was not notified about the person deleted by the other client");
  }
}
