import type {
  AbstractControl,
  ValidationErrors,
  ValidatorFn
} from '@angular/forms';

export type PeriodBoundary = 'start' | 'end';

const MAX_REPORT_DURATION = 366 * 24 * 60 * 60 * 1000;

export function parseLocalDateTime(
  value: unknown
): Date | null {
  if (typeof value !== 'string') {
    return null;
  }

  const match = /^(\d{2})\/(\d{2})\/(\d{4}) (\d{2}):(\d{2})$/
    .exec(value.trim());

  if (!match) {
    return null;
  }

  const day = Number(match[1]);
  const month = Number(match[2]);
  const year = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);

  if (
    year < 1000 ||
    month < 1 ||
    month > 12 ||
    day < 1 ||
    day > 31 ||
    hour < 0 ||
    hour > 23 ||
    minute < 0 ||
    minute > 59
  ) {
    return null;
  }

  const date = new Date(
    year,
    month - 1,
    day,
    hour,
    minute,
    0,
    0
  );

  if (
    date.getFullYear() !== year ||
    date.getMonth() !== month - 1 ||
    date.getDate() !== day ||
    date.getHours() !== hour ||
    date.getMinutes() !== minute
  ) {
    return null;
  }

  return date;
}

export function parsePeriodBoundary(
  value: unknown,
  boundary: PeriodBoundary
): Date | null {
  if (typeof value !== 'string') {
    return null;
  }

  const text = value.trim();

  if (!text) {
    return null;
  }

  if (/^\d{2}\/\d{2}\/\d{4}$/.test(text)) {
    const date = parseLocalDateTime(`${text} 00:00`);

    if (!date) {
      return null;
    }

    if (boundary === 'end') {
      date.setDate(date.getDate() + 1);
    }

    return date;
  }

  return parseLocalDateTime(text);
}

export function combinePeriodValue(
  dateValue: string,
  timeValue: string
): string {
  const date = dateValue.trim();
  const time = timeValue.trim();

  if (!time) {
    return date;
  }

  return `${date} ${time}`.trim();
}

export const pastDateTimeValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  if (!control.value) {
    return null;
  }

  const date = parseLocalDateTime(control.value);

  if (!date) {
    return {invalidDate: true};
  }

  return date.getTime() > Date.now()
    ? {futureDate: true}
    : null;
};

export const reportPeriodValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const fromValue = control.get('from')?.value ?? '';
  const toValue = control.get('to')?.value ?? '';

  const fromTime = control.get('fromTime')?.value ?? '';
  const toTime = control.get('toTime')?.value ?? '';

  if (!fromValue || !toValue) {
    return null;
  }

  const from = parsePeriodBoundary(
    combinePeriodValue(fromValue, fromTime),
    'start'
  );

  const to = parsePeriodBoundary(
    combinePeriodValue(toValue, toTime),
    'end'
  );

  if (!from || !to) {
    return {invalidPeriod: true};
  }

  const duration = to.getTime() - from.getTime();

  if (duration <= 0) {
    return {invalidPeriod: true};
  }

  return duration > MAX_REPORT_DURATION
    ? {periodTooLong: true}
    : null;
};
