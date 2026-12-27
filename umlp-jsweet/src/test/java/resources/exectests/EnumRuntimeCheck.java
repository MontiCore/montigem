package resources.exectests;

import util.JSweetTest;

public class EnumRuntimeCheck {

  private static int evaluations = 0;

  private static EnumRuntimeCheckColor counted(EnumRuntimeCheckColor color) {
    evaluations = evaluations + 1;
    return color;
  }

  @JSweetTest
  public static String toStringEvaluatesTargetOnce() {
    evaluations = 0;
    // RED is 0 in TypeScript
    String names = counted(EnumRuntimeCheckColor.RED).toString() + counted(EnumRuntimeCheckColor.GREEN).toString();
    return names + evaluations;
  }
}
