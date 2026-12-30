import { describe, expect, it } from 'vitest';

import { ApiError, UNKNOWN_ERROR_CODE } from './ApiError';

describe('ApiError', () => {
  it('carries the status, code, message and field errors of an error body', () => {
    const errors = [{ field: 'name', message: 'is required' }];
    const error = new ApiError(400, {
      status: 400,
      detail: 'The request is not valid.',
      code: 'VALIDATION_FAILED',
      errors,
    });

    expect(error).toBeInstanceOf(Error);
    expect(error).toMatchObject({
      name: 'ApiError',
      status: 400,
      code: 'VALIDATION_FAILED',
      message: 'The request is not valid.',
      errors,
    });
  });

  it('has no field errors when the body has none', () => {
    expect(new ApiError(404, { detail: 'Not found', code: 'NOT_FOUND' }).errors).toEqual([]);
  });

  it('keeps a code this client does not know, with everything else', () => {
    const error = new ApiError(409, {
      detail: 'Too late.',
      code: 'ADDED_LATER',
      errors: [{ field: 'date', message: 'has passed' }],
    });

    expect(error).toMatchObject({ status: 409, code: 'ADDED_LATER', message: 'Too late.' });
    expect(error.errors).toHaveLength(1);
  });

  it.each([undefined, null, '', '<html>Bad gateway</html>', 42, [], {}, { code: 7, detail: 7 }])(
    'accepts %j, which is not an error body',
    (body) => {
      expect(new ApiError(502, body)).toMatchObject({
        status: 502,
        code: UNKNOWN_ERROR_CODE,
        message: 'The API answered with status 502',
        errors: [],
      });
    },
  );

  it('carries the current count of a stock conflict', () => {
    const body = { detail: 'The stock has changed.', code: 'CONFLICT' };

    expect(new ApiError(409, { ...body, stockOnHand: 0 }).stockOnHand).toBe(0);
    expect(new ApiError(409, body).stockOnHand).toBeUndefined();
    expect(new ApiError(409, { ...body, stockOnHand: '8' }).stockOnHand).toBeUndefined();
  });

  it('drops field errors that are not in the expected shape', () => {
    const valid = { field: 'name', message: 'is required' };
    const { errors } = new ApiError(400, { errors: [valid, null, 'name', { field: 'name' }] });

    expect(errors).toEqual([valid]);
    expect(new ApiError(400, { errors: 'name' }).errors).toEqual([]);
  });
});
