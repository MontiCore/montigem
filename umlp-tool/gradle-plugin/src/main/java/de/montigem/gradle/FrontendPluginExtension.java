package de.montigem.gradle;

import org.gradle.api.model.ObjectFactory;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

import javax.inject.Inject;
import java.util.List;

public class FrontendPluginExtension {
  private final Property<Boolean> withCD2GUI;
  private final Property<Boolean> publishDomainModels;
  private final ListProperty<String> cd2guiOptions;

  @Inject
  public FrontendPluginExtension(ObjectFactory objects) {
    this.withCD2GUI = objects.property(Boolean.class);
    this.withCD2GUI.convention(false);
    this.publishDomainModels = objects.property(Boolean.class);
    // the assets are public, the domain model is not published unless requested
    this.publishDomainModels.convention(false);
    this.cd2guiOptions = objects.listProperty(String.class);
    this.cd2guiOptions.convention(List.of());
  }

  public Property<Boolean> getWithCD2GUI() {
    return withCD2GUI;
  }

  /**
   * Copy the domain model into the assets of the app (assets/models)
   */
  public Property<Boolean> getPublishDomainModels() {
    return publishDomainModels;
  }

  /**
   * Options passed on to CD2GUI when {@link #getWithCD2GUI()} is set, e.g.
   * {@code cd2guiOptions = ["NoMetrics", "NoPageInfo"]}. CD2GUI applies each option to the whole
   * diagram; {@code "ExcludeForm"} is the exception and takes the qualified name of a class as the
   * next entry: {@code ["ExcludeForm", "Domain.Address"]}.
   */
  public ListProperty<String> getCd2guiOptions() {
    return cd2guiOptions;
  }
}
