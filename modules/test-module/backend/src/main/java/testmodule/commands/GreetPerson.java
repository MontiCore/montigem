/* (c) https://github.com/MontiCore/monticore */
package testmodule.commands;

import testmodule.TestModuleManager;
import umlp.backendrte.command.SimpleResult;
import umlp.jsweet.extension.annotation.BackendOnly;
import umlp.jsweet.extension.annotation.BackendOnlyModes;

public class GreetPerson extends GreetPersonTOP {

  public GreetPerson(long personGemId) {
    super(personGemId);
  }

  @Override
  @BackendOnly(BackendOnlyModes.THROW_ERROR)
  public SimpleResult<String> doAction() {
    return replySuccess("Hello, " + TestModuleManager.getPersonSure(getPersonGemId()).getName() + "!");
  }
}
