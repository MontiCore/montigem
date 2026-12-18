/* (c) https://github.com/MontiCore/monticore */

import {CommandManager} from "./CommandManager";
import {ClientCommandCommunication} from "./ClientCommandCommunication";
import {Command} from "./Command";
import {CommandResult} from "./CommandResult";

export class ClientCommandManager extends CommandManager {

  protected commandCommunication: ClientCommandCommunication;
  private initialization?: Promise<void>;

  public constructor(commandCommunication: ClientCommandCommunication,
                     private readonly onConnectionChanged?: (connected: boolean) => void) {
    super();
    this.commandCommunication = commandCommunication.onCommandReceived(cmd => cmd.doRun());
    this.commandCommunication.onParticipantRegistration(id => this.updateParticipant(id));
    this.commandCommunication.onDisconnected(() => this.updateParticipant(null));
    void this.initCommunication().catch(() => this.updateParticipant(null));
  }

  public initCommunication(): Promise<void> {
    this.initialization ??= this.commandCommunication.init().then(id => {
      if (!Number.isSafeInteger(id) || id <= 0) {
        throw new Error("Invalid participant ID");
      }
    });
    return this.initialization;
  }

  private updateParticipant(id: number | null): void {
    const wasConnected = this.isInitSuccessFul();
    this.participantId = id ?? 0;
    const connected = this.isInitSuccessFul();
    if (connected !== wasConnected) {
      this.onConnectionChanged?.(connected);
    }
  }

  public retryInitCommunicationImmediate() {
    this.commandCommunication.retryImmediate();
  }

  public pauseRetryCommunication() {
    this.commandCommunication.pauseRetry();
  }

  public isInitSuccessFul(): boolean {
    return this.participantId > 0;
  }

  protected override async _executeCommand<T>(command: Command<T>): Promise<CommandResult<T>> {
    await this.initCommunication();
    command.setParticipantId(this.participantId);
    return await this.commandCommunication.sendCommandToServerAndReceiveResult(command);
  }
}
