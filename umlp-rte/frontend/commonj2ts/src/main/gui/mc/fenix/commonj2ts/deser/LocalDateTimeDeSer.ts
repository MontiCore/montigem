/* (c) https://github.com/MontiCore/monticore */
import {Temporal} from "../types/Temporal";
import {IsoStringDeSer} from "./IsoStringDeSer";

/** java.time.LocalDateTime as Temporal.PlainDateTime */
export class LocalDateTimeDeSer extends IsoStringDeSer<Temporal.PlainDateTime> {

  protected toIso(obj: Temporal.PlainDateTime): string {
    return obj.toString();
  }

  protected fromIso(iso: string): Temporal.PlainDateTime {
    return Temporal.PlainDateTime.from(iso);
  }
}
