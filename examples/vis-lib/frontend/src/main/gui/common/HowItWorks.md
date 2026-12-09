# How a MontiGem page works

Every example in this demo is built from the same few building blocks. This page explains them once, using the **Bar Chart** example as the running example. After reading it, you should be able to read the source code on any example page.

> **In short:** you describe a page in a `.gui` model. MontiGem generates an Angular component from it. Where the model is not enough, you add a handwritten Java class that extends the generated one. Data from the domain model is loaded automatically.

---

## 1. The domain model: what data exists

Everything starts with a class diagram. This demo uses `models/Domain.umlp`, which contains, among others, a `Person` class:

```java
classdiagram Domain {
  class Person {
    java.time.LocalDate birthday;
    String name;
    String aboutMe;
  }
  association friends [*] Person -> (friends) Person [*];
}
```

From it, MontiGem generates the database, the backend, the client-server communication and a Java/TypeScript class `domain.Person` for the frontend. The demo backend fills the database with a few sample persons when it starts.

## 2. The GUI model: what the page looks like

A page is a `.gui` file in `frontend/src/main/gui`. Here is the essence of the Bar Chart example, `example_charts/GemBarChartExample.gui`:

```java
package example_charts;

import Domain.Person;              // a class from the class diagram "Domain"
import mc.fenix.charts.GemBarChart; // a component from the library

page GemBarChartExample(List<Person> persons) {
  barchart@GemBarChart(
    data = null,
    maxValue = 10,
    showConfig = true
  );
}
```

What the parts mean:

| Part | Meaning |
|---|---|
| `page` | A page gets its own URL: `/<package>/<PageName>`, here `/example_charts/GemBarChartExample`. Use `component` instead for reusable building blocks without a URL. |
| `import mc.fenix.…` | Library components live in packages under `mc.fenix` (`basic`, `input`, `arrange`, `charts`, …). The package of each component is shown in the import of its example. |
| `import Domain.Person` | Domain classes are imported as `<ClassDiagramName>.<ClassName>`. |
| `@GemBarChart(...)` | Uses a component. Arguments are passed **by name**; parameters you leave out keep their default value. |
| `barchart@` | An optional **instance name**. You need it to address the component from Java and CSS (see below). |
| `List<Person> persons` | A page parameter. See the next section. |

Layout works by nesting: containers such as `@GemColumn(components = [...])` and `@GemRow(components = [...])` take a list of child components.

## 3. Page parameters: where the data comes from

When a page parameter has a type from the class diagram, MontiGem generates the code to **load it from the backend and keep it up to date**:

- `List<Person> persons` loads all persons. If the data changes on the server, the page updates automatically.
- `Person p` loads a single person; its id is taken from the URL, e.g. `/example_monaco/ExampleFromLib/3`.

You do not write any fetching code for this.

## 4. Handwritten Java: the TOP mechanism

The Bar Chart model says `data = null` – yet the chart shows data. The data comes from handwritten Java.

For every model `GemBarChartExample.gui`, MontiGem generates a class `GemBarChartExampleTOP`. If you put a class with the model's name in the same package under `frontend/src/main/java`, the generator uses **your** class, which extends the generated one. In your class you override what you need:

```java
package example_charts;

@Component
public class GemBarChartExample extends GemBarChartExampleTOP {

  @Override
  public GemBarChartData getBarchartData() {
    // count the persons by year of birth and number of friends ...
    for (Person person : this.getPersons()) { ... }
    return new GemBarChartData(dataEntries, labels);
  }
}
```

The naming rules:

- **Every argument becomes a getter** named `get<InstanceName><ParameterName>()`. `barchart@GemBarChart(data = …)` turns into `getBarchartData()`. Override it to compute the value in Java. This is why you give components an instance name: without one, the generated name is a counter such as `gemBarChart0`.
- **Every page parameter becomes a getter**, too: `persons` is available as `getPersons()`. In Java, domain classes live in the package `domain` (lower case): `import domain.Person;`.
- **Event handlers are methods returning a `Consumer`.** `leftClick = alert()` in the model makes the generator create a method `Consumer<Void> alert()` that does nothing. Override it in your class to react to the click (see the Button example).

The Java code is translated to TypeScript and runs in the browser. Never edit generated code (everything under `build/`): it is overwritten on the next build.

## 5. State and control statements

Parameters with a default value can serve as the page's **state**. For example, the code viewer of this demo declares `boolean isGuiVisible = false`; its Java class calls `setIsGuiVisible(true)`, and the page re-renders.

Two control statements choose what is shown:

```java
@guard(isGuiVisible) {
  @GemButton(label = "Hide GUI", leftClick = toggleGui());
} else {
  @GemButton(label = "Show GUI", leftClick = toggleGui());
}

@iterate(Person p : persons) {
  @GemTextInput(labelText = "Name:", entry = p.name);
}
```

## 6. Styling

Instance names also become **CSS classes**. Put a `.scss` file with the model's name next to the model (`GemRowExample2.scss` next to `GemRowExample2.gui`) and style the instances:

```scss
:host ::ng-deep {
  .barchart { margin-top: 2rem; }
}
```

## 7. How to read the example pages

Each example page has four parts:

1. an explanation of the component and of the example. Once you know a component, hide its explanation with **Hide explanation**; **Explanations: Show all / Hide all** in the menu bar shows or hides all of them at once. Your choice is remembered in this browser.
2. the running component,
3. the source code, which you can open with **Show/Hide Code**: **Show GUI** opens the model, **Show Java** the handwritten logic (if there is any), **Show SCSS** the styling,
4. the table of all parameters of the component.

The explanation and the parameter table are not written for this demo: they are generated from the doc comments (`/** … */`) in the GUI models – the comment above `component GemButton(…)` and its parameters, and the comment above the example's `page`. The [GUI component reference](https://www.montigem.de/gendoc_components/Frontend-RTE.html) is generated from the same comments, so you can document your own components the same way.

All example pages wrap their component in `@ExamplePage(component = …, basePath = …, componentName = …)`. That wrapper is **only the frame of this demo** – it draws the toolbar and the code viewer. To use a component in your own app, copy what is inside `component = …`.

## Where to go next

- [MontiGem tutorial](https://www.montigem.de/Tutorial.html) – build a complete app step by step, including [GUI basics](https://www.montigem.de/tutorial/02_GUIBasics.html) and the [TOP mechanism](https://www.montigem.de/tutorial/03_TOPMechanism.html).
- [GUI component reference](https://www.montigem.de/gendoc_components/Frontend-RTE.html) – all components with all their parameters.
- [About MontiGem](/common/AboutMontiGem) – who builds MontiGem and why.
