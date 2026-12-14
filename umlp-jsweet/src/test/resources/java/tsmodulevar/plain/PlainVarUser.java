/* (c) https://github.com/MontiCore/monticore */
package tsmodulevar.plain;

import java.util.List;

/**
 * var declarations whose inferred type is printed from the type tree javac synthesizes for it.
 */
public class PlainVarUser {

  public long sum(List<Plain> plains) {
    long sum = 0;
    for (var p : plains) {
      sum += p.id;
    }
    return sum;
  }

  public long local() {
    var local = new Plain();
    return local.id;
  }
}
