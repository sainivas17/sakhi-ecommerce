import { delay, http, HttpResponse } from 'msw';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, expectTypeOf, it, vi } from 'vitest';

import { ApiError } from './ApiError';
import { createApiClient } from './createApiClient';
import type { Schemas } from './schemas';

const BASE_URL = 'http://api.test';
const TERM_ID = '0199c0de-0000-7000-8000-000000000001';

// Before the server starts and replaces the global `fetch`, as Next.js can do.
const api = createApiClient({ baseUrl: `${BASE_URL}/` });

const received: Request[] = [];
const server = setupServer();

function answer(respond: () => Response | Promise<Response>): void {
  server.use(
    http.all(`${BASE_URL}/*`, ({ request }) => {
      received.push(request.clone());
      return respond();
    }),
  );
}

function lastRequest(): Request {
  const request = received.at(-1);
  if (!request) throw new Error('Nothing was received');
  return request;
}

beforeAll(() => {
  server.listen({ onUnhandledFrame: 'error' });
});

afterEach(() => {
  server.resetHandlers();
  received.length = 0;
});

afterAll(() => {
  server.close();
});

describe('requests', () => {
  it('resolves to the response body', async () => {
    const store = { storeName: 'Sakhi', address: null, contactPhone: null, whatsappNumber: null };
    answer(() => HttpResponse.json(store));

    await expect(api.get('/api/v1/store')).resolves.toEqual(store);
    expect(lastRequest().method).toBe('GET');
    expect(lastRequest().url).toBe('http://api.test/api/v1/store');
  });

  it('repeats the name for each value of a filter', async () => {
    answer(() => HttpResponse.json({}));
    await api.get('/api/v1/products', {
      params: { query: { colour: ['red', 'blue'], fabric: ['raw-silk'], onSale: true } },
    });

    expect(new URL(lastRequest().url).search).toBe(
      '?colour=red&colour=blue&fabric=raw-silk&onSale=true',
    );
  });

  it('encodes values and leaves out undefined ones', async () => {
    answer(() => HttpResponse.json({}));
    await api.get('/api/v1/products', { params: { query: { q: 'red & gold=50%', colour: [] } } });
    expect(new URL(lastRequest().url).searchParams.get('q')).toBe('red & gold=50%');
    expect([...new URL(lastRequest().url).searchParams.keys()]).toEqual(['q']);

    await api.get('/api/v1/products/{slug}', { params: { path: { slug: 'a/b?c' } } });
    expect(lastRequest().url).toBe('http://api.test/api/v1/products/a%2Fb%3Fc');
  });

  it('sends a body as JSON with post and put', async () => {
    answer(() => HttpResponse.json({}));
    const lookup = { variantIds: [TERM_ID] };
    await api.post('/api/v1/products/lookup', { body: lookup });
    expect(lastRequest().method).toBe('POST');
    expect(lastRequest().headers.get('Content-Type')).toBe('application/json');
    await expect(lastRequest().json()).resolves.toEqual(lookup);

    const term = { name: 'Silk', isActive: true, colourHex: null };
    await api.put('/api/v1/admin/terms/{id}', { params: { path: { id: TERM_ID } }, body: term });
    expect(lastRequest().method).toBe('PUT');
    await expect(lastRequest().json()).resolves.toEqual(term);
  });

  it('resolves to nothing for an empty response', async () => {
    answer(() => new HttpResponse(null, { status: 204 }));

    await expect(
      api.delete('/api/v1/admin/terms/{id}', { params: { path: { id: TERM_ID } } }),
    ).resolves.toBeUndefined();
    expect(lastRequest().method).toBe('DELETE');
  });

  it('runs the middleware', async () => {
    answer(() => HttpResponse.json({}));
    const signedIn = createApiClient({
      baseUrl: BASE_URL,
      middleware: [
        {
          onRequest: ({ request }) => {
            request.headers.set('Authorization', 'Bearer token');
          },
        },
      ],
    });
    await signedIn.get('/api/v1/store');

    expect(lastRequest().headers.get('Authorization')).toBe('Bearer token');
  });
});

