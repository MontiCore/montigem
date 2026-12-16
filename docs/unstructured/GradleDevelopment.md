## Changing the Generator: Decorator or Template

Never edit generated code under `build/`. Its source is a decorator or a template in `umlp-tool`.

| What you want to change | Where |
|---|---|
| Which classes, methods, fields, types and imports exist | Decorator in `umlp-tool/src/main/java/umlp/generator/` |
| What a method body looks like | FreeMarker template in `umlp-tool/src/main/resources/umlp/` |

A new method usually needs both, and often an `addImport(...)` call in the decorator.
A missing import shows up only when the generated code is compiled, not when the generator is compiled.

Decorator tests in `umlp-tool/src/test/java/umlp/decorator/` check the number of generated methods:

```java
() -> assertEquals(N, clazz.getCDMethodList().size(), "number of methods")
```

When you add or remove a generated method, update these numbers. Otherwise the pipeline fails although nothing is broken.

`umlp-tool` is a composite build (`includeBuild "umlp-tool"`).
A change in `umlp-tool/gradle-plugin` affects the configuration phase of every build that uses the plugin.
Compile it first: `gradle :umlp-tool:gradle-plugin:compileJava`.

## Compare Files in Gradle Task

When developing generators, it is interesting to see how the generated code changed.
By copying a few lines, you can setup gradle this way.

In ``build.gradle`` of the subproject:
``````groovy
String diff_location="diff_store"
task copyGeneratedFiles(type: Sync) {
  group = "diff"
  from umlp2java.getOutputDir() // Maybe change task which produces output
  into layout.buildDirectory.dir(diff_location)
}

task diff(type: Exec){
  group = "diff"
  dependsOn(umlp2java)      // Maybe change task which produces output
  commandLine 'cmd', '/c', 'git', 'diff', '--no-index', layout.buildDirectory.dir(diff_location).get().getAsFile().toPath(), umlp2java.getOutputDir().get().getAsFile().toPath()
  ignoreExitValue true
}
``````

#### Usage:
* Setup Base-State which is used for comparison: ``gradle <subproject>:copyGeneratedFiles``
  * Only required at the beginning. If you always copy before comparing, there never will be any difference
* Change Generator, e.g. modify ``.ftl`` files
* Run ``gradle <subproject>:diff``
  * You can also add the ``--continuous`` flag to automatically compute the diff on each save
