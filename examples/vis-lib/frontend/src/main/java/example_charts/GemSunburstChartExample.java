/* (c) https://github.com/MontiCore/monticore */
package example_charts;

import com.google.common.collect.Lists;
import domain.Person;
import mc.fenix.charts.gemsunburstcharttypes.GemSunburstData;
import mc.fenix.charts.gemsunburstcharttypes.GemSunburstDataBuilder;
import mc.fenix.charts.gemsunburstcharttypes.GemSunburstEntry;
import umlp.jsweet.extension.annotation.Component;

import java.util.ArrayList;

@Component
public class GemSunburstChartExample extends GemSunburstChartExampleTOP {

  @Override
  public GemSunburstData getData() {
    if (this.getPersons() == null) {
      return null;
    }
    GemSunburstData data = new GemSunburstDataBuilder().entry(new GemSunburstEntry("All persons", this.getPersons().size()))
        .subEntries(Lists.newArrayList(
            new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born before 1993", 0))
                .subEntries(Lists.newArrayList(
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born before 1987", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1987-1991", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1992", 0))
                        .subEntries(new ArrayList<>()).build().get()
                )).build().get(),
            new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1993-1998", 0))
                .subEntries(Lists.newArrayList(
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1993-1994", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1995-1997", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1998", 0))
                        .subEntries(new ArrayList<>()).build().get()
                )).build().get(),
            new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born after 1998", 0))
                .subEntries(Lists.newArrayList(
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 1999-2000", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born 2001-2002", 0))
                        .subEntries(new ArrayList<>()).build().get(),
                    new GemSunburstDataBuilder().entry(new GemSunburstEntry("Born after 2002", 0))
                        .subEntries(new ArrayList<>()).build().get()
                )).build().get())
        ).build().get();

    for (Person person : this.getPersons()) {
      int birthday = person.getBirthday().getYear();
      if (birthday < 1993) {
        data.getSubEntries(0).getEntry().setValue(data.getSubEntries(0).getEntry().getValue() + 1);
        if (birthday < 1987) {
          data.getSubEntries(0).getSubEntries(0).getEntry().setValue(data.getSubEntries(0).getSubEntries(0).getEntry().getValue() + 1);
        }
        else if (birthday < 1992) {
          data.getSubEntries(0).getSubEntries(1).getEntry().setValue(data.getSubEntries(0).getSubEntries(1).getEntry().getValue() + 1);
        }
        else {
          data.getSubEntries(0).getSubEntries(2).getEntry().setValue(data.getSubEntries(0).getSubEntries(2).getEntry().getValue() + 1);
        }
      }
      else if (birthday <= 1998) {
        data.getSubEntries(1).getEntry().setValue(data.getSubEntries(1).getEntry().getValue() + 1);
        if (birthday < 1995) {
          data.getSubEntries(1).getSubEntries(0).getEntry().setValue(data.getSubEntries(1).getSubEntries(0).getEntry().getValue() + 1);
        }
        else if (birthday < 1998) {
          data.getSubEntries(1).getSubEntries(1).getEntry().setValue(data.getSubEntries(1).getSubEntries(1).getEntry().getValue() + 1);
        }
        else {
          data.getSubEntries(1).getSubEntries(2).getEntry().setValue(data.getSubEntries(1).getSubEntries(2).getEntry().getValue() + 1);
        }
      }
      else {
        data.getSubEntries(2).getEntry().setValue(data.getSubEntries(2).getEntry().getValue() + 1);
        if (birthday < 2001) {
          data.getSubEntries(2).getSubEntries(0).getEntry().setValue(data.getSubEntries(2).getSubEntries(0).getEntry().getValue() + 1);
        }
        else if (birthday < 2003) {
          data.getSubEntries(2).getSubEntries(1).getEntry().setValue(data.getSubEntries(2).getSubEntries(1).getEntry().getValue() + 1);
        }
        else {
          data.getSubEntries(2).getSubEntries(2).getEntry().setValue(data.getSubEntries(2).getSubEntries(2).getEntry().getValue() + 1);
        }
      }
    }
    return data;
  }

}
