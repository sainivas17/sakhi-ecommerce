import { existsSync, readdirSync } from 'node:fs';
import { createRequire } from 'node:module';
import { join } from 'node:path';

import js from '@eslint/js';
import { recommended as eslintCommentsRecommended } from '@eslint-community/eslint-plugin-eslint-comments/configs';
import { defineConfig } from 'eslint/config';
import { createTypeScriptImportResolver } from 'eslint-import-resolver-typescript';
import { importX } from 'eslint-plugin-import-x';
import jsxA11y from 'eslint-plugin-jsx-a11y';
import reactHooks from 'eslint-plugin-react-hooks';
import globals from 'globals';
import { configs as tseslintConfigs } from 'typescript-eslint';

// @next/eslint-plugin-next is CommonJS but its types declare ESM named exports; require it directly.
const { configs: nextConfigs } = createRequire(import.meta.url)('@next/eslint-plugin-next');

const JS_FILES = ['**/*.{js,mjs,cjs}'];
const REACT_FILES = ['**/*.tsx'];

/** Files where a framework or tool requires a default export (STANDARDS §3.4). */
const DEFAULT_EXPORT_FILES = [
  '**/*.config.{js,mjs,cjs,ts,mts}',
  '**/src/app/**/{page,layout,template,default,error,global-error,not-found,loading}.tsx',
];

const ALIASES = ['components', 'features', 'hooks', 'lib', 'services', 'stores', 'types', 'utils'];

const NATIVE_DIALOG_MESSAGE =
  'Native dialogs are banned. Use the shared Modal or confirm dialog from packages/ui (STANDARDS §3.13).';

const BANNED_SYNTAX = [
  {
    selector:
      'CallExpression[callee.object.name=/^(window|globalThis|self)$/][callee.property.name=/^(alert|confirm|prompt)$/]',
    message: NATIVE_DIALOG_MESSAGE,
  },
  {
    selector: 'TSEnumDeclaration',
    message:
      'Use a union of literals or a discriminated union instead of an enum (STANDARDS §3.1).',
  },
  {
    selector: "JSXAttribute[name.name='dangerouslySetInnerHTML']",
    message: 'dangerouslySetInnerHTML is banned (STANDARDS §3.16).',
  },
];

const BASE_RESTRICTED_IMPORT_PATTERNS = [
  {
    regex: '^\\.\\./',
    message:
      'Use a path alias (@components, @features, …) instead of a parent-relative import (STANDARDS §3.3).',
  },
  {
    regex: '(^|/)index(\\.[cm]?[jt]sx?)?$',
    message: 'No barrel files. Import the module file directly (STANDARDS §3.3).',
  },
];

const BASE_RESTRICTED_IMPORT_PATHS = [
  {
    name: 'react',
    importNames: ['forwardRef'],
    message: 'ref is a normal prop in React 19 (STANDARDS §3.5).',
  },
  { name: 'lodash', message: "Use tree-shakeable 'lodash-es' imports (STANDARDS §3.3)." },
];

const FRAMEWORK_FREE_PATTERN = {
  regex: '^(next|next/.*|@tanstack/.*|@sakhi/(storefront|admin)(/.*)?)$',
  message: 'Shared packages must not import Next.js, TanStack Router, or any app (STANDARDS §3.3).',
};

/** @type {import('eslint').Linter.RuleEntry} */
const FRAMEWORK_FREE_RESTRICTED_IMPORTS = [
  'error',
  {
    paths: BASE_RESTRICTED_IMPORT_PATHS,
    patterns: [...BASE_RESTRICTED_IMPORT_PATTERNS, FRAMEWORK_FREE_PATTERN],
  },
];

/**
 * @param {string} rootDir
 * @param {string} appDir
 */
function featureIsolationZones(rootDir, appDir) {
  const featuresDir = join(rootDir, appDir, 'src', 'features');
  if (!existsSync(featuresDir)) return [];
  return readdirSync(featuresDir, { withFileTypes: true })
    .filter((entry) => entry.isDirectory())
    .map(({ name }) => ({
      target: `./${appDir}/src/features/${name}`,
      from: `./${appDir}/src/features`,
      except: [`./${name}`],
      message:
        'A feature never imports from another feature. Move shared code to components/shared, hooks or utils (STANDARDS §3.3).',
    }));
}

/**
 * @param {string} rootDir
 * @param {readonly string[]} apps
 */
function boundaryZones(rootDir, apps) {
  const crossApp = apps.flatMap((app) =>
    apps
      .filter((other) => other !== app)
      .map((other) => ({
        target: `./${app}`,
        from: `./${other}`,
        message: 'Apps never import from other apps (STANDARDS §3.3).',
      })),
  );
  const packagesFromApps = apps.map((app) => ({
    target: './packages',
    from: `./${app}`,
    message: 'Shared packages never import from an app (STANDARDS §3.3).',
  }));
  return [
    ...crossApp,
    ...packagesFromApps,
    ...apps.flatMap((app) => featureIsolationZones(rootDir, app)),
  ];
}

