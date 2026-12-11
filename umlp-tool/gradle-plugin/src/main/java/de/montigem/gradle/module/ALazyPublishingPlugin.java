package de.montigem.gradle.module;

import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.PublishArtifact;
import org.gradle.api.component.AdhocComponentWithVariants;
import org.gradle.api.component.ConfigurationVariantDetails;
import org.gradle.api.component.SoftwareComponentFactory;
import org.gradle.api.file.DuplicatesStrategy;
import org.gradle.api.internal.artifacts.dsl.LazyPublishArtifact;
import org.gradle.api.internal.file.FileResolver;
import org.gradle.api.internal.project.ProjectInternal;
import org.gradle.api.internal.tasks.TaskDependencyFactory;
import org.gradle.api.plugins.BasePlugin;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Jar;

public abstract class ALazyPublishingPlugin {

  public static final String MODULE_SOURCES_JAR_TASK = "moduleSourcesJar";
  public static final String MODULE_SOURCES_ELEMENTS_CONFIG = "moduleSourcesElements";
  /**
   * Not "sources": that is the classifier of the sourcesJar of {@code java { withSourcesJar() }},
   * which would write the same file (and the publication would contain two artifacts with the same classifier)
   */
  public static final String MODULE_SOURCES_CLASSIFIER = "jsweet-sources";

  final SoftwareComponentFactory softwareComponentFactory;
  final TaskDependencyFactory taskDependencyFactory;
  public ALazyPublishingPlugin(SoftwareComponentFactory softwareComponentFactory, TaskDependencyFactory taskDependencyFactory) {
    this.softwareComponentFactory = softwareComponentFactory;
    this.taskDependencyFactory = taskDependencyFactory;
  }

  /**
   * Create a lazy {@link org.gradle.api.internal.artifacts.publish.ArchivePublishArtifact} from a given
   * {@link Jar} task.
   * Provides compatibility between gradle 7 and 8
   * --
   * This is important for Gradle's dependency substition to work,
   *  otherwise hand-written reloactions have to be written.
   */
  protected PublishArtifact createPublishedArtifact(TaskProvider<Jar> jarTaskProvider, Project project) {
    try {
      // Attempt to use the Gradle 7.4.2 constructor via reflection
      return LazyPublishArtifact.class
          .getConstructor(org.gradle.api.provider.Provider.class, String.class, FileResolver.class)
          .newInstance(jarTaskProvider, null, ((ProjectInternal) project).getFileResolver());
    } catch (ReflectiveOperationException e7) {
      // If the 7.4.2 constructor is not found, try the Gradle 8 constructor
      try {
        // Gradle 8 - the TaskDependencyFactory parameter was added
        return LazyPublishArtifact.class.getConstructor(org.gradle.api.provider.Provider.class, String.class, FileResolver.class, TaskDependencyFactory.class)
            .newInstance(jarTaskProvider, null, ((ProjectInternal) project).getFileResolver(), taskDependencyFactory);
      } catch (ReflectiveOperationException e8) {
        throw new IllegalStateException("Incompatible LazyPublishArtifact constructor in gradle " + project.getGradle().getGradleVersion(), e8);
      }
    }
  }

  /**
   * Publishes the Java sources of the main source set of {@code target} as a sources jar,
   * the generated sources (e.g., of umlp2java or gui2java) included.
   * Applications get them via {@code montigemModuleSources}: JSweet needs the sources of the module's types,
   * e.g., to add the default methods of a module interface to the classes of the application that implement it,
   * but must not transpile them, as their TypeScript code comes from the npm package of the module.
   */
  protected void publishModuleSourcesJar(Project target) {
    target.getPluginManager().withPlugin("java", plugin -> {
      SourceSet main = target.getExtensions().getByType(SourceSetContainer.class)
          .getByName(SourceSet.MAIN_SOURCE_SET_NAME);
      TaskProvider<Jar> sourcesJar = target.getTasks().register(MODULE_SOURCES_JAR_TASK, Jar.class, task -> {
        task.setGroup("build");
        task.getArchiveClassifier().set(MODULE_SOURCES_CLASSIFIER);
        task.from(main.getAllJava());
        // the source folders come first: a hand-written file (e.g., package-info.java) wins over a generated one
        task.setDuplicatesStrategy(DuplicatesStrategy.EXCLUDE);
        task.setIncludeEmptyDirs(false);
        // generator tasks fingerprint this jar byte-wise, file timestamps would defeat the build cache
        task.setPreserveFileTimestamps(false);
        task.setReproducibleFileOrder(true);
      });
      target.getTasks().named(BasePlugin.ASSEMBLE_TASK_NAME).configure(t -> t.dependsOn(sourcesJar));

      Configuration sourcesElements = target.getConfigurations().create(MODULE_SOURCES_ELEMENTS_CONFIG, conf -> {
        conf.setCanBeConsumed(true);
        conf.setCanBeResolved(false);
        conf.setDescription("Published Java sources of the module");
        ModulePlugin.addModuleSourcesJarAttributes(conf, target);
      });
      target.getArtifacts().add(sourcesElements.getName(), sourcesJar);
      ((AdhocComponentWithVariants) target.getComponents().getByName("java"))
          .addVariantsFromConfiguration(sourcesElements, ConfigurationVariantDetails::mapToOptional);
      // Tell gradle, that the jar tasks builds a publication
      sourcesElements.getOutgoing().getArtifacts().add(createPublishedArtifact(sourcesJar, target));
    });
  }
}
