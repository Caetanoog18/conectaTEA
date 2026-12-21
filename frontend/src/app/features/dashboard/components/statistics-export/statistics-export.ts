import {
  ChangeDetectionStrategy,
  Component,
  inject,
  signal
} from '@angular/core';

import {
  HttpClient,
  HttpErrorResponse
} from '@angular/common/http';

import {
  finalize,
  from,
  map,
  switchMap
} from 'rxjs';

@Component({
  selector: 'app-statistics-export',
  standalone: true,
  templateUrl: './statistics-export.html',
  styleUrl: './statistics-export.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class StatisticsExport {

  private readonly http = inject(HttpClient);

  readonly loading = signal(false);

  readonly error = signal('');

  readonly success = signal('');

  exportStatistics(): void {

    if (this.loading()) {
      return;
    }

    this.loading.set(true);
    this.error.set('');
    this.success.set('');

    this.http.get(
      '/api/statistics/age-groups.csv',
      {
        responseType: 'blob'
      }
    ).pipe(

      switchMap(file =>
        from(file.text()).pipe(
          map(content => ({
            file,
            content
          }))
        )
      ),

      finalize(() => this.loading.set(false))

    ).subscribe({

      next: ({file, content}) => {

        if (
          !file.size ||
          !file.type.toLowerCase().includes('text/csv')
        ) {
          this.error.set(
            'O arquivo recebido é inválido.'
          );

          return;
        }

        const lines = content
          .replace(/^\uFEFF/, '')
          .split(/\r?\n/)
          .map(line => line.trim())
          .filter(line => line.length > 0);

        if (
          lines.length === 0 ||
          lines[0] !== 'Faixa etária;Quantidade'
        ) {
          this.error.set(
            'O formato das estatísticas recebidas é inválido.'
          );

          return;
        }

        if (lines.length === 1) {
          this.error.set(
            'Nenhuma faixa etária atingiu o mínimo de ' +
            '10 estudantes para exportação. ' +
            'Essa regra protege a privacidade dos estudantes.'
          );

          return;
        }

        const url = URL.createObjectURL(file);

        const link = document.createElement('a');

        link.href = url;

        link.download = 'conectatea-estatisticas.csv';

        document.body.appendChild(link);

        link.click();

        link.remove();

        setTimeout(
          () => URL.revokeObjectURL(url),
          1000
        );

        this.success.set(
          'Exportação concluída com sucesso.'
        );
      },

      error: (response: HttpErrorResponse) => {

        if (response.status === 403) {
          this.error.set(
            'Você não possui permissão para realizar esta exportação.'
          );

          return;
        }

        if (response.status === 404) {
          this.error.set(
            'A exportação estatística está indisponível.'
          );

          return;
        }

        this.error.set(
          'Não foi possível gerar as estatísticas.'
        );
      }
    });
  }
}
