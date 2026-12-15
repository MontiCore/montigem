package gui.components;

import technicaldataaas.AssetAdministrationShell;
import technicaldataaas.SubmodelElement;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component
public class Shell extends ShellTOP {

  @Override
  public String getTitleForShell(AssetAdministrationShell shell) {
    if (shell == null) {
      return "";
    }
    return shell.getId().getValue();
  }


}
