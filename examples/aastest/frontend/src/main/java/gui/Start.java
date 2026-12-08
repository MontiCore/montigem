package gui;

import technicaldataaas.Environment;
import technicaldataaas.commands.CallImporter;
import technicaldataaas.commands.GetPath;
import umlp.backendrte.command.CommandManager;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;
import java.util.function.Consumer;

@Component()
public class Start extends StartTOP {
  @Override
  public String getEnvironmentAmountTitle(List<Environment> envs) {
    if (envs == null) {
      return "";
    }
    return "Number of environments loaded: " + envs.size();
  }

  @Override
  public Consumer<Void> action(String path) {
    return $ -> {
      CommandManager.executeCommand(new CallImporter(path));
    };
  }

  @Override
  public Consumer<Void> action2(String path) {
    return $ -> {
      CommandManager.executeCommand(new GetPath(path));
    };
  }
}
