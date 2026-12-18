/* (c) https://github.com/MontiCore/monticore */
package hardy.flensburg;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.io.IOException;

@SpringBootApplication(
    scanBasePackages = {"umlp.backendrte.service.websocket"}
)
public class FlensburgServerApplication extends FlensburgServerApplicationTOP {

  public static void main(String[] args) {
    SpringApplication.run(FlensburgServerApplication.class, args);
  }

  @Override
  public void init() throws IOException {
    super.init();
    FlensburgDummies.getInstance().inventComplex();
  }

}
