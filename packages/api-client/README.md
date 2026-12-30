# @sakhi/api-client

The one way the apps call the backend. Its types come from the backend's OpenAPI document.

```ts
import { createApiClient } from '@sakhi/api-client/createApiClient';

const api = createApiClient({ baseUrl: 'http://localhost:8080' });

const sarees = await api.get('/api/v1/products', {
  params: { query: { colour: ['red', 'blue'] } },
  next: { tags: ['products'], revalidate: 300 },
});
```

- **Success:** each method resolves to the response body, or `undefined` for a 204.
- **Error response:** it throws an `ApiError` with `status`, `code` and `errors[]`. `code` can be one this client does not know yet, so always have a default case. `stockOnHand` is set when a stock adjustment was refused because the count had changed.
- **No response:** the error of `fetch` is passed on, for example when offline or aborted. It has no `status`.
- **Options:** everything `fetch` takes, such as `signal` and `credentials`, plus `next` for Next.js caching.
- **Types:** `Schemas['StorefrontSummary']` from `@sakhi/api-client/schemas`.
- **Middleware:** change the headers of the request it gets. Returning a new `Request` loses `next`, so nothing would be cached.

## After changing the API

Run `pnpm gen:api` from the repo root and commit both files it writes. It needs Java and Docker, but no running backend. Never edit them by hand.

| File                | Made from                          | Checked by                              |
| ------------------- | ---------------------------------- | --------------------------------------- |
| `openapi.json`      | the backend's code and annotations | `./mvnw verify` (`OpenApiDocumentTest`) |
| `src/schema.gen.ts` | `openapi.json`                     | `pnpm check:api`                        |

This package pins TypeScript 5.9.3, unlike the rest of the repo (6.0.3), because `openapi-typescript@7` declares a `typescript: ^5.x` peer dependency.
