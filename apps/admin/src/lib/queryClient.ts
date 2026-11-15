import { QueryClient } from '@tanstack/react-query';

const MAX_QUERY_RETRIES = 1;
const FIRST_SERVER_ERROR_STATUS = 500;

function httpStatusOf(error: unknown): number | undefined {
  if (typeof error === 'object' && error !== null && 'status' in error) {
    return typeof error.status === 'number' ? error.status : undefined;
  }
  return undefined;
}

/** Retry once on network or 5xx errors; never retry 4xx (STANDARDS §3.8). */
export function shouldRetryQuery(failureCount: number, error: unknown): boolean {
  if (failureCount >= MAX_QUERY_RETRIES) return false;
  const status = httpStatusOf(error);
  return status === undefined || status >= FIRST_SERVER_ERROR_STATUS;
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      // Reservations and stock are multi-user: always refetch on mount (STANDARDS §3.8).
      queries: { staleTime: 0, retry: shouldRetryQuery },
      mutations: { retry: false },
    },
  });
}
