package gui;

import technicaldataaas.AssetAdministrationShell;
import umlp.jsweet.extension.annotation.Component;

import java.util.List;

@Component()
public class AASOverview extends AASOverviewTOP{

  @Override
  public Boolean isEmpty(List<AssetAdministrationShell> shells) {
    return shells == null || shells.isEmpty();
  }

}
