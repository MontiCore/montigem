package mydomain.commands;

import mydomain.B;
import mydomain.MyDomainManager;
import umlp.backendrte.command.SimpleResult;

public class CreateB extends CreateBTOP {
  @Override
  public SimpleResult<B> doAction() {
    return replySuccess(MyDomainManager.bBuilder().build().orElseThrow());
  }
}
