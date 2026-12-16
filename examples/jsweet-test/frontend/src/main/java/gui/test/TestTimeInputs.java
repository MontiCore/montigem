/* (c) https://github.com/MontiCore/monticore */
package gui.test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** java.time text inputs, see TimeInputsE2ETest */
public class TestTimeInputs extends TestTimeInputsTOP {

  @Override
  public String describe(LocalDate date, LocalTime time, LocalDateTime dateTime) {
    return "date=" + date + " time=" + time + " dateTime=" + dateTime;
  }
}
