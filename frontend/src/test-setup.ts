import {vi} from 'vitest';

if (typeof globalThis.IntersectionObserver === 'undefined') {

  class IntersectionObserverMock implements IntersectionObserver {
    readonly root: Element | Document | null;

    readonly rootMargin: string;

    readonly thresholds: readonly number[];

    readonly scrollMargin = '0px';

    readonly delay = 0;

    readonly trackVisibility = false;

    constructor(
      _callback: IntersectionObserverCallback,
      options: IntersectionObserverInit = {}
    ) {

      this.root = options.root ?? null;

      this.rootMargin = options.rootMargin ?? '0px';

      const threshold = options.threshold ?? 0;

      this.thresholds = Array.isArray(threshold)
        ? threshold
        : [threshold];
    }

    observe = vi.fn((_target: Element): void => {
    });

    unobserve = vi.fn((_target: Element): void => {
    });

    disconnect = vi.fn((): void => {
    });

    takeRecords(): IntersectionObserverEntry[] {
      return [];
    }
  }

  vi.stubGlobal(
    'IntersectionObserver',
    IntersectionObserverMock
  );
}
