/* (c) https://github.com/MontiCore/monticore */

package umlp._lsp;

import de.mclsg.lsp.ISymbolUsageResolutionProvider;
import de.mclsg.lsp.document_management.DocumentManager;
import de.mclsg.lsp.modelpath.multiproject.ProjectLayout;
import de.mclsg.lsp.util.LanguageServerContext;
import de.monticore.cd4analysis._lsp.features.code_action.CollapseHierarchyCodeActionStrategy;
import de.monticore.cd4analysis._lsp.features.code_action.ExtractSuperClassCodeActionStrategy;
import de.monticore.cd4analysis._lsp.features.code_action.PullUpFieldCodeActionStrategy;
import de.monticore.cd4analysis._lsp.features.code_action.UnfoldByAttributesStrategy;
import de.monticore.io.paths.MCPath;
import umlp._lsp.features.code_action.UMLPCodeActionProvider;
import umlp._lsp.language_access.UMLPScopeManager;

public class UMLPLanguageServer extends UMLPLanguageServerTOP{
  public UMLPLanguageServer(DocumentManager documentManager, ProjectLayout layout, UMLPScopeManager scopeManager, ISymbolUsageResolutionProvider symbolUsageResolutionProvider) {
    super(documentManager, layout, scopeManager, symbolUsageResolutionProvider);

    UMLPCodeActionProvider codeActionProvider = new UMLPCodeActionProvider(documentManager, languageAccess.getPrettyPrinter().orElseThrow());
    codeActionProvider.addCodeActionStrategy(new PullUpFieldCodeActionStrategy(documentManager, symbolUsageResolutionProvider, languageAccess.getPrettyPrinter().orElseThrow()));
    codeActionProvider.addCodeActionStrategy(new ExtractSuperClassCodeActionStrategy(documentManager, languageAccess.getPrettyPrinter().orElseThrow()));
    codeActionProvider.addCodeActionStrategy(new CollapseHierarchyCodeActionStrategy(documentManager, languageAccess.getPrettyPrinter().orElseThrow(), symbolUsageResolutionProvider));
    codeActionProvider.addCodeActionStrategy(new UnfoldByAttributesStrategy(documentManager, languageAccess.getPrettyPrinter().orElseThrow()));
    textDocumentService.register(codeActionProvider);
  }

  @Override
  protected UMLPLanguageServerContext initContext() {
    return new UMLPLanguageServerContext(this) {
      // set in initMills, which the super constructor calls
      protected TypeCheck3State typeCheck;

      @Override
      protected void initMills() {
        typeCheck = new TypeCheck3State();
        typeCheck.captureFrom(super::initMills);
      }

      @Override
      protected LanguageServerContext _noLockOpen() {
        LanguageServerContext res = super._noLockOpen();
        typeCheck.open();
        return res;
      }

      @Override
      public void _noLockClose() {
        typeCheck.close();
        super._noLockClose();
      }
    };
  }
}
