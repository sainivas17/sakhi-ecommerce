import { join } from 'node:path';

import { ESLint } from 'eslint';
import { afterAll, beforeAll, describe, expect, it } from 'vitest';

import { createConfig } from './createConfig.js';

const FIXTURE_ROOT = join(import.meta.dirname, 'fixtures');

let eslint: ESLint;
let originalCwd = '';

async function ruleIdsFor(relativePath: string): Promise<(string | null)[]> {
  const [result] = await eslint.lintFiles([join(FIXTURE_ROOT, relativePath)]);
  return result?.messages.map((message) => message.ruleId) ?? [];
}

describe('shared ESLint config', () => {
  beforeAll(() => {
    // Lint from the fixture root, as the real workspace lints from its root. The TypeScript
    // resolver drops tsconfig paths when ESLint's cwd differs from process.cwd().
    originalCwd = process.cwd();
    process.chdir(FIXTURE_ROOT);
    eslint = new ESLint({
      cwd: FIXTURE_ROOT,
      overrideConfigFile: true,
      overrideConfig: createConfig({
        rootDir: FIXTURE_ROOT,
        apps: ['apps/storefront', 'apps/admin'],
        nextApps: ['apps/storefront'],
        frameworkFreePackages: ['packages/ui'],
      }),
    });
  });

  afterAll(() => {
    process.chdir(originalCwd);
  });

  it.each([
    ['an explicit any', 'apps/admin/src/explicitAny.ts', '@typescript-eslint/no-explicit-any'],
    [
      'a non-null assertion',
      'apps/admin/src/nonNullAssertion.ts',
      '@typescript-eslint/no-non-null-assertion',
    ],
    ['a @ts-ignore comment', 'apps/admin/src/tsIgnore.ts', '@typescript-eslint/ban-ts-comment'],
    ['window.alert', 'apps/admin/src/nativeDialog.ts', 'no-restricted-syntax'],
    ['a bare confirm()', 'apps/admin/src/bareConfirm.ts', 'no-restricted-globals'],
    ['a barrel import', 'apps/admin/src/barrelImport.ts', 'no-restricted-imports'],
    ['forwardRef', 'apps/admin/src/forwardRefImport.ts', 'no-restricted-imports'],
    ['dangerouslySetInnerHTML', 'apps/admin/src/dangerousHtml.tsx', 'no-restricted-syntax'],
    [
      'a floating promise',
      'apps/admin/src/floatingPromise.ts',
      '@typescript-eslint/no-floating-promises',
    ],
    ['an image without alt text', 'apps/admin/src/imageWithoutAlt.tsx', 'jsx-a11y/alt-text'],
    [
      'a raw <img> in the Next app',
      'apps/storefront/src/rawImage.tsx',
      '@next/next/no-img-element',
    ],
    ['an enum', 'apps/admin/src/enumDeclaration.ts', 'no-restricted-syntax'],
    [
      'an eslint-disable without a reason',
      'apps/admin/src/undescribedDisable.ts',
      '@eslint-community/eslint-comments/require-description',
    ],
    ['a cross-app import', 'apps/admin/src/crossAppImport.ts', 'import-x/no-restricted-paths'],
    ['a parent-relative import', 'apps/admin/src/crossAppImport.ts', 'no-restricted-imports'],
    [
      'a feature-to-feature import',
      'apps/admin/src/features/orders/ordersLeak.ts',
      'import-x/no-restricted-paths',
    ],
    [
      'a framework import from a shared package',
      'packages/ui/src/frameworkImport.ts',
      'no-restricted-imports',
    ],
  ])('fails on %s', async (_description, file, expectedRule) => {
    expect(await ruleIdsFor(file)).toContain(expectedRule);
  });

  it.each([
    'apps/admin/src/features/products/productName.ts',
    'apps/storefront/src/storefrontName.ts',
    // A local binding named `confirm` (e.g. from the shared confirm dialog) is not the native dialog.
    'apps/admin/src/localConfirm.ts',
  ])('passes clean code in %s', async (file) => {
    expect(await ruleIdsFor(file)).toEqual([]);
  });
});
