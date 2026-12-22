/* (c) https://github.com/MontiCore/monticore */
package umlp.generator.gui;

import de.monticore.ast.ASTNode;
import de.monticore.cd.facade.CDModifier;
import de.monticore.cd.facade.CDParameterFacade;
import de.monticore.cd4code.CD4CodeMill;
import de.monticore.cd4codebasis._ast.ASTCDClass;
import de.monticore.cd4codebasis._ast.ASTCDParameter;
import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.cdbasis._ast.ASTCDPackage;
import de.monticore.generating.templateengine.GlobalExtensionManagement;
import de.monticore.guidsl._ast.ASTGUICompilationUnit;
import de.monticore.guidsl._ast.ASTGUIComponent;
import de.monticore.guidsl._ast.ASTGUINamedArg;
import de.monticore.guidsl._symboltable.BuiltInTypes;
import de.monticore.symbols.basicsymbols._symboltable.VariableSymbol;
import de.monticore.types.MCTypeFacade;
import de.monticore.types.check.SymTypeExpression;
import de.monticore.types.check.SymTypeOfGenerics;
import de.monticore.types.check.SymTypeOfObject;
import de.monticore.types.mcbasictypes._ast.ASTMCQualifiedType;
import de.monticore.types.mcbasictypes._ast.ASTMCType;
import de.monticore.types.mcfullgenerictypes.MCFullGenericTypesMill;
import de.monticore.types.mcsimplegenerictypes.MCSimpleGenericTypesMill;
import de.monticore.types.mcsimplegenerictypes._ast.ASTMCBasicGenericTypeBuilder;
import de.se_rwth.commons.Joiners;
import de.se_rwth.commons.Splitters;
import de.se_rwth.commons.StringTransformations;
import de.se_rwth.commons.logging.Log;
import umlp.UMLPMill;
import umlp.generator.AbstractDecorator;
import umlp.generator.domain.decorator.DiagramObserverDecorator;
import umlp.generator.domain.decorator.ManagerDecorator;
import umlp.generator.domain.decorator.commands.ManagerSubscriptionDecorator;
import umlp.generator.gui.gentypescript.printer.TypeScriptTypes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public abstract class GUI2ClassDecorator extends AbstractDecorator {

  protected ASTCDClass clazz;
  protected ASTGUICompilationUnit gui;

  protected static final GUIGeneratorUtil util = GUIGeneratorUtil.getInstance();

  public GUI2ClassDecorator(final GlobalExtensionManagement glex) {
    super(glex);
  }

  public void transform(ASTCDCompilationUnit origCD, ASTCDCompilationUnit decoratedCD) {
  }

  public void transform(ASTGUICompilationUnit gui, ASTCDCompilationUnit cd) {
    this.gui = gui;
    replaceTemplates();

    // package
    ASTCDPackage cdPackage = CD4CodeMill.cDPackageBuilder()
        .setMCQualifiedName(gui.getMCPackageDeclaration().getMCQualifiedName())
        .build();
    cd.getCDDefinition().addCDElement(cdPackage);

    // class
    clazz = emptyClass();
    cdPackage.addCDElement(withOrigin(clazz));

    init();

    extendClass(cd);
    addClassAnnotation();
  }

  protected void init() {
  }

  protected void replaceTemplates() {
  }

  public ASTCDClass emptyClass() {
    String className = className();
    return UMLPMill.cDClassBuilder()
        .setModifier(CDModifier.PUBLIC.build())
        .setName(className)
        .build();
  }

  protected String className() {
    return util.getBaseClassName(gui.getGUIComponentDeclaration());
  }

  protected void extendClass(ASTCDCompilationUnit cd) {
  }

  protected void addClassAnnotation() {
  }

  protected void addRouter() {
  }

  protected void addConstructor() {
  }

  protected void addInit() {
  }

  protected void addDestroy() {
  }

  /*
  protected String importAndPrintType(SymTypeExpression ste) {
    return createTypeAndAddImports(ste).printType();
  }
  /**/

  protected void addImport(String qType) {
    getCD4C().addImport(clazz, qType);
  }

  protected ASTMCType getSimpleType(ASTMCType astmcType) {
    if (astmcType instanceof ASTMCQualifiedType) {
      List<String> nameList = ((ASTMCQualifiedType) astmcType).getNameList();
      if (!nameList.isEmpty()) {
        return MCTypeFacade.getInstance().createQualifiedType(nameList.get(nameList.size() - 1));
      }
    }
    return astmcType;
  }

  protected String calcBaseArgName(ASTGUIComponent component, ASTGUINamedArg arg) {
    return component.getId().getName() + StringTransformations.capitalize(arg.getName());
  }

  public List<ASTCDParameter> getIterationItemParameters(ASTNode node) {
    List<VariableSymbol> iterateArgs = util.findIterationItemSymbols(node.getEnclosingScope());
    List<ASTCDParameter> params = new ArrayList<>();
    for (VariableSymbol vs : iterateArgs) {
      ASTMCType paramType = getSimpleType(createTypeAndAddImports(vs.getType()));
      params.add(CDParameterFacade.getInstance().createParameter(paramType, vs.getName()));
    }
    return params;
  }

  /**
   * Transform a GUI type into a Java type and add all necessary imports for its usage. For example,
   * `Event<Person>` is transformed into `Consumer<Person>` and imports
   * `java.util.function.Consumer`, `my.domain.Person` are added along the way.
   *
   * @param ste GUI type to be processed
   * @return Java type that corresponds to the input GUI type
   */
  protected ASTMCType createTypeAndAddImports(SymTypeExpression ste) {
    if (ste.isTypeVariable()) {
      return MCTypeFacade.getInstance().createQualifiedType(ste.asTypeVariable().print());
    }
    if (!ste.hasTypeInfo()) {
      Log.error("0x0001B Encountered a SymTypeExpression disconnected from a type symbol: "
          + ste.printFullName());
    }
    if (ste.isObjectType()) {
      // given in GUI:
      // import hardy.Domain.Person;
      // the resolved type is `hardy.Person`
      // but the CD Generator produces `hardy.domain.Person`, so calculate that instead

      String qType = ste.asObjectType().printFullName();
      String type = ste.asObjectType().print();

      List<String> parts = new ArrayList<>(Splitters.DOT.splitToList(qType));
      if (parts.size() > 1) {
        String domainPackage = parts.get(parts.size() - 2).toLowerCase();
        parts.set(parts.size() - 2, domainPackage);
        qType = Joiners.DOT.join(parts);
      }
      addImport(qType);
      return MCTypeFacade.getInstance().createQualifiedType(qType);
    }
    else if (ste.isGenericType()) {
      SymTypeOfGenerics stog = ste.asGenericType();
      String qType = stog.getTypeConstructorFullName();
      String type = stog.getTypeInfo().getName();
      if (qType.equals(BuiltInTypes.EVENT.getQName())) {
        qType = TypeScriptTypes.CONSUMER.getJavaQName().get();
        type = TypeScriptTypes.CONSUMER.getMCType();
      }
      addImport(qType);

      ASTMCBasicGenericTypeBuilder genTypeBuilder = MCFullGenericTypesMill.mCBasicGenericTypeBuilder()
          .setNamesList(new ArrayList<>(Arrays.asList(type)))
          .setMCTypeArgumentsList(new ArrayList<>());
      for (SymTypeExpression steArg : stog.getArgumentList()) {
        genTypeBuilder.addMCTypeArgument(
            MCSimpleGenericTypesMill.mCCustomTypeArgumentBuilder()
                .setMCType(createTypeAndAddImports(steArg))
                .build());
      }
      return genTypeBuilder.build();
    }
    else if (ste.isPrimitive()) {
      return MCTypeFacade.getInstance().createQualifiedType(
          ste.asPrimitive().getBoxedPrimitiveName());
    }
    else if (!(ste.isNullType() || ste.isVoidType() || ste.isWildcard() || ste.isTypeVariable())) {
      Log.error("0x00010 Encountered unsupported type in a parameter: '"
          + ste.printFullName() + "'");
    }
    return MCTypeFacade.getInstance().createQualifiedType(ste.printFullName());
  }

  /**
   * Transform a GUI type into a Java type for Angular Transpilation For example,
   * `java.util.List<Person>` is transformed into `def.js.Array<Person>`
   *
   * @param ste GUI type to be processed
   * @return Java type that corresponds to the input GUI type
   */
  protected ASTMCType createAngularType(SymTypeExpression ste) {
    if (ste.isGenericType() && ste.asGenericType().getTypeInfo().getFullName().equals("java.util.List")) {

      SymTypeOfGenerics stog = ste.asGenericType();
      String qType = "def.js.Array";

      ASTMCBasicGenericTypeBuilder genTypeBuilder = MCFullGenericTypesMill.mCBasicGenericTypeBuilder()
          .setNamesList(new ArrayList<>(Arrays.asList(qType)))
          .setMCTypeArgumentsList(new ArrayList<>());
      for (SymTypeExpression steArg : stog.getArgumentList()) {
        genTypeBuilder.addMCTypeArgument(
            MCSimpleGenericTypesMill.mCCustomTypeArgumentBuilder()
                .setMCType(createTypeAndAddImports(steArg))
                .build());
      }
      return genTypeBuilder.build();
    }
    return createTypeAndAddImports(ste);
  }

  protected void importCommand(ASTMCType domainClass) {
    String typeName = "";
    String packageName = "";
    if (domainClass instanceof ASTMCQualifiedType) {
      List<String> nameList = ((ASTMCQualifiedType) domainClass).getNameList();
      typeName = nameList.get(nameList.size() - 1);

      if (nameList.size() > 1) {
        List<String> packageNameList = nameList.subList(0, nameList.size() - 1);
        packageName = packageNameList.stream().map(String::toLowerCase).collect(Collectors.joining("."));
      }
    }
    if (!packageName.isEmpty()) {
      Joiners.DOT.join(packageName.toLowerCase(), COMMAND_PACKAGE,
          domainClass.printType() + ManagerSubscriptionDecorator.SUFFIX);
    }

    String commandQName = Joiners.DOT.join(packageName.toLowerCase(), COMMAND_PACKAGE,
        typeName + ManagerSubscriptionDecorator.SUFFIX);

    addImport(commandQName);
  }

  // Use method above which keeps the TypeInformation
  @Deprecated
  protected void importCommand(String domainClassName) {
    if (util.getMainDomainModelSimpleName().isEmpty() || util.getMainDomainModelQName().isEmpty()) {
      Log.error("0x00007 Could not identify the manager name: domain class diagram is missing");
    }
    String domainQName = util.getMainDomainModelQName().get();
    String commandQName = Joiners.DOT.join(domainQName.toLowerCase(), COMMAND_PACKAGE,
        domainClassName + ManagerSubscriptionDecorator.SUFFIX);

    addImport(commandQName);
  }

  protected String getAndImportManager() {
    if (util.getMainDomainModelSimpleName().isEmpty() || util.getMainDomainModelQName().isEmpty()) {
      Log.error("0x00007 Could not identify the manager name: domain class diagram is missing");
    }
    // We want to import java generated somepackage.flensburg.FlensburgManager;
    // but the qualified name of domain is actually somepackage.Flensburg
    // append Manager and insert lowercase cd name (e.g., flensburg) to get the result
    String manager = ManagerDecorator.getClassName(util.getMainDomainModelSimpleName().get());
    String qManager = ManagerDecorator.getClassName(util.getMainDomainModelQName().get());
    String domain = util.getMainDomainModelSimpleName().get().toLowerCase();

    addImport(insertDomain2QType(qManager, domain));
    return manager;
  }

  /**
   * Constructs and imports the Manager of a domain object
   *
   * @param domainType
   * @return
   */
  protected String getAndImportManager(SymTypeOfObject domainType) {
    // TODO: Right now only really useful for objects from extended CDs
    // By default, the getAndImportManager() should be used
    // Right now this is only used for singletons

    // We want to import java generated somepackage.flensburg.FlensburgManager;
    // but the qualified name of domain is actually somepackage.Flensburg
    // append Manager and insert lowercase cd name (e.g., flensburg) to get the result
    String packageName = domainType.getTypeInfo().getPackageName();
    int dotIx = packageName.lastIndexOf('.');
    String domainSimple = dotIx == -1 ? packageName : packageName.substring(dotIx + 1);

    String manager = ManagerDecorator.getClassName(domainSimple);
    String domain = packageName.toLowerCase();

    addImport(insertDomain2QType(manager, domain));

    return manager;
  }

  /**
   * Constructs and imports the empty implementation of the full observer of the main domain, e.g.,
   * ittestmodule.EmptyItTestModuleFullObserver. The full observer also observes the domains the main domain
   * extends (e.g., of modules), cf. {@link DiagramObserverDecorator}.
   *
   * @return the simple name of the empty full observer, empty if the main domain is unknown
   */
  protected Optional<String> getAndImportEmptyFullObserver() {
    if (util.getMainDomainModelSimpleName().isEmpty() || util.getMainDomainModelQName().isEmpty()) {
      Log.error("0x00007 Could not identify the domain observer: domain class diagram is missing");
      return Optional.empty();
    }
    String observer = DiagramObserverDecorator.getEmptyFullObserverName(util.getMainDomainModelSimpleName().get());
    String qObserver = observer;
    int lastDotIdx = util.getMainDomainModelQName().get().lastIndexOf(".");
    if (lastDotIdx > 0) {
      qObserver = util.getMainDomainModelQName().get().substring(0, lastDotIdx) + "." + observer;
    }
    String domain = util.getMainDomainModelSimpleName().get().toLowerCase();

    addImport(insertDomain2QType(qObserver, domain));
    return Optional.of(observer);
  }

  protected String insertDomain2QType(String qType, String domain) {
    String insert = domain + ".";
    String res = qType;
    int lastIndex = res.lastIndexOf('.');

    if (lastIndex != -1) {
      StringBuilder sb = new StringBuilder(res);
      sb.insert(lastIndex + 1, insert);
      res = sb.toString();
    }
    else {
      res = insert + res;
    }
    return res;
  }

}
