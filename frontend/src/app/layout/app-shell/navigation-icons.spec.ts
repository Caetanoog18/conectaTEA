import { describe, expect, it } from 'vitest';
import { getNavigationIcon } from './navigation-icons';

describe('NavigationIcons', () => {
  it.each([
    ['/schools', 'ct-icon-school'],
    ['/dashboard', 'ct-icon-dashboard'],
    ['/students', 'ct-icon-students'],
    ['/my-students', 'ct-icon-students'],
    ['/guardians', 'ct-icon-guardians'],
    ['/users', 'ct-icon-users'],
    ['/audit-events', 'ct-icon-audit'],
    ['/institution', 'ct-icon-institution']
  ])('should resolve the icon for %s', (path, expectedIcon) => {
    expect(getNavigationIcon(path)).toBe(expectedIcon);
  });

  it('should return a fallback icon for an unknown route', () => {
    expect(getNavigationIcon('/unknown')).toBe('ct-icon-dashboard');
  });
});
