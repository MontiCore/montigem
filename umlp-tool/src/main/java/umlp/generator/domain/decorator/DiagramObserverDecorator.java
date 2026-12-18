/* (c) https://github.com/MontiCore/monticore */
package umlp.generator.domain.decorator;

import de.monticore.cd.methodtemplates.CD4C;
import de.monticore.cd4codebasis._ast.ASTCDMethod;
import de.monticore.cd4codebasis._ast.ASTCDMethodSignature;
import de.monticore.cd4codebasis._ast.ASTCDParameter;
import de.monticore.cdbasis._ast.ASTCDClass;
import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.cdbasis._ast.ASTCDDefinition;
import de.monticore.cdbasis._ast.ASTCDPackage;
import de.monticore.cdinterfaceandenum._ast.ASTCDInterface;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import de.monticore.generating.templateengine.StringHookPoint;
import de.monticore.symbols.basicsymbols._symboltable.DiagramSymbol;
import de.monticore.types.mcbasictypes._ast.ASTMCImportStatement;
import de.se_rwth.commons.Joiners;
import de.se_rwth.commons.StringTransformations;
import umlp.UMLPMill;
import umlp.generator.AbstractDecorator;
import umlp.generator.util.PathUtil;
import umlp.generator.util.UMLPSymbolTables;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static de.monticore.cd.facade.CDModifier.PUBLIC;

public class DiagramObserverDecorator extends AbstractDecorator {

  public static final String SUFFIX = "Observer";
  public static final String FULL = "Full";
  public static final String PREFIX = "Empty";
  public static final String NOTIFY_ADD_TEMPLATE = "umlp.diagram.NotifyAdd";
  public static final String NOTIFY_DELETE_TEMPLATE = "umlp.diagram.NotifyDelete";
  public static final String MAYBE_NOTIFY_ADD_TEMPLATE = "umlp.diagram.MaybeNotifyAdd";
  public static final String MAYBE_NOTIFY_DELETE_TEMPLATE = "umlp.diagram.MaybeNotifyDelete";
  public static final String GET_SCOPE_GLOBAL_TEMPLATE = "umlp.common_observer.GetScopeGlobal";

  private Optional<GenerationSummary> generationSummary = Optional.empty();

  public DiagramObserverDecorator(GlobalExtensionManagement glex) {
    super(glex);
  }

  public void transform(ASTCDCompilationUnit origCD, ASTCDCompilationUnit decoratedCD) {
    ASTCDPackage astcdPackage = getPackage(origCD, decoratedCD, DEFAULT_PACKAGE);
    ASTCDInterface inter = createInterface(origCD);
    astcdPackage.addCDElement(withOrigin(inter));
    ASTCDInterface fullInter = createFullInterface(origCD);
    astcdPackage.addCDElement(withOrigin(fullInter));
    astcdPackage.addCDElement(withOrigin(createEmptyImpl(origCD, inter, fullInter)));
  }

  /**
   * @return the name of the observer of a domain, e.g., TestModuleObserver
   */
  public static String getObserverName(String cdName) {
    return cdName + SUFFIX;
  }

  /**
   * @return the name of the full observer of a domain, e.g., ItTestModuleFullObserver
   */
  public static String getFullObserverName(String cdName) {
    return cdName + FULL + SUFFIX;
  }

  /**
   * @return the name of the empty implementation of the full observer of a domain, e.g., EmptyItTestModuleFullObserver
   */
  public static String getEmptyFullObserverName(String cdName) {
    return PREFIX + getFullObserverName(cdName);
  }

