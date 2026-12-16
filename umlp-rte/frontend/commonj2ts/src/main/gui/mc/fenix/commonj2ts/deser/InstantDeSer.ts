/* (c) https://github.com/MontiCore/monticore */
import {Temporal} from "../types/Temporal";
import {IsoStringDeSer} from "./IsoStringDeSer";

/** java.time.Instant as Temporal.Instant */
export class InstantDeSer extends IsoStringDeSer<Temporal.Instant> {

  protected toIso(obj: Temporal.Instant): string {
    return obj.toString();
  }

  protected fromIso(iso: string): Temporal.Instant {
    return Temporal.Instant.from(iso);
  }
}
