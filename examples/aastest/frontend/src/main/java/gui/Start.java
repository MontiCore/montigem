package gui;

import technicaldataaas.Environment;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component()
public class Start extends StartTOP {
  @Override
  public String getEnvironmentAmountTitle(List<Environment> envs) {
    if (envs == null) {
      return "";
    }
    return "Number of environments loaded: " + envs.size();
  }
}
