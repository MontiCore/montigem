/* (c) https://github.com/MontiCore/monticore */
package umlp.backendrte.command;

/**
 * Receives backend participant registration and deregistration events.
 * Register an implementation with {@link CommandManager#addParticipantLifecycleListener} during startup.
 */
public interface ParticipantLifecycleListener {

  /** Runs after a participant has been assigned an ID and registered. */
  default void participantRegistered(long participantId) {}

  /** Runs after a registered participant is removed. */
  default void participantDeregistered(long participantId) {}
}
