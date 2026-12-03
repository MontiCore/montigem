/* (c) https://github.com/MontiCore/monticore */

import {afterEach, beforeEach, describe, expect, it, vi} from "vitest";
import {ClientCommandManager} from "../../command/ClientCommandManager";
import {Command} from "../../command/Command";
import {CommandManager} from "../../command/CommandManager";
import {CommandObjectMapper} from "../../command/CommandObjectMapper";
import {SimpleResult} from "../../command/SimpleResult";
import {LoadingState} from "../../common/LoadingState";
import {ClientCommandWebsocketCommunication} from "./ClientCommandWebsocketCommunication";

class TestSocket {
  static instances: TestSocket[] = [];

  readyState = 0;
  onopen?: () => void;
  onclose?: (event: {wasClean: boolean}) => void;
  onmessage?: (event: {data: string}) => void;
  send = vi.fn<(payload: string) => void>();

  constructor() {
    TestSocket.instances.push(this);
  }

  open(): void {
    this.readyState = 1;
    this.onopen?.();
  }

  receive(message: unknown): void {
    this.onmessage?.({data: JSON.stringify(message)});
  }

  close(wasClean = true): void {
    if (this.readyState !== 3) {
      this.readyState = 3;
      this.onclose?.({wasClean});
    }
  }
}

class TestCommand extends Command<string> {
  public async checkAccessPolicy(): Promise<boolean> {
    return true;
  }

  protected async doAction(): Promise<SimpleResult<string>> {
    return new SimpleResult<string>().createFromObject(this.getId(), "ok", "Test");
  }
}

const serialize = (command: Command<unknown>) => JSON.stringify({
  id: command.getId(),
  participantId: command.getParticipantId()
});

const reply = (commandId: number) => ({
  commandId,
  typeParameter: "Test",
  simpleResult: true,
  successful: true,
  value: "ok"
});

