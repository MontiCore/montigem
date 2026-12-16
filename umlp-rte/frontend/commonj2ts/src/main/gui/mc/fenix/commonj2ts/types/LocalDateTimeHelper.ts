/* (c) https://github.com/MontiCore/monticore */
import {Temporal} from "./Temporal";
import {DurationHelper} from "./DurationHelper";
import {ZonedDateTimeHelper} from "./ZonedDateTimeHelper";
import {JavaUtilUtils} from "../javautil/JavaUtilUtils";
import {TimeUnits} from "./TimeUnits";

/** ISO_LOCAL_DATE and ISO_LOCAL_TIME of java.time; Temporal's from accepts more */
const ISO_DATE = "(?:\\d{4}|[+-]\\d{4,10})-\\d{2}-\\d{2}";
const ISO_TIME = "\\d{2}:\\d{2}(?::\\d{2}(?:\\.\\d{1,9})?)?";

type DateOrDateTime = Temporal.PlainDate | Temporal.PlainDateTime;
type TimeOrDateTime = Temporal.PlainTime | Temporal.PlainDateTime;
// also a ZonedDateTime, for the getters
type WithDate = DateOrDateTime | Temporal.ZonedDateTime;
type WithTime = TimeOrDateTime | Temporal.ZonedDateTime;

/** java.time methods without a direct Temporal counterpart, and toString like java.time (see JavaTimeAdapter) */
export class LocalDateTimeHelper {

