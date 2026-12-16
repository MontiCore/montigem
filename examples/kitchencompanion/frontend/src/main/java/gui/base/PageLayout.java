package gui.base;

import def.dom.Globals;

import java.util.ArrayList;
import java.util.List;

public class PageLayout extends PageLayoutTOP {
  private static final int SNOWFLAKE_COUNT = 24;

  @Override
  public void init() {
    super.init();
    setDocumentOverflowY("hidden");
  }

  @Override
  public List<Integer> snowflakeIds() {
    List<Integer> flakes = new ArrayList<>();
    for (int i = 0; i < SNOWFLAKE_COUNT; i++) {
      flakes.add(i);
    }
    return flakes;
  }

  @Override
  public Boolean isWinterSeason() {
    return Season.isWinterToday();
  }

  @Override
  public void destroy() {
    setDocumentOverflowY("");
    super.destroy();
  }

  private void setDocumentOverflowY(String value) {
    Globals.document.documentElement.style.overflowY = value;
  }
}