describe("WebSocket command communication", () => {
  let manager: ClientCommandManager;
  let readiness: boolean[];
  let participantIds: number[];
  let disconnectCount: number;

  beforeEach(() => {
    vi.useFakeTimers();
    vi.stubGlobal("WebSocket", TestSocket);
    TestSocket.instances = [];
    vi.spyOn(CommandObjectMapper, "serializeCommand").mockImplementation(async command => serialize(command));
    vi.spyOn(CommandObjectMapper, "deserializeResponse").mockImplementation(async payload =>
      new SimpleResult<string>().createFromObject(JSON.parse(payload).commandId, "ok", "Test")
    );

    readiness = [];
    participantIds = [];
    disconnectCount = 0;
    const communication = new ClientCommandWebsocketCommunication("ws://localhost", 1_000);
    communication.onParticipantRegistration(id => participantIds.push(id));
    communication.onDisconnected(() => disconnectCount++);
    manager = new ClientCommandManager(communication, connected => readiness.push(connected));
    CommandManager.initMe(manager);
  });

  afterEach(() => {
    TestSocket.instances.at(-1)?.close();
    CommandManager.init();
    vi.restoreAllMocks();
    vi.unstubAllGlobals();
    vi.useRealTimers();
  });

  it("waits for a valid participant ID before setting readiness or serializing queued commands", async () => {
    const socket = TestSocket.instances[0];
    const command = new TestCommand();
    command.setId(1);
    const result = CommandManager.executeCommand(command);
    socket.open();
    socket.receive(0);
    socket.receive(null);
    await vi.advanceTimersByTimeAsync(0);
    expect(readiness).toEqual([]);
    expect(participantIds).toEqual([]);
    expect(CommandObjectMapper.serializeCommand).not.toHaveBeenCalled();
    expect(socket.send).not.toHaveBeenCalled();

    socket.receive(42);
    await vi.advanceTimersByTimeAsync(0);
    expect(readiness).toEqual([true]);
    expect(participantIds).toEqual([42]);
    expect(CommandManager.getParticipantId()).toBe(42);
    expect(socket.send).toHaveBeenCalledExactlyOnceWith('{"id":1,"participantId":42}');
    socket.receive(reply(1));
    expect(await (await result).isSuccessful()).toBe(true);
  });

  it("restamps an unsent command after reconnect and does not replay a sent command", async () => {
    const originalSocket = TestSocket.instances[0];
    originalSocket.open();
    originalSocket.receive(42);
    await manager.initCommunication();

    const sentCommand = new TestCommand();
    sentCommand.setId(1);
    const sentResult = CommandManager.executeCommand(sentCommand);
    await vi.advanceTimersByTimeAsync(0);
    expect(originalSocket.send).toHaveBeenCalledExactlyOnceWith('{"id":1,"participantId":42}');

    let finishSerialization!: () => void;
    vi.mocked(CommandObjectMapper.serializeCommand).mockImplementationOnce(command => {
      const payload = serialize(command);
      return new Promise(resolve => {
        finishSerialization = () => resolve(payload);
      });
    });
    const queuedCommand = new TestCommand();
    queuedCommand.setId(2);
    const queuedResult = CommandManager.executeCommand(queuedCommand);
    await vi.advanceTimersByTimeAsync(0);

    originalSocket.close(false);
    expect(readiness).toEqual([true, false]);
    expect(participantIds).toEqual([42]);
    expect(disconnectCount).toBe(1);
    expect(await (await sentResult).isSuccessful()).toBe(false);
    await vi.advanceTimersByTimeAsync(400);
    const newSocket = TestSocket.instances[1];
    newSocket.open();
    finishSerialization();
    await vi.advanceTimersByTimeAsync(0);
    expect(newSocket.send).not.toHaveBeenCalled();

    newSocket.receive(43);
    await vi.advanceTimersByTimeAsync(0);
    expect(readiness).toEqual([true, false, true]);
    expect(participantIds).toEqual([42, 43]);
    expect(disconnectCount).toBe(1);
    expect(CommandManager.getParticipantId()).toBe(43);
    expect(newSocket.send).toHaveBeenCalledExactlyOnceWith('{"id":2,"participantId":43}');
    newSocket.receive(reply(2));
    expect(await (await queuedResult).isSuccessful()).toBe(true);
  });

  it("applies pushed commands in wire order and continues after one rejects", async () => {
    const socket = TestSocket.instances[0];
    socket.open();
    socket.receive(42);

    const received = new TestCommand();
    received.setId(1);
    const runReceived = vi.spyOn(received, "doRun").mockRejectedValue(new Error("command failed"));
    const following = new TestCommand();
    following.setId(2);
    const runFollowing = vi.spyOn(following, "doRun");
    let finishDecoding!: (command: TestCommand) => void;
    vi.spyOn(CommandObjectMapper, "deserializeCommand")
      .mockImplementationOnce(() => new Promise(resolve => { finishDecoding = resolve; }))
      .mockResolvedValueOnce(following);

    socket.receive({id: 1, commandType: "FailingCommand"});
    socket.receive({id: 2, commandType: "FollowingCommand"});
    await vi.advanceTimersByTimeAsync(0);
    expect(runFollowing).not.toHaveBeenCalled();

    finishDecoding(received);
    await vi.advanceTimersByTimeAsync(0);
    expect(runReceived).toHaveBeenCalledTimes(1);
    expect(runFollowing).toHaveBeenCalledTimes(1);
    expect(CommandObjectMapper.deserializeResponse).not.toHaveBeenCalled();
  });

  it.each(["returns null", "rejects"])("settles a request and resumes the push queue when reply decoding %s", async failure => {
    const socket = TestSocket.instances[0];
    socket.open();
    socket.receive(42);

    const load = new TestCommand();
    load.setId(3);
    const received = new TestCommand();
    const runReceived = vi.spyOn(received, "doRun").mockImplementation(() => CommandManager.executeCommand(load));
    const following = new TestCommand();
    const runFollowing = vi.spyOn(following, "doRun");
    const deserializeCommand = vi.spyOn(CommandObjectMapper, "deserializeCommand")
      .mockResolvedValueOnce(received)
      .mockResolvedValueOnce(following);
    const deserializeResponse = vi.mocked(CommandObjectMapper.deserializeResponse);
    if (failure === "returns null") {
      deserializeResponse.mockResolvedValueOnce(null);
    } else {
      deserializeResponse.mockRejectedValueOnce(new Error("invalid object"));
    }

    socket.receive({id: 1, commandType: "LoadFromPush"});
    socket.receive({id: 2, commandType: "FollowingCommand"});
    await vi.advanceTimersByTimeAsync(0);
    expect(socket.send).toHaveBeenCalledExactlyOnceWith('{"id":3,"participantId":42}');
    expect(runFollowing).not.toHaveBeenCalled();

    socket.receive(reply(3));
    await vi.advanceTimersByTimeAsync(0);
    expect(runFollowing).toHaveBeenCalledTimes(1);
    expect(deserializeCommand).toHaveBeenCalledTimes(2);
    const result = await runReceived.mock.results[0].value;
    expect(result.getCommandId()).toBe(3);
    expect(result.getTypeParameter()).toBe("Test");
    expect(result.asSimpleResult().getLoadingState()).toBe(LoadingState.FAILED_TO_LOAD);
  });

  it("times out a missing reply, ignores a late reply, and allows later requests", async () => {
    const socket = TestSocket.instances[0];
    socket.open();
    socket.receive(42);

    const command = new TestCommand();
    command.setId(1);
    const result = CommandManager.executeCommand(command);
    const settled = vi.fn();
    void result.then(settled);
    await vi.advanceTimersByTimeAsync(999);
    expect(settled).not.toHaveBeenCalled();
    await vi.advanceTimersByTimeAsync(1);
    expect((await result).asSimpleResult().getLoadingState()).toBe(LoadingState.FAILED_TO_LOAD);
    expect(socket.send).toHaveBeenCalledTimes(1);

    socket.receive(reply(1));
    await vi.advanceTimersByTimeAsync(0);
    expect(CommandObjectMapper.deserializeResponse).not.toHaveBeenCalled();

    const next = new TestCommand();
    next.setId(2);
    const nextResult = CommandManager.executeCommand(next);
    await vi.advanceTimersByTimeAsync(0);
    socket.receive(reply(2));
    expect(await (await nextResult).isSuccessful()).toBe(true);
    expect(socket.send).toHaveBeenCalledTimes(2);
  });
});
