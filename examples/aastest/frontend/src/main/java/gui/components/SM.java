package gui.components;

import technicaldataaas.NameType;
import technicaldataaas.Submodel;
import technicaldataaas.SubmodelElement;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component
public class SM extends SMTOP {

//  @Override
//  public List<SubmodelElement> getSMEs(Submodel val_$_$0) {
//    if (val_$_$0 == null) {
//      return List.of();
//    }
//
//    return val_$_$0.getSubmodelElementList();
//  }

  @Override
  public String getTitle(Submodel val_$_$0) {
    if (val_$_$0 == null) {
      return "";
    }

    return val_$_$0.getIdShortGem().asOpt().map(NameType::getValue).orElse("");
  }
}