  /**
   * The observer of a domain, which its manager notifies: it observes the classes of the domain only
   */
  protected ASTCDInterface createInterface(ASTCDCompilationUnit origCD) {
    String name = getObserverName(origCD.getCDDefinition().getName());

    ASTCDInterface ast = UMLPMill.cDInterfaceBuilder()
            .setModifier(PUBLIC.build())
            .setName(name).build();

    GenerationSummary generationSummary = new GenerationSummary(new ArrayList<>(),
                                                                new ArrayList<>(),
                                                                new ArrayList<>());
    this.generationSummary = Optional.of(generationSummary);

    CD4C cd4C = getCD4C();

    // Methods
    getConcreteDomainClasses(origCD).forEach(c -> {
      String cName = c.getName();
      generationSummary.addMethod(cd4C.addMethod(ast, NOTIFY_ADD_TEMPLATE, cName), NOTIFY_ADD_TEMPLATE, c);
      generationSummary.addMethod(cd4C.addMethod(ast, NOTIFY_DELETE_TEMPLATE, cName), NOTIFY_DELETE_TEMPLATE, c);
      generationSummary.addMethod(cd4C.addMethod(ast, MAYBE_NOTIFY_ADD_TEMPLATE, cName), MAYBE_NOTIFY_ADD_TEMPLATE, c);
      generationSummary.addMethod(cd4C.addMethod(ast, MAYBE_NOTIFY_DELETE_TEMPLATE, cName),
                                  MAYBE_NOTIFY_DELETE_TEMPLATE,
                                  c);
    });

    generationSummary
        .otherMethodSignatures()
        .add(new GeneratedMethodSignature(GET_SCOPE_GLOBAL_TEMPLATE,
                                          cd4C.addMethod(ast, GET_SCOPE_GLOBAL_TEMPLATE)));
    generationSummary
        .importStatements()
        .add(cd4C.addImport(ast, PathUtil.getBackendRTECommonPath("NotificationScope")));

    return ast;
  }

  /**
   * The full observer of a domain observes the domain and all domains it (transitively) extends, e.g., of modules:
   * ItTestModuleFullObserver extends ItTestModuleObserver, TestModuleObserver.
   * Pages extend its empty implementation, such that they can register with the managers of all these domains.
   */
  protected ASTCDInterface createFullInterface(ASTCDCompilationUnit origCD) {
    String cdName = origCD.getCDDefinition().getName();
    List<DiagramSymbol> extendedCDs = getTransitivelyExtendedCDs(origCD);

    List<String> superInterfaces = new ArrayList<>();
    superInterfaces.add(getObserverName(cdName));
    extendedCDs.forEach(cd -> superInterfaces.add(getObserverName(cd.getName())));

    ASTCDInterface ast = UMLPMill.cDInterfaceBuilder()
        .setModifier(PUBLIC.build())
        .setName(getFullObserverName(cdName)).build();
    ast.setCDExtendUsage(getExtendUsageFacade().createCDExtendUsage(superInterfaces.toArray(String[]::new)));

    CD4C cd4C = getCD4C();
    // each super interface has a default getScope method
    cd4C.addMethod(ast, GET_SCOPE_GLOBAL_TEMPLATE);
    cd4C.addImport(ast, PathUtil.getBackendRTECommonPath("NotificationScope"));
    extendedCDs.forEach(cd -> cd4C.addImport(ast, getObserverQName(cd)));

    return ast;
  }

