/* (c) https://github.com/MontiCore/monticore */
package collabtextdemo;

import collabtextmodule.CollabText;
import collabtextmodule.CollabTextModuleManager;
import collabtextmodule.CollabTextParticipantLifecycle;
import jakarta.annotation.PostConstruct;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.ParticipantLifecycleListener;

import java.io.IOException;

@SpringBootApplication(
    exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class},
    scanBasePackages = {"umlp.backendrte.service.websocket", "umlp.backendrte.service.rest", "service"}
)
public class CollabTextDemoServerApplication extends CollabTextDemoServerApplicationTOP {

  public static void main(String[] args) {
    SpringApplication.run(CollabTextDemoServerApplication.class, args);
  }

  @PostConstruct
  @Override
  public void init() throws IOException {
    super.init();
    CollabText sharedNotes = CollabTextModuleManager.collabTextBuilder().build().get();
    sharedNotes.replace(0, 0,
        "Open this page in a second window and type in both of them.\n");

    DemoPresence presence = CollabTextDemoManager.getDemoPresence();
    CommandManager.getInstance().addParticipantLifecycleListener(new ParticipantLifecycleListener() {
      @Override
      public void participantRegistered(long participantId) {
        updateCount(1);
      }

      @Override
      public void participantDeregistered(long participantId) {
        updateCount(-1);
      }

      private synchronized void updateCount(int change) {
        presence.setConnectedUsers(presence.getConnectedUsers() + change);
      }
    });
    CommandManager.getInstance().addParticipantLifecycleListener(new CollabTextParticipantLifecycle());
  }
}
