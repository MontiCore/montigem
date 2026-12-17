/* (c) https://github.com/MontiCore/monticore */
package person;

import domain.DomainManager;
import domain.Person;
import domain.Role;
import mc.fenix.input.gemdropdowninputtypes.Option;
import umlp.jsweet.extension.annotation.Component;

import java.util.ArrayList;
import java.util.List;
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

  /**
   * Creates the person from the inputs and hands it to the parent through the event
   * newPerson, e.g. FriendsOf adds it as a friend.
   */
  @Override
  public Consumer<Void> createPerson() {
    return $ -> {
      Person person = this.getPerson();
      person.setAboutMe("");
      person.setAddress(this.getAddress());
      if (person.build().isPresent() && this.getNewPerson() != null) {
        this.getNewPerson().accept(person);
      }
      resetForm();
    };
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