  static readonly DAYS_OF_WEEK = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];

  static readonly MONTHS = ["JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE", "JULY", "AUGUST", "SEPTEMBER",
    "OCTOBER", "NOVEMBER", "DECEMBER"];

  private static readonly EPOCH = new Temporal.PlainDate(1970, 1, 1);

  static ofDateTime(year: number, month: number, day: number, hour: number, minute: number, second = 0,
                    nanoOfSecond = 0): Temporal.PlainDateTime {
    return new Temporal.PlainDateTime(year, month, day, hour, minute, second,
      ...LocalDateTimeHelper.split(nanoOfSecond));
  }

  static ofTime(hour: number, minute: number, second = 0, nanoOfSecond = 0): Temporal.PlainTime {
    return new Temporal.PlainTime(hour, minute, second, ...LocalDateTimeHelper.split(nanoOfSecond));
  }

  static ofEpochSecond(epochSecond: number, nanoOfSecond = 0, offset = "Z"): Temporal.PlainDateTime {
    const nanos = BigInt(epochSecond) * BigInt(TimeUnits.NANOS_PER_SECOND) + BigInt(nanoOfSecond);
    return Temporal.Instant.fromEpochNanoseconds(nanos).toZonedDateTimeISO(ZonedDateTimeHelper.tz(offset))
      .toPlainDateTime();
  }

  static instantOfEpochSecond(epochSecond: number, nanoAdjustment = 0): Temporal.Instant {
    return Temporal.Instant.fromEpochNanoseconds(BigInt(epochSecond) * BigInt(TimeUnits.NANOS_PER_SECOND)
      + BigInt(nanoAdjustment));
  }

  static getEpochSecond(instant: Temporal.Instant): number {
    return Math.floor(instant.epochMilliseconds / TimeUnits.MILLIS_PER_SECOND);
  }

  static toEpochSecond(dateTime: Temporal.PlainDateTime | Temporal.ZonedDateTime, offset = "Z"): number {
    const zoned = dateTime instanceof Temporal.ZonedDateTime ? dateTime
      : dateTime.toZonedDateTime(ZonedDateTimeHelper.tz(offset));
    return Math.floor(zoned.epochMilliseconds / TimeUnits.MILLIS_PER_SECOND);
  }

  static getNano(time: WithTime | Temporal.Instant): number {
    if (time instanceof Temporal.Instant) {
      return Number(TimeUnits.nanoOf(time.epochNanoseconds));
    }
    return time.millisecond * TimeUnits.NANOS_PER_MILLI + time.microsecond * TimeUnits.NANOS_PER_MICRO
      + time.nanosecond;
  }

  static getDayOfWeek(date: WithDate): string {
    return LocalDateTimeHelper.DAYS_OF_WEEK[date.dayOfWeek % 7];
  }

  static getMonth(date: WithDate): string {
    return LocalDateTimeHelper.MONTHS[date.month - 1];
  }

  /** only the java.time formats; Temporal also takes e.g. a date-time or 20240101 */
  static parseDate(text: string): Temporal.PlainDate {
    return Temporal.PlainDate.from(LocalDateTimeHelper.checkFormat(text, ISO_DATE));
  }

  static parseDateTime(text: string): Temporal.PlainDateTime {
    return Temporal.PlainDateTime.from(LocalDateTimeHelper.checkFormat(text, ISO_DATE + "[Tt]" + ISO_TIME));
  }

  static parseTime(text: string): Temporal.PlainTime {
    return Temporal.PlainTime.from(LocalDateTimeHelper.checkFormat(text, ISO_TIME));
  }

  private static checkFormat(text: string, format: string): string {
    if (text == null || !new RegExp("^" + format + "$").test(text)) {
      throw new RangeError("Text '" + text + "' could not be parsed");
    }
    return text;
  }

  /** String(value) like Java: Temporal's toString differs and its values refuse the + operator */
  static toJavaString(value: any): string {
    return JavaUtilUtils.isTemporal(value) ? LocalDateTimeHelper.toString(value) : String(value);
  }

  static withNano<T extends WithTime>(time: T, nanoOfSecond: number): T {
    if (nanoOfSecond < 0 || nanoOfSecond >= TimeUnits.NANOS_PER_SECOND) {
      throw new RangeError("Invalid value for NanoOfSecond: " + nanoOfSecond);
    }
    const [millisecond, microsecond, nanosecond] = LocalDateTimeHelper.split(nanoOfSecond);
    return (time as any).with({millisecond, microsecond, nanosecond});
  }

  static toSecondOfDay(time: Temporal.PlainTime): number {
    return time.hour * TimeUnits.SECONDS_PER_HOUR + time.minute * TimeUnits.SECONDS_PER_MINUTE + time.second;
  }

  static ofSecondOfDay(secondOfDay: number): Temporal.PlainTime {
    if (secondOfDay < 0 || secondOfDay >= TimeUnits.SECONDS_PER_DAY) {
      throw new RangeError("Invalid value for SecondOfDay: " + secondOfDay);
    }
    return LocalDateTimeHelper.ofSecondAndNano(secondOfDay, 0);
  }

  static toNanoOfDay(time: Temporal.PlainTime): number {
    return LocalDateTimeHelper.toSecondOfDay(time) * TimeUnits.NANOS_PER_SECOND + LocalDateTimeHelper.getNano(time);
  }

  static ofNanoOfDay(nanoOfDay: number): Temporal.PlainTime {
    const nanos = BigInt(nanoOfDay);
    if (nanos < 0n || nanos >= BigInt(TimeUnits.SECONDS_PER_DAY) * BigInt(TimeUnits.NANOS_PER_SECOND)) {
      throw new RangeError("Invalid value for NanoOfDay: " + nanoOfDay);
    }
    return LocalDateTimeHelper.ofSecondAndNano(Number(TimeUnits.secondsOf(nanos)), Number(TimeUnits.nanoOf(nanos)));
  }

  private static ofSecondAndNano(secondOfDay: number, nanoOfSecond: number): Temporal.PlainTime {
    return LocalDateTimeHelper.ofTime(Math.floor(secondOfDay / TimeUnits.SECONDS_PER_HOUR),
      Math.floor(secondOfDay % TimeUnits.SECONDS_PER_HOUR / TimeUnits.SECONDS_PER_MINUTE),
      secondOfDay % TimeUnits.SECONDS_PER_MINUTE, nanoOfSecond);
  }

  static toEpochDay(date: Temporal.PlainDate): number {
    return LocalDateTimeHelper.EPOCH.until(date).days;
  }

  static ofEpochDay(epochDay: number): Temporal.PlainDate {
    return LocalDateTimeHelper.EPOCH.add({days: epochDay});
  }

  static withDayOfYear<T extends WithDate>(date: T, dayOfYear: number): T {
    if (dayOfYear < 1 || dayOfYear > date.daysInYear) {
      throw new RangeError("Invalid day of year " + dayOfYear + " for the year " + date.year);
    }
    return date.with({month: 1, day: 1}).add({days: dayOfYear - 1}) as T;
  }

  /** like java.time; null stays null, which string concatenation prints as "null" */
  static toString(value: Temporal.PlainDate | WithTime | Temporal.Instant | Temporal.Duration): string {
    if (value == null) {
      return null;
    }
    if (value instanceof Temporal.ZonedDateTime) {
      // e.g. 2026-11-17T09:00+01:00[Europe/Berlin], without the zone if it is an offset
      const offset = ZonedDateTimeHelper.getOffset(value);
      const zone = ZonedDateTimeHelper.getZone(value);
      return LocalDateTimeHelper.toString(value.toPlainDateTime()) + offset + (zone !== offset ? "[" + zone + "]" : "");
    }
    if (value instanceof Temporal.Duration) {
      return DurationHelper.toString(value);
    }
    if (value instanceof Temporal.PlainDate) {
      return value.toString();
    }
    if (value instanceof Temporal.Instant) {
      const dateTime = value.toZonedDateTimeISO("UTC").toPlainDateTime();
      return dateTime.toPlainDate().toString() + "T" + LocalDateTimeHelper.timeString(dateTime.toPlainTime(), true)
        + "Z";
    }
    const time = value instanceof Temporal.PlainDateTime ? value.toPlainTime() : value;
    const s = LocalDateTimeHelper.timeString(time, false);
    return value instanceof Temporal.PlainDateTime ? value.toPlainDate().toString() + "T" + s : s;
  }

  /** the wall time as UTC milliseconds, for libraries that show the UTC fields (e.g. Plotly) */
  static toEpochMilliseconds(value: DateOrDateTime): number {
    const dateTime = value instanceof Temporal.PlainDate ? value.toPlainDateTime() : value;
    return dateTime.toZonedDateTime("UTC").epochMilliseconds;
  }

  /** a Date whose local fields show the wall time, e.g. for date pickers */
  static toDate(value: DateOrDateTime): Date {
    const t = value instanceof Temporal.PlainDate ? value.toPlainDateTime() : value;
    return new Date(t.year, t.month - 1, t.day, t.hour, t.minute, t.second, t.millisecond);
  }

  static fromDate(date: Date): Temporal.PlainDateTime {
    return new Temporal.PlainDateTime(date.getFullYear(), date.getMonth() + 1, date.getDate(), date.getHours(),
      date.getMinutes(), date.getSeconds(), date.getMilliseconds());
  }

  /** HH:mm[:ss[.fraction]] like java.time */
  private static timeString(time: Temporal.PlainTime, withSeconds: boolean): string {
    let s = TimeUnits.pad(time.hour) + ":" + TimeUnits.pad(time.minute);
    const nano = LocalDateTimeHelper.getNano(time);
    if (withSeconds || time.second > 0 || nano > 0) {
      s += ":" + TimeUnits.pad(time.second);
      if (nano > 0) {
        s += "." + (nano % TimeUnits.NANOS_PER_MILLI === 0 ? TimeUnits.pad(nano / TimeUnits.NANOS_PER_MILLI, 3)
          : nano % TimeUnits.NANOS_PER_MICRO === 0 ? TimeUnits.pad(nano / TimeUnits.NANOS_PER_MICRO, 6)
            : TimeUnits.pad(nano, 9));
      }
    }
    return s;
  }

  /** nanoOfSecond as millisecond, microsecond, nanosecond */
  private static split(nanoOfSecond: number): [number, number, number] {
    return [Math.floor(nanoOfSecond / TimeUnits.NANOS_PER_MILLI),
      Math.floor(nanoOfSecond % TimeUnits.NANOS_PER_MILLI / TimeUnits.NANOS_PER_MICRO),
      nanoOfSecond % TimeUnits.NANOS_PER_MICRO];
  }
}
