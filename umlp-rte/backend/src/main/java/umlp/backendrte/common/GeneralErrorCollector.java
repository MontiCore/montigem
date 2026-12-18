/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.common;

// RTE-P

import jsweet.lang.Async;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.ServerError;
import umlp.backendrte.command.SyncError;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

// Wandelt generelle Fehler(z.B. Verbindungsfehler) in Fehlernachrichten um und verteilt sie an alle observer.
// Static delegate, daher ersetzbar, z.B. für unterschiedliche Texte fürs Log und Endnutzer
public class GeneralErrorCollector {
  protected static GeneralErrorCollector instance;
  protected List<GeneralErrorObserver> observers = new CopyOnWriteArrayList<>();

  @Async
  public static void init(){
    initMe(new GeneralErrorCollector());
  }

  @Async
  public static synchronized GeneralErrorCollector getInstance(){
    if(instance == null){
      instance = new GeneralErrorCollector();
    }
    return instance;
  }

  @Async
  public static void addErrorObserver(GeneralErrorObserver observer){
    getInstance()._addErrorObserver(observer);
  }

  public static synchronized void initMe(GeneralErrorCollector generalErrorCollector) {
    instance = generalErrorCollector;
  }

  protected void _addErrorObserver(GeneralErrorObserver observer) {
    observers.add(observer);
  }

  @Async
  public static boolean containsErrorObserver(GeneralErrorObserver observer){
    return getInstance()._containsErrorObserver(observer);
  }

  protected boolean _containsErrorObserver(GeneralErrorObserver observer) {
    return observers.contains(observer);
  }

  @Async
  public static boolean removeErrorObserver(GeneralErrorObserver observer){
    return getInstance()._removeErrorObserver(observer);
  }

  protected boolean _removeErrorObserver(GeneralErrorObserver observer) {
    return observers.remove(observer);
  }

  @Async
  public static void reportConnectionError(){
    getInstance()._reportConnectionError();
  }

  protected void _reportConnectionError() {
    // Connection errors können nicht synchronisiert werden, die Verbindung ist nicht benutzbar!
    String msg = _buildConnectionErrorMsg();
    observers.forEach(obs -> obs.notifyConnectionError(msg));
  }

  protected String _buildConnectionErrorMsg() {
    return "Connection error!";
  }

  @Async
  public static void reportServerError(Throwable t){
    if (CommandManager.getParticipantId() == 0) {
      CommandManager.sendCommandToSubscribers(new ServerError(t));
    }
    notifyServerError(t);
  }

  public static void notifyServerError(Throwable t) {
    getInstance()._reportServerError(t);
  }

  protected void _reportServerError(Throwable t) {
    String msg = _buildServerErrorMsg(t);
    observers.forEach(obs -> obs.notifyServerError(msg));
  }

  protected String _buildServerErrorMsg(Throwable t) {
    return "Server error: " + t.getMessage();
  }

  @Async
  public static void reportSyncError(){
    if (CommandManager.getParticipantId() == 0) {
      CommandManager.sendCommandToSubscribers(new SyncError());
    }
    notifySyncError();
  }

  public static void notifySyncError() {
    getInstance()._reportSyncError();
  }

  protected void _reportSyncError() {
    String msg = _buildSyncErrorMsg();
    observers.forEach(obs -> obs.notifySyncError(msg));
  }

  protected String _buildSyncErrorMsg() {
    return "Sync error!";
  }
}
