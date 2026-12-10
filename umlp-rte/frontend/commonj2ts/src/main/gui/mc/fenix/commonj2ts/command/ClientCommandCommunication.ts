/* (c) https://github.com/MontiCore/monticore */

import {Command} from "./Command";
import {CommandReceiveObserver} from "./CommandReceiveObserver";
import {CommandResult} from "./CommandResult";
import {CommandResultReceiveObserver} from "./CommandResultReceiveObserver";

export interface ClientCommandCommunication {

  /**
   * Sendet ein Command an den Server und wartet auf das Ergebnis
   */
  sendCommandToServerAndReceiveResult<T>(command: Command<T>): Promise<CommandResult<T>>;

  /**
   * Initiiert die Verbindung und liefert die vom Server verteilte Participant Id
   */
  init(): Promise<number>;

  /** Reports the participant ID assigned to each registered session. */
  onParticipantRegistration(observer: (participantId: number) => void): void;

  /** Signals that a registered session has disconnected. */
  onDisconnected(observer: () => void): void;

  onCommandReceived(observer: CommandReceiveObserver): ClientCommandCommunication;

  onCommandResultReceived(observer: CommandResultReceiveObserver): ClientCommandCommunication;

  retryImmediate(): void;

  pauseRetry(): void;
}
