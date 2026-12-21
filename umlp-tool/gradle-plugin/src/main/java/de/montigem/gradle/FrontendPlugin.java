/* (c) https://github.com/MontiCore/monticore */
package de.montigem.gradle;

import de.monticore.gradle.common.CommonMCTask;
import de.montigem.gradle.common.ContentSyncTask;
import de.montigem.gradle.specific.CD2GUITask;
import de.montigem.gradle.specific.CreateSymlinkTask;
import de.montigem.gradle.specific.GUIJava2TSTask;
import de.montigem.gradle.specific.GUI2JavaTask;
import de.montigem.gradle.specific.GUIVariabilityTask;
import de.montigem.gradle.specific.PrepareGeneratorDiffTask;
import de.montigem.gradle.specific.SetupFrontendTask;
import de.montigem.gradle.specific.UMLP2JSweetObserverTask;
import de.montigem.gradle.specific.UMLP2SymTask;
import de.montigem.gradle.specific.UMLPJava2TSTask;
import de.montigem.gradle.specific.cd.CD2JavaTask;
import de.montigem.gradle.specific.merge.MergeTask;
import de.montigem.gradle.specific.serialize.CD2SymTask;
import groovy.lang.Closure;
import org.gradle.api.Action;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.ExternalModuleDependency;
import org.gradle.api.artifacts.ProjectDependency;
import org.gradle.api.artifacts.repositories.MavenArtifactRepository;
import org.gradle.api.artifacts.repositories.MavenRepositoryContentDescriptor;
import org.gradle.api.attributes.Bundling;
import org.gradle.api.attributes.VerificationType;
import org.gradle.api.file.Directory;
import org.gradle.api.file.DuplicatesStrategy;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.SourceTask;
import org.gradle.api.tasks.Sync;
import org.gradle.api.tasks.TaskCollection;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.internal.FileUtils;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;

import static de.montigem.gradle.BackendPlugin.MERGE_UMLP_DIR;
import static de.montigem.gradle.BackendPlugin.MERGE_UMLP_TASK;
import static de.montigem.gradle.BackendPlugin.OCL2JAVA_TASK;
import static de.montigem.gradle.BackendPlugin.UMLP2JAVA_TASK;
import static de.montigem.gradle.FrontendBasePlugin.CREATE_SYMLINK_TASK;
import static de.montigem.gradle.FrontendBasePlugin.GUI2JAVA_TASK;
import static de.montigem.gradle.FrontendBasePlugin.GUI_TYPES_CONFIG;
import static de.montigem.gradle.FrontendBasePlugin.SETUP_FRONTEND_TASK;
import static de.montigem.gradle.FrontendBasePlugin.UMLP2SYM_TASK;
import static de.montigem.gradle.FrontendBasePlugin.UMLP_GROUP_NAME;
import static de.montigem.gradle.FrontendBasePlugin.getModels;
import static de.montigem.gradle.FrontendBasePlugin.getProjectProperty;
import static de.montigem.gradle.FrontendBasePlugin.inRTE;
import static de.montigem.gradle.FrontendBasePlugin.inUMLP;
import static de.montigem.gradle.FrontendBasePlugin.useLocalDependencies;
import static de.montigem.gradle.FrontendBasePlugin.umlpVersion;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_UMLP_SYMBOLS_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_IMPORT_MAP_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_SOURCES_CONFIG;
import static de.montigem.gradle.MGBasePlugin.MONTIGEM_MODULE_UMLP_MODELS_CONFIG;

public abstract class FrontendPlugin implements Plugin<Project> {

