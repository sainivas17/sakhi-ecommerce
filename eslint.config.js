import { createConfig } from '@sakhi/config/eslint';

export default createConfig({
  rootDir: import.meta.dirname,
  apps: ['apps/storefront', 'apps/admin'],
  nextApps: ['apps/storefront'],
  frameworkFreePackages: ['packages/ui', 'packages/api-client'],
  ignores: [
    // Generated files.
    'apps/admin/src/routeTree.gen.ts',
    'packages/api-client/src/schema.gen.ts',
    // Deliberate violations that the lint-rules test asserts on.
    'packages/config/eslint/fixtures/**',
    // Java backend: has its own checks (./mvnw verify); only build output such as JaCoCo HTML is JS.
    'backend/**',
  ],
});
