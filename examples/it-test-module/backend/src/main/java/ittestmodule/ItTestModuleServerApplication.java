/* (c) https://github.com/MontiCore/monticore */
package ittestmodule;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(
    scanBasePackages = {"umlp.backendrte.service.websocket", "umlp.backendrte.service.rest", "service"}
)
public class ItTestModuleServerApplication extends ItTestModuleServerApplicationTOP {

  public static void main(String[] args) {
    SpringApplication.run(ItTestModuleServerApplication.class, args);
  }
}
