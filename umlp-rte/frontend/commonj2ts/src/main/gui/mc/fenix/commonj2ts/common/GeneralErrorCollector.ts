/* (c) https://github.com/MontiCore/monticore */
import {AsyncList} from '../javautil/AsyncList';
import {IUMLPList} from '../common/IUMLPList';
import {GeneralErrorObserver} from './GeneralErrorObserver';

export class GeneralErrorCollector {
  static instance: GeneralErrorCollector = null;

  observers: IUMLPList<GeneralErrorObserver>;
  private initialization?: Promise<GeneralErrorCollector>;

  constructor() {
  }

  public __GeneralErrorCollectorConstructor(): Promise<GeneralErrorCollector> {
    return this.initialization ??= new AsyncList<GeneralErrorObserver>().__AsyncListConstructor().then(observers => {
      this.observers ??= observers;
      return this;
    });
  }

  public static async init() {
    const collector = new GeneralErrorCollector();
    GeneralErrorCollector.initMe(collector);
    await collector.__GeneralErrorCollectorConstructor();
  }

  public static async getInstance(): Promise<GeneralErrorCollector> {
    GeneralErrorCollector.instance ??= new GeneralErrorCollector();
    return GeneralErrorCollector.instance.__GeneralErrorCollectorConstructor();
  }

  public static async addErrorObserver(observer: GeneralErrorObserver) {
    await (await GeneralErrorCollector.getInstance())._addErrorObserver(observer);
  }

  public static initMe(generalErrorCollector: GeneralErrorCollector) {
    GeneralErrorCollector.instance = generalErrorCollector;
  }

  public static async containsErrorObserver(observer: GeneralErrorObserver): Promise<boolean> {
    return await (await GeneralErrorCollector.getInstance())._containsErrorObserver(observer);
  }

  public static async removeErrorObserver(observer: GeneralErrorObserver): Promise<boolean> {
    return await (await GeneralErrorCollector.getInstance())._removeErrorObserver(observer);
  }

  public static async reportConnectionError() {
    await (await GeneralErrorCollector.getInstance())._reportConnectionError();
  }

  public static async reportServerError(t: Error) {
    await (await GeneralErrorCollector.getInstance())._reportServerError(t);
  }

  public static async reportSyncError() {
    await (await GeneralErrorCollector.getInstance())._reportSyncError();
  }

  async _addErrorObserver(observer: GeneralErrorObserver) {
    await this.observers.add(observer);
  }

  async _containsErrorObserver(observer: GeneralErrorObserver): Promise<boolean> {
    return await this.observers.contains(observer);
  }

  async _removeErrorObserver(observer: GeneralErrorObserver): Promise<boolean> {
    return await this.observers.removeElement(observer);
  }

  _reportConnectionError(): void | Promise<void> {
    const msg: string = this._buildConnectionErrorMsg();
    return this.observers.forEach(observer => observer.notifyConnectionError(msg));
  }

  _buildConnectionErrorMsg(): string {
    return "Connection error!";
  }

  _reportServerError(t: Error): void | Promise<void> {
    const msg: string = this._buildServerErrorMsg(t);
    return this.observers.forEach(observer => observer.notifyServerError(msg));
  }

  _buildServerErrorMsg(t: Error): string {
    return "Server error: " + t.message;
  }

  _reportSyncError(): void | Promise<void> {
    const msg: string = this._buildSyncErrorMsg();
    return this.observers.forEach(observer => observer.notifySyncError(msg));
  }

  _buildSyncErrorMsg(): string {
    return "Sync error!";
  }
}

GeneralErrorCollector["__class"] = "umlp.backendrte.common.GeneralErrorCollector";


