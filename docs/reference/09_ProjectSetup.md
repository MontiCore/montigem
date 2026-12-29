# 9. Project Setup & Build

## 9.1 Folder Structure

*   `models/`: `.umlp` and `.gui` files.
*   `backend/`: Spring Boot application.
*   `frontend/`: Angular application.

## 9.2 Gradle Tasks

*   `gradle build`: Builds the entire project.
*   `gradle :backend:run`: Starts the backend server.
*   `gradle :frontend:runApp`: Starts the frontend dev server.
*   `gradle :frontend:sync_gui2java2ts`: Updates the frontend code after model changes (faster than full restart).

## Using Conitnuous Build / Hot Reload with MontiGem

### Hot Reload of UMLP Backend
The build can be configured to automatically compile & re-start the backend on each save-operation.
For example, the developer is changing the UMLP class diagram and saves the file with CTRL+S.
Then the build system will automatically start the ``UMLPTask`` to generate java files, compile these java files and run them.

Initial configuration for Hot Reload of Backend:
* Add the spring-boot gradle plugin to the ``build.gradle``
  * [Documentation](https://docs.spring.io/spring-boot/docs/current/gradle-plugin/reference/htmlsingle/)
* Add ``spring-boot-devtools`` as a developmentOnly dependencie in `build.gradle`
  * e.g. `dependencies {   developmentOnly("org.springframework.boot:spring-boot-devtools:$spring_version") } `

Start Hot Reload:
* Start ``gradle <backend_subproject>:run``
  * Command should keep running, do not terminate
* Start ``gradle <backend_subproject>:continuous --continuous`` in new terminal
  * Command should keep running, do not terminate
* Edit files. On each "Save" the new state should be started automatically. Look at the output of the previous commands for information.
* (Optional) Install LiveReload Plugin in the Browser. It will automatically refresh the page after each update.
  * [Firefox Addon](https://addons.mozilla.org/de/firefox/addon/live-reload/) or [Chrome Addon](https://chrome.google.com/webstore/detail/livereload/jnihajbhpnppcggbcgedagnkighmdlei)

Currently Known Limitations:
* Changes in the database-schemata (e.g. changes of .umlp file) could lead to problems and might require a full restart
  * Workaround: Close the DBConnection on Exit
```java
@PreDestroy
public void onExit() {
  try { DatabaseAccessManager.closeConnection();} catch (SQLException ignored) {}
}
```
* changes in the gradle build setup (e.g., `build.gradle`) do not lead to an automatic reload

### Hot Reload of UMLP Frontend
Requires use of UMLP-Frontend-Plugin

Start Hot Reload:
* Start ``gradle <frontend_subproject>:run``
  * Command should keep running, do not terminate
* Start ``gradle <frontend_subproject>:continuous --continuous`` in new terminal
  * Command should keep running, do not terminate

Currently Known Limitations:
* During reload an error-message might be shown for a few seconds

### Warm Generator and JSweet
The generator and JSweet stay loaded for 10 minutes after their last use, so the build after an edit starts faster.
At most 4 class loaders of each stay open. A large parallel build closes its class loaders after 6 seconds.
The system property `umlp.toolLoaderIdleSeconds` sets the time, e.g. in `gradle.properties`:
```properties
systemProp.umlp.toolLoaderIdleSeconds=6
```
The value `6` gives the behavior of earlier versions, e.g. when the memory of the machine is low.

### Windows on CPUs with Efficiency Cores
Intel CPUs from the 12th generation on have fast performance cores and slower efficiency cores.
Windows may run the Gradle daemon on the efficiency cores, because it runs in the background.
Single generator and JSweet steps then take up to 3 times longer, and the build times vary a lot.
Run this once in a PowerShell with administrator rights, with the `java.exe` of the JDK that runs Gradle:
```powershell
powercfg /powerthrottling disable /path "C:\Program Files\Java\jdk-21\bin\java.exe"
```
`powercfg /powerthrottling list` shows the setting, `powercfg /powerthrottling reset /path "<same path>"` removes it.

### Fewer Reports
By default, the generators write all MontiCore reports to `build/mc_reports`, about 18 files per model.
If you do not read them, keep only the report that the incremental build needs, e.g. in `gradle.properties`:
```properties
umlp.reports=incgen
```
The setting is an input of the generator tasks, so a change runs the generators again.

### Partial Generation of GUI Models
By default, `gui2java` generates all GUI models after each change.
It can also generate only the GUI models that are affected by the change.
For example, when a parameter of a component changes, the component and all models that use it are generated.
The generated files are the same as after a full run.

To enable partial generation, set this in `gradle.properties`:
```properties
umlp.partial=true
```

All models are still generated in the following cases:
* The project uses module configurations, own templates or additional pipeline steps
* A type of the domain changes, e.g. its superclass, or gets a new attribute
* The tags, an option of the generator or its version changes

To generate all models once, start ``gradle <frontend_subproject>:gui2java --rerun``.

Currently Known Limitations:
* The list of input files in the report `18_InvolvedFiles.txt` is not complete
* Gradle reports an error if a custom task generates sources of the backend, but `gui2java` does not depend on this task
  * Workaround: Add `dependsOn` to `gui2java`, as described in the error message

## Notes for Developers of UMLP-Tool
The gradle-``UMLPTask`` supports incremental builds.
It only runs when a _relevant_ input has changed.
For example, when a new file ``hwc/A.java`` is added and it corresponds to a generated `A.java` in the output, the generator runs again.
But when a new file ``hwc/B.java`` is added which does *not* correspond to a generated `B.java`, the generator does not run again.
With partial generation, `gui2java` starts for every new or removed hand-written file, and the tool finds the affected models.

To ensure the correctness of this check, ``UMLPTask`` needs information of the input/outputs.

The ``IncGenGradleReporter`` must be enabled and configured with the correct parameters. This is already handled in `UMLPReports.java`.
At the end of the generation process, the reports must be written with ``Reporting.flush(..)``

The reporter must be notified for the following events:
* File Read: ``Reporting.reportOpenInputFile(...)``
* Existence Checks of File: ``Reporting.reportHWCExistenceCheck(...)``
* Output File created: ``Reporting.reportFileCreation(...)``

## 9.3 Custom Build Tasks

You can extend `build.gradle` to add custom tasks, e.g., to copy assets.

```groovy
// frontend/build.gradle
tasks.register("copySourceCodeToAssets", Copy) {
  from("src/main/gui") { include "**/*.gui" }
  into layout.buildDirectory.dir("app/src/assets/source-code")
}
tasks.named("sync_gui2java2ts") { dependsOn "copySourceCodeToAssets" }
```

---
[< Previous: TOP Mechanism](08_TOPMechanism.md) | [Back to Index](../MontiGem_Documentation.md) | [Next: How-To Guides >](10_HowTo_MasterDetail.md)