/**
 * Shared flat config for every TypeScript package in the workspace (STANDARDS §3.1–§3.3).
 *
 * @param {object} options
 * @param {string} options.rootDir Workspace root (absolute).
 * @param {readonly string[]} options.apps App folders relative to rootDir, e.g. `apps/admin`.
 * @param {readonly string[]} options.nextApps App folders that use Next.js.
 * @param {readonly string[]} options.frameworkFreePackages Packages that must not import a framework or app.
 * @param {readonly string[]} [options.ignores] Extra glob patterns to skip.
 * @returns {import('eslint').Linter.Config[]}
 */
export function createConfig({ rootDir, apps, nextApps, frameworkFreePackages, ignores = [] }) {
  return defineConfig(
    {
      ignores: [
        '**/node_modules/**',
        '**/.next/**',
        '**/dist/**',
        '**/coverage/**',
        '**/next-env.d.ts',
        ...ignores,
      ],
    },
    { linterOptions: { reportUnusedDisableDirectives: 'error' } },
    js.configs.recommended,
    tseslintConfigs.strictTypeChecked,
    importX.flatConfigs.recommended,
    importX.flatConfigs.typescript,
    eslintCommentsRecommended,
    {
      languageOptions: {
        parserOptions: { projectService: true, tsconfigRootDir: rootDir },
      },
      settings: {
        'import-x/resolver-next': [
          createTypeScriptImportResolver({
            alwaysTryTypes: true,
            noWarnOnMultipleProjects: true,
            project: [
              join(rootDir, 'apps/*/tsconfig.json'),
              join(rootDir, 'packages/*/tsconfig.json'),
            ],
          }),
        ],
      },
      rules: {
        '@eslint-community/eslint-comments/require-description': ['error', { ignore: [] }],
        '@eslint-community/eslint-comments/no-unused-disable': 'error',

        '@typescript-eslint/ban-ts-comment': [
          'error',
          { 'ts-expect-error': true, 'ts-ignore': true, 'ts-nocheck': true, 'ts-check': false },
        ],
        '@typescript-eslint/consistent-type-imports': [
          'error',
          { prefer: 'type-imports', fixStyle: 'separate-type-imports' },
        ],
        '@typescript-eslint/no-import-type-side-effects': 'error',
        '@typescript-eslint/explicit-module-boundary-types': 'error',
        '@typescript-eslint/switch-exhaustiveness-check': 'error',
        '@typescript-eslint/no-floating-promises': 'error',

        'import-x/no-cycle': 'error',
        'import-x/no-self-import': 'error',
        'import-x/no-duplicates': 'error',
        'import-x/no-useless-path-segments': 'error',
        'import-x/no-mutable-exports': 'error',
        'import-x/no-default-export': 'error',
        'import-x/first': 'error',
        'import-x/newline-after-import': 'error',
        'import-x/order': [
          'error',
          {
            groups: ['builtin', 'external', 'internal', 'parent', 'sibling', 'index'],
            pathGroups: [
              { pattern: '@sakhi/**', group: 'internal', position: 'before' },
              { pattern: `@{${ALIASES.join(',')}}/**`, group: 'internal', position: 'after' },
            ],
            pathGroupsExcludedImportTypes: ['builtin'],
            'newlines-between': 'always',
            alphabetize: { order: 'asc', caseInsensitive: true },
          },
        ],
        'import-x/no-restricted-paths': [
          'error',
          { basePath: rootDir, zones: boundaryZones(rootDir, apps) },
        ],

        'no-restricted-imports': [
          'error',
          { paths: BASE_RESTRICTED_IMPORT_PATHS, patterns: BASE_RESTRICTED_IMPORT_PATTERNS },
        ],
        'no-restricted-syntax': ['error', ...BANNED_SYNTAX],
        // Globals only, so a local `confirm` (e.g. from the shared confirm dialog hook) is allowed.
        'no-restricted-globals': [
          'error',
          ...['alert', 'confirm', 'prompt'].map((name) => ({
            name,
            message: NATIVE_DIALOG_MESSAGE,
          })),
        ],
      },
    },
    {
      files: JS_FILES,
      extends: [tseslintConfigs.disableTypeChecked],
      languageOptions: { globals: globals.node },
      rules: { '@typescript-eslint/explicit-module-boundary-types': 'off' },
    },
    {
      files: REACT_FILES,
      extends: [reactHooks.configs.flat['recommended-latest'], jsxA11y.flatConfigs.strict],
      languageOptions: { globals: globals.browser },
      rules: { 'react-hooks/exhaustive-deps': 'error' },
    },
    ...nextApps.map((app) => ({
      files: [`${app}/**/*.{ts,tsx}`],
      extends: [nextConfigs['core-web-vitals']],
      settings: { next: { rootDir: join(rootDir, app) } },
    })),
    ...frameworkFreePackages.map((pkg) => ({
      files: [`${pkg}/**/*.{ts,tsx}`],
      rules: { 'no-restricted-imports': FRAMEWORK_FREE_RESTRICTED_IMPORTS },
    })),
    {
      files: DEFAULT_EXPORT_FILES,
      rules: { 'import-x/no-default-export': 'off' },
    },
  );
}
