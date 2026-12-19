import {FormControl, FormGroup} from '@angular/forms';
import {describe, expect, it} from 'vitest';

import {
  combinePeriodValue,
  parsePeriodBoundary,
  reportPeriodValidator
} from './record-date.validators';

describe('PeriodBoundary', () => {
  it('should accept a start date without time', () => {
    expect(
      parsePeriodBoundary('18/12/2026', 'start')
    ).toEqual(
      new Date(2026, 11, 18, 0, 0)
    );
  });

  it('should include the entire end date', () => {
    expect(
      parsePeriodBoundary('18/12/2026', 'end')
    ).toEqual(
      new Date(2026, 11, 19, 0, 0)
    );
  });

  it('should preserve an explicit start time', () => {
    expect(
      parsePeriodBoundary('18/12/2026 14:30', 'start')
    ).toEqual(
      new Date(2026, 11, 18, 14, 30)
    );
  });

  it('should preserve an explicit end time', () => {
    expect(
      parsePeriodBoundary('18/12/2026 16:45', 'end')
    ).toEqual(
      new Date(2026, 11, 18, 16, 45)
    );
  });

  it('should preserve explicit midnight', () => {
    expect(
      parsePeriodBoundary('18/12/2026 00:00', 'end')
    ).toEqual(
      new Date(2026, 11, 18, 0, 0)
    );
  });

  it('should handle the last day of the year', () => {
    expect(
      parsePeriodBoundary('31/12/2026', 'end')
    ).toEqual(
      new Date(2027, 0, 1, 0, 0)
    );
  });

  it('should accept leap years', () => {
    expect(
      parsePeriodBoundary('29/02/2028', 'start')
    ).toEqual(
      new Date(2028, 1, 29, 0, 0)
    );
  });

  it('should reject invalid dates', () => {
    expect(
      parsePeriodBoundary('31/02/2026', 'start')
    ).toBeNull();
  });

  it('should reject invalid times', () => {
    expect(
      parsePeriodBoundary('18/12/2026 25:70', 'start')
    ).toBeNull();
  });

  it('should accept empty optional boundaries', () => {
    expect(
      parsePeriodBoundary('', 'start')
    ).toBeNull();

    expect(
      parsePeriodBoundary('', 'end')
    ).toBeNull();
  });

  it('should combine date and time', () => {
    expect(
      combinePeriodValue('18/12/2026', '15:30')
    ).toBe('18/12/2026 15:30');
  });

  it('should keep a date without time', () => {
    expect(
      combinePeriodValue('18/12/2026', '')
    ).toBe('18/12/2026');
  });

  it('should allow a single-day report', () => {
    const form = new FormGroup({
      from: new FormControl('18/12/2026'),
      to: new FormControl('18/12/2026')
    });

    expect(reportPeriodValidator(form)).toBeNull();
  });

  it('should reject an inverted period', () => {
    const form = new FormGroup({
      from: new FormControl('19/12/2026'),
      to: new FormControl('18/12/2026')
    });

    expect(reportPeriodValidator(form)).toEqual({
      invalidPeriod: true
    });
  });

  it('should reject reports longer than 366 days', () => {
    const form = new FormGroup({
      from: new FormControl('01/01/2025'),
      to: new FormControl('31/12/2026')
    });

    expect(reportPeriodValidator(form)).toEqual({
      periodTooLong: true
    });
  });

  it('should validate separate time controls', () => {
    const form = new FormGroup({
      from: new FormControl('18/12/2026'),
      fromTime: new FormControl('15:00'),
      to: new FormControl('18/12/2026'),
      toTime: new FormControl('14:00')
    });

    expect(reportPeriodValidator(form)).toEqual({
      invalidPeriod: true
    });
  });
});
