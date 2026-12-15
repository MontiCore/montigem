package technicaldataaas;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.aasx.AASXDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.core.DeserializationException;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.json.JsonDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.dataformat.xml.XmlDeserializer;
import org.eclipse.digitaltwin.aas4j.v3.model.*;
import org.eclipse.digitaltwin.aas4j.v3.model.Key;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultEnvironment;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static technicaldataaas.TechnicalDataAASManager.administrativeInformationBuilder;
import static technicaldataaas.TechnicalDataAASManager.assetAdministrationShellBuilder;
import static technicaldataaas.TechnicalDataAASManager.assetInformationBuilder;
import static technicaldataaas.TechnicalDataAASManager.contentTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.environmentBuilder;
import static technicaldataaas.TechnicalDataAASManager.extensionBuilder;
import static technicaldataaas.TechnicalDataAASManager.identifierBuilder;
import static technicaldataaas.TechnicalDataAASManager.keyBuilder;
import static technicaldataaas.TechnicalDataAASManager.labelTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.langStringBuilder;
import static technicaldataaas.TechnicalDataAASManager.multiLanguageNameTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.multiLanguageTextTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.nameTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.pathTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.referenceBuilder;
import static technicaldataaas.TechnicalDataAASManager.resourceBuilder;
import static technicaldataaas.TechnicalDataAASManager.revisionTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.specificAssetIdBuilder;
import static technicaldataaas.TechnicalDataAASManager.valueDataTypeBuilder;
import static technicaldataaas.TechnicalDataAASManager.versionTypeBuilder;

import de.se_rwth.commons.logging.Log;

public class TechnicalDataImporter {


  public static void main(String[] args) {

    TechnicalDataImporter.Import(args[0]);

  }

  public static void path(String path) {
    Path p = Path.of(path);
    System.out.println("cwd:      " + Path.of("").toAbsolutePath());
    System.out.println("resolved: " + p.toAbsolutePath());
    System.out.println("exists:   " + Files.exists(p));

  }


