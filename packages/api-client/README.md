# @sakhi/api-client

Types (and later the HTTP client) generated from the backend OpenAPI spec. Never edit generated files by hand.

- `pnpm gen:api` (from the repo root) reads `http://localhost:8080/v3/api-docs` from a running backend (slice 0.2) and writes `src/schema.gen.ts`.
- This package pins TypeScript 5.9.3, unlike the rest of the repo (6.0.3), because `openapi-typescript@7` declares a `typescript: ^5.x` peer dependency.
