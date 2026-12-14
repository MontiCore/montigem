# Integration test: an app that uses a module

The app uses the module `modules/test-module` (domain `TestModule`, npm library `@montigem/test-module`).
Its main domain `ItTestModule` differs from the domain of the module.

## Commands of module domain methods

The page `home.GreetingPage` calls the domain method `greet` of the module singleton `Greeter`.
`gui2java` must import the command from the package of the module (`testmodule.commands.Greet`),
not from the package of the app's main domain (`ittestmodule.commands.Greet`, which does not exist).

The test is the compilation of the generated GUI classes:
```
gradle :examples:it-test-module:frontend:compileJava
```

## App classes that extend module classes

`Visitor` of the app extends the module class `Person`, so `VisitorObserver` extends the module's
`PersonObserver`, which has default methods. JSweet adds them to `VisitorAllObserver` only if it knows the
source of `PersonObserver`. The frontend therefore depends on the sources jar of the module
(`montigemModuleSources`), which `extractModuleSources` extracts into `build/montigemModuleSources`.
JSweet compiles these sources but does not transpile them: `Person` is imported from `@montigem/test-module`.

Without the module sources, `VisitorAllObserver` lacks e.g. `maybeNotifySetName`, and the Angular build fails with
`TS2420: Class 'VisitorAllObserver' incorrectly implements interface 'VisitorObserver'`:
```
gradle :examples:it-test-module:frontend:buildApp
```

## Classes of the module's domain in the app's GUI models

The page `home.PersonPage(Person person, Greeter greeter)` uses the module class `Person`:
- like for a class of the app's domain (cf. `VisitorPage`), the page must get the route
  `PersonPage/:home_PersonPage_person_RoutingId` and load the `Person` in `initPerson()`;
- `greeter.greetPerson(person)` must create the command with the person's id,
  `new GreetPerson(person.getGemId())`, as its constructor takes `long personGemId`.

`gui2java` only gets the app's domain (`-dm ItTestModule`). It recognizes `Person` as a domain class by the tag
`managed` in `TestModule.tags` (in the module's domain symbols jar, which the frontend plugin adds to the symbol path
of `gui2java` from `montigemModuleUMLPSymbols`). Without it, the person is treated like a plain
object, and `compileJava` fails because the object is passed instead of its id:
```
gradle :examples:it-test-module:frontend:compileJava
```

### Lists of module classes are updated

The page `home.PersonListPage(List<Person> persons, List<Visitor> visitors)` must be notified when a person or a
visitor is added or deleted, by the client that shows the page or by another client (via the server). It implements the observer interfaces of both domains, `TestModuleObserver` and
`ItTestModuleObserver`, and registers with both managers, `TestModuleManager` and `ItTestModuleManager`. The JUnit test
`PersonListPageTest` counts the calls of `notifyPersonsObservers` and `notifyVisitorsObservers`:
```
gradle :examples:it-test-module:frontend:test --tests home.PersonListPageTest
```
## The mock manager initializes the manager of the module

`ItTestModuleMock.init()` initializes `TestModuleManager` with `TestModule4ItTestModuleMock`, like
`ItTestModuleManagerImpl.init()` and `ItTestModuleManagerClientImpl.init()` do with their delegating managers.
So tests based on `ItTestModuleMockTestSetup` work without initializing the module's mock by hand, and the mock knows
that visitors are persons. The objects of both domains get their gemIds from one counter. The JUnit test
`ModuleMockTest` checks this:
```
gradle :examples:it-test-module:frontend:test --tests mockmanager.ModuleMockTest
```
