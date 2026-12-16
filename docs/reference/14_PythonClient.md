# 14. Python Client Generator

The Python client generator creates a [pydantic](https://docs.pydantic.dev/)-based Python interface for a MontiGem domain model.

## 14.1 Gradle Setup

The task `UMLPCDGenTask` of the MontiGem Gradle plugin runs the [CDGen](https://github.com/MontiCore/cd4analysis) tool with custom decorators.
It reads the model with the UMLP parser, as the other MontiGem generators do.

```groovy
import de.montigem.gradle.specific.cd.UMLPCDGenTask

plugins {
  id 'de.rwth.se.montigem-backend'
}

configurations {
  pyGen
}

dependencies {
  pyGen("umlp.experiments.python-client:backend:$umlp_version:cd2pojo")
}

// Generate the files for use with the python-generator
def generatePyGem = tasks.register("generatePyGem", UMLPCDGenTask) {
  input.from(project.file("models/MyDomain.umlp"))
  outputDir.set(project.layout.buildDirectory.dir("py_out"))
  configTemplate = 'cd2python.Gem2Py' // This config template describes the Gem2Py decorators
  getExtraClasspathElements().from(configurations.pyGen)
}
```

Run `gradle generatePyGem`; the client is placed in `build/py_out`.


## 14.2 Runtime

The generated code depends on the `montigem_runtime` package (`experiments/python-client/runtime-package`, requires Python >= 3.8, pydantic and websockets).
This reference assumes Python 3.12 or newer.

```powershell
pip install montigem_runtime --extra-index-url https://git.rwth-aachen.de/api/v4/projects/68013/packages/pypi/simple
```

## 14.3 Usage

Each class `MyClass` of a domain `MyDomain` is generated as module `MyDomain.MyClass`, which defines the class `MyDomain.MyClass.MyClass`.

Connect to the backend's command endpoint and run the command consumer alongside your own code:

```python
import asyncio
from montigem_runtime.commandmanager import CommandManager
from MyDomain.MyDomainManager import MyDomainManager
from MyDomain.MyDomainCommandHandler import MyDomainCommandHandler

command_manager = CommandManager()
my_domain_manager = MyDomainManager(command_manager)
cmd_handler = MyDomainCommandHandler()


async def main():
  async def do_stuff():
    p1 = await my_domain_manager.get(Person, 42)
    p2 = await p1.sibling
    await p2.setName("Peter")
    print(p2.name, await p1.sibling.name)
    async for parent in p1.parents:
      print("parent", parent.name)

  async with asyncio.TaskGroup() as tg:
    tg.create_task(command_manager.connect(host="ws://localhost:8081/umlp/api/command"))
    tg.create_task(command_manager.command_forwarding_consumer(cmd_handler, my_domain_manager))
    tg.create_task(do_stuff())


if __name__ == "__main__":
  asyncio.run(main())
```

```
umlp MyDomain {
  class Person {
    String name;
  }
  association Person -> (sibling) Person [0..1];
  association Person -> (parents) Person [*];
}
```

**Backends with a login:**
`connect` passes all further arguments on to the `connect` of the websockets library.
A session cookie is sent as a header. How to obtain the cookie depends on the login of the application.

```python
command_manager.connect(host="ws://localhost:8081/umlp/api/command",
                        additional_headers={"Cookie": "JSESSIONID=..."})
```

**Fetching an object:**

```python
from MyDomain.Person import Person

person = await my_domain_manager.get(Person, gem_id=42)
```

**Creating a new instance:**

```python
from MyDomain.Person import Person

person2 = await my_domain_manager.create(Person(gemId=42, name='Peter'))
```

**Getting the gemId of an element:**

```python
print(person.gemId)
```

**Reading primitive attributes:**

```python
print(person.name)
```

**Setting primitive attributes:**

```python
await person.setName("Petra")
```

**Dates:**
Attributes of type `java.time.LocalDateTime` and `java.time.LocalDate` (also inside an `Optional`) are generated as `datetime.datetime` and `datetime.date`.
Use values without a time zone. Lists of dates are not supported.

```python
await person.setBirthday(datetime.date(2000, 1, 2))
```

**Following mandatory/optional associations:**

```python
other_person = await person.sibling
```

*Hint: the association getters and setters can be chained with a single await, e.g. `await person.sibling.sibling.sibling.name`*

**Setting mandatory/optional associations:**

```python
await person.setSibling(other_person.gemId)
await person.setSibling(-1)  # setting optional ones absent
```

**Following multiple associations:**

```python
async for parent in person.parents:
  print(parent.name)
```

*(More information is available via the `GemList` interface)*

**Setting multiple associations:**

```python
await person.parents_add(len(person.parents), other_person.gemId)
await person.parents_rem(index_in_list=1)
```

**Deleting an object:**

```python
await my_domain_manager.delete(person)
```

**Calling methods of the model (custom commands):**
Each method of a `<<singleton>>` class is generated as a static async method.
Domain objects are passed as the object or as its gemId.

```
<<singleton>>
class PersonService {
  Person marry(Person a, Person b);
}
```

```python
from MyDomain.PersonService import PersonService

couple = await PersonService.marry(person, person_2)
```

Methods with optional or list parameters or results are not generated.
Their commands have to be constructed manually:

````python
await CommandManager.instance.send(
  Command(commandType="mydomain.commands.MyCustomCommand",
          personGemId=person.gemId,
          person2GemId=person_2.gemId))
````

**Observers:**
Each domain class is generated with an Observer class as well.

````python
from MyDomain.PersonObserver import PersonObserver


class MyPersonObserver(PersonObserver):
  async def notifySetname(self, person: Person, _old_value: str, name: str):
    pass


person._observer.append(MyPersonObserver())
````

---
[< Previous: Testing](13_Testing.md) | [Back to Index](../MontiGem_Documentation.md)
