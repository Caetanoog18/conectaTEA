import '@angular/compiler';
import { ElementRef, Injector, runInInjectionContext } from '@angular/core';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Instance } from 'flatpickr/dist/types/instance';
import { BrazilianDateDirective } from './brazilian-date.directive';

describe('BrazilianDateDirective automatic closing', () => {
  let input: HTMLInputElement;
  let directive: BrazilianDateDirective;
  let calendar: Instance;
  let value: string;

  beforeEach(() => {
    vi.useFakeTimers();
    input = document.createElement('input');
    document.body.appendChild(input);
    const injector = Injector.create({
      providers: [{ provide: ElementRef, useValue: new ElementRef(input) }]
    });
    directive = runInInjectionContext(injector, () => new BrazilianDateDirective());
    directive.dateTime = true;
    directive.dateStorage = 'brazilian';
    directive.minimumDate = '2026-12-05';
    directive.registerOnChange(result => value = result);
    directive.writeValue('09/12/2026 13:02');
    directive.ngAfterViewInit();
    calendar = (input as HTMLInputElement & { _flatpickr: Instance })._flatpickr;
    calendar.open();
  });

  afterEach(() => {
    directive.ngOnDestroy();
    input.remove();
    vi.useRealTimers();
  });

  it('closes on day selection and preserves time', () => {
    const days = calendar.calendarContainer.querySelectorAll<HTMLElement>(
      '.flatpickr-day:not(.prevMonthDay):not(.nextMonthDay)'
    );
    days[9].click();
    expect(value).toBe('10/12/2026 13:02');
    expect(calendar.isOpen).toBe(false);
  });

  it('keeps disabled days and month navigation open', () => {
    calendar.calendarContainer.querySelector<HTMLElement>('.flatpickr-disabled')!.click();
    expect(calendar.isOpen).toBe(true);
    calendar.nextMonthNav.click();
    expect(calendar.isOpen).toBe(true);
  });

  it('waits for the second minute digit', () => {
    const minutes = calendar.minuteElement!;
    minutes.value = '3';
    minutes.dispatchEvent(new Event('input', { bubbles: true }));
    vi.advanceTimersByTime(800);
    expect(calendar.isOpen).toBe(true);
    minutes.value = '35';
    minutes.dispatchEvent(new Event('input', { bubbles: true }));
    vi.advanceTimersByTime(800);
    expect(value).toBe('09/12/2026 13:35');
    expect(calendar.isOpen).toBe(false);
  });

  it('waits until the last minute arrow click', () => {
    const arrow = calendar.minuteElement!.parentElement!.querySelector<HTMLElement>('.arrowUp')!;
    arrow.click();
    vi.advanceTimersByTime(400);
    arrow.click();
    vi.advanceTimersByTime(400);
    expect(calendar.isOpen).toBe(true);
    vi.advanceTimersByTime(400);
    expect(value).toBe('09/12/2026 13:04');
    expect(calendar.isOpen).toBe(false);
  });

  it('closes after the minute keyboard arrow', () => {
    const minutes = calendar.minuteElement!;
    minutes.focus();
    minutes.dispatchEvent(new KeyboardEvent('keydown', {
      bubbles: true, key: 'ArrowUp', keyCode: 38, which: 38
    }));
    vi.advanceTimersByTime(800);
    expect(value).toBe('09/12/2026 13:03');
    expect(calendar.isOpen).toBe(false);
  });

  it('confirms with Enter', () => {
    const minutes = calendar.minuteElement!;
    minutes.value = '18';
    minutes.dispatchEvent(new KeyboardEvent('keydown', { bubbles: true, key: 'Enter' }));
    expect(value).toBe('09/12/2026 13:18');
    expect(calendar.isOpen).toBe(false);
  });

  function typeText(text: string, cursor = text.length): void {
    input.value = text;
    input.setSelectionRange(cursor, cursor);
    input.dispatchEvent(new InputEvent('input', { bubbles: true }));
  }

  it('previews the date and time during typing', () => {
    typeText('12/03/2027');
    expect(calendar.currentYear).toBe(2027);
    expect(calendar.currentMonth).toBe(2);
    expect(calendar.selectedDates[0].getDate()).toBe(12);
    expect(input.value).toBe('12/03/2027');
    expect(value).toBe('');
    typeText('12/03/2027 14:');
    expect(calendar.hourElement!.value).toBe('14');
    typeText('12/03/2027 14:35');
    expect(calendar.minuteElement!.value).toBe('35');
    expect(value).toBe('12/03/2027 14:35');
    vi.advanceTimersByTime(700);
    expect(calendar.isOpen).toBe(false);
  });

  it('keeps the cursor during edits', () => {
    typeText('11/12/2026 13:02', 2);
    vi.advanceTimersByTime(800);
    expect(input.selectionStart).toBe(2);
    expect(calendar.isOpen).toBe(true);
    expect(calendar.selectedDates[0].getDate()).toBe(11);
  });

  it('rejects impossible dates, out-of-range dates and invalid times', () => {
    for (const text of ['31/02/2027 12:00', '01/12/2026 14:20', '12/03/2027 24:00']) {
      typeText(text);
      expect(calendar.selectedDates).toHaveLength(0);
      expect(directive.validate()).toEqual({ brazilianDate: true });
      expect(value).toBe('');
    }
    typeText('');
    expect(directive.validate()).toBeNull();
  });

  it('supports date-only ISO fields and pasted leap days', () => {
    directive.ngOnDestroy();
    const injector = Injector.create({
      providers: [{ provide: ElementRef, useValue: new ElementRef(input) }]
    });
    directive = runInInjectionContext(injector, () => new BrazilianDateDirective());
    directive.registerOnChange(result => value = result);
    directive.ngAfterViewInit();
    calendar = (input as HTMLInputElement & { _flatpickr: Instance })._flatpickr;
    calendar.open();
    typeText('29/02/2028');
    expect(value).toBe('2028-02-29');
    expect(calendar.currentMonth).toBe(1);
    expect(calendar.selectedDates[0].getDate()).toBe(29);
    expect(input.value).toBe('29/02/2028');
  });

  it('preserves an invalid draft after clicking outside', () => {
    input.focus();
    typeText('31/02/2027 13:20');
    document.body.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
    input.blur();
    vi.advanceTimersByTime(900);
    expect(input.value).toBe('31/02/2027 13:20');
    expect(value).toBe('');
    expect(directive.validate()).toEqual({ brazilianDate: true });
  });
});
