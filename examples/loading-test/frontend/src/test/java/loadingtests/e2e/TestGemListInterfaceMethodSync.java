package loadingtests.e2e;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import loadingtests.LeftSide;
import loadingtests.LoadingTestsManager;
import loadingtests.RightSide;
import loadingtests.commands.Animal_removeFood;
import loadingtests.commands.associations.LeftSide_connectedLeftList_connectedRightList_rightSide_remove;
import loadingtests.test_infrastructure.AbstractLoadingTestsE2ETest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import umlp.backendrte.command.CommandManager;
import umlp.backendrte.command.Participant;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static loadingtests.e2e.E2EUtil.isLoadedAnimalFunction;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static umlp.test_rte.playwright.ComponentKind.GemButton;

public class TestGemListInterfaceMethodSync extends AbstractLoadingTestsE2ETest {

  LeftSide leftSide;
  RightSide rightSide;
  RightSide rightSideAlternative;

  @BeforeEach
  void init(Page page) {
    // Bidirectional assoc
    this.leftSide = LoadingTestsManager.leftSideBuilder().label("L 1").build().get();
    this.rightSide = LoadingTestsManager.rightSideBuilder().label("R 1").build().get();
    this.rightSideAlternative = LoadingTestsManager.rightSideBuilder().label("R 2").build().get();

    page.onConsoleMessage(cm -> System.out.println("[BROWSER] " + cm.text()));
  }

  @Test
  public void testAdd(Page page) throws Exception{
    navAndWait(page, "/test_gemlist_listinterface_sync/TestGemListListInterface/"
        + leftSide.getGemId()+ "/"+rightSide.getGemId()); //go to page we want to test
    waitRdy(page);

    Locator l = page.locator(GemButton.selector() + ":text-is(\"Test List Interface Add\")");
    l.click();

    page.waitForCondition(() -> leftSide.getConnectedRightListList().size() == 1);
    assertEquals(rightSide.getGemId(), leftSide.getConnectedRightListList().get(0).getGemId());
  }

  @Test
  void testPushedRemovesDoNotLoadUncachedObjects(Page page) {
    leftSide.addConnectedRightList(rightSide);
    leftSide.addConnectedRightList(rightSideAlternative);
    var food = LoadingTestsManager.foodBuilder().name("food").build().get();
    var animal = LoadingTestsManager.animalBuilder().name("uncached").legs(4).food(Set.of(food)).build().get();
    AtomicLong participantId = new AtomicLong();
    page.onWebSocket(socket -> socket.onFrameReceived(frame -> {
      if (frame.text() != null && frame.text().matches("[0-9]+")) {
        participantId.set(Long.parseLong(frame.text()));
      }
    }));
    navAndWait(page, "/test_update_withhwc/HwcUpdate");
    page.waitForCondition(() -> participantId.get() > 0);

    int ownerId = (int) leftSide.getGemId();
    int removedId = (int) rightSide.getGemId();
    int animalId = (int) animal.getGemId();
    assertEquals(2, page.evaluate("""
        async id => (await window.LoadingTestsManager.getLeftSideSure(id)).sizeConnectedRightLists()
        """, ownerId));
    String isLoadedRightSide = "id => window.LoadingTestsManager.isLoadedRightSide(id)";
    assertEquals(Boolean.FALSE, page.evaluate(isLoadedRightSide, removedId));
    assertEquals(Boolean.FALSE, page.evaluate(isLoadedAnimalFunction, animalId));

    Participant participant = CommandManager.getInstance().getParticipant(participantId.get());
    participant.sendCommand(new Animal_removeFood(animalId, food.getGemId(), -1));
    participant.sendCommand(new LeftSide_connectedLeftList_connectedRightList_rightSide_remove(ownerId, removedId, -1, 1));

    page.waitForCondition(() -> Boolean.TRUE.equals(page.evaluate("""
        async id => (await (await window.LoadingTestsManager.getLeftSideSure(id)).sizeConnectedRightLists()) === 1
        """, ownerId)));
    assertEquals((int) rightSideAlternative.getGemId(), page.evaluate("""
        async id => (await window.LoadingTestsManager.getLeftSideSure(id))._internal_getConnectedRightListGemList().getID(0)
        """, ownerId));
    assertEquals(Boolean.FALSE, page.evaluate(isLoadedRightSide, removedId));
    assertEquals(Boolean.FALSE, page.evaluate(isLoadedAnimalFunction, animalId));
  }

  @Test
  public void testRemove(Page page) throws Exception{
    leftSide.addConnectedRightList(rightSide);
    navAndWait(page, "/test_gemlist_listinterface_sync/TestGemListListInterface/"
        + leftSide.getGemId()+ "/"+rightSide.getGemId()); //go to page we want to test


    page.locator(GemButton.selector() + ":text-is(\"Test List Interface Remove\")").click();

    page.waitForCondition(() -> leftSide.getConnectedRightListList().isEmpty());
  }

  @Disabled
  @Test
  public void testSet(Page page) throws Exception{
    leftSide.addConnectedRightList(rightSide);
    assertEquals(rightSide.getGemId(), leftSide.getConnectedRightListList().get(0).getGemId());
    navAndWait(page, "/test_gemlist_listinterface_sync/TestGemListListInterface/"
        + leftSide.getGemId()+ "/"+rightSideAlternative.getGemId()); //go to page we want to test
    waitRdy(page);

    page.locator(GemButton.selector() + ":text-is(\"Test List Interface Set\")").click();

    waitRdy(page);
    assertEquals(1, leftSide.getConnectedRightListList().size());
    assertEquals(rightSideAlternative.getGemId(), leftSide.getConnectedRightListList().get(0).getGemId());
  }
}
