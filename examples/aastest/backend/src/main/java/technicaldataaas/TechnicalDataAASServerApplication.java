package technicaldataaas;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;


import java.io.IOException;
import java.util.Optional;

@SpringBootApplication(
    scanBasePackages = {"umlp.backendrte.service.websocket", "umlp.backendrte.service.rest", "service"}
)
public class TechnicalDataAASServerApplication extends TechnicalDataAASServerApplicationTOP{
  public static void main(String[] args) {
    SpringApplication.run(TechnicalDataAASServerApplication.class, args);
  }

  @PostConstruct
  @Override
  public void init() throws IOException {
    super.init();

    Optional<Identifier> identifier = TechnicalDataAASManager.identifierBuilder().value("IDIDIDIDIDID").build();

    if (identifier.isEmpty()) {
      throw new RuntimeException("Identifier is empty");
    }

    Optional<NameType> nameType = TechnicalDataAASManager.nameTypeBuilder().value("SHORTNAME").build();

    if (nameType.isEmpty()) {
      throw new  RuntimeException("Name type is empty");
    }

    Optional<AssetInformation> assetInformation = TechnicalDataAASManager.assetInformationBuilder().assetKind(AssetKind.INSTANCE).build();

    if (assetInformation.isEmpty()) {
      throw new   RuntimeException("Asset information is empty");
    }

    var shell = TechnicalDataAASManager.assetAdministrationShellBuilder()
        .id(identifier.get())
        .idShort(nameType.get())
        .assetInformation(assetInformation.get())
            .build();

    if (shell.isEmpty()) {
      throw new   RuntimeException("Shell is empty");
    }

    Optional<Identifier> identifier2 = TechnicalDataAASManager.identifierBuilder().value("subid").build();

    if (identifier2.isEmpty()) {

      throw new RuntimeException("Identifier2 is empty");
    }

    var submodel = TechnicalDataAASManager.technicalDataBuilder()
        .id(identifier2.get())
        .build();

    if (submodel.isEmpty()) {

      throw new    RuntimeException("Submodel is empty");
    }


    Optional<Environment> env = TechnicalDataAASManager.environmentBuilder()
        .assetAdministrationShellAdd(shell.get())
        .submodelAdd(submodel.get())
        .build();

    if (env.isEmpty()) {
      throw new   RuntimeException("Environment is empty");
    }
  }

}
