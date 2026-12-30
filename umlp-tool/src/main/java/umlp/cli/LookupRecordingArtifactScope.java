/* (c) https://github.com/MontiCore/monticore */
package umlp.cli;

import de.monticore.guidsl.GUIDSLMill;
import de.monticore.guidsl._symboltable.GUIDSLArtifactScope;
import de.monticore.guidsl._symboltable.IGUIDSLArtifactScope;
import de.monticore.symboltable.ImportStatement;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The scope of a GUI model that remembers which names the model looks for in other models. */
public class LookupRecordingArtifactScope extends GUIDSLArtifactScope {

  protected final Set<String> searchedNames = new HashSet<>();

  /** Every search that leaves the model comes through here, also if it finds nothing. */
  @Override
  public Set<String> calculateQualifiedNames(String name, String packageName,
                                             List<ImportStatement> imports) {
    Set<String> result = super.calculateQualifiedNames(name, packageName, imports);
    searchedNames.addAll(result);
    return result;
  }

  public Set<String> getSearchedNames() {
    Set<String> result = new HashSet<>(searchedNames);
    // the generators look for the imports directly in the global scope
    getImportsList().forEach(i -> result.add(i.getStatement()));
    return result;
  }

  /** Creates these scopes for all models. */
  public static class Mill extends GUIDSLMill {
    @Override
    protected IGUIDSLArtifactScope _artifactScope() {
      return new LookupRecordingArtifactScope();
    }
  }
}