describe('options of one request', () => {
  /** The mock server cannot see these options, so look at the request just before it is sent. */
  const onRequest = vi.fn<(options: { request: Request }) => void>();
  const observed = createApiClient({ baseUrl: BASE_URL, middleware: [{ onRequest }] });

  it('passes on the Next.js caching options', async () => {
    answer(() => HttpResponse.json({}));
    const next = { revalidate: 300, tags: ['products'] };
    await observed.get('/api/v1/products', { next });

    expect(onRequest.mock.lastCall?.[0].request).toHaveProperty('next', next);
  });

  it('passes on credentials', async () => {
    answer(() => HttpResponse.json({}));
    await observed.post('/api/v1/admin/auth/refresh', { credentials: 'include' });
    expect(onRequest.mock.lastCall?.[0].request.credentials).toBe('include');

    await observed.get('/api/v1/store');
    expect(onRequest.mock.lastCall?.[0].request.credentials).toBe('same-origin');
  });

  it('passes on headers', async () => {
    answer(() => HttpResponse.json({}));
    await api.get('/api/v1/store', { headers: { 'Accept-Language': 'hi' } });

    expect(lastRequest().headers.get('Accept-Language')).toBe('hi');
  });

  it('stops when the signal is aborted', async () => {
    answer(async () => {
      await delay('infinite');
      return HttpResponse.json({});
    });
    const controller = new AbortController();
    const outcome = expect(
      api.get('/api/v1/store', { signal: controller.signal }),
    ).rejects.toMatchObject({ name: 'AbortError' });
    await vi.waitFor(() => {
      expect(received).toHaveLength(1);
    });
    controller.abort();

    await outcome;
  });
});

describe('failures', () => {
  const failure = async (response: Response): Promise<unknown> => {
    answer(() => response);
    return api.get('/api/v1/products').catch((error: unknown) => error);
  };

  it('throws an ApiError for an error of the API, also with a code it does not know', async () => {
    const error = await failure(
      HttpResponse.json(
        { detail: 'Not today.', code: 'ADDED_LATER' },
        { status: 409, headers: { 'Content-Type': 'application/problem+json' } },
      ),
    );

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 409, code: 'ADDED_LATER', message: 'Not today.' });
  });

  it.each([
    ['a web page', () => new HttpResponse('<html>Bad gateway</html>', { status: 502 })],
    ['no body', () => new HttpResponse(null, { status: 502 })],
    [
      'a length of 0',
      () => new HttpResponse('', { status: 502, headers: { 'Content-Length': '0' } }),
    ],
  ])('throws an ApiError for an error with %s', async (_name, response) => {
    const error = await failure(response());

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 502, code: 'UNKNOWN_ERROR' });
  });

  it('passes on a failed connection as it is, without a status', async () => {
    const error = await failure(HttpResponse.error());

    expect(error).toBeInstanceOf(TypeError);
    expect(error).not.toHaveProperty('status');
  });
});

/** Only checked by `pnpm typecheck`. */
describe('types', () => {
  it('accept only paths that have the method', () => {
    expectTypeOf<'/api/v1/products'>().toExtend<Parameters<typeof api.get>[0]>();
    expectTypeOf<'/api/v1/unknown'>().not.toExtend<Parameters<typeof api.get>[0]>();
    expectTypeOf<'/api/v1/products'>().not.toExtend<Parameters<typeof api.post>[0]>();
  });

  it('give the parameters and body of the endpoint', () => {
    type ListOptions = NonNullable<Parameters<typeof api.get<'/api/v1/products'>>[1]>;
    type Query = NonNullable<NonNullable<ListOptions['params']>['query']>;
    expectTypeOf<Query['sort']>().toEqualTypeOf<'newest' | 'priceAsc' | 'priceDesc' | undefined>();
    expectTypeOf<Query['colour']>().toEqualTypeOf<string[] | undefined>();
    expectTypeOf<Query>().not.toHaveProperty('color');
    expectTypeOf<ListOptions>().not.toHaveProperty('parms');

    type LookupOptions = Parameters<typeof api.post<'/api/v1/products/lookup'>>[1];
    expectTypeOf<LookupOptions['body']['variantIds']>().toEqualTypeOf<string[]>();
  });

  it('require options only when the endpoint does', () => {
    expectTypeOf<[path: '/api/v1/products']>().toExtend<
      Parameters<typeof api.get<'/api/v1/products'>>
    >();
    expectTypeOf<[path: '/api/v1/products/{slug}']>().not.toExtend<
      Parameters<typeof api.get<'/api/v1/products/{slug}'>>
    >();
  });

  it('give the response body', () => {
    expectTypeOf(api.get<'/api/v1/store'>).returns.resolves.toEqualTypeOf<
      Schemas['StoreResponse']
    >();
    expectTypeOf(
      api.delete<'/api/v1/admin/terms/{id}'>,
    ).returns.resolves.toEqualTypeOf<undefined>();
  });
});