  public static final String UMLP_JAVA2TS_TASK = "umlpJava2ts";
  public static final String SYNC_UMLP_JAVA2TS_TASK = "sync_umlpJava2ts";
  public static final String SYNC_GUI2JAVA2TS_TASK = "sync_gui2java2ts";
  public static final String SYNC_GUI2JAVA_TASK = "sync_gui2java";
  public static final String SYNC_DOMAIN_MODELS_TASK = "sync_domainModels";
  public static final String UMLP2JSWEET_OBSERVER_TASK = "umlp2jsweetObserver";
  public static final String GUI_JAVA2TS_TASK = "guiJava2ts";
  public static final String CD2GUI_TASK = "cd2gui";
  public static final String GUI_VARIABILITY = "guiVariability";
  public static final String MERGE_GUI_MODELS_TASK = "mergeGuiModels";
  public static final String CD2JAVA_TASK = "cd2java";
  public static final String CD2SYM_TASK = "cd2sym";
  public static final String EXTRACT_MODULE_SOURCES_TASK = "extractModuleSources";

  public static final String SRC_UMLP_CONFIG = "srcUMLPConfig";
  public static final String JSWEET_CONFIG = "jsweetConfig";
  public static final String JSWEET_TOOL_CONFIG = "jsweetTool";

  public static List<String> defaultExcludedSources = List.of(
      "glob:**/shellapi/*ShellAPI.java",
      "glob:**/Abstract*E2ETest*.java",
      "glob:**/test_infrastructure/*.java",

      "glob:**/*ManagerImpl.java",
      "glob:**/*TestSetup.java",
      "glob:**/*DummyProvider.java",
      "glob:**/*ServerApplication.java",
      "glob:**/*DAO.java",
      "glob:**/*DAOFactory.java",
      "glob:**/*DAONeo4J.java",
      "glob:**/*DAOInterface.java",
      // the suffix of the generator (DbObserverDecorator.SUFFIX); globs are case-sensitive on Linux
      "glob:**/*DbObserver.java",
      // the Neo4j query builders (genNeo4j, QueryBuilderMapDecorator.SUFFIX) only exist in the backend
      "glob:**/*QueryBuilderMap.java"
  );

