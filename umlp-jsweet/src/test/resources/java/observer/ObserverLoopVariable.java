package observer;

import umlp.backendrte.common.GemIdentifiable;
import umlp.jsweet.extension.annotation.ObserverRegistrationParams;

import java.util.List;

public class ObserverLoopVariable {

  public static class Item implements GemIdentifiable {
    public long getGemId() {
      return 0;
    }

    public boolean isSelected() {
      return true;
    }
  }

  @ObserverRegistrationParams
  public String countSelected(List<Item> items) {
    int selected = 0;
    for (Item item : items) {
      if (item.isSelected()) {
        selected++;
      }
    }
    return selected + "/" + items.size();
  }

  @ObserverRegistrationParams
  public int countKeywordVariable(List<Item> items) {
    int selected = 0;
    for (Item function : items) {
      if (function.isSelected()) {
        selected++;
      }
    }
    return selected;
  }

  @ObserverRegistrationParams
  public int countNames(List<String> names) {
    int length = 0;
    for (String name : names) {
      length += name.length();
    }
    return length;
  }

  public int countWithoutObserverParams(List<Item> items) {
    int selected = 0;
    for (Item other : items) {
      if (other.isSelected()) {
        selected++;
      }
    }
    return selected;
  }
}
