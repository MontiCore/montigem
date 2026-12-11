/* (c) https://github.com/MontiCore/monticore */
package tsmodule.app;

import tsmodule.domain.Person;
import tsmodule.domain.commands.SetName;
import tsmodule.lib.LibType;
import tsmodule.lib.sub.LibHelper;

/**
 * A consumer of both modules.
 */
public class AppUser {

  public LibType lib = new LibType();

  public LibHelper helper = new LibHelper();

  public Person person = new Person();

  public SetName setName = new SetName();
}
