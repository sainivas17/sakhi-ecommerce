import createClient from 'openapi-fetch';
import type { Client, FetchOptions, FetchResponse, Middleware } from 'openapi-fetch';

import { ApiError } from './ApiError';
import type { paths } from './schema.gen';

type HttpMethod = 'get' | 'post' | 'put' | 'delete';
type MediaType = `${string}/${string}`;

type PathWith<Method extends HttpMethod> = {
  [Path in keyof paths]: paths[Path][Method] extends object ? Path : never;
}[keyof paths];

/** Next.js caching. Declared here because this package does not depend on Next.js. */
interface NextOptions {
  next?: { revalidate?: number | false; tags?: string[] };
}

/** The parameters and body the endpoint takes, plus everything `fetch` takes. */
type RequestOptions<Operation> = Omit<FetchOptions<Operation>, 'parseAs'> & NextOptions;

/** The options can be left out when the endpoint requires none. */
type OptionsArgument<Options> = object extends Options ? [options?: Options] : [options: Options];

type ResponseBody<Operation> =
  Operation extends Record<string | number, unknown>
    ? Extract<FetchResponse<Operation, object, MediaType>, { data: unknown }>['data']
    : never;

type ApiMethod<Method extends HttpMethod> = <Path extends PathWith<Method>>(
  path: Path,
  ...options: OptionsArgument<RequestOptions<paths[Path][Method]>>
) => Promise<ResponseBody<paths[Path][Method]>>;

export interface ApiClient {
  get: ApiMethod<'get'>;
  post: ApiMethod<'post'>;
  put: ApiMethod<'put'>;
  delete: ApiMethod<'delete'>;
}

export interface ApiClientOptions {
  /** Where the backend runs, without `/api/v1`: the paths include it. */
  baseUrl: string;
  /** Such as adding the access token. Change the request's headers; a new request loses `next`. */
  middleware?: readonly Middleware[];
}

/** The client without the types of our API. */
type UntypedClient = Client<Record<string, Record<HttpMethod, object>>>;

/**
 * The first signature is what callers see, made from the OpenAPI document. The second only sends.
 * TypeScript hardly compares the two, so the tests of the types matter.
 */
function methodOf<Method extends HttpMethod>(
  client: UntypedClient,
  method: Method,
): ApiMethod<Method>;
function methodOf(
  client: UntypedClient,
  method: HttpMethod,
): (...sent: never[]) => Promise<unknown> {
  return async (path: string, options?: object) => {
    const { data, error, response } = await client.request(method, path, { ...options });
    if (!response.ok) throw new ApiError(response.status, error);
    return data;
  };
}

/**
 * The one way to call the backend (STANDARDS §3.8). Each method resolves to the response body, or
 * throws an {@link ApiError} when the API answers with an error.
 */
export function createApiClient({ baseUrl, middleware = [] }: ApiClientOptions): ApiClient {
  const client: UntypedClient = createClient({
    baseUrl,
    // Looked up for each call: Next.js replaces the global `fetch` with its caching one, possibly
    // after this client was created.
    fetch: (request) => globalThis.fetch(request),
  });
  client.use(...middleware);

  return {
    get: methodOf(client, 'get'),
    post: methodOf(client, 'post'),
    put: methodOf(client, 'put'),
    delete: methodOf(client, 'delete'),
  };
}