  @Override
  public void apply(Project project) {
    // setDirectories(project);
    project.getPluginManager().apply(FrontendBasePlugin.class);

    FrontendPluginExtension extension = project.getExtensions()
        .create("montigem", FrontendPluginExtension.class);

    Directory models = getModels(project);
    // default name(s) of .umlp file(s)

    SourceSet mainSourceSet = project.getExtensions()
        .getByType(SourceSetContainer.class)
        .getByName(SourceSet.MAIN_SOURCE_SET_NAME);

    setupJSweetClasspath(project);

    TaskProvider<SetupFrontendTask> setupFrontend = project.getTasks().named(SETUP_FRONTEND_TASK, SetupFrontendTask.class);

    Provider<Boolean> withCD2GUI = extension.getWithCD2GUI();
    Provider<Boolean> publishDomainModels = extension.getPublishDomainModels();
    Provider<Directory> cd2guiDir = project.getLayout().getBuildDirectory().dir("cd2gui");
    Provider<Directory> guiVariabilityDir = project.getLayout().getBuildDirectory().dir("guiVariability");
    Provider<Directory> guiModelsDir = project.getLayout().getBuildDirectory().dir("guiModels");
    Provider<Directory> cd2javaDir = project.getLayout().getBuildDirectory().dir("cd2java");
    Provider<Directory> cd2tagsDir = project.getLayout().getBuildDirectory().dir("cd2tags");
    Provider<Directory> gui2jsweetAdapterDir = project.getLayout().getBuildDirectory().dir("gui2jsweetAdapter");
    Provider<Directory> cd2jsweetAdapterDir = project.getLayout().getBuildDirectory().dir("cd2jsweetAdapter");
    Provider<Directory> internalJSweetDir = project.getLayout().getBuildDirectory().dir("internal_jsweet");
    Provider<Directory> umlp2jsweetAdapterDir = project.getLayout().getBuildDirectory().dir("umlp2jsweetAdapter");
    Provider<Directory> umlp2jsweetObserverDir = project.getLayout().getBuildDirectory().dir("umlp2jsweetObserver");
    Provider<RegularFile> hwcLink = project.getLayout().getBuildDirectory().file("app/hwc");
    Provider<RegularFile> cd2guiLink = project.getLayout().getBuildDirectory().file("app/cd2gui");
    Provider<RegularFile> intermediateHWCLink = project.getLayout().getBuildDirectory().file("hwc");
    Provider<Directory> gui2symDir = project.getLayout().getBuildDirectory().dir("gui2sym");
    Provider<Directory> gui2javaSymDir = project.getLayout().getBuildDirectory().dir("gui2java_sym");
    Provider<Directory> gui2javaDir = project.getLayout().getBuildDirectory().dir("gui2java");
    Provider<Directory> gui2java2tsDir = project.getLayout().getBuildDirectory().dir("gui2java2ts");
    Provider<Directory> umlpJava2tsDir = project.getLayout().getBuildDirectory().dir("umlpJava2ts");
    Provider<Directory> syncGUI2Java2TSOut = project.getLayout().getBuildDirectory().dir("app/gui2java2ts");
    Provider<Directory> syncGUI2JavaOut = project.getLayout().getBuildDirectory().dir("app/gui2java");
    Provider<Directory> syncUMLPJava2TSOut = project.getLayout().getBuildDirectory().dir("app/umlpJava2ts");
    Provider<Directory> syncDomainModelsOut = project.getLayout().getBuildDirectory().dir("app/src/assets/models");

    Directory srcJSweet = project.getLayout().getProjectDirectory().dir("src/main/jsweet");
    Directory srcUMLPJSweet = srcJSweet.dir("umlp2jsweetAdapter");
    Directory srcGUIJSweet = srcJSweet.dir("gui2jsweetAdapter");
    Directory srcGUI = project.getLayout().getProjectDirectory().dir("src/main/gui");
    Directory srcJava = project.getLayout().getProjectDirectory().dir("src/main/java");

    Optional<Project> parent = Optional.ofNullable(project.getParent());
    Optional<Project> backend = parent.map(value -> value.findProject(value.getPath() + ":backend"));

    TaskProvider<? extends Task> mergeUMLP;
    if (backend.isPresent()) {
      mergeUMLP = backend.get().getTasks().named(MERGE_UMLP_TASK);
      project.getDependencies().add("implementation", backend.get());
      project.getDependencies().add(SRC_UMLP_CONFIG, backend.get());
    }
    else {
      mergeUMLP = project.getTasks().register(MERGE_UMLP_TASK, MergeTask.class, task -> {
        task.source(models);
        task.getOutputFile().set(project.getLayout().getBuildDirectory().file(MERGE_UMLP_DIR));

        task.onlyIf(t -> ((MergeTask) t).getSource().getFiles().size() > 1);
      });
    }

    var umlpFile = mergeUMLP.map(task -> {
      SourceTask t = (SourceTask) task;
      if (t.getSource().getFiles().size() == 1) {
        return t.getSource().getFiles().iterator().next();
      }
      else {
        return ((MergeTask)t).getOutputFile().get();
      }
    });

    var umlpName = mergeUMLP.map(task -> {
      SourceTask t = (SourceTask) task;
      if (t.getSource().getFiles().size() == 1) {
        return FileUtils.removeExtension(t.getSource().getFiles().iterator().next().getName());
      }
      else {
        return FileUtils.removeExtension(((MergeTask)t).getOutputFile().getAsFile().get().getName());
      }
    });

    var oclFiles = models.dir("ocl").getAsFileTree().matching(pf -> pf.include("**/*.ocl"));
    TaskProvider<CD2GUITask> cd2gui = project.getTasks().register(CD2GUI_TASK, CD2GUITask.class);
    cd2gui.configure(task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.dependsOn(mergeUMLP);
      task.getInput().from(umlpFile);
      task.getOutputDir().set(cd2guiDir);
      task.getOcl().from(oclFiles);
      task.getCd2guiOptions().convention(extension.getCd2guiOptions());

      task.onlyIf(t -> withCD2GUI.get());
    });

