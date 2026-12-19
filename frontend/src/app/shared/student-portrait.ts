import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  output,
  signal
} from '@angular/core';

import {HttpClient} from '@angular/common/http';

import {
  takeUntilDestroyed,
  toObservable
} from '@angular/core/rxjs-interop';

import {
  catchError,
  EMPTY,
  finalize,
  Subject,
  startWith,
  switchMap
} from 'rxjs';

interface Portrait {
  image: string | null;
  age: string;
  editable: boolean;
}

@Component({
  selector: 'app-student-portrait',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,

  template: `
    <div class="portrait">

      @if (data()?.image; as image) {
        <img
          [src]="'data:image/jpeg;base64,' + image"
          alt="Foto do estudante"
        >
      } @else {
        <span class="initial" aria-hidden="true">
          {{ name().slice(0, 1).toUpperCase() }}
        </span>
      }

      @if (
        (showAge() && data()) ||
        data()?.editable ||
        busy() ||
        error()
      ) {
        <div class="portrait-details">

          @if (data(); as current) {

            @if (showAge()) {
              <strong>{{ current.age }}</strong>
            }

            @if (current.editable) {
              <div class="buttons">

                <input
                  #file
                  hidden
                  type="file"
                  accept="image/jpeg,image/png"
                  (change)="select(file)"
                >

                <button
                  type="button"
                  [disabled]="busy()"
                  (click)="file.click()"
                >
                  {{
                    current.image
                      ? 'Alterar foto'
                      : 'Adicionar foto'
                  }}
                </button>

                @if (current.image) {
                  <button
                    type="button"
                    [disabled]="busy()"
                    (click)="remove()"
                  >
                    Remover foto
                  </button>
                }

              </div>
            }
          }

          @if (busy()) {
            <span role="status">
              Salvando…
            </span>
          }

          @if (error()) {
            <span role="alert">
              {{ error() }}
            </span>

            @if (!data()) {
              <button
                type="button"
                (click)="refresh.next()"
              >
                Tentar novamente
              </button>
            }
          }

        </div>
      }

    </div>
  `,

  styles: [`
    :host {
      display: block;
      min-width: 0;
    }

    .portrait {
      display: flex;
      align-items: center;
      gap: 12px;
      flex-wrap: wrap;
    }

    .portrait-details {
      min-width: 0;
    }

    .buttons {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      gap: 12px;
    }

    img,
    .initial {
      width: 72px;
      height: 72px;
      flex-shrink: 0;
      border-radius: 50%;
      object-fit: cover;
      background: var(--color-primary-light);
      color: var(--color-primary);
      display: grid;
      place-items: center;
      font-size: 26px;
      font-weight: 700;
    }

    strong {
      font-size: 14px;
      color: var(--color-text-secondary);
    }

    button {
      background: white;
      border: 1px solid var(--color-border);
      border-radius: 10px;
      padding: 8px 10px;
      font: inherit;
      font-size: 13px;
      color: var(--color-primary);
      cursor: pointer;
      margin-top: 6px;
    }

    button:hover:not(:disabled) {
      background: var(--color-primary-light);
    }

    button:disabled {
      cursor: not-allowed;
      opacity: 0.6;
    }

    [role="status"] {
      display: block;
      margin-top: 6px;
      font-size: 13px;
      color: var(--color-text-secondary);
    }

    [role="alert"] {
      display: block;
      margin-top: 6px;
      font-size: 13px;
      color: var(--color-danger);
    }
  `]
})
export class StudentPortrait {

  readonly studentId = input.required<string>();

  readonly name = input.required<string>();

  readonly showAge = input<boolean>(true);

  readonly ageChange = output<string>();

  readonly data = signal<Portrait | null>(null);

  readonly error = signal('');

  readonly busy = signal(false);

  readonly refresh = new Subject<void>();

  private readonly http = inject(HttpClient);

  private readonly destroy = inject(DestroyRef);

  constructor() {
    toObservable(this.studentId)
      .pipe(
        switchMap(id =>
          this.refresh.pipe(
            startWith(undefined),

            switchMap(() => {
              this.data.set(null);
              this.error.set('');

              return this.http
                .get<Portrait>(this.url(id))
                .pipe(
                  catchError(() => {
                    this.error.set(
                      'Não foi possível carregar a foto e a idade.'
                    );

                    this.ageChange.emit('Não informada');

                    return EMPTY;
                  })
                );
            })
          )
        ),

        takeUntilDestroyed(this.destroy)
      )
      .subscribe(result => {
        this.data.set(result);

        this.ageChange.emit(
          result.age || 'Não informada'
        );
      });
  }

  select(input: HTMLInputElement): void {
    const file = input.files?.[0];

    input.value = '';

    if (!file) {
      return;
    }

    if (
      !['image/jpeg', 'image/png'].includes(file.type) ||
      file.size > 2 * 1024 * 1024
    ) {
      this.error.set(
        'Selecione uma foto JPG ou PNG de até 2 MiB.'
      );

      return;
    }

    const body = new FormData();

    body.append('file', file);

    this.save(body);
  }

  remove(): void {
    if (
      window.confirm(
        'Remover a foto deste estudante?'
      )
    ) {
      this.save(null);
    }
  }

  private url(id: string): string {
    return `/api/me/students/${id}/portrait`;
  }

  private save(body: FormData | null): void {
    if (
      this.busy() ||
      !this.data()?.editable
    ) {
      return;
    }

    const id = this.studentId();

    this.busy.set(true);
    this.error.set('');

    const request = body
      ? this.http.put<void>(
        this.url(id),
        body
      )
      : this.http.delete<void>(
        this.url(id)
      );

    request
      .pipe(
        takeUntilDestroyed(this.destroy),

        finalize(() => {
          this.busy.set(false);
        })
      )
      .subscribe({
        next: () => {
          if (this.studentId() === id) {
            this.refresh.next();
          }
        },

        error: () => {
          if (this.studentId() === id) {
            this.error.set(
              'Falha ao salvar. Confira a imagem e suas permissões.'
            );
          }
        }
      });
  }
}
