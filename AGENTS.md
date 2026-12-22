# MontiGem / UMLP

Instructions for AI coding agents. Keep this file short: only facts that hold for the whole
repository and that are slow to find in the code. Details belong in `docs/`.

## What this repository is

This is the MontiGem framework itself **and** applications built with it.

| Path | Content |
|---|---|
| `umlp-tool/` | The generator (class diagrams and GUI models to Java) and the Gradle plugins. A composite build (`includeBuild`), with its own `settings.gradle`. |
| `umlp-jsweet/` | Adapters and checks for the Java to TypeScript transpilation (JSweet). |
| `umlp-rte/backend/`, `umlp-rte/frontend/` | Runtime: Java backend and the Angular libraries published as `@umlp/*`. |
| `umlp-test-rte/` | Test runtime used by application tests. |
| `examples/`, `modules/`, `products/` | Applications and reusable modules built with MontiGem. `examples/it-test` and `examples/jsweet-test` are the main test beds. |
| `experiments/` | Prototypes. |
| `docs/` | Documentation, published at https://www.montigem.de. |

A change in `umlp-tool`, `umlp-jsweet` or `umlp-rte` affects every application, here and in
other repositories. When an application fails, first decide whether the cause is in the
application's handwritten code or in the framework.

## How code is produced

1. **Model to Java.** Models (`.umlp`, `.cd`, `.gui`) are read by decorators
   (`umlp-tool/src/main/java/umlp/generator/`), which build the classes that the FreeMarker
   templates (`umlp-tool/src/main/resources/umlp/`) print.
2. **Java to TypeScript.** Handwritten and generated Java of an application's frontend is
   transpiled by JSweet with the adapters of `umlp-jsweet`.

Rules that follow:

- Never edit generated code under `build/`. Change the decorator (which classes, methods,
  fields, imports exist) or the template (what a method body looks like). A new method
  usually needs both.
- Compiling the generator proves nothing about its output. Generate and look at the result;
  `examples/it-test` and `examples/jsweet-test` are the fast ways.
- Decorator tests in `umlp-tool/src/test/java/umlp/decorator/` assert the number of generated
  methods (`"number of methods"`). Update these numbers when you add or remove a method.
- In `umlp-tool/src/main/java/umlp/generator`, do not call `ASTCDCardinality#isMult`. Use
  `GenService.isList`, which also covers `[1..*]`.
- Java that is transpiled cannot use JVM-only APIs. For backend-only code use
  `@BackendOnly` (methods and constructors only) or `jsweet.lang.Erased` (class, method or field).
  `JSweetCoCoChecker` reports unsupported calls with `0xEE0..` codes. Before you treat such a
  message as a framework bug, check whether a neighbouring class already carries `@Erased`.

## Build and test

There is no Gradle wrapper. Use the installed `gradle` (8.14.4 or a later 8.14.x) with Java 21. Building needs
no credentials.

| Purpose | Command |
|---|---|
| Check a change in the JSweet adapters | `gradle :umlp-jsweet:compileJava` |
| Check a change in the Gradle plugins | `gradle :umlp-tool:gradle-plugin:compileJava` |
| Build the generator CLI | `gradle :umlp-tool:shadowJar` (result: `umlp-tool/build/libs/UMLPTool.jar`) |
| Integration tests | `gradle :examples:it-test:test` |
| Run one example | `gradle runServer` in the example folder, e.g. `examples/vis-lib` |

- Do not build everything at once on a developer machine: it can exhaust the heap. Build
  one project at a time. If a run was killed, run `gradle --stop` before the next one.
- After something was published, add `--refresh-dependencies`. Gradle caches SNAPSHOT
  versions for up to 24 hours.
- The npm packages `@umlp/*` have their own versions. When you change a library, raise the
  version in its `package.json`. Applications with a lockfile get a newer build only with
  `npm update`. Details: [umlp-rte/frontend/README.md](umlp-rte/frontend/README.md).
- CI: every push to a branch on GitHub runs `.github/workflows/trigger_montigem_downstream.yml`.
  It starts a pipeline in the GitLab project `montigem-pipeline`, which builds this branch and
  dependent projects. Its logs need GitLab access.

## Conventions

- Pull request title: `#1234 Short description`. Fill the changelog section of the pull
  request template (`.github/pull_request_template.md`).
- Write code, comments and documentation in English.
- Match the comment density of the file you change.

## Where to read more

| Topic | File |
|---|---|
| Full user reference (data models, GUI models, frontend logic, TOP mechanism) | [docs/reference/MontiGem_Full_Reference.md](docs/reference/MontiGem_Full_Reference.md) |
| Patterns and pitfalls in applications | [docs/designpatterns/MontiGem_Patterns_and_Pitfalls.md](docs/designpatterns/MontiGem_Patterns_and_Pitfalls.md) |
| Known errors and their solutions | [docs/unstructured/aiassistant/Troubleshooting.md](docs/unstructured/aiassistant/Troubleshooting.md) |
| Which Java is safe for JSweet | [docs/JSweetUserGuide.md](docs/JSweetUserGuide.md) |
| Extending the JSweet adapters | [docs/unstructured/JSWEET_DEVELOPER_GUIDE.md](docs/unstructured/JSWEET_DEVELOPER_GUIDE.md) |
| Comparing generated code before and after a change | [devScripts/generatorcompare/README.md](devScripts/generatorcompare/README.md) |
| Tests of applications and of the platform | [docs/unstructured/Testing.md](docs/unstructured/Testing.md) |
| Using local changes in another project (Windows junction warning) | [docs/unstructured/LocalDevelopment.md](docs/unstructured/LocalDevelopment.md) |

## Skills (optional)

More MontiGem know-how ships as agent skills in the SE AI Toolbox. This file works without
them.

- Claude Code: `/plugin marketplace add https://git.rwth-aachen.de/se/ai4se/se_ai_toolbox.git#marketplace`,
  then `/plugin install montigem-full@se-ai-toolbox` (needs SE GitLab access).
- Do not run the toolbox CLI or its Gradle task in this repository. It rewrites this file.
- If this file and a skill disagree, this file wins.
