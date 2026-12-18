/* (c) https://github.com/MontiCore/monticore */

import {ClientCommandCommunication} from "../../command/ClientCommandCommunication";
import {Command} from "../../command/Command";
import {CommandObjectMapper} from "../../command/CommandObjectMapper";
import {CommandReceiveObserver} from "../../command/CommandReceiveObserver";
import {CommandResult} from "../../command/CommandResult";
import {CommandResultReceiveObserver} from "../../command/CommandResultReceiveObserver";
import {SimpleResult} from "../../command/SimpleResult";
import {LoadingState} from "../../common/LoadingState";
import {webSocket, WebSocketSubject} from 'rxjs/webSocket';
import {BehaviorSubject, defer, filter, firstValueFrom, merge, of, pairwise, retry, Subject, timeout, timer} from "rxjs";
import {Log} from "../../logging";

export class ClientCommandWebsocketCommunication implements ClientCommandCommunication {
  public static MAX_TRIES: number = 10;
  // TODO AGe: any
  private session: WebSocketSubject<any>;
  // TODO AGe: URI
  private uri: string = 'ws://localhost:8000';

  // not necessary?
  // private headers: WebSocketHttpHeaders;

  private messages: Map<number, Subject<CommandResult<any>>> = new Map();

  private commandObserver: Array<CommandReceiveObserver> = [];
  private commandObserverChain: Promise<void> = Promise.resolve();
  private commandResultObserver: Array<CommandResultReceiveObserver> = [];

  private socket: WebSocketSubject<any>;
  private readonly registration = new BehaviorSubject<{ participantId: number } | null>(null);

  private immediateRetry: Subject<any> = new Subject();
  private retryCount: number = 0;

  /*
  executor: ExecutorService;
  private initLatch: number;
  /**/

  public constructor(uri: string, private readonly responseTimeoutMs: number = 60_000) {
    this.uri = uri;
  }

  public async sendCommandToServerAndReceiveResult<T>(command: Command<T>): Promise<CommandResult<T>> {
    while (true) {
      const registration = await this.waitForRegistration();
      if (registration === null) {
        break;
      }
      command.setParticipantId(registration.participantId);
      const payload = await CommandObjectMapper.serializeCommand(command);
      if (registration !== this.registration.value) {
        // The socket closed during serialization. Stamp the command again for the next socket.
        continue;
      }
      if (payload === null) {
        break;
      }

      const commandId = command.getId();
      const resultSubject = new Subject<CommandResult<T>>();
      this.messages.set(commandId, resultSubject);
      const result = firstValueFrom(
        resultSubject.pipe(timeout({first: this.responseTimeoutMs, with: () => of(null)})),
        {defaultValue: null}
      );
      try {
        Log.info(`Sending message to server: ${payload}`, this.constructor.name);
        if (this.sendMessage(payload)) {
          const response = await result;
          if (response !== null) {
            return response;
          }
        }
      } finally {
        if (this.messages.get(commandId) === resultSubject) {
          this.messages.delete(commandId);
        }
        resultSubject.complete();
      }
      // A sent command may have run before the socket closed. Leave retry decisions to the caller.
      break;
    }

    Log.warn("Could not receive response from server for command id: " + command.getId());
    return new SimpleResult<T>().createFromLoadingState(
      command.getId(), LoadingState.FAILED_TO_LOAD, command.getCommandType()
    );
  }

  private waitForRegistration(): Promise<{ participantId: number } | null> {
    return firstValueFrom(this.registration.pipe(filter(value => value !== null)), {defaultValue: null});
  }

  public onParticipantRegistration(observer: (participantId: number) => void): void {
    this.registration.pipe(filter(value => value !== null))
      .subscribe(value => observer(value.participantId));
  }

  public onDisconnected(observer: () => void): void {
    this.registration.pipe(pairwise(), filter(([previous, current]) => previous !== null && current === null))
      .subscribe(() => observer());
  }

