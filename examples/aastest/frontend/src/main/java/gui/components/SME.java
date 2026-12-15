package gui.components;

import technicaldataaas.SubmodelElement;
import technicaldataaas.SubmodelElementCollection;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component
public class SME extends SMETOP {

  @Override
  public String getTitle(SubmodelElement sme) {
    if (sme == null) {
      return "";
    }
    return sme.getIdShort().getValue();
  }


}
