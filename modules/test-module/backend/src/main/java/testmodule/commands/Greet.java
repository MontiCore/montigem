/* (c) https://github.com/MontiCore/monticore */
package testmodule.commands;

import umlp.backendrte.command.SimpleResult;
import umlp.jsweet.extension.annotation.BackendOnly;
import umlp.jsweet.extension.annotation.BackendOnlyModes;

public class Greet extends GreetTOP {

  public Greet(String name) {
    super(name);
  }

  @Override
  @BackendOnly(BackendOnlyModes.THROW_ERROR)
  public SimpleResult<String> doAction() {
    return replySuccess("Hello, " + getName() + "!");
  }
}