  public static void Import(String arg) {

    List<String> submodelidshorts = List.of("Technical Data"); // set during generation process

    File aasPath = new File(arg);
    System.out.println(aasPath);
    org.eclipse.digitaltwin.aas4j.v3.model.Environment env = new DefaultEnvironment();

    try (InputStream input = new FileInputStream(aasPath)) {
      if (aasPath.getName().endsWith(".aasx")) {
        env = new AASXDeserializer(input).read();

      } else if (aasPath.getName().endsWith(".json")) {
        env = new JsonDeserializer()
            .read(input, StandardCharsets.UTF_8, org.eclipse.digitaltwin.aas4j.v3.model.Environment.class);

      } else if (aasPath.getName().endsWith(".xml")) {
        env = new XmlDeserializer()
            .read(input, StandardCharsets.UTF_8);

      }
    } catch (IOException | InvalidFormatException | DeserializationException e) {
      System.out.println(e.getMessage());
      throw new RuntimeException(e);
    }

    if (env.getAssetAdministrationShells().isEmpty()) {
      return;
    }

    System.out.println("I LIVE");

    System.out.println(env.getAssetAdministrationShells());

    EnvironmentBuilder envBuilder = environmentBuilder();

    System.out.println("hello?");

    for (org.eclipse.digitaltwin.aas4j.v3.model.AssetAdministrationShell shell : env.getAssetAdministrationShells()) {

      if (0 != shell.getAssetInformation().getAssetKind().compareTo(org.eclipse.digitaltwin.aas4j.v3.model.AssetKind.INSTANCE)) {
        continue;
      }

      technicaldataaas.AssetAdministrationShell cdShellBuilder = assetAdministrationShellBuilder();

      if (shell.getEmbeddedDataSpecifications() != null) {
        for (EmbeddedDataSpecification embeddedDataSpecification : shell.getEmbeddedDataSpecifications()) {
          cdShellBuilder.addDataSpecification(AASReference2CDReference(embeddedDataSpecification.getDataSpecification()));
        }
      }

      System.out.println("embed succeeded");

      if (shell.getExtensions() != null) {
        for (org.eclipse.digitaltwin.aas4j.v3.model.Extension extension : shell.getExtensions()) {
          cdShellBuilder.addExtension(AASExtension2CDExtension(extension));
        }
      }

      System.out.println("extension succeeded");

      if (shell.getDescription() != null) {
        cdShellBuilder.setDescription(AASLangStringTextTypeList2CDMultiLanguageTextType(shell.getDescription()));
      }

      System.out.println("description succeeded");

      if (shell.getDisplayName() != null) {
        cdShellBuilder.setDisplayName(AASLangStringNameTypeList2CDMultiLanguageNameType(shell.getDisplayName()));
      }

      System.out.println("displayname succeeded");

      if (shell.getIdShort() != null) {
        cdShellBuilder.setIdShort(String2NameType(shell.getIdShort()));
      }

      System.out.println("idshort succeeded");

      if (shell.getAdministration() != null) {
        cdShellBuilder.setAdministration(AASAdministration2CDAdministration(shell.getAdministration()));
      }

      System.out.println("administration succeeded");

      cdShellBuilder.setId(String2Identifier(shell.getId()));

      System.out.println("id succeeded");

      if (shell.getDerivedFrom() != null) {
        cdShellBuilder.setDerivedFrom(AASReference2CDReference(shell.getDerivedFrom()));
      }
      else {
        cdShellBuilder.setDerivedFromAbsent();
      }

      cdShellBuilder.setAssetInformation(AASAssetInformation2CdAssetInformation(shell.getAssetInformation()));

      if (shell.getSubmodels().isEmpty()) {
        continue;
      }

      for (org.eclipse.digitaltwin.aas4j.v3.model.Reference reference : shell.getSubmodels()) {
        if (reference == null) {
          continue;
        }

        cdShellBuilder.addSubmodel(AASReference2CDReference(reference));

        org.eclipse.digitaltwin.aas4j.v3.model.Submodel submodel = getSubmodelForReference(reference, env.getSubmodels());

        if (submodel == null) {
          continue;
        }

        //TODO: handle the submodels
      }

      Optional<? extends technicaldataaas.AssetAdministrationShell> cdShell = cdShellBuilder.build();
      if (cdShell.isPresent()) {
        envBuilder.addAssetAdministrationShell(cdShell.get());
      } else {
        Log.warn("Asset Administration Shell Builder returned empty optional on " + shell.getIdShort());
      }
    }

    Optional<technicaldataaas.Environment> cdEnv = envBuilder.build();

  }

