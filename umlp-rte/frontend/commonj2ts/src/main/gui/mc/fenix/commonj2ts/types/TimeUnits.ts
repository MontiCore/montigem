/* (c) https://github.com/MontiCore/monticore */

/** time unit lengths and arithmetic shared by the java.time helpers */
export class TimeUnits {

  static readonly SECONDS_PER_MINUTE = 60;
  static readonly SECONDS_PER_HOUR = 3600;
  static readonly SECONDS_PER_DAY = 86400;
  static readonly MILLIS_PER_SECOND = 1000;
  static readonly NANOS_PER_MICRO = 1000;
  static readonly NANOS_PER_MILLI = 1000000;
  static readonly NANOS_PER_SECOND = 1000000000;

  /** rounded down like Math.floorDiv */
  static secondsOf(nanos: bigint): bigint {
    const nanosPerSecond = BigInt(TimeUnits.NANOS_PER_SECOND);
    const seconds = nanos / nanosPerSecond;
    return nanos % nanosPerSecond < 0n ? seconds - 1n : seconds;
  }

  /** 0 to 999,999,999, also for negative nanos */
  static nanoOf(nanos: bigint): bigint {
    const nanosPerSecond = BigInt(TimeUnits.NANOS_PER_SECOND);
    const nano = nanos % nanosPerSecond;
    return nano < 0n ? nano + nanosPerSecond : nano;
  }

  static pad(n: number, digits = 2): string {
    return String(n).padStart(digits, "0");
  }
}
