/* (c) https://github.com/MontiCore/monticore */
package example_input;

import de.se_rwth.commons.logging.Log;
import domain.DomainManager;
import domain.Message;
import domain.Role;
import domain.commands.Answer;
import domain.commands.Message_delete;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.CommandResult;
import umlp.jsweet.extension.annotation.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.function.Consumer;

@Component
public class GemChat extends GemChatTOP {
  @Override
  public Consumer<Void> sendMessage(Message message) {
    return $ -> this.messageHandler(message);
  }

  private void messageHandler(Message message) {
    message.setSender(Role.USER);
    message.setReceiver(Role.SYSTEM);
    message.setTimestamp(LocalDateTime.now());
    message.build();
    this.setUserMsg(DomainManager.messageBuilder());

    CommandResult<Message> messageCommandResult = CommandManager.executeCommand(
        new Answer(message.getGemId()));
    Log.info("GemChat", messageCommandResult.asSimpleResult().get().getContent());
  }

  /**
   * Deletes all messages on the server. Deleted objects are not removed from lists that
   * are already loaded, so the loaded list is emptied as well. clear() empties the same
   * list instance, so messages sent afterwards still show up.
   */
  @Override
  public Consumer<Void> clearMessages() {
    return $ -> {
      for (Message message : new ArrayList<>(this.getMessages())) {
        CommandManager.executeCommand(new Message_delete(message.getGemId()));
      }
      this.getMessages().clear();
    };
  }
}
