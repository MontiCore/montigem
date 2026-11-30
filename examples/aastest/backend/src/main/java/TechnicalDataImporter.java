import de.se_rwth.commons.logging.Log;
import importerutil.ImporterUtils;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.aasx.AASXDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.core.DeserializationException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.xml.XmlDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Direction;
import org.eclipse.digitaltwin.aas4j.v3.model.EntityType;
import org.eclipse.digitaltwin.aas4j.v3.model.Environment;
import org.eclipse.digitaltwin.aas4j.v3.model.Key;
import org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.ModellingKind;
import org.eclipse.digitaltwin.aas4j.v3.model.QualifierKind;
import org.eclipse.digitaltwin.aas4j.v3.model.Reference;
import org.eclipse.digitaltwin.aas4j.v3.model.ReferenceTypes;
import org.eclipse.digitaltwin.aas4j.v3.model.Resource;
import org.eclipse.digitaltwin.aas4j.v3.model.SpecificAssetId;
import org.eclipse.digitaltwin.aas4j.v3.model.StateOfEvent;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;
import org.eclipse.digitaltwin.aas4j.v3.model.AssetInformation;
import technicaldataaas.AssetInformationBuilder;
import technicaldataaas.IdentifierBuilder;
import technicaldataaas.KeyBuilder;
import technicaldataaas.LabelType;
import technicaldataaas.ReferenceBuilder;
import technicaldataaas.ResourceBuilder;
import technicaldataaas.SpecificAssetIdBuilder;
import technicaldataaas.TechnicalDataAASManagerClientImpl;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static technicaldataaas.TechnicalDataAASManager.assetInformationBuilder;
import static technicaldataaas.TechnicalDataAASManager.contentTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.identifierBuilder;
import static technicaldataaas.TechnicalDataAASManager.keyBuilder;
import static technicaldataaas.TechnicalDataAASManager.labelTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.pathTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.referenceBuilder;
import static technicaldataaas.TechnicalDataAASManager.resourceBuilder;
import static technicaldataaas.TechnicalDataAASManager.specificAssetIdBuilder;

public class TechnicalDataImporter {

