/* (c) https://github.com/MontiCore/monticore */
package mgscript;

import org.graalvm.webimage.api.JS;
import org.graalvm.webimage.api.JSString;
import umlp.backendrte.command.Command;
import umlp.backendrte.command.CommandObjectMapper;
import umlp.backendrte.command.CommandResult;
import umlp.backendrte.command.ClientCommandCommunication;
import umlp.backendrte.common.Result;

/**
 * Sends the requests of the client managers synchronously through {@code globalThis.dashboardSendRequest},
 * which the worker implements, as the interpreter cannot wait for asynchronous results.
 */
final class BrowserCommandCommunication implements ClientCommandCommunication {

  @JS(args = {"json"}, value = "return globalThis.dashboardSendRequest(json) ?? null;")
  private static native JSString send(JSString json);

  @Override
  public <T> CommandResult<T> sendCommandToServerAndReceiveResult(Command<T> command) {
    JSString response = send(JSString.of(CommandObjectMapper.serializeCommand(command)));
    if (response == null) {
      throw new IllegalStateException("No response to " + command.getCommandType());
    }
    return (CommandResult<T>) CommandObjectMapper.deserializeResponse(response.asString())
        .orElseThrow(() -> new IllegalStateException("Unreadable response to " + command.getCommandType()));
  }

  @Override
  public Result<Long> init() {
    // The backend executes the requests, participant 0
    return Result.ok(0L);
  }
}
