/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.service.websocket;

import de.monticore.symboltable.serialization.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import umlp.backendrte.command.Command;
import umlp.backendrte.command.CommandObjectMapper;
import umlp.backendrte.command.CommandResult;
import umlp.backendrte.command.SimpleResult;
import umlp.backendrte.common.LoadingState;

import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ClientCommandWebsocketCommunicationTest {
  private final BlockingQueue<TextMessage> sent = new LinkedBlockingQueue<>();
  private final ExecutorService caller = Executors.newSingleThreadExecutor();
  private final TestMapper mapper = new TestMapper();
  private ClientCommandWebsocketCommunication client;
  private WebSocketSession session;

  @BeforeEach
  void installMapper() {
    mapper.install();
  }

  @AfterEach
  void closeClient() throws Exception {
    caller.shutdownNow();
    if (client != null) {
      client.afterConnectionClosed(session, CloseStatus.NORMAL);
      client.close();
      assertTrue(client.executor.awaitTermination(2, TimeUnit.SECONDS));
    }
    assertTrue(caller.awaitTermination(2, TimeUnit.SECONDS));
    mapper.restore();
  }

  @Test
  void unreadableReplyResolvesRequestFromPushedCommandAndUnblocksNextPush() throws Exception {
    connect(60_000);
    TestCommand request = new TestCommand("load");
    BlockingQueue<CommandResult<Object>> results = new LinkedBlockingQueue<>();
    CountDownLatch following = new CountDownLatch(1);
    client.onCommandReceived(command -> {
      if (command.getCommandType().equals("loadFromPush")) {
        results.add(client.sendCommandToServerAndReceiveResult(request));
      } else {
        following.countDown();
      }
    });

    receive("{\"commandType\":\"loadFromPush\"}");
    assertNotNull(sent.poll(2, TimeUnit.SECONDS));
    receive("{\"commandType\":\"following\"}");
    receive(reply(request, "Unreadable"));

    CommandResult<Object> result = results.poll(2, TimeUnit.SECONDS);
    assertNotNull(result);
    assertEquals(request.getId(), result.getCommandId());
    assertEquals("Unreadable", result.getTypeParameter());
    assertEquals(LoadingState.FAILED_TO_LOAD, result.asSimpleResult().getLoadingState());
    assertTrue(following.await(2, TimeUnit.SECONDS));
    assertEquals(2, mapper.commandDecodes.get());
    assertEquals(1, mapper.replyDecodes.get());
  }

  @Test
  void throwingPushDoesNotStopFollowingPush() throws Exception {
    connect(60_000);
    BlockingQueue<String> calls = new LinkedBlockingQueue<>();
    client.onCommandReceived(command -> {
      calls.add(command.getCommandType());
      if (command.getCommandType().equals("throws")) {
        throw new IllegalStateException("test failure");
      }
    });

    receive("{\"commandType\":\"throws\"}");
    receive("{\"commandType\":\"following\"}");
    assertEquals("throws", calls.poll(2, TimeUnit.SECONDS));
    assertEquals("following", calls.poll(2, TimeUnit.SECONDS));
  }

  @Test
  void missingReplyTimesOutAndLateReplyIsIgnored() throws Exception {
    connect(100);
    TestCommand request = new TestCommand("load");
    Future<CommandResult<Object>> result = caller.submit(() -> client.sendCommandToServerAndReceiveResult(request));
    assertNotNull(sent.poll(2, TimeUnit.SECONDS));
    assertEquals(LoadingState.FAILED_TO_LOAD, result.get(2, TimeUnit.SECONDS).asSimpleResult().getLoadingState());

    receive(reply(request, "Test"));
    assertEquals(0, mapper.replyDecodes.get());
    assertTrue(sent.isEmpty());
  }

  @Test
  void validReplyResolvesItsRequestAndDisconnectReleasesAnotherWaiter() throws Exception {
    connect(60_000);
    TestCommand request = new TestCommand("load");
    Future<CommandResult<Object>> result = caller.submit(() -> client.sendCommandToServerAndReceiveResult(request));
    assertNotNull(sent.poll(2, TimeUnit.SECONDS));
    receive(reply(request, "Test"));
    assertEquals("ok", result.get(2, TimeUnit.SECONDS).asSimpleResult().get());

    TestCommand next = new TestCommand("next");
    Future<CommandResult<Object>> nextResult = caller.submit(() -> client.sendCommandToServerAndReceiveResult(next));
    assertNotNull(sent.poll(2, TimeUnit.SECONDS));
    client.afterConnectionClosed(session, CloseStatus.NORMAL);
    assertEquals(LoadingState.FAILED_TO_LOAD, nextResult.get(2, TimeUnit.SECONDS).asSimpleResult().getLoadingState());
  }

  private void connect(long timeoutMs) throws Exception {
    session = (WebSocketSession) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[]{WebSocketSession.class}, (proxy, method, args) -> switch (method.getName()) {
          case "getId" -> "test-session";
          case "isOpen" -> true;
          case "sendMessage" -> {
            sent.add((TextMessage) args[0]);
            yield null;
          }
          case "close" -> null;
          default -> throw new UnsupportedOperationException(method.getName());
        });
    client = new ClientCommandWebsocketCommunication("ws://localhost", new WebSocketHttpHeaders(), timeoutMs);
    setClientField("session", WebSocketSessionManager.register(session));
    setClientField("initLatch", new CountDownLatch(1));
    receive("42");
  }

  private void setClientField(String name, Object value) throws ReflectiveOperationException {
    var field = ClientCommandWebsocketCommunication.class.getDeclaredField(name);
    field.setAccessible(true);
    field.set(client, value);
  }

  private void receive(String payload) {
    client.handleTextMessage(session, new TextMessage(payload));
  }

  private static String reply(TestCommand command, String type) {
    return "{\"commandId\":" + command.getId() + ",\"typeParameter\":\"" + type + "\",\"simpleResult\":true}";
  }

  private static class TestCommand extends Command<Object> {
    TestCommand(String commandType) {
      super(commandType);
    }

    @Override
    public boolean checkAccessPolicy() {
      return true;
    }

    @Override
    protected CommandResult<Object> doAction() {
      return new SimpleResult<>(getId(), "ok", "Test");
    }
  }

  private static class TestMapper extends CommandObjectMapper {
    private final AtomicInteger commandDecodes = new AtomicInteger();
    private final AtomicInteger replyDecodes = new AtomicInteger();
    private CommandObjectMapper previous;

    void install() {
      previous = instance;
      instance = this;
    }

    void restore() {
      instance = previous;
    }

    @Override
    protected Optional<String> _serializeCommand(Command<?> command) {
      return Optional.of("{\"id\":" + command.getId() + "}");
    }

    @Override
    protected Optional<Command<Object>> _deserializeCommand(String payload) {
      commandDecodes.incrementAndGet();
      return Optional.of(new TestCommand(JsonParser.parseJsonObject(payload).getStringMember("commandType")));
    }

    @Override
    public Optional<String> _serializeResponse(CommandResult<?> result) {
      throw new UnsupportedOperationException();
    }

    @Override
    protected Optional<CommandResult<?>> _deserializeResponse(String payload) {
      replyDecodes.incrementAndGet();
      var json = JsonParser.parseJsonObject(payload);
      if (json.getStringMember("typeParameter").equals("Unreadable")) {
        return Optional.empty();
      }
      return Optional.of(new SimpleResult<>(json.getLongMember("commandId"), "ok", "Test"));
    }
  }
}
