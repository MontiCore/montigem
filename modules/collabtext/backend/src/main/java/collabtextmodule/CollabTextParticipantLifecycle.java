/* (c) https://github.com/MontiCore/monticore */
package collabtextmodule;

import jsweet.lang.Erased;
import umlp.backendrte.command.ParticipantLifecycleListener;

import java.util.List;

@Erased
public class CollabTextParticipantLifecycle implements ParticipantLifecycleListener {

  @Override
  public void participantDeregistered(long participantId) {
    for (CollabText text : CollabTextModuleManager.getCollabTextList()) {
      for (CollabTextCursor cursor : ownedBy(text.getCursorsList(), participantId)) {
        text.removeCursors(cursor);
      }
    }
    for (CollabTextCursor cursor : ownedBy(CollabTextModuleManager.getCollabTextCursorList(), participantId)) {
      CollabTextModuleManager.deleteCollabTextCursor(cursor.getGemId());
    }
  }

  private List<CollabTextCursor> ownedBy(List<CollabTextCursor> cursors, long participantId) {
    return cursors.stream().filter(cursor -> cursor.getParticipant() == participantId).toList();
  }
}