  public static void main(String[] args) {

    List<String> submodelidshorts = List.of("Technical Data"); // set during generation process

    File aasPath = new File(args[0]);
    Environment env = new DefaultEnvironment();

    try (InputStream input = new FileInputStream(aasPath)) {
      if (aasPath.getName().endsWith(".aasx")) {
        env = new AASXDeserializer(input).read();

      } else if (aasPath.getName().endsWith(".json")) {
        env = new JsonDeserializer()
            .read(input, StandardCharsets.UTF_8, Environment.class);

      } else if (aasPath.getName().endsWith(".xml")) {
        env = new XmlDeserializer()
            .read(input, StandardCharsets.UTF_8);

      }
    } catch (IOException | InvalidFormatException | DeserializationException e) {
      throw new RuntimeException(e);
    }

    if (env.getAssetAdministrationShells().isEmpty()) {
      return;
    }

    for (AssetAdministrationShell shell : env.getAssetAdministrationShells()) {

      if (0 != shell.getAssetInformation().getAssetKind().compareTo(AssetKind.INSTANCE)) {
        continue;
      }

      technicaldataaas.AssetAdministrationShell cdShell = TechnicalDataAASManagerClientImpl.assetAdministrationShellBuilder();

      if (shell.getDerivedFrom() != null) {
        cdShell.setDerivedFrom(AASReference2CDReference(shell.getDerivedFrom()));
      }
      else {
        cdShell.setDerivedFromAbsent();
      }

      cdShell.setAssetInformation(AASAssetInformation2CdAssetInformation(shell.getAssetInformation()));

      if (shell.getSubmodels().isEmpty()) {
        continue;
      }

      for (Reference reference : shell.getSubmodels()) {
        if (reference == null) {
          continue;
        }

        cdShell.addSubmodel(AASReference2CDReference(reference));

        Submodel submodel = getSubmodelForReference(reference, env.getSubmodels());

        if (submodel == null) {
          continue;
        }

        List<ImporterUtils.IdentifiedAASElement> elements = ImporterUtils.getIdentifiedAasElements(submodel); // needs new function to get the id with the sme
        for (SubmodelElement submodelElement : submodel.getSubmodelElements()) {
          // check for the name of the class using the map and the identified name or using the semantic id
          // build based on that so big switch for all the classes that might get generated
          // in the switch, check for id or sem id to determine which class should be chosen
          // then for children of smc or sml look recurse but so that the result in the value of the parent is

        }
      }
    }
  }
  private static technicaldataaas.AssetInformation AASAssetInformation2CdAssetInformation(AssetInformation assetInformation) {
    AssetInformationBuilder builder = assetInformationBuilder();
    builder.assetKind(AASAssetKind2CDAssetKind(assetInformation.getAssetKind()));

    if (assetInformation.getGlobalAssetId() != null) {
      builder.globalAssetId(String2Identifier(assetInformation.getGlobalAssetId()));
    }

    for (SpecificAssetId specificAssetId : assetInformation.getSpecificAssetIds()) {
      if (specificAssetId == null) {
        continue;
      }

      builder.addSpecificAssetId(AASSpecificAssetId2CDSpecificAssetId(specificAssetId));
    }

    if (assetInformation.getAssetType() != null) {
      builder.assetType(String2Identifier(assetInformation.getAssetType()));
    }

    if (assetInformation.getDefaultThumbnail() != null) {
      builder.defaultThumbnail(AASResource2CDResource(assetInformation.getDefaultThumbnail()));
    }

    Optional<technicaldataaas.AssetInformation> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("Builder returned empty optional. Builder called with value " + assetInformation);
      return null;
    }
  }

  private static technicaldataaas.Resource AASResource2CDResource(Resource resource) {
    ResourceBuilder builder = resourceBuilder();

    builder.path(String2PathType(resource.getPath()));
    if (resource.getContentType() != null) {
      builder.contentType(String2ContentType(resource.getContentType()));
    }

    Optional<technicaldataaas.Resource> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("Resource Builder returned empty optional. Builder called with value " + resource);
      return null;
    }
  }

  private static technicaldataaas.ContentType String2ContentType(String value) {
    Optional<technicaldataaas.ContentType> temp = contentTypeBuilder().value(value).build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("ContentType Builder returned empty optional. Builder called with value " + value);
      return null;
    }
  }

  private static technicaldataaas.PathType String2PathType(String value) {
    Optional<technicaldataaas.PathType> temp = pathTypeBuilder().value(value).build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("PathType Builder returned empty optional. Builder called with value " + value);
      return null;
    }
  }

  private static technicaldataaas.SpecificAssetId AASSpecificAssetId2CDSpecificAssetId(SpecificAssetId specificAssetId) {
    SpecificAssetIdBuilder builder = specificAssetIdBuilder();

    builder.name(String2LabelType(specificAssetId.getName()));
    builder.value(String2Identifier(specificAssetId.getValue()));

    if (specificAssetId.getExternalSubjectId() != null) {
      builder.externalSubjectId(AASReference2CDReference(specificAssetId.getExternalSubjectId()));
    }

    Optional<technicaldataaas.SpecificAssetId> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("SpecificAssetId Builder returned empty optional. Builder called with value " + specificAssetId.toString());
      return null;
    }
  }

  private static technicaldataaas.LabelType String2LabelType(String value) {
    Optional<technicaldataaas.LabelType> temp = labelTypeBuilder().value(value).build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("LabelType Builder returned empty optional. Builder called with value " + value);
      return null;
    }
  }

  private static Submodel getSubmodelForReference(Reference reference, List<Submodel> submodels) {

    StringBuilder id = new StringBuilder();
    for (Key key : reference.getKeys()) {
      id.append(key.getValue());
    }

    for (Submodel submodel : submodels) {
      if (submodel.getId().contentEquals(id)) {
        return submodel;
      }
    }
    return null;
  }

  private static technicaldataaas.Reference AASReference2CDReference(Reference reference) {
    ReferenceBuilder builder = referenceBuilder();
    for (Key key : reference.getKeys()) {
      builder.addKey(keyBuilder().type(AASKeyTypes2CDKeyTypes(key.getType())).value(String2Identifier(key.getValue())));
    }

    builder.type(AASReferenceTypes2CDReferenceTypes(reference.getType()));

    if (reference.getReferredSemanticId() != null) {
      builder.referredSemanticId(AASReference2CDReference(reference.getReferredSemanticId()));
    }
    Optional<technicaldataaas.Reference> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("Builder returned empty optional for reference "+ reference.toString());
      return null;
    }
  }

  private static technicaldataaas.Identifier String2Identifier(String value) {
    Optional<technicaldataaas.Identifier> temp = identifierBuilder().value(value).build();
    if (temp.isPresent()) {
      return temp.get();
    }
    else {
      Log.error("Identifier Builder returned empty optional. Builder called with value " + value);
      return null;
    }
  }

  // simplify this to generator and not all written out (only maybe AASEntityType)
  private static technicaldataaas.KeyTypes AASKeyTypes2CDKeyTypes(KeyTypes type) {
    return technicaldataaas.KeyTypes.valueOf(type.name());
  }


  private static technicaldataaas.AssetKind AASAssetKind2CDAssetKind(AssetKind type) {
    return technicaldataaas.AssetKind.valueOf(type.name());
  }

  private static technicaldataaas.ModellingKind AASModellingKind2CDModellingKind(ModellingKind type) {
    return technicaldataaas.ModellingKind.valueOf(type.name());
  }

  private static technicaldataaas.QualifierKind AASQualifierKind2CDQualifierKind(QualifierKind type) {
    return technicaldataaas.QualifierKind.valueOf(type.name());
  }

  private static technicaldataaas.AASEntityType AASEntityType2CDEntityType(EntityType type) {
    return technicaldataaas.AASEntityType.valueOf(type.name());
  }

  private static technicaldataaas.ReferenceTypes AASReferenceTypes2CDReferenceTypes(ReferenceTypes type) {
    return technicaldataaas.ReferenceTypes.valueOf(type.name());
  }

  private static technicaldataaas.Direction AASDirection2CDDirection(Direction type) {
    return technicaldataaas.Direction.valueOf(type.name());
  }

  private static technicaldataaas.StateOfEvent AASStateOfEvent2CDStateOfEvent(StateOfEvent type) {
    return technicaldataaas.StateOfEvent.valueOf(type.name());
  }


}
