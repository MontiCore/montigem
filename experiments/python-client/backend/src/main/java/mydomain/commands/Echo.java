package mydomain.commands;

import umlp.backendrte.command.SimpleResult;

public class Echo extends EchoTOP {
  public Echo(String text) {
    super(text);
  }

  @Override
  public SimpleResult<String> doAction() {
    return replySuccess(getText());
  }
}
