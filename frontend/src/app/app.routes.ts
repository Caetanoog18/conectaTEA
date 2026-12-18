import {inject} from '@angular/core';
import {CanActivateChildFn, Router, Routes} from '@angular/router';
import {AuthService} from './core/auth/auth';
import {authGuard} from './core/auth/auth.guard';
import {roleGuard} from './core/auth/role.guard';
import {ADMIN_ROLES, MANAGEMENT_ROLES, PROFESSIONAL_ROLES} from './core/auth/roles';


const schoolGuard: CanActivateChildFn = (route, state) => {
  if (route.routeConfig?.path === 'schools' || inject(AuthService).getInstitutionId()) {
    return true;
  }

  return inject(Router).createUrlTree(['/schools'], {queryParams: {returnUrl: state.url}});
};

const managementAccess = {
  roles: MANAGEMENT_ROLES
};

const administratorAccess = {
  roles: ADMIN_ROLES
};

const professionalAccess = {
  roles: PROFESSIONAL_ROLES
};

export const routes: Routes = [
  {
    path: 'login',
    loadComponent: () =>
      import('./features/auth/pages/login/login')
        .then(component => component.Login)
  },
  {
    path: 'register',
    loadComponent: () =>
      import('./features/auth/pages/register/register')
        .then(component => component.Register)
  },
  {
    path: '',
    canActivate: [authGuard],
    canActivateChild: [authGuard, schoolGuard, roleGuard],
    loadComponent: () =>
      import('./layout/app-shell/app-shell')
        .then(component => component.AppShell),
    children: [
      {
        path: 'schools',
        loadComponent: () =>
          import('./features/institution/pages/schools/schools')
            .then(component => component.Schools)
      },
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./features/dashboard/pages/dashboard/dashboard')
            .then(component => component.Dashboard)
      },
      {
        path: 'access-denied',
        loadComponent: () =>
          import('./features/access/pages/access-denied/access-denied')
            .then(component => component.AccessDenied)
      },
      {
        path: 'students/new',
        data: managementAccess,
        loadComponent: () =>
          import('./features/students/pages/student-form/student-form')
            .then(component => component.StudentForm)
      },
      {
        path: 'students/:studentId/edit',
        data: managementAccess,
        loadComponent: () =>
          import('./features/students/pages/student-form/student-form')
            .then(component => component.StudentForm)
      },
      {
        path: 'students/:studentId/guardians/new',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/students/pages/student-guardian-form/student-guardian-form'
            ).then(component => component.StudentGuardianForm)
      },
      {
        path: 'students/:studentId/guardians/:guardianId/edit',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/students/pages/student-guardian-form/student-guardian-form'
            ).then(component => component.StudentGuardianForm)
      },
      {
        path: 'students/:studentId/care-team/new',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/careteam/pages/professional-link-form/professional-link-form'
            ).then(component => component.ProfessionalLinkForm)
      },
      {
        path: 'students/:studentId/guardian-links/:linkId/consents/new',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/consents/pages/consent-form/consent-form'
            ).then(component => component.ConsentForm)
      },
      {
        path: 'students/:studentId/guardian-links/:linkId/consents',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/consents/pages/consent-history/consent-history'
            ).then(component => component.ConsentHistory)
      },
      {
        path: 'students/:studentId',
        data: managementAccess,
        loadComponent: () =>
          import(
            './features/students/pages/student-detail/student-detail'
            ).then(component => component.StudentDetail)
      },
      {
        path: 'students',
        data: managementAccess,
        loadComponent: () =>
          import('./features/students/pages/student-list/student-list')
            .then(component => component.StudentList)
      },
      {
        path: 'guardians/new',
        data: managementAccess,
        loadComponent: () =>
          import('./features/guardians/pages/guardian-form/guardian-form')
            .then(component => component.GuardianForm)
      },
      {
        path: 'guardians/:guardianId/edit',
        data: managementAccess,
        loadComponent: () =>
          import('./features/guardians/pages/guardian-form/guardian-form')
            .then(component => component.GuardianForm)
      },
      {
        path: 'guardians',
        data: managementAccess,
        loadComponent: () =>
          import('./features/guardians/pages/guardian-list/guardian-list')
            .then(component => component.GuardianList)
      },
      {
        path: 'users/new',
        data: administratorAccess,
        loadComponent: () =>
          import('./features/users/pages/user-form/user-form')
            .then(component => component.UserForm)
      },
      {
        path: 'users',
        data: administratorAccess,
        loadComponent: () =>
          import('./features/users/pages/user-list/user-list')
            .then(component => component.UserList)
      },
      {
        path: 'institution',
        loadComponent: () =>
          import('./features/institution/pages/institution-page/institution-page')
            .then(component => component.InstitutionPage)
      },
      {
        path: 'my-students/:studentId/documents',
        data: professionalAccess,
        loadComponent: () =>
          import(
            './features/follow-up/pages/student-documents/student-documents'
            ).then(component => component.StudentDocuments)
      },
      {
        path: 'my-students/:studentId/records',
        data: professionalAccess,
        loadComponent: () =>
          import(
            './features/follow-up/pages/student-records/student-records'
            ).then(component => component.StudentRecords)
      },
      {
        path: 'my-students/:studentId',
        data: professionalAccess,
        loadComponent: () =>
          import(
            './features/follow-up/pages/follow-up-detail/follow-up-detail'
            ).then(component => component.FollowUpDetail)
      },
      {
        path: 'my-students/:studentId/timeline',
        data: {
          ...professionalAccess,
          historyMode: 'timeline'
        },
        loadComponent: () =>
          import('./features/history/pages/history-page/history-page')
            .then(component => component.HistoryPage)
      },
      {
        path: 'audit-events',
        data: {
          ...administratorAccess,
          historyMode: 'audit'
        },
        loadComponent: () =>
          import('./features/history/pages/history-page/history-page')
            .then(component => component.HistoryPage)
      },
      {
        path: 'my-students',
        data: professionalAccess,
        loadComponent: () =>
          import(
            './features/follow-up/pages/follow-up-list/follow-up-list'
            ).then(component => component.FollowUpList)
      },
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'dashboard'
      }
    ]
  },
  {
    path: '**',
    redirectTo: 'dashboard'
  }
];
