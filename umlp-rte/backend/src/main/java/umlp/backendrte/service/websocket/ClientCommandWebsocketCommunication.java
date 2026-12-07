/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.service.websocket;

import de.monticore.symboltable.serialization.JsonParser;
import de.monticore.symboltable.serialization.json.JsonObject;
import de.se_rwth.commons.logging.Log;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import umlp.backendrte.command.ClientCommandCommunication;
import umlp.backendrte.command.Command;
import umlp.backendrte.command.CommandObjectMapper;
import umlp.backendrte.command.CommandReceiveObserver;
import umlp.backendrte.command.CommandResult;
import umlp.backendrte.command.CommandResultReceiveObserver;
import umlp.backendrte.command.SimpleResult;
import umlp.backendrte.common.LoadingState;
import umlp.backendrte.common.Result;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

public class ClientCommandWebsocketCommunication extends TextWebSocketHandler implements
    ClientCommandCommunication {
  private final long responseTimeoutMs;
  private Optional<Long> participantId = Optional.empty();
  private WebSocketSession session;
  private final String uri;
  private final WebSocketHttpHeaders headers;
  private final Map<Long, PendingResponse> pendingResponses = new HashMap<>();
  private StringBuilder messageBuffer = new StringBuilder();

  private List<CommandReceiveObserver> commandObserver = new ArrayList<>();
  private List<CommandResultReceiveObserver> commandResultObserver = new ArrayList<>();

  ExecutorService executor;
  private CountDownLatch initLatch;

  private static class PendingResponse {
    private CommandResult<?> result;
  }

  public ClientCommandWebsocketCommunication(String uri) {
    this(uri, new WebSocketHttpHeaders());
  }

  public ClientCommandWebsocketCommunication(String uri, WebSocketHttpHeaders headers) {
    this(uri, headers, 60_000);
  }

  public ClientCommandWebsocketCommunication(String uri, WebSocketHttpHeaders headers, long responseTimeoutMs) {
    this.uri = uri;
    this.headers = headers;
    this.responseTimeoutMs = responseTimeoutMs;
    executor = Executors.newFixedThreadPool(1);
  }

  public synchronized <T> CommandResult<T> sendCommandToServerAndReceiveResult(Command<T> command) {
    command.setParticipantId(participantId.get());
    long commandId = command.getId();
    PendingResponse pending = new PendingResponse();
    if (pendingResponses.putIfAbsent(commandId, pending) != null) {
      Log.warn("Command id already awaiting a WebSocket response: " + commandId);
      return new SimpleResult<>(commandId, LoadingState.FAILED_TO_LOAD, command.getCommandType());
    }

    try {
      String payload = CommandObjectMapper.serializeCommand(command);
      Log.info(String.format("Sending message to server: %s", payload), this.getClass().getName());
      if (WebSocketSessionManager.sendMessage(session, payload)) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(responseTimeoutMs);
        while (pending.result == null && pendingResponses.get(commandId) == pending) {
          long remaining = deadline - System.nanoTime();
          if (remaining <= 0) {
            break;
          }
          TimeUnit.NANOSECONDS.timedWait(this, remaining);
        }
        if (pending.result != null) {
          Log.info("Received answer from server for command with id " + commandId, this.getClass().getName());
          return (CommandResult<T>) pending.result;
        }
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } finally {
      pendingResponses.remove(commandId, pending);
    }
    Log.warn("Could not receive response from server for command id: " + commandId);
    return new SimpleResult<>(commandId, LoadingState.FAILED_TO_LOAD, command.getCommandType());
  }

  public Result<Long> init() {
    initLatch = new CountDownLatch(2);
    StandardWebSocketClient webSocketClient = new StandardWebSocketClient();
    try {
      this.session = WebSocketSessionManager.register(
          webSocketClient.doHandshake(this, headers, URI.create(uri)).get());
    }
    catch (InterruptedException e) {
      Log.warn(String.format("Could not establish a websocket connection to URI '%s'", uri));
      return Result.error();
    }
    catch (ExecutionException e) {
      Log.warn(String.format("Could not establish a websocket connection to URI '%s'", uri));
      return Result.error();
    }

    try {
      // Warte bis die Verbindung aufgebaut ist und eine Antwort eintrifft
      boolean await = initLatch.await(2, TimeUnit.SECONDS);
      if (await && this.participantId.isPresent()) {
        return Result.ok(this.participantId.get());
      }
      else {
        return Result.error();
      }
    }
    catch (InterruptedException e) {
      e.printStackTrace();
      return Result.error();
    }
  }

  @Override
  public void afterConnectionEstablished(WebSocketSession session) {
    initLatch.countDown();
  }

  @Override
  public boolean supportsPartialMessages() {
    return true;
  }

  @Override
  protected synchronized void handleTextMessage(WebSocketSession session, TextMessage message) {
    messageBuffer.append(message.getPayload());
    if (!message.isLast()) {
      return; // Wait for more parts
    }

    String completeMessage = messageBuffer.toString();
    messageBuffer = new StringBuilder(); // Reassign to allow Garbage Collection of large buffers

    if (expectInitMessage()) {
      // Fall initialisierung der Verbindung
      try {
        this.participantId = Optional.of(Long.parseLong(completeMessage));
      } catch (NumberFormatException e) {
        this.participantId = Optional.empty();
      }
      initLatch.countDown();
      return;
    }

    try {
      JsonObject envelope = JsonParser.parseJsonObject(completeMessage);
      if (envelope != null && envelope.hasStringMember("commandType")) {
        CommandObjectMapper.deserializeCommand(completeMessage).ifPresent(this::dispatchCommand);
      } else if (envelope != null && envelope.hasStringMember("typeParameter")) {
        envelope.getLongMemberOpt("commandId").ifPresent(
            id -> handleResponse(id, envelope.getStringMember("typeParameter"), completeMessage));
      }
    } catch (RuntimeException e) {
      Log.warn("WebSocket message handling failed", e);
    }
  }

  private void dispatchCommand(Command<Object> command) {
    try {
      executor.execute(() -> {
        try {
          for (CommandReceiveObserver observer : commandObserver) {
            observer.accept(command);
          }
        } catch (RuntimeException e) {
          Log.warn("Received command " + command.getCommandType() + " (" + command.getId() + ") failed", e);
        }
      });
    } catch (RejectedExecutionException e) {
      Log.warn("Could not dispatch received command " + command.getId(), e);
    }
  }

  // Called on the socket thread under the receive monitor, independently of pushed commands.
  private void handleResponse(long commandId, String typeParameter, String payload) {
    PendingResponse pending = pendingResponses.get(commandId);
    if (pending == null || pending.result != null) {
      return;
    }

    Optional<CommandResult<?>> decoded = CommandObjectMapper.deserializeResponse(payload)
        .filter(result -> result.getCommandId() == commandId);
    if (decoded.isPresent()) {
      pending.result = decoded.get();
    } else {
      Log.warn("Could not decode WebSocket response for command " + commandId + " (" + typeParameter + ")");
      pending.result = new SimpleResult<>(commandId, LoadingState.FAILED_TO_LOAD, typeParameter);
    }
    notifyAll();
    for (CommandResultReceiveObserver observer : commandResultObserver) {
      observer.accept(pending.result);
    }
  }

  protected boolean expectInitMessage() {
    return initLatch.getCount() > 0;
  }

  public ClientCommandWebsocketCommunication onCommandReceived(CommandReceiveObserver observer) {
    this.commandObserver.add(observer);
    return this;
  }

  public ClientCommandWebsocketCommunication onCommandResultReceived(CommandResultReceiveObserver observer) {
    this.commandResultObserver.add(observer);
    return this;
  }

  public boolean isOpen() {
    return session.isOpen();
  }

  public void close() throws IOException {
    if (executor != null && !executor.isShutdown()) {
      executor.shutdown();
    }
    if (session != null && session.isOpen()) {
      session.close();
    }
  }

  @Override
  public synchronized void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
    Log.warn(String.format("Websocket connection %s closed with status %s", session.getId(), status.toString()));
    WebSocketSessionManager.deregister(session);
    pendingResponses.clear();
    notifyAll();
    super.afterConnectionClosed(session, status);
  }

  @Override
  public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
    Log.warn(String.format("Websocket %s transportation error", session.getId()));
    super.handleTransportError(session, exception);
  }
}
