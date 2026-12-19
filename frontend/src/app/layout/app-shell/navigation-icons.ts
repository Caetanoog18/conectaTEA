const NAVIGATION_ICONS = new Map<string, string>([
  ['/schools', 'ct-icon-school'],
  ['/dashboard', 'ct-icon-dashboard'],
  ['/students', 'ct-icon-students'],
  ['/my-students', 'ct-icon-students'],
  ['/guardians', 'ct-icon-guardians'],
  ['/users', 'ct-icon-users'],
  ['/audit-events', 'ct-icon-audit'],
  ['/institution', 'ct-icon-institution']
]);

export function getNavigationIcon(path: string): string {
  return NAVIGATION_ICONS.get(path) ?? 'ct-icon-dashboard';
}
