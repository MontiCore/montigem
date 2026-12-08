/* (c) https://github.com/MontiCore/monticore */
package navigation;

import common.ExplanationSettings;
import umlp.jsweet.extension.annotation.Component;

import java.util.function.Consumer;

@Component
public class Navigation extends NavigationTOP {

  @Override
  public void init() {
    super.init();
  }

  @Override
  public Consumer<Void> showAllExplanations() {
    return $ -> ExplanationSettings.setAllHidden(false);
  }

  @Override
  public Consumer<Void> hideAllExplanations() {
    return $ -> ExplanationSettings.setAllHidden(true);
  }
}
