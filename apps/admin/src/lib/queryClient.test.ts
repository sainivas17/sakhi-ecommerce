import { describe, expect, it } from 'vitest';

import { createQueryClient, shouldRetryQuery } from './queryClient';

describe('shouldRetryQuery', () => {
  it('retries a network error once', () => {
    const networkError = new TypeError('Failed to fetch');

    expect(shouldRetryQuery(0, networkError)).toBe(true);
    expect(shouldRetryQuery(1, networkError)).toBe(false);
  });

  it('retries a server error once', () => {
    expect(shouldRetryQuery(0, { status: 503 })).toBe(true);
    expect(shouldRetryQuery(1, { status: 503 })).toBe(false);
  });

  it.each([400, 401, 403, 404, 409, 422])('never retries a %i client error', (status) => {
    expect(shouldRetryQuery(0, { status })).toBe(false);
  });

  it('treats a non-numeric status as a network error', () => {
    expect(shouldRetryQuery(0, { status: 'bad' })).toBe(true);
  });
});

describe('createQueryClient', () => {
  it('refetches on mount by default and never retries mutations', () => {
    const defaults = createQueryClient().getDefaultOptions();

    expect(defaults.queries?.staleTime).toBe(0);
    expect(defaults.queries?.retry).toBe(shouldRetryQuery);
    expect(defaults.mutations?.retry).toBe(false);
  });
});
