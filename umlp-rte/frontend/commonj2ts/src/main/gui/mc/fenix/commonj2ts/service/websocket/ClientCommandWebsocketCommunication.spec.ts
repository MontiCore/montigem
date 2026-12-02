/* (c) https://github.com/MontiCore/monticore */

import {afterEach, beforeEach, describe, expect, it, vi} from "vitest";
import {ClientCommandManager} from "../../command/ClientCommandManager";
import {Command} from "../../command/Command";
import {CommandManager} from "../../command/CommandManager";
import {CommandObjectMapper} from "../../command/CommandObjectMapper";
import {SimpleResult} from "../../command/SimpleResult";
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

describe("WebSocket participant registration", () => {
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
      new SimpleResult<string>().createFromObject(JSON.parse(payload).id, "ok", "Test")
    );

    readiness = [];
    participantIds = [];
    disconnectCount = 0;
    const communication = new ClientCommandWebsocketCommunication("ws://localhost");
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
    socket.receive({id: 1});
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
    newSocket.receive({id: 2});
    expect(await (await queuedResult).isSuccessful()).toBe(true);
  });
});
