package umlp.generator.gui.coco;

import de.monticore.expressions.commonexpressions._ast.ASTMinusPrefixExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTExpression;
import de.monticore.expressions.expressionsbasis._ast.ASTLiteralExpression;
import de.monticore.guidsl.GUIDSLMill;
import de.monticore.guidsl._ast.ASTGUIParam;
import de.monticore.guidsl._cocos.GUIDSLASTGUIParamCoCo;
import de.monticore.literals.mccommonliterals._ast.ASTNumericLiteral;
import de.se_rwth.commons.logging.Log;

public class GUIParamDefaultOnlyLiteralCoCo implements GUIDSLASTGUIParamCoCo {

  @Override
  public void check(ASTGUIParam node) {
    if (node.isPresentDefault() && !isSupportedDefault(node.getDefault())) {
      Log.error("Default value of parameter "
              + GUIDSLMill.prettyPrint(node, false) + " must be a literal or a negated numeric literal.",
          node.get_SourcePositionStart(), node.get_SourcePositionEnd());
    }
  }

  private boolean isSupportedDefault(ASTExpression expression) {
    return expression instanceof ASTLiteralExpression
        || (expression instanceof ASTMinusPrefixExpression minus
            && minus.getExpression() instanceof ASTLiteralExpression literal
            && literal.getLiteral() instanceof ASTNumericLiteral);
  }
}
