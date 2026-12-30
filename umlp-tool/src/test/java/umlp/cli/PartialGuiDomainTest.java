/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.generating.templateengine.StringHookPoint;
import de.monticore.gradle.common.GradleLog;
import de.monticore.guidsl.GUIDSLMill;
import de.monticore.symboltable.ISymbol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import umlp.UMLPTool;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Changes of the domain Dom. In most tests, the page Other uses an attribute of it. */
public class PartialGuiDomainTest extends AbstractPartialGuiTest {

  @BeforeEach
  public void useDomain() {
    domains = List.of("Dom");
  }

  @Test
  public void onlyTheModelsThatUseAChangedMember() throws Throwable {
    writePerson(attribute("name", "java.lang.String"));
    useInOther("Dom.Person p", "p.name");
    // Box uses the type, but not the attribute
    edit("gui/ui/Box.gui", "String title", "String title, Dom.Person p = null");
    assertEquals(ALL, runAndCompareWithFullRun());
    writePerson(attribute("age", "java.lang.String"), attribute("name", "java.lang.String"));
    assertEquals(Set.of(), runAndCompareWithFullRun());
    writePerson(attribute("age", "java.lang.Integer"), attribute("name", "java.lang.String"));
    assertEquals(Set.of(), runAndCompareWithFullRun());
    writePerson(attribute("name", "java.lang.CharSequence"));
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
    writePerson();
    assertRunFailsWithOneError();
    writePerson(attribute("name", "java.lang.CharSequence"));
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  @Test
  public void aChangedTypeOfAnAttribute() throws IOException {
    writePerson(attribute("flag", "java.lang.String"));
    useInOther("Dom.Person p", "p.flag == null ? \"a\" : \"b\"");
    assertEquals(ALL, runAndCompareWithFullRun());
    assertTrue(isInOutputs("getFlag()"));
    writePerson(attribute("flag", "java.lang.Boolean"));
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
    assertTrue(isInOutputs("isFlag()"));
  }

  @Test
  public void aChangedAttributeOfTheSuperclass() throws IOException {
    generateDomain("Dom", "class Person { String name; } class Item extends Person { }");
    useInOther("Dom.Item i", "i.name");
    assertEquals(ALL, runAndCompareWithFullRun());
    generateDomain("Dom", "class Person { CharSequence name; } class Item extends Person { }");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
  }

  @Test
  public void aChangedCardinalityOfARole() throws IOException {
    String domain = "class Person { } class Item { } association Person -> (item) Item ";
    generateDomain("Dom", domain + "[1];");
    useInOther("Dom.Person p", "p.item == null ? \"a\" : \"b\"");
    assertEquals(ALL, runAndCompareWithFullRun());
    generateDomain("Dom", domain + "[1];");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    generateDomain("Dom", domain + "[*];");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
  }

  @Test
  public void twoDomains() throws IOException {
    domains = List.of("Dom", "Shop");
    generateDomain("Dom", "class Person { String name; }");
    generateDomain("Shop", "class Item { String label; }");
    useInOther("Shop.Item i", "i.label");
    assertEquals(ALL, runAndCompareWithFullRun());
    generateDomain("Dom", "class Person { CharSequence name; }");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    generateDomain("Shop", "class Item { CharSequence label; }");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
  }

  /** It works in a full run, because Box loads the domain. A partial run may only load Other. */
  @Test
  public void anImportWithAWrongCase() throws IOException {
    generateDomain("Dom", "class Person { String name; }");
    edit("gui/ui/Box.gui", "String title", "String title, Dom.Person p = null");
    edit("gui/app/Other.gui", "import ui.Leaf;", "import ui.Leaf;\nimport dom.Person;");
    useInOther("Person p", "p.name");
    assertEquals(ALL, runAndCompareWithFullRun());
    edit("gui/app/Other.gui", "p.name", "\"z\"");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
  }

  @Test
  public void everythingAfterAChangedTag() throws IOException {
    writePerson(attribute("name", "java.lang.String"));
    assertEquals(ALL, runAndCompareWithFullRun());
    write("domain/Dom.tags", "/* c */\ntags Dom {\n  tag Dom.Person.name with derived;\n}\n");
    assertEquals(ALL, runAndCompareWithFullRun());
    write("domain/Dom.tags", "/* c */\ntags Dom {\n  tag Dom.Person with singleton;\n}\n");
    assertEquals(ALL, runAndCompareWithFullRun());
    assertEquals(Set.of(), runAndCompareWithFullRun());
  }

  /** The symbol file nests the types of a package. */
  @Test
  public void typesInAPackage() throws IOException {
    generateDomain("Dom", "class Person { } package x { class Item { String label; } }");
    useInOther("Dom.x.Item i", "i.label");
    assertEquals(ALL, runAndCompareWithFullRun());
    generateDomain("Dom", "class Person { } package x { class Item { String label; int age; } }");
    assertEquals(Set.of(), runAndCompareWithFullRun());
    generateDomain("Dom", "class Person { } package x { class Item { CharSequence label; } }");
    assertEquals(Set.of("Other"), runAndCompareWithFullRun());
    generateDomain("Dom",
        "class Person { } package x { class Item extends Person { CharSequence label; } }");
    assertEquals(ALL, runAndCompareWithFullRun());
  }

  /** The template prints all members of Person, also those that no model uses. */
  @Test
  public void everythingWithTemplatesOfAModule() throws IOException {
    moduleArguments = List.of("-m", "umlp.cli.PersonModule");
    writePerson(attribute("name", "java.lang.String"));
    assertEquals(ALL, runAndCompareWithFullRun());
    assertTrue(isInOutputs("Person has name"));
    writePerson(attribute("age", "java.lang.String"));
    assertEquals(ALL, runAndCompareWithFullRun());
  }

  public static class PersonMembers extends StringHookPoint {
    public PersonMembers() {
      super("// Person has " + GUIDSLMill.globalScope().resolveOOType("Dom.Person").orElseThrow()
          .getFieldList().stream().map(ISymbol::getName).collect(Collectors.joining(",")));
    }
  }

  protected void useInOther(String parameter, String text) throws IOException {
    edit("gui/app/Other.gui", "Other()", "Other(" + parameter + ")");
    edit("gui/app/Other.gui", "\"y\"", text);
  }

  protected boolean isInOutputs(String text) throws IOException {
    return readOutputs().values().stream().anyMatch(output -> output.contains(text));
  }

  /** Lets the tool write the symbol file. {@link #writePerson} writes a shorter one by hand. */
  protected void generateDomain(String name, String content) throws IOException {
    write("model/" + name + ".umlp", "umlp " + name + " { " + content + " }\n");
    GradleLog.init();
    String out = dir.resolve("domainOut").toString();
    new UMLPTool().run(new String[]{"-i", dir.resolve("model/" + name + ".umlp").toString(),
        "-so", "-s", dir.resolve("domain").toString(), "-o", out, "-r", out});
    assertTrue(Files.exists(dir.resolve("domain/" + name + ".umlpsym")));
  }

  protected void writePerson(String... attributes) throws IOException {
    write("domain/Dom.umlpsym", "{\"name\":\"Dom\",\"symbols\":[{"
        + "\"kind\":\"de.monticore.cdbasis._symboltable.CDTypeSymbol\",\"name\":\"Person\","
        + "\"fullName\":\"Dom.Person\",\"packageName\":\"Dom\",\"isClass\":true,"
        + "\"spannedScope\":{\"symbols\":[" + String.join(",", attributes) + "]}}]}");
  }

  protected String attribute(String name, String type) {
    return "{\"kind\":\"de.monticore.symbols.oosymbols._symboltable.FieldSymbol\","
        + "\"name\":\"" + name + "\",\"fullName\":\"Dom.Person." + name + "\","
        + "\"packageName\":\"Dom\",\"isPublic\":true,\"type\":{"
        + "\"kind\":\"de.monticore.types.check.SymTypeOfObject\",\"objName\":\"" + type + "\"}}";
  }
}