  /**
   * An empty implementation of the full observer: the notify methods of the domain and of all domains it extends
   * (e.g., of modules). Useful in Typescript, since ts interfaces do not support default methods
   *
   * @param i     the observer of the domain
   * @param fullI the full observer of the domain
   */
  protected ASTCDClass createEmptyImpl(ASTCDCompilationUnit origCD, ASTCDInterface i, ASTCDInterface fullI) {
    ASTCDClass ast = UMLPMill.cDClassBuilder()
        .setModifier(PUBLIC.build())
        .setCDInterfaceUsage(getInterfaceUsageFacade().createCDInterfaceUsage(fullI.getName()))
        .setName(PREFIX + fullI.getName()).build();

    for (ASTCDMethod astcdMethod : i.getCDMethodList()) {
      if (astcdMethod.getName().startsWith("maybe") || astcdMethod.getName().equals("getScope")) {
        continue;
      }
      ASTCDMethod element = astcdMethod.deepClone();
      element.setIsDefault(false);
      element.setModifier(PUBLIC.build());
      replaceMethodBody(element, new StringHookPoint(""), ast);
    }

    for (DiagramSymbol extendedCD : getTransitivelyExtendedCDs(origCD)) {
      ASTCDCompilationUnit extendedCDAST =
          UMLPSymbolTables.getDiagramFor((ASTCDDefinition) extendedCD.getAstNode());
      String extendedPackage = getPackageName(extendedCD, "");
      for (ASTCDClass c : getConcreteDomainClasses(extendedCDAST)) {
        // imported instead of qualified, JSweet does not handle qualified names of domain classes properly
        getCD4C().addImport(ast, Joiners.DOT.join(extendedPackage, c.getName()));
        addEmptyMethod(ast, "notify" + c.getName() + "Added",
            getCDParameterFacade().createParameter(c.getName(), StringTransformations.uncapitalize(c.getName())));
        addEmptyMethod(ast, "notify" + c.getName() + "Deleted",
            getCDParameterFacade().createParameter("Long", "gemId"));
      }
    }

    return ast;
  }

  protected void addEmptyMethod(ASTCDClass target, String name, ASTCDParameter parameter) {
    ASTCDMethod method = getCDMethodFacade().createMethod(PUBLIC.build(), name, parameter);
    replaceMethodBody(method, new StringHookPoint(""), target);
  }

  /**
   * @return the qualified name of the observer of the given domain, e.g., testmodule.TestModuleObserver
   */
  protected String getObserverQName(DiagramSymbol cd) {
    return Joiners.DOT.join(getPackageName(cd, ""), getObserverName(cd.getName()));
  }

  /**
   * @return the class diagrams the given one extends, directly or transitively (e.g., the domains of modules)
   */
  protected List<DiagramSymbol> getTransitivelyExtendedCDs(ASTCDCompilationUnit origCD) {
    DiagramSymbol ownCD = origCD.getCDDefinition().getSymbol();
    return UMLPSymbolTables.getExtensionDiamond(ownCD).keySet().stream()
        .filter(cd -> cd != ownCD)
        .toList();
  }

  public Optional<GenerationSummary> getGenerationSummary() {
    return generationSummary;
  }

  public static final class GenerationSummary {

    private final Collection<NotifyMethod> notifyMethodSignatures;
    private final Collection<GeneratedMethodSignature> otherMethodSignatures;
    private final Collection<ASTMCImportStatement> importStatements;

    public GenerationSummary(Collection<NotifyMethod> notifyMethodSignatures,
                             Collection<GeneratedMethodSignature> otherMethodSignatures,
                             Collection<ASTMCImportStatement> importStatements) {
      this.notifyMethodSignatures = notifyMethodSignatures;
      this.otherMethodSignatures = otherMethodSignatures;
      this.importStatements = importStatements;
    }

    void addMethod(ASTCDMethodSignature signature, String template, ASTCDClass changedType) {
      notifyMethodSignatures.add(new NotifyMethod(changedType,
                                                  new GeneratedMethodSignature(template,
                                                                               signature)));
    }

    public Collection<NotifyMethod> notifyMethodSignatures() {
      return notifyMethodSignatures;
    }

    public Collection<GeneratedMethodSignature> otherMethodSignatures() {
      return otherMethodSignatures;
    }

    public Collection<ASTMCImportStatement> importStatements() {
      return importStatements;
    }
  }

  public static final class NotifyMethod {

    private final ASTCDClass changedType;
    private final GeneratedMethodSignature generatedMethodSignature;

    public NotifyMethod(ASTCDClass changedType, GeneratedMethodSignature generatedMethodSignature) {
      this.changedType = changedType;
      this.generatedMethodSignature = generatedMethodSignature;
    }

    public ASTCDClass changedType() {
      return changedType;
    }

    public GeneratedMethodSignature generatedMethodSignature() {
      return generatedMethodSignature;
    }
  }
}
