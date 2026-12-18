import {
  HttpErrorResponse,
  HttpInterceptorFn
} from '@angular/common/http';
import {inject} from '@angular/core';
import {catchError, switchMap, throwError} from 'rxjs';
import {AuthService} from '../auth/auth';

export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) {
    return next(request);
  }

  const auth = inject(AuthService);

  const context = auth.context();
  const school = auth.getInstitutionId();

  const secured = request.clone({
    setHeaders: {
      'X-Session-Context': context
    }
  });

  const lifecycle = [
    '/api/session/login',
    '/api/session/current',
    '/api/session/refresh',
    '/api/session/logout',
    '/api/invitations/accept'
  ];

  if (lifecycle.includes(request.url)) {
    return next(secured);
  }

  return next(secured).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.headers?.has('X-Session-Changed')) {
        auth.expire();
      }

      if (
        error.status !== 401
        || !auth.isAuthenticated()
        || context !== auth.context()
      ) {
        return throwError(() => error);
      }

      return auth.refresh().pipe(
        catchError(failure => {
          if (context === auth.context()) {
            auth.expire();
          }

          return throwError(() => failure);
        }),
        switchMap(profile => {
          if (
            profile.contextId !== context
            || profile.institutionId !== school
          ) {
            auth.expire();

            return throwError(() => error);
          }

          return next(secured);
        })
      );
    })
  );
};