    TaskProvider<GUIVariabilityTask> guiVariability = project.getTasks().register(GUI_VARIABILITY, GUIVariabilityTask.class);
    guiVariability.configure(task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getInput().from(cd2gui.flatMap(CommonMCTask::getOutputDir));
      task.getInput().from(srcGUI);
      task.getOutputDir().set(guiVariabilityDir);

      task.onlyIf(t -> withCD2GUI.get());
    });

    // GUIVariability
    TaskProvider<Sync> mergeGuiModels = project.getTasks().register(MERGE_GUI_MODELS_TASK, Sync.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.from(cd2gui.flatMap(CommonMCTask::getOutputDir), spec -> spec.include("**/*.gui"));
      task.from(guiVariability.flatMap(CommonMCTask::getOutputDir), spec -> spec.include("**/*.gui"));
      task.into(guiModelsDir);
      task.setDuplicatesStrategy(DuplicatesStrategy.INCLUDE);
    });

    TaskProvider<CreateSymlinkTask> createSymlinkTask = project.getTasks().named(CREATE_SYMLINK_TASK, CreateSymlinkTask.class);

    boolean cdPresent;
    File folder = srcGUI.getAsFile();
    if (folder.exists()) {
      Set<File> cdFiles = project.fileTree(folder, spec -> {
        spec.include("**/*.cd");
      }).getFiles();
      cdPresent = !cdFiles.isEmpty();
    }
    else {
      cdPresent = false;
    }

    TaskProvider<UMLP2SymTask> umlp2sym = project.getTasks().named(UMLP2SYM_TASK, UMLP2SymTask.class);
    umlp2sym.configure(task -> {
      task.dependsOn(mergeUMLP);
      task.getInput().setFrom(umlpFile);
    });

    TaskProvider<UMLPJava2TSTask> umlpJava2ts = project.getTasks().register(UMLP_JAVA2TS_TASK, UMLPJava2TSTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.dependsOn(mergeUMLP);

      task.getJSweetAdapterDir().set(umlp2jsweetAdapterDir);
      if (srcUMLPJSweet.getAsFile().exists()) {
        task.getHandWrittenJSweetDir().set(srcUMLPJSweet);
      }

      task.getJSweetWorkingDir().set(internalJSweetDir.map(dir -> dir.dir("umlpJava2ts")));
      task.getJSweetCandiesDir().set(internalJSweetDir.map(dir -> dir.dir("umlpCandies")));
      task.getOutputDir().set(umlpJava2tsDir);

      // add domain-sources to the to-be-transpiled
      task.getInput().from(project.getConfigurations().named(SRC_UMLP_CONFIG));
      task.getInput4RelativePathCalculation().from(srcGUI.getAsFileTree().matching(
          patternFilter -> patternFilter.include("**/*.ts")
      ));
      task.getJSweetClassPath().from(project.getConfigurations().named(JSWEET_TOOL_CONFIG));

      for (String s : defaultExcludedSources) {
        task.getExcludeSource().add(s);
      }
    });

    // srcUMLPConfig carries no task dependencies: the tasks writing the sources of its projects
    Set<String> sourceTaskNames = Set.of(UMLP2JAVA_TASK, OCL2JAVA_TASK,
        TestInfrastructurePlugin.UMLP_TEST_INFRASTRUCTURE_TASK_NAME);
    Callable<List<TaskCollection<Task>>> srcUMLPSourceTasks = () -> project.getConfigurations()
        .getByName(SRC_UMLP_CONFIG).getAllDependencies().withType(ProjectDependency.class).stream()
        .map(d -> project.project(d.getPath()).getTasks().matching(t -> sourceTaskNames.contains(t.getName())))
        .toList();
    umlpJava2ts.configure(t -> t.dependsOn(srcUMLPSourceTasks));

    TaskProvider<CD2JavaTask> cd2java = project.getTasks().register(CD2JAVA_TASK, CD2JavaTask.class);
    cd2java.configure(task -> {
      task.setGroup(UMLP_GROUP_NAME);
      if (srcJava.getAsFile().exists()) {
        task.getHandWrittenCodeDir().from(srcJava);
      }
      task.getInput().from(srcGUI);
      task.getOutputDir().set(cd2javaDir);
      task.getSymbolOutDir().set(cd2tagsDir);

      task.onlyIf(t -> cdPresent);
    });
    mainSourceSet.getJava().srcDir(cd2java.flatMap(CommonMCTask::getOutputDir));

    TaskProvider<CD2SymTask> cd2sym = project.getTasks().register(CD2SYM_TASK, CD2SymTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getInput().set(srcGUI);
      task.getOutput().set(project.getLayout().getBuildDirectory().dir("cd2sym"));
      task.onlyIf(t -> cdPresent);
    });

    TaskProvider<GUI2JavaTask> gui2java = project.getTasks().register(GUI2JAVA_TASK, GUI2JavaTask.class);
    gui2java.configure(task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.dependsOn(createSymlinkTask, setupFrontend, mergeUMLP);

      task.getDomain().set(Collections.emptyList());
      task.getDomain().add(umlpName);
      if (!inRTE(project)) {
        task.getSymbolPath().from(project.getConfigurations().named(MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG));
        task.getSymbolPath().from(project.getConfigurations().named(MONTIGEM_MODULE_IMPORT_MAP_CONFIG));
        // the domain symbols of the modules: their classes are tagged 'managed' (in their .tags),
        // so GUI models can use them like the classes of the app's domain
        task.getSymbolPath().from(project.getConfigurations().named(MONTIGEM_MODULE_UMLP_SYMBOLS_CONFIG));
      }
      // the Java sources umlpJava2ts translates: the generator only checks which classes exist,
      // .java and .ts alike, so it need not wait for the backend compilation and JSweet
      task.getImportsDir().from(project.getConfigurations().named(SRC_UMLP_CONFIG));
      task.dependsOn(srcUMLPSourceTasks);
      if (withCD2GUI.get()) {
        task.getSymbolPath().from(cd2gui.map(t -> t.getOutputDir().file("symbols")));
      }
      else {
        task.getSymbolPath().from(umlp2sym.flatMap(CommonMCTask::getOutputDir));
      }
      task.getSymbolPath().from(project.getConfigurations().named(GUI_TYPES_CONFIG));
      task.getSymbolPath().from(cd2sym.flatMap(CD2SymTask::getOutput));
      task.getSymbolPath().from(project.getLayout().getBuildDirectory().dir("tags"));
      task.getInput().from(srcGUI);
      task.getInput().from(mergeGuiModels);
      if (cdPresent) {
        task.getInput().from(cd2java.flatMap(CommonMCTask::getOutputDir));
      }
      task.getGuiCreateModelsAsFile().set(
          withCD2GUI.flatMap(v -> {
            if (v) {
              return cd2gui.flatMap(t ->
                  umlpName.flatMap(n ->
                      t.getOutputDir().file("meta/" + n.toLowerCase() + "/guiCreateTextModels")));
            }
            return project.getObjects().fileProperty();
          })
      );
      task.getModelDir().from(srcGUI);
      task.getModelDir().from(mergeGuiModels);
      task.getHandWrittenCodeDir().from(intermediateHWCLink);
      if (srcJava.getAsFile().exists()) {
        task.getHandWrittenCodeDir().from(srcJava);
      }
      if (withCD2GUI.get()) {
        task.getHandWrittenCodeDir().from(cd2gui.flatMap(t -> t.getOutputDir().dir("guiImpl")));
        task.getHandWrittenCodeDir().from(cd2gui.flatMap(t -> t.getOutputDir().dir("guiStyle")));
      }
      task.getOutputDir().set(gui2javaDir);
      task.getSymbolOutDir().set(gui2javaSymDir);

      task.getGUIGenJSweet().set(true);
      task.getGUIGenTSFunctionality().set(false);
    });
    mainSourceSet.getJava().srcDir(gui2java.flatMap(CommonMCTask::getOutputDir));

    TaskProvider<GUIJava2TSTask> guiJava2ts = project.getTasks().register(GUI_JAVA2TS_TASK, GUIJava2TSTask.class);
    guiJava2ts.configure(task -> {
      task.setGroup(UMLP_GROUP_NAME);

      task.getGeneratedSources().set(gui2java.flatMap(CommonMCTask::getOutputDir));
      task.getGeneratedSymbols().set(gui2java.flatMap(GUI2JavaTask::getSymbolOutDir));
      task.getSymbolOutDir().set(gui2symDir);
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
      task.getJSweetClassPath().from(project.getConfigurations().named(JSWEET_TOOL_CONFIG));

      // TODO: Remove the following at some point
      // required with getExcludeTranspile - otherwise "import { Project } from 'dtcockpit/Project';" is missing in GUI ts files
      // Add the domain-sources as a java-source
      task.getInput4RelativePathCalculation().from(project.getConfigurations().named(SRC_UMLP_CONFIG));
      // but exclude them from being transpiled (thus, only available as source files)
      task.getExcludeTranspileFiles().from(project.getConfigurations().named(SRC_UMLP_CONFIG));
      // TODO: END OF REMOVAL

      // task.getOutputDir().set(guiJava2tsDir);

      // TODO: Fix ShellAPI imports
      // Required due to "imports cannot use * wildcards when using modules"
      for (String s : defaultExcludedSources) {
        task.getExcludeSource().add(s); // via @Erased
      }
    });

    if (!inRTE(project)) {
      addModuleSources(registerExtractModuleSources(project), umlpJava2ts, guiJava2ts);
    }

    TaskProvider<UMLP2JSweetObserverTask> umlp2jsweetObserver = project.getTasks().register(
        UMLP2JSWEET_OBSERVER_TASK, UMLP2JSweetObserverTask.class, task -> {
          task.setGroup(UMLP_GROUP_NAME);
          task.dependsOn(mergeUMLP);
          task.getInput().from(umlpFile);
          task.getOutputDir().set(umlp2jsweetObserverDir);
          task.getHandWrittenCodeDir().from(srcGUI);
          task.getSymbolPath().from(cd2gui.map(t -> t.getOutputDir().dir("symbols")));
          task.getSymbolPath().from(project.getConfigurations().named(MONTIGEM_MODULE_GUI_SYMBOLS_CONFIG));
          task.getSymbolPath().from(project.getConfigurations().named(MONTIGEM_MODULE_IMPORT_MAP_CONFIG));
          task.getModelDir().from(project.getConfigurations().named(MONTIGEM_MODULE_UMLP_MODELS_CONFIG));
        });

    // writes where the generated code is, for the scripts in devScripts/generatorcompare
    PrepareGeneratorDiffTask.register(project).configure(task -> {
      task.dependsOn(umlp2sym, umlpJava2ts, umlp2jsweetObserver, guiJava2ts, cd2java, cd2sym);
      task.addDir(umlp2sym.flatMap(CommonMCTask::getOutputDir));
      task.addDir(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));
      task.addDir(umlpJava2ts.flatMap(UMLPJava2TSTask::getJSweetAdapterDir));
      task.addDir(umlp2jsweetObserver.flatMap(CommonMCTask::getOutputDir));
      task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getOutputDir));
      task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getSymbolOutDir));
      task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getJSweetAdapterDir));
      task.addDir(guiJava2ts.flatMap(GUIJava2TSTask::getCD2JavaJSweetAdapterDir));
      // only exist if the app has .cd files
      task.addDir(cd2java.flatMap(CD2JavaTask::getOutputDir));
      task.addDir(cd2sym.flatMap(CD2SymTask::getOutput));
      task.addDir(cd2java.flatMap(CD2JavaTask::getSymbolOutDir));
    });

    addJSweetDependencies(project);

    // Sync Output of a task to the correct directory. This done because "npm serve" cannot
    // handle the intermediate state while the UMLPTasks are running and Hot-Reload aborts.
    // Only changed files are written, ng serve rebuilds for every written file
    TaskProvider<ContentSyncTask> syncUMLPJava2TS = project.getTasks().register(SYNC_UMLP_JAVA2TS_TASK, ContentSyncTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getFrom().from(umlpJava2ts.flatMap(UMLPJava2TSTask::getOutputDir));
      task.getInto().set(syncUMLPJava2TSOut);
    });

    TaskProvider<ContentSyncTask> syncGUI2Java2TS = project.getTasks().register(SYNC_GUI2JAVA2TS_TASK, ContentSyncTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getFrom().from(guiJava2ts.flatMap(GUIJava2TSTask::getOutputDir));
      task.getFrom().from(umlp2jsweetObserver.flatMap(CommonMCTask::getOutputDir));
      task.getInto().set(syncGUI2Java2TSOut);
      // Angular needs no symbol files, and CD4A writes identity hash codes into .umlpsym
      task.getExcludes().addAll("**/*.java", "**/*.umlpsym", "**/*.tags");
      // the GUI code imports the domain code, ng serve must not see new GUI code with old domain code
      task.mustRunAfter(syncUMLPJava2TS);
    });
    // hand-written components reference generated templates in the output folder of the generator
    TaskProvider<ContentSyncTask> syncGUI2Java = project.getTasks().register(SYNC_GUI2JAVA_TASK, ContentSyncTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.getFrom().from(gui2java.flatMap(CommonMCTask::getOutputDir));
      task.getInto().set(syncGUI2JavaOut);
      task.getIncludes().add("**/*.html");
    });
    // the domain model the GUI is generated for, as umlp2sym and cd2gui read it, served as asset of the app
    TaskProvider<ContentSyncTask> syncDomainModels = project.getTasks().register(SYNC_DOMAIN_MODELS_TASK, ContentSyncTask.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.dependsOn(mergeUMLP);
      // syncs nothing if disabled, so models copied before are removed
      task.getFrom().from(publishDomainModels.map(v -> v ? List.of(umlpFile) : List.of()));
      task.getInto().set(syncDomainModelsOut);
      // setupFrontend writes the rest of src/
      task.mustRunAfter(setupFrontend);
    });
    TaskProvider<Task> generate = project.getTasks().named("generate");
    generate.configure(task -> task.dependsOn(guiJava2ts, syncUMLPJava2TS, syncGUI2Java2TS, syncGUI2Java, syncDomainModels));

    createSymlinkTask.configure(task -> {
      task.getLinks().put(
          intermediateHWCLink.get().getAsFile(),
          srcGUI.getAsFile()
      );

      task.getLinks().put(
          hwcLink.get().getAsFile(),
          srcGUI.getAsFile()
      );

      if (withCD2GUI.get()) {
        task.dependsOn(cd2gui);
        task.getLinks().put(
            cd2guiLink.get().getAsFile(),
            cd2guiDir.get().getAsFile()
        );
      }
    });
  }

  /**
   * Extracts the sources jars of the used modules ({@code montigemModuleSources}) for the JSweet tasks.
   * JSweet compiles these sources together with the ones it transpiles, but does not transpile them:
   * their TypeScript code is imported from the npm packages of the modules (cf. {@code @TSModule}).
   * Without them, JSweet does not know, e.g., the default methods of a module interface and does not add them
   * to the classes that implement it
   */
  public static TaskProvider<Sync> registerExtractModuleSources(Project project) {
    Provider<Configuration> moduleSources = project.getConfigurations().named(MONTIGEM_MODULE_SOURCES_CONFIG);
    return project.getTasks().register(EXTRACT_MODULE_SOURCES_TASK, Sync.class, task -> {
      task.setGroup(UMLP_GROUP_NAME);
      task.dependsOn(moduleSources);
      task.from(moduleSources.map(config -> config.getFiles().stream().map(project::zipTree).toList()));
      task.include("**/*.java");
      task.setDuplicatesStrategy(DuplicatesStrategy.EXCLUDE);
      task.setIncludeEmptyDirs(false);
      task.into(project.getLayout().getBuildDirectory().dir("montigemModuleSources"));
    });
  }

  /**
   * Adds the extracted sources of the used modules to the JSweet tasks, as sources that are not transpiled
   */
  public static void addModuleSources(TaskProvider<Sync> extractModuleSources,
                                      TaskProvider<UMLPJava2TSTask> umlpJava2ts,
                                      TaskProvider<GUIJava2TSTask> guiJava2ts) {
    umlpJava2ts.configure(task -> {
      task.getInput().from(extractModuleSources);
      task.getExcludeTranspileFiles().from(extractModuleSources);
    });
    guiJava2ts.configure(task -> {
      // as the sources of srcUMLPConfig: guiJava2ts passes these to JSweet as sources
      task.getInput4RelativePathCalculation().from(extractModuleSources);
      task.getExcludeTranspileFiles().from(extractModuleSources);
    });
  }

  public static void setupJSweetClasspath(Project project) {
    project.getConfigurations().register(SRC_UMLP_CONFIG, config -> {
      config.setTransitive(false);
      config.attributes(at -> {
        at.attribute(VerificationType.VERIFICATION_TYPE_ATTRIBUTE,
            project.getObjects()
                .named(VerificationType.class, VerificationType.MAIN_SOURCES));
        at.attribute(Bundling.BUNDLING_ATTRIBUTE,
            project.getObjects().named(Bundling.class, Bundling.EXTERNAL));
      });
    });

    // Configuration containing the compile/transpile dependencies (for running jsweet)
    project.getConfigurations().register(JSWEET_CONFIG, config -> {
      config.extendsFrom(project.getConfigurations().getByName("compileClasspath"));
    });

    // JSweet itself, umlp-jsweet brings the transpiler. The class loader that runs JSweet stays open between
    // builds (see Java2TSAction), so it must not contain the project's own jars, which change with every edit.
    // JSweet compiles against the project's runtimeClasspath instead.
    project.getConfigurations().register(JSWEET_TOOL_CONFIG, config -> config.setCanBeConsumed(false));

    if (inUMLP(project) && useLocalDependencies(project)) {
      project.getDependencies().add(JSWEET_CONFIG, project.project(":umlp-jsweet"));
      project.getDependencies().add(JSWEET_TOOL_CONFIG, project.project(":umlp-jsweet"));
      project.getDependencies().add("runtimeOnly", project.project(":umlp-jsweet"));
    }
    else {
      project.getDependencies().add(JSWEET_CONFIG, "umlp:umlp-jsweet:" + umlpVersion(project));
      project.getDependencies().add(JSWEET_TOOL_CONFIG, "umlp:umlp-jsweet:" + umlpVersion(project));
    }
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
    if (inUMLP(project) && useLocalDependencies(project)) {
      project.getDependencies().add(JSWEET_CONFIG, project.project(":umlp-jsweet"));
    }
    else {
      project.getDependencies().add("implementation", "umlp:umlp-jsweet:" + umlpVersion(project));
    }

    // Add dependency to jsweet-core, to import the annotations (such as @Erased)
    // Only during compilation of the backend
    // TODO: Use constant for jsweet-core
    project.getDependencies().add("compileOnly", "org.jsweet:jsweet-core:6.3.0");
  }

  public static String getStringProjectPropertyStrip(Project project, String propertyName, String defaultValue) {
    String stringProjectProperty = getProjectProperty(project, propertyName).orElse(defaultValue);
    return stringProjectProperty
        .replace("'", "")
        .replace("\"", "")
        .strip();
  }

}
