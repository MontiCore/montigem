/* (c) https://github.com/MontiCore/monticore */
package dashboard;

import java.util.List;
import mgscript.BrowserMGScript;

/**
 * Main class of the WebAssembly interpreter of the example: scripts access the domain like the backend
 * interpreter does (cf. {@code InterpreterWithErrorHandling.addDomain} in DashboardServerApplication),
 * but through the client managers, which load the data from the backend.
 */
public final class DashboardBrowserInterpreter {

  public static void main(String[] args) {
    DashboardCommandObjectMapper.init();
    BrowserMGScript.start(List.of("dashboard"), DashboardManagerClientImpl::init);
  }
}
