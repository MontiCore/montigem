package umlp.py;

import de.monticore.cd.codegen.decorators.data.AbstractDecorator;
import de.monticore.cd.facade.CDMethodFacade;
import de.monticore.cd.facade.CDParameterFacade;
import de.monticore.cd.methodtemplates.CD4C;
import de.monticore.cd4code._visitor.CD4CodeTraverser;
import de.monticore.cd4codebasis._ast.ASTCDMethod;
import de.monticore.cd4codebasis._ast.ASTCDParameter;
import de.monticore.cd4codebasis._visitor.CD4CodeBasisVisitor2;
import de.monticore.cdbasis.CDBasisMill;
import de.monticore.cdbasis._ast.ASTCDClass;
import de.monticore.cdbasis._ast.ASTCDDefinition;
import de.monticore.cdbasis._visitor.CDBasisVisitor2;
import de.monticore.generating.templateengine.TemplateHookPoint;
import de.monticore.types.check.SymTypeExpression;
import de.se_rwth.commons.StringTransformations;
import de.se_rwth.commons.logging.Log;
import umlp.py.utily.Pyutils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The methods of the model are commands of the backend:
 * each one becomes a static async method, which sends the command and returns its result.
 */
public class GemMethodDecorator extends AbstractDecorator<AbstractDecorator.NoData> implements
    CD4CodeBasisVisitor2, CDBasisVisitor2 {

  protected String domainName;

  @Override
  public void visit(ASTCDDefinition node) {
    this.domainName = node.getName();
  }

  @Override
  public void visit(ASTCDMethod origNode) {
    var parent = decoratorData.getParent(origNode).get();
    if (!(parent instanceof ASTCDClass)) {
      return; // methods of interfaces are no commands
    }
    ASTCDClass decClazz = decoratorData.getAsDecorated((ASTCDClass) parent);
    // the copied method has java types, it is replaced by the python one
    decClazz.removeCDMember(decoratorData.getAsDecorated(origNode));
    var modifier = ((ASTCDClass) parent).getModifier();
    if (!modifier.isPresentStereotype() || !modifier.getStereotype().contains("singleton")) {
      return; // the backend only has commands for the methods of singletons
    }

    List<Map<String, Object>> params = new ArrayList<>();
    List<ASTCDParameter> pyParams = new ArrayList<>();
    for (ASTCDParameter param : origNode.getCDParameterList()) {
      var info = UmlpAttrHelper.getFromSymTypeExpr(param.getSymbol().getType());
      if (info.getMultiplicity() != UmlpAttrHelper.Multiplicity.MANDATORY) {
        // shortcut: such commands still have to be sent by hand, add the GemId/GemIdList naming of the umlp tool when needed
        Log.warn("No python method for " + origNode.getName() + ": optional and list parameters are not supported",
            param.get_SourcePositionStart());
        return;
      }
      // same names as the OwnCommandDecorator of the umlp tool: domain objects are sent as <name>GemId
      boolean gem = info.getTypeClass() == UmlpAttrHelper.RealType.GEM;
      Map<String, Object> p = new HashMap<>();
      p.put("name", param.getName());
      p.put("json", gem ? param.getName() + "GemId" : param.getName());
      p.put("gem", gem);
      params.add(p);
      pyParams.add(CDParameterFacade.getInstance().createParameter("typing.Any", param.getName()));
    }

    String returnKind = "VOID";
    String returnType = "";
    SymTypeExpression ret = origNode.getSymbol().getType();
    if (!ret.isVoidType()) {
      var info = UmlpAttrHelper.getFromSymTypeExpr(ret);
      if (info.getMultiplicity() != UmlpAttrHelper.Multiplicity.MANDATORY) {
        Log.warn("No python method for " + origNode.getName() + ": optional and list results are not supported",
            origNode.get_SourcePositionStart());
        return;
      }
      if (UmlpAttrHelper.isDate(ret)) {
        returnKind = "CONVERT";
        returnType = UmlpAttrHelper.pyDateParser(ret);
      } else if (info.getTypeClass() == UmlpAttrHelper.RealType.BUILD_IN) {
        returnKind = "VALUE";
      } else {
        // an enum is created from its value, a domain object is handed to the manager
        returnKind = info.getTypeClass() == UmlpAttrHelper.RealType.ENUM ? "CONVERT" : "GEM";
        returnType = ret.printFullName() + "." + ret.print();
        CD4C.getInstance().addImport(decClazz, ret.printFullName());
      }
    }

    var method = CDMethodFacade.getInstance().createMethod(CDBasisMill.modifierBuilder().PUBLIC().build(),
        origNode.getName(), pyParams.toArray(new ASTCDParameter[0]));
    Pyutils.markAsAsync(method);
    Pyutils.markAsStatic(glexOpt, method);

    String commandType = domainName.toLowerCase() + ".commands." + StringTransformations.capitalize(origNode.getName());
    String kind = returnKind;
    String type = returnType;
    glexOpt.ifPresent(glex -> glex.replaceTemplate(Pyutils.EMPTY_TEMPLATE, method,
        new TemplateHookPoint("cd2python.gem.OwnCommand", commandType, params, kind, type, domainName.toLowerCase())));
    addToClass(decClazz, method);
  }

  @Override
  public void addToTraverser(CD4CodeTraverser traverser) {
    traverser.add4CD4CodeBasis(this);
    traverser.add4CDBasis(this);
  }


}
