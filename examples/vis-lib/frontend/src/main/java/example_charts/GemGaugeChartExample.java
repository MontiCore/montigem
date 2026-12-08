/* (c) https://github.com/MontiCore/monticore */
package example_charts;

import domain.Person;
import mc.fenix.charts.gemgaugecharttypes.GemGaugeChartData;
import mc.fenix.charts.gemgaugecharttypes.GemGaugeChartDataBuilder;
import mc.fenix.charts.gemgaugecharttypes.GemGaugeChartEntry;
import mc.fenix.charts.gemgaugecharttypes.GemGaugeChartEntryBuilder;
import umlp.jsweet.extension.annotation.Component;

import java.util.Arrays;
import java.util.List;

@Component
public class GemGaugeChartExample extends GemGaugeChartExampleTOP {

  /**
   * One dial per age group, showing the average number of friends of the persons in
   * that group (rounded). Called by the GUI model via "data = getData()".
   */
  @Override
  public GemGaugeChartData getData() {
    int[] friends = {0, 0, 0};
    int[] people = {0, 0, 0};

    if (this.getPersons() != null) {
      for (Person person : this.getPersons()) {
        int year = person.getBirthday().getYear();
        int group = year < 1993 ? 0 : (year <= 1998 ? 1 : 2);
        friends[group] += person.getFriendsList().size();
        people[group]++;
      }
    }

    List<GemGaugeChartEntry> entries = Arrays.asList(
        entry("People born before 1993", friends[0], people[0]),
        entry("People born between 1993 and 1998", friends[1], people[1]),
        entry("People born after 1998", friends[2], people[2])
    );
    return new GemGaugeChartDataBuilder().entries(entries).build().get();
  }

  private GemGaugeChartEntry entry(String name, int friends, int people) {
    int average = people == 0 ? 0 : (int) Math.round((double) friends / people);
    return new GemGaugeChartEntryBuilder()
        .name(name)
        .value(average)
        .type("#friends")
        .build().get();
  }
}
