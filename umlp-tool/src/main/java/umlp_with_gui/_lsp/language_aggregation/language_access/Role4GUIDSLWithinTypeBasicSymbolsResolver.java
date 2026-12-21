/* (c) https://github.com/MontiCore/monticore */

package umlp_with_gui._lsp.language_aggregation.language_access;

import de.monticore.cdassociation._symboltable.ICDAssociationScope;
import de.monticore.symbols.basicsymbols._symboltable.IBasicSymbolsScope;
import de.monticore.symbols.basicsymbols._symboltable.VariableSymbol;
import de.monticore.symboltable.modifiers.AccessModifier;
import de.monticore.types3.util.OOWithinTypeBasicSymbolsResolver;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Additionally resolves the roles of the associations of a domain class as its variables,
 * e.g., {@code c.someRole} for {@code association SomeClass -> (someRole) OtherClass}.
 * The GUI models of the language server use the symbols of the domain models instead of their symbol files,
 * in which the roles are fields (see RoleSymbolDeSer).
 */
public class Role4GUIDSLWithinTypeBasicSymbolsResolver extends OOWithinTypeBasicSymbolsResolver {

  /**
   * Must be called while the language server context of the GUIDSL is open, which keeps this delegate.
   */
  public static void init() {
    setDelegate(new Role4GUIDSLWithinTypeBasicSymbolsResolver());
  }

  @Override
  protected Optional<VariableSymbol> resolveVariableLocally(IBasicSymbolsScope scope, String name,
                                                            AccessModifier accessModifier,
                                                            Predicate<VariableSymbol> predicate) {
    Optional<VariableSymbol> variable = super.resolveVariableLocally(scope, name, accessModifier, predicate);
    if (variable.isPresent() || !(scope instanceof ICDAssociationScope)) {
      return variable;
    }
    return ((ICDAssociationScope) scope).resolveCDRoleLocallyMany(false, name, AccessModifier.ALL_INCLUSION, r -> true)
        .stream()
        .<VariableSymbol>map(CDRoleSymbol2VariableSymbolAdapter::new)
        .filter(predicate)
        .findFirst();
  }
}
