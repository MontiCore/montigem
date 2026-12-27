/* (c) https://github.com/MontiCore/monticore */
package associations2;

import associations2.test_infrastructure.Associations2MockTestSetup;
import de.monticore.symboltable.serialization.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class Associations2Test extends Associations2MockTestSetup {

  public Associations2Test() {
    super(1);
  }

  @Test
  public void testLeftToRightDeleteRight() {
    Associations2Mock.init();

    DleftToRight rs = Associations2Manager.dleftToRightBuilder().build().get();
    CleftToRight ls = Associations2Manager.cleftToRightBuilder().dleftToRightAdd(rs).build().get();
    assertTrue(ls.getDleftToRightList().contains(rs));

    Associations2Manager.deleteDleftToRight(rs.getGemId());
    assertFalse(Associations2Manager.isLoadedDleftToRight(rs.gemId));
    // TODO
    // assertTrue(ls.getDleftToRight().isEmpty());
  }

  @Test
  public void testLeftToRightDeleteLeft() {
    Associations2Mock.init();

    GleftToRight ls = Associations2Manager.gleftToRightBuilder().build().get();
    HleftToRight rs = Associations2Manager.hleftToRightBuilder().build().get();
    ls.addHleftToRight(rs);
    assertTrue(ls.getHleftToRightList().contains(rs));

    Associations2Manager.deleteHleftToRight(rs.getGemId());
    // TODO
    // assertTrue(ls.getHleftToRight().isEmpty());
  }

  @Test
  public void testDeleteSync() {
    Associations2Mock.init();
    getClients(0).activate();

    GleftToRight ls = Associations2Manager.gleftToRightBuilder().build().get();

    getBackend().activate();

    Associations2Manager.deleteGleftToRight(ls.getGemId());
    // TODO
    // assertTrue(ls.getHleftToRight().isEmpty());
  }

  @Test
  public void testIdListKeepsOrderAndIsMutable() {
    Associations2Mock.init();
    DleftToRight d1 = Associations2Manager.dleftToRightBuilder().build().get();
    DleftToRight d2 = Associations2Manager.dleftToRightBuilder().build().get();
    CleftToRight empty = Associations2Manager.cleftToRightBuilder().build().get();
    CleftToRight several = Associations2Manager.cleftToRightBuilder()
        .dleftToRightAdd(d2).dleftToRightAdd(d1).build().get();

    CleftToRightDeSer deSer = new CleftToRightDeSer();
    assertEquals(List.of(), idsOf(deSer, deSer.serialize(empty)));
    assertEquals(List.of(d2.getGemId(), d1.getGemId()), idsOf(deSer, deSer.serialize(several)));
    assertEquals(List.of(), idsOf(deSer, "{\"gemId\": 4711}"));

    // callers may change the returned list
    List<Long> ids = deSer.deserializeDleftToRight(JsonParser.parseJsonObject(deSer.serialize(several)));
    ids.add(4712L);
    assertEquals(List.of(d2.getGemId(), d1.getGemId(), 4712L), ids);
  }

  private List<Long> idsOf(CleftToRightDeSer deSer, String json) {
    return deSer.deserialize(JsonParser.parseJsonObject(json)).get()
        ._internal_getDleftToRightGemList().getIDs();
  }
}
