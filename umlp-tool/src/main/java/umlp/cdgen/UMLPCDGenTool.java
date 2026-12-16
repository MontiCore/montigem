/* (c) https://github.com/MontiCore/monticore */
package umlp.cdgen;

import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.cdgen.CDGenTool;
import de.se_rwth.commons.logging.Log;
import umlp._parser.UMLPParser;

import java.io.IOException;
import java.util.Optional;

/**
 * The CDGen tool (the decorator based generator of CD4Analysis) for UMLP models:
 * the model is read by the UMLP parser, which knows the keywords umlp, ontology and entity.
 */
public class UMLPCDGenTool extends CDGenTool {

  public static void gradleMain(String[] args) {
    new UMLPCDGenTool().run(args);
  }

  @Override
  public ASTCDCompilationUnit parse(String model) {
    try {
      UMLPParser parser = new UMLPParser();
      Optional<ASTCDCompilationUnit> optAst = parser.parse(model);
      if (!parser.hasErrors() && optAst.isPresent()) {
        return optAst.get();
      }
      Log.error("0xA1050 Model could not be parsed.");
    } catch (IOException e) {
      Log.error("0xA1051 Failed to parse " + model, e);
    }
    return null;
  }
}
