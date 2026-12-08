/* (c) https://github.com/MontiCore/monticore */
package person;

import domain.DomainManager;
import domain.Person;
import domain.Role;
import mc.fenix.input.gemdropdowninputtypes.Option;
import umlp.jsweet.extension.annotation.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

@Component
public class CreatePerson extends CreatePersonTOP {

  @Override
  public String getBdayEntry() {
    Person person = this.getPerson();
    if (person != null && person.getBirthday() != null) {
      return person.getBirthday().toString();
    }
    return null;
  }

  // Instead of the generated create(person), build the person here: the parent gets the
  // created person through the event newPerson (e.g. FriendsOf adds it as a friend).
  @Override
  public void createButtonLeftClick(Void event) {
    Person person = this.getPerson();
    person.setAboutMe("");
    person.setAddress(this.getAddress());
    Optional<? extends Person> created = person.build();
    if (created.isPresent() && this.getNewPerson() != null) {
      this.getNewPerson().accept(created.get());
    }
    resetForm();
  }

  // Discards the input and tells the parent through the event cancel.
  @Override
  public Consumer<Void> doCancel() {
    return $ -> {
      if (this.getCancel() != null) {
        this.getCancel().accept(this.getPerson());
      }
      resetForm();
    };
  }

  /** Starts over with empty builders, i.e. empty inputs. */
  private void resetForm() {
    this.setPerson(DomainManager.personBuilder());
    this.setAddress(DomainManager.addressBuilder());
  }

  @Override
  public List<Option> getRoleOpts() {
    List<Option> roleOptions =new ArrayList<>();
    roleOptions.add(new Option(Role.SYSTEM.toString(),"System"));
    roleOptions.add(new Option(Role.USER.toString(),"User"));
    roleOptions.add(new Option(Role.TOOL.toString(),"Tool"));
    roleOptions.add(new Option(Role.ASSISTANT.toString(),"Assistant"));
    return roleOptions;
  }
}
