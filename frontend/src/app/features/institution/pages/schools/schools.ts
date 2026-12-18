import {ChangeDetectionStrategy, Component, DestroyRef, inject, OnInit, signal} from '@angular/core';
import {HttpClient, HttpErrorResponse} from '@angular/common/http';
import {NonNullableFormBuilder, ReactiveFormsModule, Validators} from '@angular/forms';
import {takeUntilDestroyed} from '@angular/core/rxjs-interop';
import {ActivatedRoute, Router} from '@angular/router';
import {Observable} from 'rxjs';
import {AuthService} from '../../../../core/auth/auth';
import {InstitutionService} from '../../data-access/institution.service';

interface School {
  id: string;
  name: string;
  city: string;
  state: string;
}

interface Directory {
  platformAdmin: boolean;
  schools: School[];
}

@Component({
  selector: 'app-schools',
  imports: [ReactiveFormsModule],
  templateUrl: './schools.html',
  styleUrls: ['../../../../shared/styles/management.scss', './schools.scss'],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class Schools implements OnInit {
  private readonly auth = inject(AuthService);
  private readonly http = inject(HttpClient);
  private readonly institutions = inject(InstitutionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly builder = inject(NonNullableFormBuilder);

  readonly directory = signal<Directory | null>(null);
  readonly busy = signal(false);
  readonly error = signal('');
  readonly message = signal('');
  readonly activeId = this.auth.getInstitutionId();
  readonly email = this.builder.control('', [Validators.required, Validators.email, Validators.maxLength(254)]);
  readonly form = this.builder.group({
    name: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(160)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    city: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    state: ['', [Validators.required, Validators.pattern(/^[A-Za-z]{2}$/)]],
    taxId: ['', Validators.pattern(/^\d{14}$/)]
  });

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.run(this.http.get<Directory>('/api/me/institutions'), directory => {
      this.directory.set(directory);
      if (!this.activeId && directory.schools.length === 1 && this.returnUrl()) {
        this.select(directory.schools[0].id);
      }
    });
  }

  select(id: string): void {
    const school = this.directory()?.schools.find(item => item.id === id);
    if (!school) {
      return;
    }

    this.run(this.auth.selectInstitution(id, school.name), () => {
      void this.router.navigateByUrl(this.returnUrl() ?? '/dashboard', {replaceUrl: true});
    });
  }

  create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const values = this.form.getRawValue();
    this.run(this.institutions.create({
      name: values.name.trim(),
      city: values.city.trim(),
      email: values.email.trim(),
      state: values.state.toUpperCase(),
      taxId: values.taxId || null,
      phone: null,
      street: null,
      addressNumber: null,
      complement: null,
      district: null,
      postalCode: null
    }), school => {
      this.form.reset();
      this.directory.update(current => current && {...current, schools: [...current.schools, school]});
      this.select(school.id);
    });
  }

  link(id: string): void {
    if (this.email.invalid) {
      this.email.markAsTouched();
      return;
    }

    this.run(this.http.post<void>('/api/me/institutions/' + id + '/members', {
      email: this.email.value.trim()
    }), () => {
      this.email.reset();
      this.message.set('Vínculo confirmado. Consulte a conta em Usuários.');
    });
  }

  private returnUrl(): string | null {
    const url = this.route.snapshot.queryParamMap.get('returnUrl');
    return url && /^\/(?![\/\\])/.test(url) && !url.startsWith('/schools') && !url.startsWith('/login')
      ? url : null;
  }

  private run<T>(request: Observable<T>, success: (value: T) => void): void {
    if (this.busy()) {
      return;
    }

    this.busy.set(true);
    this.error.set('');
    this.message.set('');
    request.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: value => {
        this.busy.set(false);
        success(value);
      },
      error: (error: HttpErrorResponse) => {
        this.busy.set(false);
        if (error.status === 401 || !this.auth.isAuthenticated()) {
          this.auth.logout();
          void this.router.navigateByUrl('/login');
          return;
        }

        const messages: Record<number, string> = {
          400: 'Confira os dados informados.',
          403: 'Acesso negado. Atualize a lista de escolas.',
          404: 'Conta ativa ou escola não encontrada.',
          409: 'Confira se o CNPJ já existe ou se o vínculo precisa ser reativado em Usuários.'
        };
        this.error.set(messages[error.status] ?? 'Não foi possível concluir a operação. Tente novamente.');
      }
    });
  }
}
