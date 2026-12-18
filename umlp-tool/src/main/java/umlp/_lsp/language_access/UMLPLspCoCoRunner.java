/* (c) https://github.com/MontiCore/monticore */

package umlp._lsp.language_access;

import de.mclsg.lsp.document_management.DocumentManager;
import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import umlp.UMLPTool;
import umlp._cocos.UMLPCoCos;

public class UMLPLspCoCoRunner extends UMLPLspCoCoRunnerTOP {

  public UMLPLspCoCoRunner(DocumentManager documentManager) {
    super(documentManager);
  }

  /**
   * Uses a new checker for each run, since CoCos such as UMLPCheckCommandUnique collect state
   * while checking a model.
   */
  @Override
  public void runAllCoCos(ASTCDCompilationUnit ast) {
    UMLPCoCos.checkAll(ast);
  }

  @Override
  protected UMLPTool initTool() {
    return new UMLPTool(false);
  }
}
