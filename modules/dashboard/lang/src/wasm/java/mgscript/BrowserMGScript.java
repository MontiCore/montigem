package mgscript;

import de.monticore.class2mc.OOClass2MCResolver;
import de.monticore.expressions.commonexpressions.interpreter.CommonExpressionsInterpreter;
import de.monticore.interpreter.calculations.MICalculationValue;
import de.monticore.interpreter.util.InterpreterDataForBasicSymbols;
import de.monticore.interpreter.util.SymTypeExpression2JavaClassVisitor;
import de.monticore.interpreter.util.SymbolAccessHandler;
import de.monticore.symbols.oosymbols._symboltable.MethodSymbol;
import de.monticore.symboltable.ImportStatement;
import de.monticore.types3.util.TypeContextCalculator;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import mc.fenix.charts.gempiecharttypes.GemPieChartData;
import mc.fenix.charts.gempiecharttypes.GemPieChartTypesDeSer;
import org.graalvm.webimage.api.JS;
import org.graalvm.webimage.api.JSString;
import umlp.backendrte.command.ClientCommandManager;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.common.BaseClassObjectMapper;

public final class BrowserMGScript extends MGScriptInterpreter {
  private static final String PIE_CHART_TYPE = "mc.fenix.charts.gempiecharttypes.GemPieChartData";

  @JS(args = {"handler"}, value = "globalThis.interpretPieChart = handler;")
  private static native void export(Function<JSString, JSString> handler);

  @JS(args = {"message"}, value = "console.debug(message);")
  private static native void debug(JSString message);

  private static List<String> domainPackages = List.of();
  private static Runnable initDomain = () -> { };

  /**
   * Exports the interpreter of pie-chart scripts to JavaScript as {@code globalThis.interpretPieChart}.
   * Called by the main class of the application's image after it initialized its command object mapper.
   *
   * @param domainPackages packages imported by default within the scripts, as {@code InterpreterWithErrorHandling.addDomain}
   * @param initDomain     installs fresh client managers of the domain, run before each script such that it
   *                       loads current data instead of the data that previous scripts loaded
   */
  public static void start(List<String> domainPackages, Runnable initDomain) {
    BrowserMGScript.domainPackages = domainPackages;
    BrowserMGScript.initDomain = initDomain;
    Log.init();
    Log.enableFailQuick(false);
    // BCEL initializes a default classpath while reading the embedded class files.
    if (System.getProperty("java.home") == null) {
      System.setProperty("java.home", "/");
    }
    BaseClassObjectMapper.addDeSers(GemPieChartTypesDeSer.getInstance().getDeSerMap());
    CommandManager.initMe(new ClientCommandManager(new BrowserCommandCommunication()));
    export(script -> JSString.of(interpretPieChart(script.asString())));
  }

  private static String interpretPieChart(String script) {
    Log.getFindings().clear();
    try {
      initDomain.run();
      BrowserMGScript interpreter = new BrowserMGScript();
      interpreter.setup();
      // Same default imports as InterpreterWithErrorHandling of the backend
      interpreter.addDefaultImportStatement(new ImportStatement("dashboardmodule", true));
      interpreter.addDefaultImportStatement(new ImportStatement("umlp.backendrte.common.GemList", false));
      domainPackages.forEach(p -> interpreter.addDefaultImportStatement(new ImportStatement(p, true)));
      Object result = interpreter.interpret(script).asNativeObject();
      Optional<Finding> error = Log.getFindings().stream().filter(Finding::isError).findFirst();
      if (error.isPresent()) {
        debug(JSString.of("Interpreting the pie chart in the backend: " + error.get()));
      } else if (result instanceof GemPieChartData chart) {
        return BaseClassObjectMapper.serialize(chart, PIE_CHART_TYPE).orElse("");
      }
    } catch (Exception | LinkageError e) {
      // The server provides the normal interpretation result and diagnostics.
      debug(JSString.of("Interpreting the pie chart in the backend: " + e));
    }
    return "";
  }

  @Override
  protected OOClass2MCResolver createClassResolver() {
    return new OOClass2MCResolver(false) {
      @Override
      protected Optional<URL> loadFromSymbolPath(String qualifiedName) {
        return Optional.ofNullable(BrowserMGScript.class.getResource(
            "/mgscript-symbols/" + qualifiedName.replace('.', '/') + ".bin"));
      }
    };
  }

  @Override
  protected void addAvailableClassesToGlobalScope() {
    // The browser resolver only reads the symbol resources included in the image.
  }

  @Override
  protected CommonExpressionsInterpreter createCommonExpressionsInterpreter(InterpreterDataForBasicSymbols data) {
    return new CommonExpressionsInterpreter(data) {
      {
        symbolAccessHandler = new BridgeAwareSymbolAccessHandler();
      }

      @Override
      protected MICalculationValue segmentStack(MICalculationValue calculation) {
        return calculation;
      }
    };
  }

  /**
   * Native Image does not find bridge methods, which the interpreter looks up for methods overridden with
   * a more specific return type, e.g., Object get(int) of a GemList. Uses the overriding method instead.
   */
  private static final class BridgeAwareSymbolAccessHandler extends SymbolAccessHandler {
    @Override
    public MethodHandle getHandleOfSymbol(MethodSymbol symbol) {
      try {
        return super.getHandleOfSymbol(symbol);
      } catch (IllegalArgumentException notFound) {
        if (symbol.isIsStatic() || symbol.isIsConstructor()) {
          throw notFound;
        }
        SymTypeExpression2JavaClassVisitor toJava = new SymTypeExpression2JavaClassVisitor();
        Class<?> owner = toJava.calculate(TypeContextCalculator.getEnclosingType(symbol.getEnclosingScope()).get()).get();
        MethodType type = toJava.calculate(symbol.getFunctionType().getType(), symbol.getFunctionType().getArgumentTypeList());
        try {
          Method method = owner.getMethod(symbol.getName(), type.parameterArray());
          return MethodHandles.publicLookup().unreflect(method).asType(type.insertParameterTypes(0, owner));
        } catch (ReflectiveOperationException e) {
          notFound.addSuppressed(e);
          throw notFound;
        }
      }
    }
  }
}
