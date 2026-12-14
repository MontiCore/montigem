/* (c) https://github.com/MontiCore/monticore */
package dashboardmodule.browser;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import java.util.Optional;
import jsweet.lang.Erased;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import umlp.backendrte.command.Command;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.CommandObjectMapper;

/**
 * Answers the domain requests of the WebAssembly interpreter, which cannot use the websocket of the page.
 * Only requests are accepted, executed with the same rights as the backend interpreter of the data scripts.
 * Applications enable it by scanning the package {@code dashboardmodule.browser}.
 */
@Erased
@RestController
public class BrowserInterpreterRequestService {

  @PostMapping(value = "/dashboard/requests", consumes = APPLICATION_JSON_VALUE, produces = APPLICATION_JSON_VALUE)
  public ResponseEntity<String> request(@RequestBody String json) {
    Optional<Command<Object>> request = CommandObjectMapper.deserializeCommand(json);
    if (request.isEmpty() || !request.get().isRequest()) {
      return ResponseEntity.badRequest().build();
    }
    request.get().setParticipantId(0);
    return ResponseEntity.ok(CommandObjectMapper.serializeResponse(CommandManager.executeCommand(request.get())));
  }
}
