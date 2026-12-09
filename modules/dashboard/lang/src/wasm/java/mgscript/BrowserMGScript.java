package mgscript;

import de.monticore.class2mc.OOClass2MCResolver;
import de.monticore.expressions.commonexpressions.interpreter.CommonExpressionsInterpreter;
import de.monticore.interpreter.calculations.MICalculationValue;
import de.monticore.interpreter.util.InterpreterDataForBasicSymbols;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;
import java.net.URL;
import java.util.Optional;
import java.util.function.Function;
import mc.fenix.charts.gempiecharttypes.GemPieChartData;
import mc.fenix.charts.gempiecharttypes.GemPieChartTypesDeSer;
import org.graalvm.webimage.api.JS;
import org.graalvm.webimage.api.JSString;
import umlp.backendrte.common.BaseClassObjectMapper;

public final class BrowserMGScript extends MGScriptInterpreter {
  private static final String PIE_CHART_TYPE = "mc.fenix.charts.gempiecharttypes.GemPieChartData";

  @JS(args = {"handler"}, value = "globalThis.interpretPieChart = handler;")
  private static native void export(Function<JSString, JSString> handler);

  public static void main(String[] args) {
    Log.init();
    Log.enableFailQuick(false);
    // BCEL initializes a default classpath while reading the embedded class files.
    if (System.getProperty("java.home") == null) {
      System.setProperty("java.home", "/");
    }
    BaseClassObjectMapper.addDeSers(GemPieChartTypesDeSer.getInstance().getDeSerMap());
    export(script -> JSString.of(interpretPieChart(script.asString())));
  }

  private static String interpretPieChart(String script) {
    Log.getFindings().clear();
    try {
      BrowserMGScript interpreter = new BrowserMGScript();
      interpreter.setup();
      Object result = interpreter.interpret(script).asNativeObject();
      if (result instanceof GemPieChartData chart && Log.getFindings().stream().noneMatch(Finding::isError)) {
        return BaseClassObjectMapper.serialize(chart, PIE_CHART_TYPE).orElse("");
      }
    } catch (Exception | LinkageError ignored) {
      // The server provides the normal interpretation result and diagnostics.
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
      @Override
      protected MICalculationValue segmentStack(MICalculationValue calculation) {
        return calculation;
      }
    };
  }
}
