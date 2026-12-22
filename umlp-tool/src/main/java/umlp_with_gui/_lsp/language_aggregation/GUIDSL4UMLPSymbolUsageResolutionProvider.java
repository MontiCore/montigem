/* (c) https://github.com/MontiCore/monticore */

package umlp_with_gui._lsp.language_aggregation;

import de.mclsg.PositionUtils;
import de.mclsg.lsp.document_management.DocumentInformation;
import de.mclsg.parser.MatchedToken;
import de.monticore.expressions.commonexpressions._ast.ASTCallExpression;
import de.monticore.expressions.commonexpressions._ast.ASTFieldAccessExpression;
import de.monticore.expressions.commonexpressions._visitor.CommonExpressionsVisitor2;
import de.monticore.guidsl.GUIDSLMill;
import de.monticore.guidsl._ast.ASTGUICompilationUnit;
import de.monticore.guidsl._ast.ASTGUINamedArg;
import de.monticore.guidsl._lsp.GUIDSLSymbolUsageResolutionProvider;
import de.monticore.guidsl._visitor.GUIDSLTraverser;
import de.monticore.guidsl._visitor.GUIDSLVisitor2;
import de.monticore.symboltable.ISymbol;
import de.monticore.types3.TypeCheck3;
import umlp_with_gui._lsp.language_aggregation.language_access.CDRoleSymbol2VariableSymbolAdapter;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Additionally finds the symbols of names that name-based resolution in the enclosing scope cannot find:
 * <ul>
 *   <li>the field, method or association role accessed on an expression, e.g., {@code someAttribute} in
 *   {@code c.someAttribute}, {@code someMethod} in {@code c.someMethod()} or {@code someRole} in {@code c.someRole}. These are only visible in the type of the expression
 *   they are accessed on, which is calculated by TypeCheck3.</li>
 *   <li>the parameter of the used component a named argument refers to, e.g., the first {@code value}
 *   in {@code @GemText(value = value)}. This parameter is in the scope of the component's declaration.</li>
 * </ul>
 */
public class GUIDSL4UMLPSymbolUsageResolutionProvider extends GUIDSLSymbolUsageResolutionProvider {

  @Override
  public List<ISymbol> getSymbols(DocumentInformation information, MatchedToken token) {
    return findUsage(information, token)
        .flatMap(UsageFinder::getSymbol)
        .map(List::of)
        .orElseGet(() -> super.getSymbols(information, token));
  }

  @Override
  public Object getResolutionKey(DocumentInformation information, MatchedToken token) {
    // The accessed expression and the used component are not part of the key for name-based resolution
    return findUsage(information, token)
        .<Object>map(usage -> token)
        .orElseGet(() -> super.getResolutionKey(information, token));
  }

  protected Optional<UsageFinder> findUsage(DocumentInformation information, MatchedToken token) {
    // Only an AST without parse errors has a symbol table, which the lookups below require
    if (!information.parseErrors.isEmpty()) {
      return Optional.empty();
    }
    UsageFinder finder = new UsageFinder(token);
    GUIDSLTraverser traverser = GUIDSLMill.traverser();
    traverser.add4CommonExpressions(finder);
    traverser.add4GUIDSL(finder);
    AtomicReference<Optional<UsageFinder>> res = new AtomicReference<>(Optional.empty());
    information.syncAccessArtifactScope(scope -> {
      if (scope.isPresent()) {
        ((ASTGUICompilationUnit) information.ast).accept(traverser);
        res.set(Optional.of(finder).filter(UsageFinder::isFound));
      }
    });
    return res.get();
  }

  protected static class UsageFinder implements CommonExpressionsVisitor2, GUIDSLVisitor2 {
    protected final MatchedToken token;
    protected ASTGUINamedArg namedArg;
    protected ASTFieldAccessExpression access;
    protected ASTCallExpression call;

    protected UsageFinder(MatchedToken token) {
      this.token = token;
    }

    @Override
    public void visit(ASTGUINamedArg node) {
      if (node.getName().equals(token.token.getText())
          && PositionUtils.toRange(node).map(r -> r.getStart().equals(token.range.getStart())).orElse(false)) {
        namedArg = node;
      }
    }

    @Override
    public void visit(ASTFieldAccessExpression node) {
      if (node.getName().equals(token.token.getText())
          && PositionUtils.toRange(node).map(r -> r.getEnd().equals(token.range.getEnd())).orElse(false)) {
        access = node;
      }
    }

    @Override
    public void endVisit(ASTCallExpression node) {
      if (access != null && node.getExpression() == access) {
        call = node;
      }
    }

    protected boolean isFound() {
      return namedArg != null || access != null;
    }

    protected Optional<ISymbol> getSymbol() {
      if (namedArg != null) {
        return namedArg.isPresentNameSymbol() ? Optional.of(namedArg.getNameSymbol()) : Optional.empty();
      }
      if (call != null) {
        // The method is selected from the overloads by the arguments of the call,
        // the calculated type of the call's expression is cached afterward
        TypeCheck3.typeOf(call);
      }
      // The definition of a role is the role, not its adapter
      return TypeCheck3.typeOf(access).getSourceInfo().getSourceSymbol()
          .map(s -> s instanceof CDRoleSymbol2VariableSymbolAdapter adapter ? adapter.getAdaptee() : s);
    }
  }
}
