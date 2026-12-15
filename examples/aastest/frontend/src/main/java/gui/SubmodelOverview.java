package gui;

import technicaldataaas.Submodel;
import technicaldataaas.TechnicalData;
import technicaldataaas.TechnicalDataAASManagerClientImpl;
import umlp.backendrte.common.GemList;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component
public class SubmodelOverview extends SubmodelOverviewTOP{

  @Override
  public Boolean isEmpty(List<Submodel> submodels) {
    return submodels.isEmpty();
  }

}
