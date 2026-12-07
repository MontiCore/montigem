/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import umlp.backendrte.command.Command;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.ServerError;
import umlp.backendrte.command.SyncError;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class GeneralErrorCollectorTest {
  private GeneralErrorCollector previousCollector;
  private CommandManager previousManager;

  @BeforeEach
  void saveContext() {
    previousCollector = GeneralErrorCollector.getInstance();
    previousManager = CommandManager.getInstance();
    GeneralErrorCollector.initMe(null);
  }

  @AfterEach
  void restoreContext() {
    GeneralErrorCollector.initMe(previousCollector);
    CommandManager.initMe(previousManager);
  }

  @Test
  void concurrentCallersShareAnInitializedCollector() throws Exception {
    try (var callers = Executors.newFixedThreadPool(4)) {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<GeneralErrorCollector>> collectors = new ArrayList<>();
      for (int i = 0; i < 4; i++) {
        collectors.add(callers.submit(() -> {
          start.await();
          return GeneralErrorCollector.getInstance();
        }));
      }
      start.countDown();
      GeneralErrorCollector collector = collectors.getFirst().get(2, TimeUnit.SECONDS);
      assertTrue(collector.observers.isEmpty());
      for (var result : collectors) {
        assertSame(collector, result.get(2, TimeUnit.SECONDS));
      }
    }
  }

  @Test
  void receivedErrorsNotifyLocalObserversWithoutBroadcasting() {
    var manager = new RecordingCommandManager(1);
    CommandManager.initMe(manager);
    var notifications = recordErrors();

    assertTrue(new SyncError().doAction().wasSuccessful());
    assertTrue(new ServerError(new IllegalStateException("test")).doAction().wasSuccessful());

    assertEquals(List.of("Sync error!", "Server error: test"), notifications);
    assertTrue(manager.broadcasts.isEmpty());
  }

  @Test
  void reportsNotifyLocallyAndOnlyTheServerBroadcasts() {
    var server = new RecordingCommandManager(0);
    CommandManager.initMe(server);
    var notifications = recordErrors();

    GeneralErrorCollector.reportSyncError();
    GeneralErrorCollector.reportServerError(new IllegalStateException("server"));
    assertEquals(List.of(SyncError.class, ServerError.class), server.broadcasts);

    var client = new RecordingCommandManager(1);
    CommandManager.initMe(client);
    GeneralErrorCollector.reportSyncError();
    GeneralErrorCollector.reportServerError(new IllegalStateException("client"));

    assertTrue(client.broadcasts.isEmpty());
    assertEquals(List.of("Sync error!", "Server error: server", "Sync error!", "Server error: client"), notifications);
  }

  private List<String> recordErrors() {
    List<String> notifications = new ArrayList<>();
    GeneralErrorCollector.addErrorObserver(new GeneralErrorObserver() {
      @Override
      public void notifySyncError(String message) {
        notifications.add(message);
      }

      @Override
      public void notifyServerError(String message) {
        notifications.add(message);
      }
    });
    return notifications;
  }

  private static class RecordingCommandManager extends CommandManager {
    private final List<Class<?>> broadcasts = new ArrayList<>();

    RecordingCommandManager(long id) {
      participantId = id;
    }

    @Override
    protected <T> void _sendCommandToSubscribers(Command<T> command) {
      broadcasts.add(command.getClass());
    }
  }
}
