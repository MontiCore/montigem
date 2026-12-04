/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.command;

// RTE-P

import umlp.backendrte.common.GeneralErrorCollector;

// Command der an Clients gesendet wird um ein GeneralErrorCollector#reportServerError zu synchronisieren
public class ServerError extends Command<Void> {
  protected Throwable t;

  public ServerError(Throwable t) {
    super("umlp.command.ServerError");
    this.t = t;
  }

  @Override
  public StatusResult doAction() {
    GeneralErrorCollector.notifyServerError(t);
    return StatusResult.ok(getId());
  }

  @Override
  public boolean checkAccessPolicy() {
    return true;
  }
}
