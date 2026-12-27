/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DomainSymbolHashesTest {

  private static final String NAME = createField("name", "String");
  private static final String GET_NAME = "{'name':'getName','type':'String',"
      + "'spannedScope':{'symbols':[{'name':'locale','type':'Locale'}]}}";

  private final DomainSymbolHashes previous = hash("'isClass':true", NAME, GET_NAME);

  @Test
  public void changedMembers() {
    assertChangedNames(Set.of(), hash("'isClass':true", NAME, GET_NAME));
    assertChangedNames(Set.of("Dom.Person.name"),
        hash("'isClass':true", createField("name", "int"), GET_NAME));
    assertChangedNames(Set.of("Dom.Person.name", "Dom.Person.age"),
        hash("'isClass':true", createField("age", "String"), GET_NAME));
  }

  @Test
  public void aParameterBelongsToItsMethod() {
    assertChangedNames(Set.of("Dom.Person.getName"),
        hash("'isClass':true", NAME, GET_NAME.replace("Locale", "int")));
  }

  @Test
  public void changedTypes() {
    assertTrue(hash("'isInterface':true", NAME, GET_NAME).isAnyTypeChanged(previous));
    assertTrue(new DomainSymbolHashes().isAnyTypeChanged(previous)); // removed
    assertTrue(hash("'isClass':true", NAME, GET_NAME,
        "{'name':'Person','isConstructor':true}").isAnyTypeChanged(previous));
    assertFalse(previous.isAnyTypeChanged(new DomainSymbolHashes())); // new, so no model uses it
    assertEquals(Set.of("Dom", "Dom.Person", "Dom.Person.name", "Dom.Person.getName"),
        previous.findChangedNames(new DomainSymbolHashes()));
  }

  @Test
  public void changedSuperTypeOfAnEmptyType() {
    DomainSymbolHashes before = new DomainSymbolHashes();
    before.addDomain("Dom", "{\"symbols\":[{\"name\":\"Named\",\"superTypes\":[\"Entity\"]}]}");
    DomainSymbolHashes after = new DomainSymbolHashes();
    after.addDomain("Dom", "{\"symbols\":[{\"name\":\"Named\"}]}");
    assertTrue(after.isAnyTypeChanged(before));
  }

  private void assertChangedNames(Set<String> names, DomainSymbolHashes current) {
    assertFalse(current.isAnyTypeChanged(previous));
    assertEquals(names, current.findChangedNames(previous));
  }

  private static String createField(String name, String type) {
    return "{'name':'" + name + "','type':'" + type + "'}";
  }

  private static DomainSymbolHashes hash(String person, String... members) {
    DomainSymbolHashes result = new DomainSymbolHashes();
    result.addDomain("Dom", ("{'name':'Dom','symbols':[{'name':'Person'," + person
        + ",'spannedScope':{'symbols':[" + String.join(",", members) + "]}}]}")
        .replace('\'', '"'));
    return result;
  }
}
