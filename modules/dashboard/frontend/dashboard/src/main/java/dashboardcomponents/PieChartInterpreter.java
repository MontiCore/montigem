package dashboardcomponents;

import dashboardmodule.DashboardModuleBaseClassObjectMapper;
import dashboardmodule.commands.InterpretPieChart;
import java.util.Optional;
import jsweet.lang.Async;
import jsweet.lang.Replace;
import mc.fenix.charts.gempiecharttypes.GemPieChartData;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.SimpleResult;

public final class PieChartInterpreter {
  private static final String PIE_CHART_TYPE = "mc.fenix.charts.gempiecharttypes.GemPieChartData";

  public static SimpleResult<GemPieChartData> interpret(String script) {
    String browserResult = interpretInBrowser(script);
    if (browserResult != null) {
      Optional<GemPieChartData> chart = DashboardModuleBaseClassObjectMapper.deserialize(browserResult, PIE_CHART_TYPE);
      if (chart.isPresent()) {
        return new SimpleResult<>(0L, chart.get(), PIE_CHART_TYPE);
      }
    }
    return CommandManager.executeCommand(new InterpretPieChart(script)).asSimpleResult();
  }

  @Async
  @Replace("""
      return await (globalThis as any).dashboardPieChartInterpreter?.(script) ?? null;
      """)
  private static String interpretInBrowser(String script) {
    return null;
  }
}
