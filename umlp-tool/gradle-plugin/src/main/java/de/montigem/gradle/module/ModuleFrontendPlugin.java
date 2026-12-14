package de.montigem.gradle.module;

import com.github.gradle.node.NodeExtension;
import com.github.gradle.node.NodePlugin;
import com.github.gradle.node.npm.task.NpmInstallTask;
import com.github.gradle.node.npm.task.NpmSetupTask;
import com.github.gradle.node.npm.task.NpmTask;
import com.github.gradle.node.npm.task.NpxTask;
import com.github.gradle.node.task.NodeSetupTask;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.monticore.gradle.common.CommonMCTask;
import de.montigem.gradle.DependencyPlugin;
import de.montigem.gradle.MGBasePlugin;
import de.montigem.gradle.specific.CreateNpmrcTask;
import de.montigem.gradle.specific.GUIJava2TSTask;
import de.montigem.gradle.specific.FrontendJson;
import de.montigem.gradle.specific.GenerateLibIndexTask;
import de.montigem.gradle.specific.PrepareGeneratorDiffTask;
import de.montigem.gradle.specific.SetupModuleWorkspaceTask;
import de.montigem.gradle.specific.GUI2JavaTask;
import de.montigem.gradle.specific.GUI2SymTask;
import de.montigem.gradle.specific.integrationtesting.LocalNpmAdduserTask;
import de.montigem.gradle.specific.integrationtesting.StartLocalNpmRegistryTask;
import de.montigem.gradle.specific.UMLP2SymTask;
import de.montigem.gradle.specific.UMLP2TSTask;
import de.montigem.gradle.specific.UMLPJava2TSTask;
import de.montigem.gradle.specific.cd.CD2JavaTask;
import de.montigem.gradle.specific.serialize.CD2SymTask;
import groovy.lang.Closure;
import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.ExternalModuleDependency;
import org.gradle.api.artifacts.repositories.MavenArtifactRepository;
import org.gradle.api.artifacts.repositories.MavenRepositoryContentDescriptor;
import org.gradle.api.attributes.Bundling;
import org.gradle.api.attributes.Category;
import org.gradle.api.attributes.LibraryElements;
import org.gradle.api.attributes.Usage;
import org.gradle.api.component.AdhocComponentWithVariants;
import org.gradle.api.component.ConfigurationVariantDetails;
import org.gradle.api.component.SoftwareComponentFactory;
import org.gradle.api.file.Directory;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFile;
import org.gradle.api.internal.tasks.TaskDependencyFactory;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.internal.FileUtils;

import javax.inject.Inject;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static de.montigem.gradle.FrontendBasePlugin.GUI2JAVA_TASK;
import static de.montigem.gradle.FrontendBasePlugin.TEST_TIMEOUT;
import static de.montigem.gradle.FrontendBasePlugin.UMLP_GROUP_NAME;
import static de.montigem.gradle.FrontendBasePlugin.addClientRTEDependency;
import static de.montigem.gradle.FrontendBasePlugin.addGUITypesDependency;
import static de.montigem.gradle.FrontendBasePlugin.addProjectDependencies;
import static de.montigem.gradle.FrontendBasePlugin.getModels;
import static de.montigem.gradle.FrontendBasePlugin.inRTE;
import static de.montigem.gradle.FrontendBasePlugin.inUMLP;
import static de.montigem.gradle.FrontendBasePlugin.npmDistTag;
import static de.montigem.gradle.FrontendBasePlugin.umlpVersion;
import static de.montigem.gradle.FrontendBasePlugin.useLocalDependencies;
import static de.montigem.gradle.FrontendBasePlugin.useNpmDistTag;
import static de.montigem.gradle.FrontendPlugin.CD2JAVA_TASK;
import static de.montigem.gradle.FrontendPlugin.CD2SYM_TASK;
import static de.montigem.gradle.FrontendPlugin.GUI_JAVA2TS_TASK;
import static de.montigem.gradle.FrontendPlugin.JSWEET_TOOL_CONFIG;
import static de.montigem.gradle.FrontendPlugin.SRC_UMLP_CONFIG;
import static de.montigem.gradle.FrontendPlugin.UMLP_JAVA2TS_TASK;
import static de.montigem.gradle.FrontendPlugin.addModuleSources;
import static de.montigem.gradle.FrontendPlugin.registerExtractModuleSources;
import static de.montigem.gradle.FrontendPlugin.defaultExcludedSources;
import static de.montigem.gradle.FrontendPlugin.setupJSweetClasspath;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_UMLP_SYMBOLS_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_IMPORT_MAP_CONFIG;
import static de.montigem.gradle.module.ModulePlugin.UMLP2SYM_TASK;


public class ModuleFrontendPlugin extends ALazyPublishingPlugin implements Plugin<Project> {

  public static final String GUI2SYM_TASK = "gui2sym";
  public static final String UMLP2TS_TASK = "umlp2ts";
  public static final String GUI2SYM_JAR_TASK = "gui2symJar";
  public static final String BUILD_LIB_TASK = "buildLib";
  public static final String GENERATE_INDEX_TASK = "generateIndex";
  public static final String PREPARE_LIB_TASK = "prepareLib";
  public static final String TEST_LIB_TASK = "testLib";
  public static final String PUBLISH_LIBS_LOCAL_TASK = "publishLibsToLocalNpmRepo";
  public static final String INSTALL_TEST_BROWSER_TASK = "installTestBrowser";

  @Inject
  public ModuleFrontendPlugin(SoftwareComponentFactory softwareComponentFactory, TaskDependencyFactory taskDependencyFactory) {
    super(softwareComponentFactory, taskDependencyFactory);
  }

