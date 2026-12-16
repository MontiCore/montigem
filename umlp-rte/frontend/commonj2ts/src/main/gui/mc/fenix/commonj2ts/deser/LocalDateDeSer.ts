/* (c) https://github.com/MontiCore/monticore */
import {Temporal} from "../types/Temporal";
import {IsoStringDeSer} from "./IsoStringDeSer";

/** java.time.LocalDate as Temporal.PlainDate */
export class LocalDateDeSer extends IsoStringDeSer<Temporal.PlainDate> {

  protected toIso(obj: Temporal.PlainDate): string {
    return obj.toString();
  }

  protected fromIso(iso: string): Temporal.PlainDate {
    return Temporal.PlainDate.from(iso);
  }
}