  private static technicaldataaas.Extension AASExtension2CDExtension(org.eclipse.digitaltwin.aas4j.v3.model.Extension extension) {
    ExtensionBuilder builder = extensionBuilder();

    builder.name(String2NameType(extension.getName()));

    if (extension.getValueType() != null) {
      builder.valueType(Optional.of(AASDataTypeDefXsd2DataTypeDefXsd(extension.getValueType())));
    }

    if (extension.getValue() != null) {
      builder.value(String2ValueDataType(extension.getValue()));
    }

    if (extension.getRefersTo() != null) {
      for (org.eclipse.digitaltwin.aas4j.v3.model.Reference reference : extension.getRefersTo()) {
        builder.addRefersTo(AASReference2CDReference(reference));
      }
    }

    if (extension.getSemanticId() != null) {
      builder.semanticId(AASReference2CDReference(extension.getSemanticId()));
    }

    if (extension.getSupplementalSemanticIds() != null) {
      for (org.eclipse.digitaltwin.aas4j.v3.model.Reference reference : extension.getSupplementalSemanticIds()) {
        builder.addSupplementalSemanticId(AASReference2CDReference(reference));
      }
    }

    Optional<technicaldataaas.Extension> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("Extension Builder returned empty optional on value " + extension);
      return null;
    }
  }

  private static technicaldataaas.MultiLanguageTextType AASLangStringTextTypeList2CDMultiLanguageTextType(List<LangStringTextType> description) {
    MultiLanguageTextTypeBuilder builder = multiLanguageTextTypeBuilder();

    for (LangStringTextType langStringTextType : description) {
      builder.addLangString(AASAbstractLangString2CDLangString(langStringTextType));
    }

    Optional<technicaldataaas.MultiLanguageTextType> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("MultiLanguageTextType Builder returned empty optional on value displayName");
      return null;
    }
  }


  private static technicaldataaas.MultiLanguageNameType AASLangStringNameTypeList2CDMultiLanguageNameType(List<LangStringNameType> displayName) {
    MultiLanguageNameTypeBuilder builder = multiLanguageNameTypeBuilder();

    for (LangStringNameType langStringNameType : displayName) {
      builder.langStringAdd(AASAbstractLangString2CDLangString(langStringNameType));
    }

    Optional<technicaldataaas.MultiLanguageNameType> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("MultiLanguageNameType Builder returned empty optional on value displayName");
      return null;
    }
  }

  private static technicaldataaas.LangString AASAbstractLangString2CDLangString(AbstractLangString abstractLangString) {
    LangStringBuilder builder = langStringBuilder();

    builder.language(abstractLangString.getLanguage());
    builder.text(abstractLangString.getText());

    Optional<technicaldataaas.LangString> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("LangString Builder returned empty optional with value " + abstractLangString);
      return null;
    }
  }

  private static technicaldataaas.AdministrativeInformation AASAdministration2CDAdministration(org.eclipse.digitaltwin.aas4j.v3.model.AdministrativeInformation administration) {
    AdministrativeInformationBuilder builder = administrativeInformationBuilder();

    if (administration.getRevision() != null) {
      builder.revision(String2RevisionType(administration.getRevision()));
    }

    if (administration.getVersion() != null) {
      builder.version(String2VersionType(administration.getVersion()));
    }

    if (administration.getCreator() != null) {
      builder.creator(AASReference2CDReference(administration.getCreator()));
    }

    if (administration.getTemplateId() != null) {
      builder.templateId(String2Identifier(administration.getTemplateId()));
    }

    if (!administration.getEmbeddedDataSpecifications().isEmpty()) {
      for (EmbeddedDataSpecification embeddedDataSpecification : administration.getEmbeddedDataSpecifications()) {
        builder.addDataSpecification(AASReference2CDReference(embeddedDataSpecification.getDataSpecification()));
      }
    }

    Optional<technicaldataaas.AdministrativeInformation> temp = builder.build();
    if (temp.isPresent()) {
      return temp.get();
    } else {
      Log.error("AdministrativeInformation Builder returned empty optional. Builder called with value " + administration);
      return null;
    }
  }

  private static technicaldataaas.AssetInformation AASAssetInformation2CdAssetInformation(org.eclipse.digitaltwin.aas4j.v3.model.AssetInformation assetInformation) {
    AssetInformationBuilder builder = assetInformationBuilder();
    builder.assetKind(AASAssetKind2CDAssetKind(assetInformation.getAssetKind()));

    if (assetInformation.getGlobalAssetId() != null) {
      builder.globalAssetId(String2Identifier(assetInformation.getGlobalAssetId()));
    }

    for (org.eclipse.digitaltwin.aas4j.v3.model.SpecificAssetId specificAssetId : assetInformation.getSpecificAssetIds()) {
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

  private static technicaldataaas.Resource AASResource2CDResource(org.eclipse.digitaltwin.aas4j.v3.model.Resource resource) {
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


  private static technicaldataaas.SpecificAssetId AASSpecificAssetId2CDSpecificAssetId(org.eclipse.digitaltwin.aas4j.v3.model.SpecificAssetId specificAssetId) {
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

  private static <T> T buildOrLog(String typeName, String value,
                                  Function<String, Optional<T>> builder) {
    return builder.apply(value).orElseGet(() -> {
      Log.error(typeName + " Builder returned empty optional. Builder called with value " + value);
      return null;
    });
  }

  private static technicaldataaas.NameType String2NameType(String value) {
    return buildOrLog("NameType", value,
        v -> nameTypeBuilder().value(v).build());
  }

  private static technicaldataaas.LabelType String2LabelType(String value) {
    return buildOrLog("LabelType", value,
        v -> labelTypeBuilder().value(v).build());
  }

  private static technicaldataaas.VersionType String2VersionType(String value) {
    return buildOrLog("VersionType", value,
        v -> versionTypeBuilder().value(v).build());
  }

  private static technicaldataaas.RevisionType String2RevisionType(String value) {
    return buildOrLog("RevisionType", value,
        v -> revisionTypeBuilder().value(v).build());
  }

  private static technicaldataaas.ContentType String2ContentType(String value) {
    return buildOrLog("ContentType", value,
        v -> contentTypeBuilder().value(v).build());
  }

  private static technicaldataaas.PathType String2PathType(String value) {
    return buildOrLog("PathType", value,
        v -> pathTypeBuilder().value(v).build());
  }

  private static technicaldataaas.Identifier String2Identifier(String value) {
    return buildOrLog("Identifier", value,
        v -> identifierBuilder().value(v).build());
  }

  private static technicaldataaas.ValueDataType String2ValueDataType(String value) {
    return buildOrLog("ValueDataType", value,
        v -> valueDataTypeBuilder().value(v).build());
  }

  private static org.eclipse.digitaltwin.aas4j.v3.model.Submodel getSubmodelForReference(org.eclipse.digitaltwin.aas4j.v3.model.Reference reference, List<org.eclipse.digitaltwin.aas4j.v3.model.Submodel> submodels) {

    StringBuilder id = new StringBuilder();
    for (org.eclipse.digitaltwin.aas4j.v3.model.Key key : reference.getKeys()) {
      id.append(key.getValue());
    }

    for (Submodel submodel : submodels) {
      if (submodel.getId().contentEquals(id)) {
        return submodel;
      }
    }
    return null;
  }

  private static technicaldataaas.Reference AASReference2CDReference(org.eclipse.digitaltwin.aas4j.v3.model.Reference reference) {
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


  // simplify this to generator and not all written out (only maybe AASEntityType)
  private static technicaldataaas.KeyTypes AASKeyTypes2CDKeyTypes(org.eclipse.digitaltwin.aas4j.v3.model.KeyTypes type) {
    return technicaldataaas.KeyTypes.valueOf(type.name());
  }


  private static technicaldataaas.AssetKind AASAssetKind2CDAssetKind(org.eclipse.digitaltwin.aas4j.v3.model.AssetKind type) {
    return technicaldataaas.AssetKind.valueOf(type.name());
  }

  private static technicaldataaas.ModellingKind AASModellingKind2CDModellingKind(org.eclipse.digitaltwin.aas4j.v3.model.ModellingKind type) {
    return technicaldataaas.ModellingKind.valueOf(type.name());
  }

  private static technicaldataaas.QualifierKind AASQualifierKind2CDQualifierKind(org.eclipse.digitaltwin.aas4j.v3.model.QualifierKind type) {
    return technicaldataaas.QualifierKind.valueOf(type.name());
  }

  private static technicaldataaas.AASEntityType AASEntityType2CDEntityType(EntityType type) {
    return technicaldataaas.AASEntityType.valueOf(type.name());
  }

  private static technicaldataaas.ReferenceTypes AASReferenceTypes2CDReferenceTypes(org.eclipse.digitaltwin.aas4j.v3.model.ReferenceTypes type) {
    return technicaldataaas.ReferenceTypes.valueOf(type.name());
  }

  private static technicaldataaas.Direction AASDirection2CDDirection(org.eclipse.digitaltwin.aas4j.v3.model.Direction type) {
    return technicaldataaas.Direction.valueOf(type.name());
  }

  private static technicaldataaas.StateOfEvent AASStateOfEvent2CDStateOfEvent(org.eclipse.digitaltwin.aas4j.v3.model.StateOfEvent type) {
    return technicaldataaas.StateOfEvent.valueOf(type.name());
  }

  private static technicaldataaas.DataTypeDefXsd AASDataTypeDefXsd2DataTypeDefXsd(org.eclipse.digitaltwin.aas4j.v3.model.DataTypeDefXsd type) {
    return technicaldataaas.DataTypeDefXsd.valueOf(type.name());
  }


}