  @Override
  public void apply(Project project) {
    project.getPluginManager().apply(NodePlugin.class);
    // track only node_modules/.package-lock.json, hashing all of node_modules takes minutes
    project.getExtensions().getByType(NodeExtension.class).getFastNpmInstall().set(true);
    project.getPluginManager().apply("java-library");
    project.getPluginManager().apply("maven-publish");
    if (!inRTE(project)) {
      project.getPluginManager().apply(MGBasePlugin.class);
    }
    else {
      project.getPluginManager().apply(DependencyPlugin.class);
    }

    addClientRTEDependency(project);

    AdhocComponentWithVariants javaComponent = (AdhocComponentWithVariants) project.getComponents().getByName("java");
    // contains e.g. [ project(":umlp-rte:frontend:arrange"), project(":umlp-rte:frontend:basic") ]
    ModuleFrontendPluginExtension extension = project.getExtensions()
        .create("montigem", ModuleFrontendPluginExtension.class);

    Provider<Boolean> useLocalNpmRepo = project.getProviders()
        .gradleProperty("useLocalNpmRepo")
        .map(Boolean::parseBoolean)
        .orElse(false);
    Provider<Boolean> publishToLocalNpmRepo = project.getProviders()
        .gradleProperty("publishToLocalNpmRepo")
        .map(Boolean::parseBoolean)
        .orElse(false);
    // the libs are published as prepatch versions, e.g. 9.0.3 -> 9.0.4-20261028143012, with the
    // dist-tag of the MontiGem version, e.g. `g-7.10.0`, and their peer dependencies on @umlp and
    // @montigem libs point to this tag
    String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    NodeExtension workspaceNode = project.getExtensions().getByType(NodeExtension.class);
    Directory sourceWorkspace = project.getLayout().getProjectDirectory();
    DirectoryProperty workspace = project.getObjects().directoryProperty();
    workspace.set(sourceWorkspace);
    Provider<RegularFile> downloadNpmrc = workspace.map(dir -> dir.file(".npmrc"));
    Provider<Map<String, String>> isolatedNpmEnvironment = project.getProviders().provider(() ->
        useLocalNpmRepo.get() || publishToLocalNpmRepo.get()
            ? Map.of("npm_config_userconfig", downloadNpmrc.get().getAsFile().getAbsolutePath())
            : Map.of());

    TaskProvider<CreateNpmrcTask> npmrc4download = project.getTasks().register("npmrc4download", CreateNpmrcTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getNpmrcFile().set(downloadNpmrc);
      task.getUseLocalNpmRepo().set(useLocalNpmRepo);
    });
    TaskProvider<NpmTask> npmInstall = project.getTasks().named("npmInstall", NpmTask.class);
    npmInstall.configure(task -> {
      task.dependsOn(npmrc4download);
      task.getEnvironment().putAll(isolatedNpmEnvironment);
    });
    if (useLocalNpmRepo.get() || publishToLocalNpmRepo.get()) {
      StartLocalNpmRegistryTask.requiredBy(project, npmInstall);
    }

    // browser-based lib tests need the browser revision of the installed playwright,
    // the install is a no-op if that revision is present already
    TaskProvider<NpxTask> installTestBrowser = project.getTasks().register(INSTALL_TEST_BROWSER_TASK, NpxTask.class, task -> {
      task.setGroup("verification");
      task.setDescription("Installs the Playwright browser used by the lib tests.");
      task.dependsOn(npmInstall);
      task.getCommand().set("playwright");
      task.getArgs().set(List.of("install", "chromium-headless-shell"));
      task.getEnvironment().putAll(isolatedNpmEnvironment);
      task.onlyIf("playwright is installed", t ->
          workspace.get().dir("node_modules/playwright-core").getAsFile().exists());
      // the Angular unit-test runner launches this Chrome instead, e.g. in CI
      task.onlyIf("CHROME_BIN is not set", t ->
          !project.getProviders().environmentVariable("CHROME_BIN").isPresent());
    });

    Provider<RegularFile> localNpmrc = project.getLayout().getBuildDirectory()
        .file("localNpmRepo/.npmrc");
    TaskProvider<LocalNpmAdduserTask> localNpmAdduser = project.getTasks().register(
        "localNpmAdduser", LocalNpmAdduserTask.class, task -> {
          task.setGroup("publishing");
          task.setDescription("Logs in using an isolated build-local npm configuration.");
          task.getNpmrcFile().set(localNpmrc);
          task.onlyIf("local npm publishing is enabled", t -> publishToLocalNpmRepo.get());
        });
    if (publishToLocalNpmRepo.get()) {
      StartLocalNpmRegistryTask.requiredBy(project, localNpmAdduser);
    }

    // default models folder
    Directory models = getModels(project);
    // default .umlp file(s)
    Set<File> umlp;
    // default name(s) of .umlp file(s)
    List<String> domainNames;

    if (models.getAsFile().exists()) {
      umlp = models.getAsFileTree().matching(spec -> spec.include("**/*.umlp")).getFiles();
      if (!umlp.isEmpty()) {
        domainNames = umlp.stream()
            .map(File::getName)
            .map(FileUtils::removeExtension)
            .collect(Collectors.toList());
      }
      else {
        domainNames = Collections.emptyList();
      }
    }
    else {
      umlp = new HashSet<>();
      domainNames = Collections.emptyList();
    }

    Optional<Project> parent = Optional.ofNullable(project.getParent());
    Optional<Project> backend;
    if (parent.isPresent()) {
      backend = Optional.ofNullable(parent.get()
          .findProject(parent.get().getPath() + ":backend"));
      if (backend.isPresent()) {
        project.getDependencies().add("implementation", backend.get());
      }
    }
    else {
      backend = Optional.empty();
    }

    // look for umlp2sym task in parent and take its output if parent present
    Optional<TaskProvider<UMLP2SymTask>> umlp2sym;
    if (parent.isPresent()) {
      umlp2sym = Optional.of(parent.get().getTasks().named(UMLP2SYM_TASK, UMLP2SymTask.class));
    }
    else {
      umlp2sym = Optional.empty();
    }

    // Create the import map jar
    TaskProvider<Jar> umlp2impJar = umlp2impInit(project, javaComponent);
    TaskProvider<Jar> gui2symJar = gui2symInit(project, javaComponent);

    List<TaskProvider<NpmTask>> buildSubprojects = new ArrayList<>();
    List<TaskProvider<NpmTask>> publishSubprojects = new ArrayList<>();
    List<TaskProvider<NpmTask>> testSubprojects = new ArrayList<>();

    SourceSet mainSourceSet = project.getExtensions()
        .getByType(SourceSetContainer.class)
        .getByName(SourceSet.MAIN_SOURCE_SET_NAME);

    if (!inRTE(project)) {
      if (inUMLP(project) && useLocalDependencies(project)) {
        project.getDependencies().add("implementation", project.project(":umlp-rte:backend"));
      }
      else {
        project.getDependencies().add("implementation", "umlp:umlp-rte:" + umlpVersion(project));
      }
    }

    addJSweetDependencies(project);

