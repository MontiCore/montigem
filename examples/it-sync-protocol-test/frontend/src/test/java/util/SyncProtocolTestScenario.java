package util;

import java.util.function.LongSupplier;

public final class SyncProtocolTestScenario {
  public long lhsId = -1;
  public long rhs0Id = -1;
  public long rhs1Id = -1;
  public long rhs2Id = -1;
  public long targetRhsId = -1;
  public long oldRhsId = -1;
  public LongSupplier pendingLhsBuild;

  public void buildPendingLhs() {
    if (pendingLhsBuild != null) {
      lhsId = pendingLhsBuild.getAsLong();
      pendingLhsBuild = null;
    }
  }
}
