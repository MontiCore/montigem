/* (c) https://github.com/MontiCore/monticore */

package umlp._lsp;

import de.monticore.types.mccollectiontypes.types3.MCCollectionSymTypeRelations;
import de.monticore.types3.SymTypeRelations;
import de.monticore.types3.TypeCheck3;
import de.monticore.types3.generics.TypeParameterRelations;
import de.monticore.types3.util.LValueRelations;
import de.monticore.types3.util.OOWithinTypeBasicSymbolsResolver;
import de.monticore.types3.util.TypeContextCalculator;
import de.monticore.types3.util.TypeVisitorOperatorCalculator;
import de.monticore.types3.util.WithinScopeBasicSymbolsResolver;
import de.monticore.types3.util.WithinTypeBasicSymbolsResolver;

import java.util.Stack;

/**
 * TypeCheck3 and its helpers keep their delegates in static fields, which the init() of each
 * language (e.g., CD4CodeTypeCheck3, GUIDSLTypeCheck3) overwrites. A language server context
 * keeps the delegates of its language here and swaps them in while it is open, like its mills.
 */
public class TypeCheck3State {
  protected TypeCheck3State.Delegates own;
  protected final Stack<TypeCheck3State.Delegates> previous = new Stack<>();

  /**
   * Keeps the delegates the given mill initialization sets up and restores the delegates that
   * were set before.
   */
  public void captureFrom(Runnable initMills) {
    Delegates before = Delegates.current();
    initMills.run();
    own = Delegates.current();
    before.apply();
  }

  public void open() {
    previous.push(Delegates.current());
    own.apply();
  }

  /**
   * Keeps re-initializations done while the context was open.
   */
  public void close() {
    own = Delegates.current();
    previous.pop().apply();
  }

  protected static class Delegates {
    protected final TypeCheck3 typeCheck = TypeCheck3Access.current();
    protected final SymTypeRelations symTypeRelations = SymTypeRelationsAccess.current();
    protected final MCCollectionSymTypeRelations collectionRelations = MCCollectionSymTypeRelationsAccess.current();
    protected final LValueRelations lValueRelations = LValueRelationsAccess.current();
    protected final WithinScopeBasicSymbolsResolver withinScopeResolver = WithinScopeBasicSymbolsResolverAccess.current();
    protected final WithinTypeBasicSymbolsResolver withinTypeResolver = WithinTypeBasicSymbolsResolverAccess.current();
    protected final OOWithinTypeBasicSymbolsResolver ooWithinTypeResolver = OOWithinTypeBasicSymbolsResolverAccess.current();
    protected final TypeContextCalculator typeContextCalculator = TypeContextCalculatorAccess.current();
    protected final TypeVisitorOperatorCalculator operatorCalculator = TypeVisitorOperatorCalculatorAccess.current();
    protected final TypeParameterRelations typeParameterRelations = TypeParameterRelationsAccess.current();

    protected static Delegates current() {
      return new Delegates();
    }

    protected void apply() {
      TypeCheck3Access.replace(typeCheck);
      SymTypeRelationsAccess.replace(symTypeRelations);
      MCCollectionSymTypeRelationsAccess.replace(collectionRelations);
      LValueRelationsAccess.replace(lValueRelations);
      WithinScopeBasicSymbolsResolverAccess.replace(withinScopeResolver);
      WithinTypeBasicSymbolsResolverAccess.replace(withinTypeResolver);
      OOWithinTypeBasicSymbolsResolverAccess.replace(ooWithinTypeResolver);
      TypeContextCalculatorAccess.replace(typeContextCalculator);
      TypeVisitorOperatorCalculatorAccess.replace(operatorCalculator);
      TypeParameterRelationsAccess.replace(typeParameterRelations);
    }
  }

  // The delegate fields are protected, so they are accessed from subclasses. The fields are used
  // instead of getDelegate(), which initializes a default delegate or logs an error if none is set.

  protected abstract static class TypeCheck3Access extends TypeCheck3 {
    static TypeCheck3 current() { return delegate; }
    static void replace(TypeCheck3 d) { delegate = d; }
  }

  protected abstract static class SymTypeRelationsAccess extends SymTypeRelations {
    static SymTypeRelations current() { return delegate; }
    static void replace(SymTypeRelations d) { delegate = d; }
  }

  protected abstract static class MCCollectionSymTypeRelationsAccess extends MCCollectionSymTypeRelations {
    static MCCollectionSymTypeRelations current() { return delegate; }
    static void replace(MCCollectionSymTypeRelations d) { delegate = d; }
  }

  protected abstract static class LValueRelationsAccess extends LValueRelations {
    static LValueRelations current() { return delegate; }
    static void replace(LValueRelations d) { delegate = d; }
  }

  protected abstract static class WithinScopeBasicSymbolsResolverAccess extends WithinScopeBasicSymbolsResolver {
    static WithinScopeBasicSymbolsResolver current() { return delegate; }
    static void replace(WithinScopeBasicSymbolsResolver d) { delegate = d; }
  }

  protected abstract static class WithinTypeBasicSymbolsResolverAccess extends WithinTypeBasicSymbolsResolver {
    static WithinTypeBasicSymbolsResolver current() { return delegate; }
    static void replace(WithinTypeBasicSymbolsResolver d) { delegate = d; }
  }

  protected abstract static class OOWithinTypeBasicSymbolsResolverAccess extends OOWithinTypeBasicSymbolsResolver {
    static OOWithinTypeBasicSymbolsResolver current() { return delegate; }
    static void replace(OOWithinTypeBasicSymbolsResolver d) { delegate = d; }
  }

  protected abstract static class TypeContextCalculatorAccess extends TypeContextCalculator {
    static TypeContextCalculator current() { return delegate; }
    static void replace(TypeContextCalculator d) { delegate = d; }
  }

  protected abstract static class TypeVisitorOperatorCalculatorAccess extends TypeVisitorOperatorCalculator {
    static TypeVisitorOperatorCalculator current() { return delegate; }
    static void replace(TypeVisitorOperatorCalculator d) { delegate = d; }
  }

  protected abstract static class TypeParameterRelationsAccess extends TypeParameterRelations {
    static TypeParameterRelations current() { return delegate; }
    static void replace(TypeParameterRelations d) { delegate = d; }
  }
}