    project.afterEvaluate(p -> {
      Map<Project, TaskProvider<SetupModuleWorkspaceTask>> stagedLibraries = new LinkedHashMap<>();
      boolean stageWorkspace = requiresManifestResolution(project, sourceWorkspace) || extension.getLibs().stream()
          .anyMatch(library -> requiresManifestResolution(library, library.getLayout().getProjectDirectory()));
      if (stageWorkspace) {
        Map<File, Provider<Directory>> libraryLinks = new LinkedHashMap<>();
        for (Project library : extension.getLibs()) {
          Directory source = library.getLayout().getProjectDirectory();
          Provider<Directory> stagedLibrary = project.getLayout().getBuildDirectory()
              .dir("npmWorkspace/.libraries/" + library.getName());
          stagedLibraries.put(library, registerNpmWorkspace(library, "setupLibraryWorkspace",
              source, stagedLibrary, false, Map.of()));
          libraryLinks.put(source.getAsFile(), stagedLibrary);
        }
        workspace.set(project.getLayout().getBuildDirectory().dir("npmWorkspace"));
        workspaceNode.getNodeProjectDir().set(workspace);
        TaskProvider<SetupModuleWorkspaceTask> setupWorkspace = registerNpmWorkspace(project, "setupModuleWorkspace",
            sourceWorkspace, workspace, true, libraryLinks);
        setupWorkspace.configure(task -> task.dependsOn(stagedLibraries.values()));
        npmrc4download.configure(task -> task.dependsOn(setupWorkspace));
      }
      for (Project subproject : extension.getLibs()) {
        TaskProvider<SetupModuleWorkspaceTask> stagedLibrary = stagedLibraries.get(subproject);
        Provider<RegularFile> libraryManifest = stagedLibrary == null
            ? subproject.provider(() -> subproject.getLayout().getProjectDirectory().file("package.json"))
            : stagedLibrary.flatMap(SetupModuleWorkspaceTask::getPackageJson);
        if (stagedLibrary != null) {
          npmInstall.configure(task -> task.getInputs().file(libraryManifest).withPropertyName(
              "libraryManifest." + subproject.getName()));
        }

        // The npm tasks of the lib (buildLib, testLib, publishLib) need the node plugin in the lib, but they run in
        // the workspace (this project: package.json, angular.json, node_modules) with the node of the workspace.
        // Only the workspace sets node up and installs the packages: the setup tasks of a lib would download node
        // again, or, in the node directory of the workspace, empty it while tasks of the workspace use it
        subproject.getPluginManager().apply(NodePlugin.class);
        subproject.getPlugins().withId("com.github.node-gradle.node", plugin -> {
          NodeExtension node = subproject.getExtensions().getByType(NodeExtension.class);
          node.getNodeProjectDir().set(workspace);
          node.getFastNpmInstall().set(true);
          node.getDownload().set(workspaceNode.getDownload());
          node.getVersion().set(workspaceNode.getVersion());
          node.getNpmVersion().set(workspaceNode.getNpmVersion());
          node.getDistBaseUrl().set(workspaceNode.getDistBaseUrl());
          node.getWorkDir().set(workspaceNode.getWorkDir());
          node.getNpmWorkDir().set(workspaceNode.getNpmWorkDir());
          for (String setupTask : List.of(NodeSetupTask.NAME, NpmSetupTask.NAME, NpmInstallTask.NAME)) {
            subproject.getTasks().named(setupTask).configure(task -> {
              task.setEnabled(false);
              task.dependsOn(project.getTasks().named(setupTask));
            });
          }
        });
        if (!inRTE(subproject)) {
          subproject.getPluginManager().apply(MGBasePlugin.class);
        }
        else {
          subproject.getPluginManager().apply(DependencyPlugin.class);
        }

        // if java plugin is applied in build.gradle, disable compileJava for subprojects
        subproject.getTasks().matching(t -> t.getName().equals("compileJava"))
            .configureEach(t -> t.setEnabled(false));

        Provider<String> libQName = extension.getLibScope().map(v -> v + "/" + subproject.getName());
        Provider<Directory> libBuildDir = p.getLayout().getBuildDirectory().dir("dist/" + subproject.getName());
        Provider<Directory> gui2javaDir = subproject.getLayout().getBuildDirectory().dir("gui2java");
        Provider<Directory> gui2java2tsDir = subproject.getLayout().getBuildDirectory().dir("gui2java2ts");
        Provider<Directory> cd2javaDir = subproject.getLayout().getBuildDirectory().dir("cd2java");
        Provider<Directory> cd2tagsDir = subproject.getLayout().getBuildDirectory().dir("cd2tags");
        Provider<Directory> umlp2tsDir = subproject.getLayout().getBuildDirectory().dir("umlp2ts");
        Provider<Directory> gui2jsweetAdapterDir = subproject.getLayout().getBuildDirectory().dir("gui2jsweetAdapter");
        Provider<Directory> cd2jsweetAdapterDir = subproject.getLayout().getBuildDirectory().dir("cd2jsweetAdapter");
        Provider<Directory> internalJSweetDir = subproject.getLayout().getBuildDirectory().dir("internal_jsweet");
        Provider<Directory> umlpJava2tsDir = subproject.getLayout().getBuildDirectory().dir("umlpJava2ts");
        Provider<Directory> umlp2jsweetAdapterDir = subproject.getLayout().getBuildDirectory().dir("umlp2jsweetAdapter");

        Directory srcJSweet = subproject.getLayout().getProjectDirectory().dir("src/main/jsweet");
        Directory srcUMLPJSweet = srcJSweet.dir("umlp2jsweetAdapter");
        Directory srcGUIJSweet = srcJSweet.dir("gui2jsweetAdapter");
        Directory srcGUI = subproject.getLayout().getProjectDirectory().dir("src/main/gui");
        Directory srcJava = subproject.getLayout().getProjectDirectory().dir("src/main/java");

        Configuration guiTypes = addGUITypesDependency(subproject);
        addProjectDependencies(subproject);
        addClientRTEDependency(subproject);
        setupJSweetClasspath(subproject);
        addJSweetDependencies(subproject);

        if (backend.isPresent()) {
          subproject.getDependencies().add("implementation", backend.get());
          if (!inRTE(subproject)) {
            subproject.getDependencies().add(SRC_UMLP_CONFIG, backend.get());
          }
        }

        mainSourceSet.getJava().srcDir(srcJava);
        boolean guiPresent;
        boolean cdPresent;
        File folder = srcGUI.getAsFile();
        if (folder.exists()) {
          Set<File> guiFiles = subproject.fileTree(folder, spec -> {
            spec.include("**/*.gui");
          }).getFiles();
          guiPresent = !guiFiles.isEmpty();

          Set<File> cdFiles = subproject.fileTree(folder, spec -> {
            spec.include("**/*.cd");
          }).getFiles();
          cdPresent = !cdFiles.isEmpty();
        }
        else {
          guiPresent = false;
          cdPresent = false;
        }

        TaskProvider<UMLPJava2TSTask> umlpJava2ts = subproject.getTasks().register(UMLP_JAVA2TS_TASK, UMLPJava2TSTask.class, task -> {
          task.setGroup(UMLP_GROUP_NAME);

          task.getJSweetAdapterDir().set(umlp2jsweetAdapterDir);
          if (srcUMLPJSweet.getAsFile().exists()) {
            task.getHandWrittenJSweetDir().set(srcUMLPJSweet);
          }

          task.getJSweetWorkingDir().set(internalJSweetDir.map(dir -> dir.dir("umlpJava2ts")));
          task.getJSweetCandiesDir().set(internalJSweetDir.map(dir -> dir.dir("umlpCandies")));
          task.getOutputDir().set(umlpJava2tsDir);

          // add domain-sources to the to-be-transpiled
          task.getInput().from(subproject.getConfigurations().named(SRC_UMLP_CONFIG));
          task.getInput4RelativePathCalculation().from(srcGUI.getAsFileTree().matching(
              patternFilter -> patternFilter.include("**/*.ts")
          ));
          task.getJSweetClassPath().from(subproject.getConfigurations().named(JSWEET_TOOL_CONFIG));

          for (String s : defaultExcludedSources) {
            task.getExcludeSource().add(s);
          }

          task.onlyIf(t -> !umlp.isEmpty());
        });

        gui2symJar.configure(task -> task.from(
            srcGUI,
            spec -> spec.include("**/*.tags")
        ));

        TaskProvider<CD2SymTask> cd2sym = subproject.getTasks().register(CD2SYM_TASK, CD2SymTask.class, task -> {
          task.setGroup(UMLP_GROUP_NAME);
          task.getInput().set(srcGUI);
          // TODO: enable when CD2SymTask is replaced
        /*
        if (!inRTE(subproject) && local) {
          task.getSymbolPath().set(subproject.getConfigurations().named(GUI_LIB_NAME));
        }
        /**/
          task.getOutput().set(subproject.getLayout().getBuildDirectory().dir("cd2sym"));
          task.onlyIf(t -> cdPresent);
        });

        gui2symJar.configure(task -> {
          task.from(
              cd2sym.flatMap(CD2SymTask::getOutput),
              spec -> spec.include("**/*sym", "**/*import.map", "**/*tags")
          );
          task.dependsOn(cd2sym);
        });

        TaskProvider<GUI2SymTask> gui2sym = subproject.getTasks().register(GUI2SYM_TASK, GUI2SymTask.class, task -> {
          task.setGroup(UMLP_GROUP_NAME);
          task.getModelDir().set(srcGUI);
          task.getInput().from(srcGUI);
          task.getSymbolPath().from(guiTypes);
          if (umlp2sym.isPresent()) {
            task.getSymbolPath().from(umlp2sym.get().flatMap(CommonMCTask::getOutputDir));
            task.dependsOn(umlp2sym.get());
          }
          task.getSymbolPath().from(cd2sym.flatMap(CD2SymTask::getOutput));
          if (!inRTE(subproject)) {
            task.getSymbolPath().from(subproject.getConfigurations().named(MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG));
            task.getSymbolPath().from(subproject.getConfigurations().named(MONTIGEM_MODULE_IMPORT_MAP_CONFIG));
          }
          task.getOutputDir().set(subproject.getLayout().getBuildDirectory().dir("gui2sym"));

          task.getTSlib().set(libQName);
          // as gui2java: calls of domain methods are generated as command executions of the main domain
          if (!domainNames.isEmpty()) {
            task.getDomain().set(Collections.emptyList());
            task.getDomain().addAll(domainNames);
          }
          task.dependsOn(cd2sym);
          task.onlyIf(t -> guiPresent);
        });
        gui2symJar.configure(task -> {
          task.from(
              gui2sym.flatMap(GUI2SymTask::getOutputDir),
              spec -> spec.include("**/*sym", "**/*import.map", "**/*tags")
          );
          task.dependsOn(gui2sym);
        });

        TaskProvider<CD2JavaTask> cd2java = subproject.getTasks().register(CD2JAVA_TASK, CD2JavaTask.class);
        cd2java.configure(task -> {
          task.setGroup(UMLP_GROUP_NAME);
          if (srcJava.getAsFile().exists()) {
            task.getHandWrittenCodeDir().from(srcJava);
          }
          task.getInput().from(srcGUI);
          task.getOutputDir().set(cd2javaDir);
          task.getSymbolOutDir().set(cd2tagsDir);
          task.getTslib().set(libQName);

          task.onlyIf(t -> cdPresent);
        });

        mainSourceSet.getJava().srcDir(cd2java.flatMap(CD2JavaTask::getOutputDir));

        gui2symJar.configure(task -> {
          task.from(
              cd2java.flatMap(CD2JavaTask::getOutputDir),
              spec -> spec.include("**/*sym", "**/*import.map", "**/*tags")
          );
          task.from(
              cd2java.flatMap(CD2JavaTask::getSymbolOutDir),
              spec -> spec.include("**/*sym", "**/*import.map", "**/*tags")
          );
        });

        TaskProvider<GUI2JavaTask> gui2java = subproject.getTasks().register(GUI2JAVA_TASK, GUI2JavaTask.class);
        gui2java.configure(task -> {
          task.setGroup(UMLP_GROUP_NAME);
          if (!inRTE(subproject)) {
            task.getSymbolPath().from(subproject.getConfigurations().named(MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG));
            task.getSymbolPath().from(subproject.getConfigurations().named(MONTIGEM_MODULE_IMPORT_MAP_CONFIG));
            // the domain symbols of the used modules, whose classes are tagged 'managed'
            task.getSymbolPath().from(subproject.getConfigurations().named(MONTIGEM_MODULE_UMLP_SYMBOLS_CONFIG));
          }
          if (!domainNames.isEmpty()) {
            task.getDomain().set(Collections.emptyList());
            task.getDomain().addAll(domainNames);
          }
          task.getImportsDir().from(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));
          if (umlp2sym.isPresent()) {
            task.getSymbolPath().from(umlp2sym.get().flatMap(CommonMCTask::getOutputDir));
            task.dependsOn(umlp2sym.get());
          }
          task.getSymbolPath().from(guiTypes);
          task.getSymbolPath().from(cd2sym.flatMap(CD2SymTask::getOutput));
          task.getInput().from(srcGUI);
          if (cdPresent) {
            task.getInput().from(cd2java.flatMap(CommonMCTask::getOutputDir));
          }
          task.getModelDir().from(srcGUI);
          task.getHandWrittenCodeDir().from(srcGUI);
          if (srcJava.getAsFile().exists()) {
            task.getHandWrittenCodeDir().from(srcJava);
          }
          task.getOutputDir().set(gui2javaDir);
          task.getTSlib().set(libQName);

          task.getGUIGenJSweet().set(true);
          task.getGUIGenTSFunctionality().set(false);

          task.onlyIf(t -> guiPresent);
        });
        mainSourceSet.getJava().srcDir(gui2java.flatMap(CommonMCTask::getOutputDir));

        TaskProvider<GUIJava2TSTask> guiJava2ts = subproject.getTasks().register(GUI_JAVA2TS_TASK, GUIJava2TSTask.class);
        guiJava2ts.configure(task -> {
          task.setGroup(UMLP_GROUP_NAME);

          task.getGeneratedSources().set(gui2java.flatMap(CommonMCTask::getOutputDir));
          task.getOutputDir().set(gui2java2tsDir);
          // configured on gui2java only: JSweet translates the same hand-written code and looks up
          // imports in the same sources
          task.getDomain().set(gui2java.flatMap(GUI2JavaTask::getDomain));
          task.getHandWrittenCodeDir().from(gui2java.map(CommonMCTask::getHandWrittenCodeDir));
          task.getSourceDirs().from(gui2java.map(CommonMCTask::getInput));
          if (cdPresent) {
            task.getCD2JavaInput().from(cd2java.flatMap(CommonMCTask::getOutputDir));
            task.getCD2JavaJSweetAdapterDir().set(cd2jsweetAdapterDir);
          }

          task.getJSweetAdapterDir().set(gui2jsweetAdapterDir);
          if (srcGUIJSweet.getAsFile().exists()) {
            task.getHandWrittenJSweetDir().set(srcGUIJSweet);
          }

          task.getInput4RelativePathCalculation().from(cd2java.flatMap(CommonMCTask::getOutputDir));
          task.getInput4RelativePathCalculation().from(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));

          task.getJSweetWorkingDir().set(internalJSweetDir.map(dir -> dir.dir("gui2java2ts")));
          task.getJSweetCandiesDir().set(internalJSweetDir.map(dir -> dir.dir("guiCandies")));
          task.getJSweetClassPath().from(subproject.getConfigurations().named(JSWEET_TOOL_CONFIG));

          // TODO: Remove the following at some point
          // required with getExcludeTranspile - otherwise "import { Project } from 'dtcockpit/Project';" is missing in GUI ts files
          // Add the domain-sources as a java-source
          task.getInput4RelativePathCalculation().from(subproject.getConfigurations().named(SRC_UMLP_CONFIG));
          // but exclude them from being transpiled (thus, only available as source files)
          task.getExcludeTranspileFiles().from(subproject.getConfigurations().named(SRC_UMLP_CONFIG));
          // TODO: END OF REMOVAL

          // task.getOutputDir().set(guiJava2tsDir);

          // TODO: Fix ShellAPI imports
          // Required due to "imports cannot use * wildcards when using modules"
          for (String s : defaultExcludedSources) {
            task.getExcludeSource().add(s); // via @Erased
            task.getExcludeSource().add("glob:**/common/Neo4jDatabaseStarter.java");
            task.getExcludeSource().add("glob:**/common/DatabaseAccessManage*.java");
            task.getExcludeSource().add("glob:**/common/GemIdManager4*.java");
          }

          task.onlyIf(t -> guiPresent);
        });

        // the Java sources of other modules this lib uses
        if (!inRTE(subproject)) {
          addModuleSources(registerExtractModuleSources(subproject), umlpJava2ts, guiJava2ts);
        }

        // writes where the generated code is, for the scripts in devScripts/generatorcompare
        TaskProvider<PrepareGeneratorDiffTask> prepareGeneratorDiff = PrepareGeneratorDiffTask.register(subproject);
        prepareGeneratorDiff.configure(task -> {
          task.dependsOn(umlpJava2ts, guiJava2ts, gui2sym, cd2java, cd2sym);
          // only exist if the lib has a domain model
          task.addDir(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));
          task.addDir(umlpJava2ts.flatMap(UMLPJava2TSTask::getJSweetAdapterDir));
          task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getOutputDir));
          // the symbols of a lib are written by gui2sym, guiJava2ts has no symbol folder here
          task.addDir(gui2sym.flatMap(GUI2SymTask::getOutputDir));
          task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getJSweetAdapterDir));
          task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getCD2JavaJSweetAdapterDir));
          // only exist if the lib has .cd files
          task.addDir(cd2java.flatMap(CD2JavaTask::getOutputDir));
          task.addDir(cd2sym.flatMap(CD2SymTask::getOutput));
          task.addDir(cd2java.flatMap(CD2JavaTask::getSymbolOutDir));
        });

        gui2symJar.configure(task -> {
          task.from(
              gui2java.flatMap(GUI2JavaTask::getOutputDir),
              spec -> spec.include("**/*sym", "**/*import.map", "**/*tags")
          );
        });

        // TODO: remove after jsweet transition is complete and import mapping is reworked
        if (!umlp.isEmpty()) {
          TaskProvider<UMLP2TSTask> umlp2ts = subproject.getTasks().register(UMLP2TS_TASK, UMLP2TSTask.class);
          umlp2ts.configure(task -> {
            task.setGroup(UMLP_GROUP_NAME);
            task.getInput().from(umlp);
            if (srcGUI.getAsFile().exists()) {
              task.getHandWrittenCodeDir().from(srcGUI);
            }
            if (srcJava.getAsFile().exists()) {
              task.getHandWrittenCodeDir().from(srcJava);
            }
            task.getOutputDir().set(umlp2tsDir);
            task.getTslib().set(libQName);
          });
          prepareGeneratorDiff.configure(task -> {
            task.dependsOn(umlp2ts);
            task.addDir(umlp2ts.flatMap(UMLP2TSTask::getOutputDir));
            task.addDir(umlp2ts.flatMap(UMLP2TSTask::getSymbolOutDir));
          });

          umlp2impJar.configure(task -> {
            task.dependsOn(umlp2ts);
            task.from(
                umlp2ts.flatMap(UMLP2TSTask::getOutputDir),
                spec -> spec.include("**/*import.map")
            );
          });
        }

        // the entry file of the lib exports every transpiled domain class and GUI component,
        // unless the lib has a hand-written index.ts
        TaskProvider<GenerateLibIndexTask> generateIndex = subproject.getTasks().register(
            GENERATE_INDEX_TASK, GenerateLibIndexTask.class, task -> {
              task.setGroup("build");
              task.setDescription("Generates the entry file index.ts of the lib, unless it is hand-written.");
              task.getDomainSources().from(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));
              task.getGuiSources().from(guiJava2ts.flatMap(GUIJava2TSTask::getOutputDir));
              task.getHandWrittenSources().from(srcGUI);
              task.getIndexFile().set(subproject.getLayout().getProjectDirectory().file("index.ts"));
            });
        // Everything needed to compile against the lib sources: the transpiled code and the entry file.
        // Apps that link the lib folder (e.g., app/libs/@montigem/<lib>) depend on this task only
        TaskProvider<Task> prepareLib = subproject.getTasks().register(PREPARE_LIB_TASK, task -> {
          task.setGroup("build");
          task.setDescription("Generates the sources of the lib: the transpiled code and index.ts.");
          task.dependsOn(umlpJava2ts, guiJava2ts, generateIndex);
        });

        TaskProvider<NpmTask> buildLib = subproject.getTasks().register(BUILD_LIB_TASK, NpmTask.class, task -> {
          task.setGroup("build");
          task.dependsOn(npmInstall, prepareLib);
          if (inUMLP(subproject) && !inRTE(subproject) && useLocalDependencies(subproject)) {
            task.dependsOn(subproject.project(":umlp-rte:frontend").getTasks().named("build"));
          }
          task.getArgs().addAll(libQName.map(v -> List.of("run", "build", v)));
          task.getWorkingDir().set(workspace.map(dir -> dir.file(".")));
          task.getEnvironment().putAll(isolatedNpmEnvironment);
          task.getInputs().files(srcGUI.getAsFileTree().matching(pattern -> {
            pattern.exclude("**/build/**");
            pattern.exclude("**/*.spec.ts", "**/*.md");
          }));
          // the lib entry file imports the generated code from build/gui2java2ts
          task.getInputs().files(subproject.fileTree(gui2java2tsDir, spec -> spec.exclude("**/*.java")))
              .withPropertyName("generatedSources");
          task.getInputs().files(subproject.file("index.ts"), subproject.file("ng-package.json"),
              libraryManifest).withPropertyName("libConfig");
          task.getInputs().files(p.file("angular.json"), p.file("tsconfig.json"),
              p.file("tsconfig.prod.json"), workspace.map(dir -> dir.file("package.json"))).withPropertyName("workspaceConfig");
          // e.g. `build/dist/login/`
          task.getOutputs().dir(libBuildDir);
        });
        if (stagedLibrary != null) {
          Provider<RegularFile> index = generateIndex.flatMap(GenerateLibIndexTask::getIndexFile);
          Provider<RegularFile> stagedIndex = stagedLibrary.flatMap(task -> task.getWorkspace().file("index.ts"));
          TaskProvider<Task> stageLibraryIndex = subproject.getTasks().register("stageLibraryIndex", task -> {
            task.getInputs().file(index);
            task.getOutputs().file(stagedIndex);
            task.dependsOn(stagedLibrary, generateIndex);
            task.doLast(t -> {
              try {
                Files.copy(index.get().getAsFile().toPath(), stagedIndex.get().getAsFile().toPath(),
                    StandardCopyOption.REPLACE_EXISTING);
              } catch (IOException e) {
                throw new UncheckedIOException(e);
              }
            });
          });
          // Keep the staging copy separate so npm install can run before source generation.
          buildLib.configure(task -> task.dependsOn(stageLibraryIndex));
        }
        buildSubprojects.add(buildLib);

        TaskProvider<NpmTask> testLib = subproject.getTasks().register(TEST_LIB_TASK, NpmTask.class, task -> {
          task.setGroup("verification");
          task.dependsOn(buildLib, installTestBrowser);
          task.getArgs().addAll(libQName.map(v -> List.of("run", "test", v)));
          task.getTimeout().set(TEST_TIMEOUT);
          task.getWorkingDir().set(workspace.map(dir -> dir.file(".")));
          task.getEnvironment().putAll(isolatedNpmEnvironment);
          task.getInputs().files(srcGUI.getAsFileTree().matching(pattern -> {
            pattern.exclude( "**/*.md");
          }));
          task.getInputs().files(p.file("angular.json"), p.file("tsconfig.json"), p.file("tsconfig.spec.json"),
              workspace.map(dir -> dir.file("package.json")));
          //TODO outputs task.getOutputs().dir(libBuildDir);
          task.onlyIf("lib directory contains *.spec.ts files", t ->
              !srcGUI.getAsFileTree().matching(pattern -> pattern.include("**/*.spec.ts")).isEmpty()
          );
        });
        testSubprojects.add(testLib);

        TaskProvider<CreateNpmrcTask> npmrc4publish = subproject.getTasks().register("npmrc4publish", CreateNpmrcTask.class, task -> {
          task.setGroup(UMLP_GROUP_NAME);
          task.dependsOn(buildLib);
          task.getNpmrcFile().set(libBuildDir.map(dir -> dir.file(".npmrc")));
          task.getGitignore().set(p.getLayout().getProjectDirectory().file(".gitignore"));
          task.getUnscoped().set(true);
          task.getUseLocalNpmRepo().set(
              publishToLocalNpmRepo);
        });

        TaskProvider<NpmTask> publishLib = subproject.getTasks().register("publishLib", NpmTask.class, task -> {
          task.setGroup("publishing");
          task.dependsOn(npmrc4publish, localNpmAdduser);
          // npm refuses prerelease versions without a tag, this also keeps `latest` unchanged
          task.getArgs().set(List.of("publish", "--tag", npmDistTag(project.getVersion().toString())));
          // e.g. `build/dist/basic/`
          task.getWorkingDir().set(libBuildDir.map(dir -> dir.file(".")));
          task.getEnvironment().putAll(publishToLocalNpmRepo.map(publishLocal -> publishLocal
              ? Map.of("npm_config_userconfig", localNpmrc.get().getAsFile().getAbsolutePath())
              : Map.of()));
          task.doFirst(t -> {
            try {
              String version = readJson(libraryManifest.get().getAsFile()).get("version").getAsString();
              File builtPackageJson = libBuildDir.get().file("package.json").getAsFile();
              JsonObject packageJson = readJson(builtPackageJson);
              packageJson.addProperty("version", prepatchVersion(version, timestamp));
              if (packageJson.has("peerDependencies")) {
                useNpmDistTag(packageJson.getAsJsonObject("peerDependencies"), project.getVersion().toString());
              }
              Files.writeString(builtPackageJson.toPath(),
                  new GsonBuilder().setPrettyPrinting().create().toJson(packageJson));
            }
            catch (IOException e) {
              throw new UncheckedIOException(e);
            }
          });
        });
        publishSubprojects.add(publishLib);
      }
    });

    TaskProvider<Task> build = project.getTasks().named("build");
    build.configure(task -> task.dependsOn(buildSubprojects));
    TaskProvider<Task> publish = project.getTasks().named("publish");
    publish.configure(task -> task.dependsOn(publishSubprojects));
    // Like publish, but can never publish to Nexus: without -PpublishToLocalNpmRepo=true it has no
    // dependencies and fails, instead of publishing the libraries to the configured repository.
    project.getTasks().register(PUBLISH_LIBS_LOCAL_TASK, task -> {
      task.setGroup("publishing");
      task.setDescription("Publishes the libraries to the local npm registry (publishToLocalNpmRepo=true).");
      if (publishToLocalNpmRepo.get()) {
        task.dependsOn(publishSubprojects);
      }
      else {
        task.doFirst(t -> {
          throw new GradleException(PUBLISH_LIBS_LOCAL_TASK + " requires -PpublishToLocalNpmRepo=true; "
              + "it refuses to publish to the Nexus npm repository.");
        });
      }
    });
    TaskProvider<Task> test = project.getTasks().named("test");
    test.configure(task -> task.dependsOn(testSubprojects));
  }

  private static File packageOverride(Directory source) {
    File siblingOverride = source.file("package.override.json").getAsFile();
    return siblingOverride.isFile() ? siblingOverride : source.file("config/package.override.json").getAsFile();
  }

  private static boolean requiresManifestResolution(Project project, Directory source) {
    return packageOverride(source).isFile() || FrontendJson.referencesProperties(
        project.getProviders().fileContents(source.file("package.json")).getAsText().getOrElse(""));
  }

  private static TaskProvider<SetupModuleWorkspaceTask> registerNpmWorkspace(Project project, String taskName,
      Directory source, Provider<Directory> destination, boolean root, Map<File, Provider<Directory>> libraryLinks) {
    return project.getTasks().register(taskName, SetupModuleWorkspaceTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.setDescription("Stages the npm workspace with its resolved package manifest.");
      task.getPackageTemplate().set(source.file("package.json"));
      File override = packageOverride(source);
      if (override.isFile()) {
        task.getPackageOverride().fileValue(override);
      }
      task.getWorkspace().set(destination);
      Provider<Directory> buildDir = project.getLayout().getBuildDirectory();
      Provider<Directory> linkTarget = root ? buildDir.map(dir -> dir.dir("dist")) : buildDir;
      task.getRequiredLinkTarget().set(linkTarget);
      RegularFile packageLock = source.file("package-lock.json");
      if (root && packageLock.getAsFile().isFile()) {
        task.getPackageLock().set(packageLock);
      }
      task.getWorkspaceFiles().from(project.fileTree(source, spec -> {
        spec.include("*");
        spec.exclude("package.json", "package.override.json", "package-lock.json", ".npmrc", ".git",
            "*.gradle", "*.gradle.kts");
        if (!root) {
          spec.exclude("index.ts");
        }
      }));
      if (!root) {
        task.getSourceDirectories().from(buildDir.map(build ->
            workspaceSourceDirectories(source, build.getAsFile(), false)));
      }
      task.getLinks().set(destination.map(dir -> {
        Map<File, File> links = new LinkedHashMap<>();
        File build = buildDir.get().getAsFile();
        if (root) {
          for (File directory : workspaceSourceDirectories(source, build, true)) {
            Provider<Directory> staged = libraryLinks.get(directory);
            links.put(dir.dir(directory.getName()).getAsFile(), staged == null ? directory : staged.get().getAsFile());
          }
        }
        // Keep ng-packagr's relative output path and the generated imports in index.ts.
        Path sourcePath = source.getAsFile().toPath();
        if (root) {
          links.put(dir.dir("build/dist").getAsFile(), linkTarget.get().getAsFile());
        } else if (!build.toPath().equals(sourcePath) && build.toPath().startsWith(sourcePath)) {
          String relativeBuild = sourcePath.relativize(build.toPath()).toString();
          links.put(dir.dir(relativeBuild).getAsFile(), build);
        }
        return links;
      }));
    });
  }

  private static List<File> workspaceSourceDirectories(Directory source, File build, boolean root) {
    File[] directories = source.getAsFile().listFiles(file -> file.isDirectory()
        && !file.getName().startsWith(".")
        && !file.getName().equals("node_modules")
        && (!root || !Set.of("build", "dist").contains(file.getName()))
        && !file.equals(build));
    return directories == null ? List.of() : List.of(directories);
  }

  public static void addUMLPSymbolsJarAttributes(Configuration config, Project project) {
    config.attributes(it -> {
      it.attribute(Category.CATEGORY_ATTRIBUTE, project.getObjects().named(Category.class, Category.LIBRARY));
      it.attribute(Usage.USAGE_ATTRIBUTE, project.getObjects().named(Usage.class, "montigem-module-domain-symbols"));
      it.attribute(Bundling.BUNDLING_ATTRIBUTE, project.getObjects().named(Bundling.class, Bundling.EXTERNAL));
      it.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.getObjects().named(LibraryElements.class, LibraryElements.JAR));
    });
  }

  protected TaskProvider<Jar> gui2symInit(Project project, AdhocComponentWithVariants javaComponent) {
    // Create the gui jar
    Configuration gui2symOutput = project.getConfigurations().create("gui2symOutput");
    gui2symOutput.setCanBeConsumed(true);
    gui2symOutput.setCanBeResolved(false);
    gui2symOutput.setDescription("Published GUI symbols of the module");

    addGuiSymbolsJarAttributes(gui2symOutput, project);

    TaskProvider<Jar> gui2symJar = project.getTasks().register(GUI2SYM_JAR_TASK, Jar.class, task -> {
      task.setGroup("build");
      task.getArchiveClassifier().set("guisymbols");
      task.setIncludeEmptyDirs(false);
      // generator tasks fingerprint this jar byte-wise, file timestamps would defeat the build cache
      task.setPreserveFileTimestamps(false);
      task.setReproducibleFileOrder(true);
    });
    project.getTasks().named(org.gradle.api.plugins.BasePlugin.ASSEMBLE_TASK_NAME).configure(it -> it.dependsOn(gui2symJar));

    // Add createGuiSymbolsJar-jar as artifact to the config
    project.getArtifacts().add(gui2symOutput.getName(), gui2symJar);
    javaComponent.addVariantsFromConfiguration(gui2symOutput, ConfigurationVariantDetails::mapToOptional);

    // Tell gradle, that the jar tasks builds a publication
    // and add the publication to the outgoing artifacts
    gui2symOutput.getOutgoing().getArtifacts().add(createPublishedArtifact(gui2symJar, project));
    return gui2symJar;
  }

  public static void addGuiSymbolsJarAttributes(Configuration config, Project project) {
    config.attributes(it -> {
      it.attribute(Category.CATEGORY_ATTRIBUTE, project.getObjects().named(Category.class, Category.LIBRARY));
      it.attribute(Usage.USAGE_ATTRIBUTE, project.getObjects().named(Usage.class, "montigem-module-gui-symbols"));
      it.attribute(Bundling.BUNDLING_ATTRIBUTE, project.getObjects().named(Bundling.class, Bundling.EXTERNAL));
      it.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.getObjects().named(LibraryElements.class, LibraryElements.JAR));
    });
  }

  protected TaskProvider<Jar> umlp2impInit(Project project, AdhocComponentWithVariants javaComponent) {
    Configuration umlp2impOutput = project.getConfigurations().create("umlp2impOutput");
    umlp2impOutput.setCanBeConsumed(true);
    umlp2impOutput.setCanBeResolved(false);
    umlp2impOutput.setDescription("Published domain import map of the module");

    addImportMapJarAttributes(umlp2impOutput, project);

    TaskProvider<Jar> umlp2impJar = project.getTasks().register("umlp2impJar", Jar.class, task -> {
      task.setGroup("build");
      task.getArchiveClassifier().set("importmap");
      task.setIncludeEmptyDirs(false);
      task.setPreserveFileTimestamps(false);
      task.setReproducibleFileOrder(true);
    });
    project.getTasks().named(org.gradle.api.plugins.BasePlugin.ASSEMBLE_TASK_NAME).configure(it -> it.dependsOn(umlp2impJar));

    // Add jar as artifact to the config
    project.getArtifacts().add(umlp2impOutput.getName(), umlp2impJar);
    javaComponent.addVariantsFromConfiguration(umlp2impOutput, ConfigurationVariantDetails::mapToOptional);

    // Tell gradle, that the jar tasks builds a publication
    // and add the publication to the outgoing artifacts
    umlp2impOutput.getOutgoing().getArtifacts().add(
        createPublishedArtifact(umlp2impJar, project)
    );
    return umlp2impJar;
  }

  public static void addImportMapJarAttributes(Configuration config, Project project) {
    config.attributes(it -> {
      it.attribute(Category.CATEGORY_ATTRIBUTE, project.getObjects().named(Category.class, Category.LIBRARY));
      it.attribute(Usage.USAGE_ATTRIBUTE, project.getObjects().named(Usage.class, "montigem-module-import-map"));
      it.attribute(Bundling.BUNDLING_ATTRIBUTE, project.getObjects().named(Bundling.class, Bundling.EXTERNAL));
      it.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, project.getObjects().named(LibraryElements.class, LibraryElements.JAR));
    });
  }

  private static JsonObject readJson(File file) throws IOException {
    try (Reader reader = new FileReader(file)) {
      return JsonParser.parseReader(reader).getAsJsonObject();
    }
  }

  /**
   * @return the prepatch version of {@code version} with the prerelease identifier {@code preid}, e.g. `9.0.4-20261028143012` for `9.0.3`
   */
  private static String prepatchVersion(String version, String preid) {
    String[] parts = version.split("-", 2)[0].split("\\.");
    if (parts.length != 3) {
      throw new GradleException("Expected a major.minor.patch version, but got " + version);
    }
    return parts[0] + "." + parts[1] + "." + (Integer.parseInt(parts[2]) + 1) + "-" + preid;
  }

  protected void addJSweetDependencies(Project project) {
    // JSweet
    MavenArtifactRepository snapshotRepo = project.getRepositories().maven(repo -> {
      repo.setUrl("https://repository.jsweet.org/artifactory/libs-snapshot-local");
    });
    MavenArtifactRepository releaseRepo = project.getRepositories().maven(repo -> {
      repo.setUrl("https://repository.jsweet.org/artifactory/libs-release-local");
    });

    // Only use jsweet repos for everything in org.jsweet*(excl jsweet-core which is in maven-central)
    // since they throw 409 errors for dependencies in other groups
    Action<MavenRepositoryContentDescriptor> filterContent = it -> it.includeModuleByRegex("org[.]jsweet.*", "(?!jsweet-core).*");
    snapshotRepo.mavenContent(filterContent);
    releaseRepo.mavenContent(filterContent);

    project.getDependencies().add("implementation", "org.jsweet:jsweet-core:6.3.0");
    Dependency dep = project.getDependencies().create("de.rwth.se.umlp.jsweet:jsweet-transpiler:3.2.5-UMLP-SNAPSHOT", new Closure<Object>(this, this) {
      @Override
      public Object call(Object arg) {
        var emd = (ExternalModuleDependency) arg;
        emd.exclude(Map.of(
            "group", "com.kohlschutter.jdk",
            "module", "standalone-home"
        ));
        return arg;
      }

      @Override
      public int getMaximumNumberOfParameters() {
        return 1;
      }
    });
    project.getDependencies().add("implementation", dep);
    project.getDependencies().add("implementation", "com.kohlschutter.jdk.compiler:standalone-jdk21:1.1.3");
    Optional<Project> jsweet = Optional.ofNullable(project.findProject(":umlp-jsweet"));
    if (inUMLP(project) && useLocalDependencies(project) && jsweet.isPresent()) {
      project.getDependencies().add("implementation", jsweet.get());
    }
    else {
      project.getDependencies().add("implementation", "umlp:umlp-jsweet:" + umlpVersion(project));
    }

    // Add dependency to jsweet-core, to import the annotations (such as @Erased)
    // Only during compilation of the backend
    // TODO: Use constant for jsweet-core
    project.getDependencies().add("compileOnly", "org.jsweet:jsweet-core:6.3.0");
  }

}
