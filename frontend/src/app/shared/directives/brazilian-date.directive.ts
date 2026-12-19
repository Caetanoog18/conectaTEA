import {
  AfterViewInit,
  Directive,
  ElementRef,
  forwardRef,
  inject,
  Input,
  OnDestroy
} from '@angular/core';

import {
  ControlValueAccessor,
  NG_VALIDATORS,
  ValidationErrors,
  NG_VALUE_ACCESSOR
} from '@angular/forms';

import flatpickr from 'flatpickr';
import {Portuguese} from 'flatpickr/dist/l10n/pt';
import type {Instance} from 'flatpickr/dist/types/instance';

@Directive({
  selector: 'input[appBrazilianDate]',
  standalone: true,
  providers: [
    {
      provide: NG_VALIDATORS,
      useExisting: forwardRef(() => BrazilianDateDirective),
      multi: true
    },
    {
      provide: NG_VALUE_ACCESSOR,
      useExisting: forwardRef(() => BrazilianDateDirective),
      multi: true
    }
  ]
})
export class BrazilianDateDirective
  implements AfterViewInit, OnDestroy, ControlValueAccessor {

  private readonly element =
    inject(ElementRef<HTMLInputElement>);

  @Input() dateTime = false;
  @Input() dateStorage: 'iso' | 'brazilian' = 'iso';
  @Input() maximumDate?: string;
  @Input() minimumDate?: string;

  private calendar?: Instance;
  private value = '';
  private disabled = false;
  private draft?: string;

  private closeTimer?: ReturnType<typeof setTimeout>;

  private readonly listeners = new AbortController();

  private onChange: (value: string) => void = () => {};
  private onTouched: () => void = () => {};

  ngAfterViewInit(): void {
    const input: HTMLInputElement = this.element.nativeElement;

    input.type = 'text';

    input.placeholder = this.dateTime
      ? 'dd/mm/aaaa hh:mm'
      : 'dd/mm/aaaa';

    input.autocomplete = 'off';

    const options = { signal: this.listeners.signal };
    input.addEventListener('input', () => this.syncTypedValue(), options);
    input.addEventListener('blur', event => {
      if (this.draft !== undefined) {
        event.stopImmediatePropagation();
        this.onTouched();
      }
    }, options);
    input.addEventListener('keydown', event => {
      if (event.key === 'Enter' && this.draft !== undefined) {
        event.preventDefault();
        event.stopImmediatePropagation();
        this.calendar?.close();
      }
    }, options);

    this.calendar = flatpickr(input, {
      locale: Portuguese,
      enableTime: this.dateTime,
      position: 'auto',
      animate: false,
      time_24hr: true,
      minuteIncrement: 1,
      allowInput: true,
      disableMobile: true,
      closeOnSelect: !this.dateTime,
      dateFormat: this.displayFormat(),
      maxDate: this.parseBoundary(this.maximumDate),
      minDate: this.parseBoundary(this.minimumDate),
      monthSelectorType: 'dropdown',

      onReady: (_, __, instance) => {
        this.addTodayButton(instance);
        if (this.dateTime) {
          this.configureTimeSelection(instance);
        }
      },

      onOpen: () => {
        this.cancelScheduledClose();
      },

      onChange: (dates, _, instance) => {
        if (this.draft !== undefined && !instance.isOpen && !dates.length) {
          return;
        }
        this.draft = undefined;
        this.updateValue(dates[0]);

        if (
          !this.dateTime &&
          dates.length > 0 &&
          instance.isOpen
        ) {
          instance.close();
        }
      },

      onClose: (_, __, instance) => {
        this.cancelScheduledClose();
        if (this.draft !== undefined) {
          instance.clear(false);
          input.value = this.draft;
        }
        this.onTouched();
      }
    });

    this.synchronizeCalendar();
    this.setDisabledState(this.disabled);
  }

  writeValue(value: string | null): void {
    this.draft = undefined;
    this.value = value ?? '';
    this.synchronizeCalendar();
  }

  registerOnChange(
    callback: (value: string) => void
  ): void {
    this.onChange = callback;
  }

  registerOnTouched(
    callback: () => void
  ): void {
    this.onTouched = callback;
  }

  setDisabledState(disabled: boolean): void {
    this.disabled = disabled;
    this.element.nativeElement.disabled = disabled;

    if (disabled) {
      this.cancelScheduledClose();
      this.calendar?.close();
    }
  }

  ngOnDestroy(): void {
    this.cancelScheduledClose();
    this.listeners.abort();
    this.calendar?.destroy();
    this.calendar = undefined;
  }

  validate(): ValidationErrors | null {
    return this.draft === undefined ? null : { brazilianDate: true };
  }

  private syncTypedValue(): void {
    const calendar = this.calendar;
    const input: HTMLInputElement = this.element.nativeElement;
    if (!calendar || this.disabled) {
      return;
    }

    const text = input.value;
    const current = calendar.selectedDates[0];
    if (this.draft === undefined && current &&
      calendar.formatDate(current, this.displayFormat()) === text &&
      calendar.formatDate(current, this.storageFormat()) === this.value) {
      return;
    }

    this.cancelScheduledClose();
    const start = input.selectionStart;
    const end = input.selectionEnd;
    const direction = input.selectionDirection ?? 'none';
    const preview = this.parseDraft(text);
    const complete = text.length === (this.dateTime ? 16 : 10);

    if (preview && calendar.isEnabled(preview, false)) {
      calendar.setDate(preview, false);
    } else {
      calendar.clear(false, false);
    }

    const selected = calendar.selectedDates[0];
    const valid = complete && selected &&
      calendar.formatDate(selected, this.displayFormat()) === text;
    this.draft = text && !valid ? text : undefined;
    input.value = text;
    input.setSelectionRange(start, end, direction);
    this.updateValue(valid ? selected : undefined);

    if (valid && calendar.isOpen && start === text.length) {
      this.closeTimer = setTimeout(() => calendar.close(), 650);
    }
  }

  private parseDraft(text: string): Date | undefined {
    const match = /^(\d{2})\/(\d{2})\/(\d{4})(?: (\d{0,2})(?::(\d{0,2}))?)?$/.exec(text);
    if (!match || (!this.dateTime && text.length !== 10)) {
      return undefined;
    }

    const day = Number(match[1]);
    const month = Number(match[2]) - 1;
    const year = Number(match[3]);
    const hour = Number(match[4] || 0);
    const minute = Number(match[5] || 0);
    const date = new Date(year, month, day, hour, minute);

    if (
      date.getFullYear() !== year || date.getMonth() !== month ||
      date.getDate() !== day || date.getHours() !== hour ||
      date.getMinutes() !== minute
    ) {
      return undefined;
    }

    return date;
  }

  private displayFormat(): string {
    return this.dateTime
      ? 'd/m/Y H:i'
      : 'd/m/Y';
  }

  private storageFormat(): string {
    if (this.dateStorage === 'brazilian') {
      return this.displayFormat();
    }

    return this.dateTime
      ? 'Y-m-d\\TH:i'
      : 'Y-m-d';
  }

  private synchronizeCalendar(): void {
    if (!this.calendar) {
      return;
    }

    if (!this.value) {
      this.calendar.clear(false);
      return;
    }

    this.calendar.setDate(
      this.value,
      false,
      this.storageFormat()
    );
  }

  private updateValue(date?: Date): void {
    this.value = date
      ? flatpickr.formatDate(
        date,
        this.storageFormat()
      )
      : '';

    this.onChange(this.value);
  }

  private parseBoundary(
    value?: string
  ): Date | undefined {
    if (!value) {
      return undefined;
    }

    return flatpickr.parseDate(
      value,
      'Y-m-d'
    );
  }

  private configureTimeSelection(
    instance: Instance
  ): void {
    const hourInput = instance.hourElement;
    const minuteInput = instance.minuteElement;

    if (!hourInput || !minuteInput) {
      return;
    }

    const options = { signal: this.listeners.signal };

    instance.daysContainer?.addEventListener('click', event => {
      const target = event.target;

      if (!(target instanceof Element)) {
        return;
      }

      const day = target.closest(
        '.flatpickr-day:not(.flatpickr-disabled):not(.notAllowed)'
      );

      if (day && instance.isOpen && instance.selectedDates.length) {
        instance.close();
      }
    }, options);

    const scheduleClose = (): void => {
      this.cancelScheduledClose();
      this.closeTimer = setTimeout(() => this.confirmTime(instance), 650);
    };

    const cancelClose = (): void => this.cancelScheduledClose();

    hourInput.addEventListener('input', cancelClose, options);
    hourInput.addEventListener('focus', cancelClose, options);


    minuteInput.addEventListener('input', () => {
      if (/^[0-5]\d$/.test(minuteInput.value)) {
        scheduleClose();
      } else {
        cancelClose();
      }
    }, options);

    minuteInput.addEventListener('increment', scheduleClose, options);
    minuteInput.addEventListener('keydown', event => {
      if (event.key === 'ArrowUp' || event.key === 'ArrowDown') {
        scheduleClose();
      }
    }, options);

    const handleKeyDown = (
      event: KeyboardEvent
    ): void => {
      if (event.key === 'Escape') {
        this.cancelScheduledClose();
        instance.close();
        return;
      }

      if (event.key === 'Enter') {
        event.preventDefault();
        event.stopPropagation();

        this.confirmTime(instance);
      }
    };

    hourInput.addEventListener(
      'keydown',
      handleKeyDown,
      options
    );

    minuteInput.addEventListener(
      'keydown',
      handleKeyDown,
      options
    );
  }

  private confirmTime(
    instance: Instance
  ): void {
    this.cancelScheduledClose();

    if (
      this.disabled ||
      !instance.isOpen ||
      !instance.selectedDates.length
    ) {
      return;
    }

    const hourInput = instance.hourElement;
    const minuteInput = instance.minuteElement;

    if (!hourInput || !minuteInput) {
      return;
    }

    if (
      !/^(?:[01]?\d|2[0-3])$/.test(hourInput.value) ||
      !/^[0-5]?\d$/.test(minuteInput.value)
    ) {
      return;
    }

    const hour = Number(hourInput.value);
    const minute = Number(minuteInput.value);

    const selected = new Date(
      instance.selectedDates[0].getTime()
    );

    selected.setHours(hour, minute, 0, 0);

    if (
      selected.getHours() !== hour ||
      selected.getMinutes() !== minute ||
      !instance.isEnabled(selected)
    ) {
      return;
    }

    instance.setDate(selected, true);
    instance.close();
  }

  private cancelScheduledClose(): void {
    if (this.closeTimer !== undefined) {
      clearTimeout(this.closeTimer);
      this.closeTimer = undefined;
    }
  }

  private addTodayButton(
    instance: Instance
  ): void {
    const button = document.createElement('button');

    button.type = 'button';
    button.className = 'ct-calendar-today';
    button.textContent = 'Hoje';

    button.setAttribute(
      'aria-label',
      'Selecionar a data de hoje'
    );

    button.addEventListener(
      'click',
      () => {
        const today = new Date();

        if (
          this.disabled ||
          !instance.isEnabled(today)
        ) {
          return;
        }

        today.setSeconds(0, 0);

        instance.setDate(today, true);

        if (instance.isOpen) {
          instance.close();
        }
      },
      {
        signal: this.listeners.signal
      }
    );

    instance.calendarContainer.appendChild(button);
  }
}
