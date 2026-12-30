import type { Schemas } from './schemas';

export type KnownErrorCode = Schemas['ProblemDetail']['code'];

/**
 * Any text, because the backend may send codes added after this client was built. The known ones
 * still autocomplete.
 */
export type ErrorCode = KnownErrorCode | (string & {});

export type FieldViolation = Schemas['FieldViolation'];

/** The code when the response was not one of our error bodies, such as a proxy's HTML page. */
export const UNKNOWN_ERROR_CODE = 'UNKNOWN_ERROR';

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null;

const isFieldViolation = (value: unknown): value is FieldViolation =>
  isRecord(value) && typeof value['field'] === 'string' && typeof value['message'] === 'string';

/** An error response of the API (SPEC §7.1). A failed connection is not one: `fetch` throws that. */
export class ApiError extends Error {
  override readonly name = 'ApiError';
  readonly status: number;
  readonly code: ErrorCode;
  /** What is wrong with which field. Empty when the error is not about fields. */
  readonly errors: readonly FieldViolation[];
  /** The current count, when an adjustment was refused because the stock had changed (SPEC §7.3). */
  readonly stockOnHand: number | undefined;

  /** @param body the response body, which can be anything: nothing in it is trusted */
  constructor(status: number, body: unknown) {
    const { code, detail, errors, stockOnHand } = isRecord(body) ? body : {};
    super(typeof detail === 'string' ? detail : `The API answered with status ${String(status)}`);
    this.status = status;
    this.code = typeof code === 'string' ? code : UNKNOWN_ERROR_CODE;
    this.errors = Array.isArray(errors) ? errors.filter(isFieldViolation) : [];
    this.stockOnHand = typeof stockOnHand === 'number' ? stockOnHand : undefined;
  }
}