  public async init(): Promise<number> {
    this.onCommandResultReceived(result => {
      result.isSuccessful().then(success => {
        if (!success) {
          Log.debug("Command with id " + result.getCommandId() + " was not successful.", this.constructor.name);
        }
      });
    });

    const firstRegistration = this.waitForRegistration();
    defer(() => {
      this.socket = webSocket({url: this.uri});
      return this.socket;
    }).pipe(
      retry({
        delay: (_, retryCount: number) => {
          this.clearRegistration();
          if (this.retryCount === -2) {
            return this.immediateRetry;
          }
          this.retryCount = Math.min(this.retryCount + 1, retryCount);
          const backoffInterval = 400;
          return merge(this.immediateRetry, timer(Math.min(10_000, Math.pow(2, this.retryCount - 1) * backoffInterval)));
        },
        resetOnSuccess: true,
      })
    ).subscribe({
      next: message => {
        void this.handleTextMessage(message).catch(error => Log.error(`WebSocket message handling failed: ${error}`));
      },
      error: err => {
        Log.error(err);
        this.afterConnectionClosed();
      },
      complete: () => this.afterConnectionClosed()
    });

    const registration = await firstRegistration;
    if (registration === null) {
      throw new Error("WebSocket closed before participant registration");
    }
    return registration.participantId;
  }

  private clearRegistration(): void {
    this.registration.next(null);
    for (const result of this.messages.values()) {
      result.complete();
    }
    this.messages.clear();
  }

  public onCommandReceived(observer: CommandReceiveObserver): ClientCommandWebsocketCommunication {
    this.commandObserver.push(observer);
    return this;
  }

  public onCommandResultReceived(observer: CommandResultReceiveObserver): ClientCommandWebsocketCommunication {
    this.commandResultObserver.push(observer);
    return this;
  }

  public isOpen(): boolean {
    return this.socket != null;
  }

  public afterConnectionClosed(): void {
    Log.warn(`Websocket connection closed`);
    this.clearRegistration();
    this.registration.complete();
    this.socket?.unsubscribe();
    this.socket = null;
  }

  public handleTransportError(exception: any): void {
    Log.warn(`Websocket transportation error ${exception}`);
  }

  public sendMessage(message: string): boolean {
    if (this.registration.value === null) {
      return false;
    }
    this.socket.next(JSON.parse(message));
    return true;
  }

  protected async handleTextMessage(message: any): Promise<void> {
    if (this.expectInitMessage()) {
      // RxJS has already parsed the server's JSON frame.
      if (Number.isSafeInteger(message) && message > 0) {
        this.registration.next({participantId: message});
      } else {
        Log.warn("Ignoring WebSocket message before participant registration");
      }
      return;
    }

    if (message === null || typeof message !== "object") {
      Log.warn("Ignoring unrecognized WebSocket message");
      return;
    }

    if (typeof message.commandType === "string") {
      this.commandObserverChain = this.commandObserverChain.then(async () => {
        const command = await CommandObjectMapper.deserializeCommand(JSON.stringify(message));
        if (command != null) {
          Log.trace(`Received command ${command.getId()}`, this.constructor.name);
          for (const observer of this.commandObserver) {
            await observer(command);
          }
        }
      }).catch(error => Log.warn(`Received command ${message.commandType} (${message.id}) failed: ${error}`));
    } else if (Number.isSafeInteger(message.commandId) && typeof message.typeParameter === "string") {
      // A pushed command can send a request while the command queue is waiting for it.
      await this.handleResponse(message.commandId, message.typeParameter, JSON.stringify(message));
    } else {
      Log.warn("Ignoring unrecognized WebSocket message");
    }
  }

  private async handleResponse(commandId: number, typeParameter: string, payload: string): Promise<void> {
    const pending = this.messages.get(commandId);
    if (pending === undefined) {
      return;
    }

    let response: CommandResult<unknown>;
    try {
      response = await CommandObjectMapper.deserializeResponse(payload);
      if (response?.getCommandId() !== commandId) {
        throw new Error("Missing or mismatched command result");
      }
    } catch (error) {
      Log.warn(`Could not decode WebSocket response for command ${commandId} (${typeParameter}): ${error}`);
      response = new SimpleResult<unknown>().createFromLoadingState(commandId, LoadingState.FAILED_TO_LOAD, typeParameter);
    }

    // The request may have timed out or disconnected during deserialization.
    if (this.messages.get(commandId) !== pending) {
      return;
    }
    pending.next(response);
    for (const observer of this.commandResultObserver) {
      observer(response);
    }
  }

  protected expectInitMessage(): boolean {
    return this.registration.value === null;
  }

  public retryImmediate() {
    this.retryCount = 0;
    this.immediateRetry.next(true);
  }

  public pauseRetry() {
    this.retryCount = -2;
  }
}
