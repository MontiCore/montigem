/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.symboltable.serialization.JsonParser;
import de.monticore.symboltable.serialization.json.JsonElement;
import de.monticore.symboltable.serialization.json.JsonObject;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Hashes of the types and the members of the domain, to find what changed since the previous run.
 * If a member such as Person.name changes, only the GUI models that use it are generated again.
 * If the type Person itself changes, e.g. its superclass, all GUI models are generated again.
 */
public class DomainSymbolHashes {

  protected final Map<String, String> types = new TreeMap<>();
  protected final Map<String, String> members = new TreeMap<>();

  /** @param symbolFile the content of the .umlpsym file of the domain */
  public void addDomain(String domain, String symbolFile) {
    JsonObject diagram = JsonParser.parseJsonObject(symbolFile);
    addHash(types, domain, printWithout("symbols", diagram));
    addSymbols(domain, diagram);
  }

  protected void addSymbols(String owner, JsonObject scope) {
    for (JsonElement element : scope.getArrayMemberOpt("symbols").orElse(List.of())) {
      JsonObject symbol = element.getAsJsonObject();
      String name = owner + "." + symbol.getStringMember("name");
      if (symbol.getBooleanMemberOpt("isConstructor").orElse(false)) {
        addHash(types, owner, symbol.toString()); // counts as a change of the type
      } else if (isMember(symbol)) {
        addHash(members, name, symbol.toString());
      } else {
        // an empty type has no scope in the file
        JsonObject typeScope = symbol.getObjectMemberOpt("spannedScope").orElseGet(JsonObject::new);
        addHash(types, name,
            printWithout("spannedScope", symbol) + printWithout("symbols", typeScope));
        addSymbols(name, typeScope);
      }
    }
  }

  /**
   * Fields, roles and methods have a type. Everything else counts as a type of the domain, also
   * packages and associations: if they change, all GUI models are generated again.
   */
  protected boolean isMember(JsonObject symbol) {
    return symbol.hasMember("type");
  }

  protected String printWithout(String member, JsonObject object) {
    return object.getMemberNames().stream().filter(name -> !name.equals(member))
        .map(name -> name + ":" + object.getMember(name)).collect(Collectors.joining(","));
  }

  /** Overloaded methods have the same name, so there can be several symbols for it. */
  protected void addHash(Map<String, String> hashes, String name, String symbol) {
    hashes.merge(name, GuiRunFileHelper.hash(symbol), String::concat);
  }

  /** Also true if a type was removed. New types are in {@link #findChangedNames}. */
  public boolean isAnyTypeChanged(DomainSymbolHashes previous) {
    return previous.types.entrySet().stream()
        .anyMatch(type -> !type.getValue().equals(types.get(type.getKey())));
  }

  /** @return new types, and new, changed and removed members, e.g. Dom.Person.name */
  public Set<String> findChangedNames(DomainSymbolHashes previous) {
    Set<String> result = new TreeSet<>(types.keySet());
    result.removeAll(previous.types.keySet());
    result.addAll(members.keySet());
    result.addAll(previous.members.keySet());
    result.removeIf(name -> members.containsKey(name)
        && members.get(name).equals(previous.members.get(name)));
    return result;
  }
}
