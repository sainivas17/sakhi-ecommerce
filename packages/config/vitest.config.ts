import { defineConfig } from 'vitest/config';

const COVERAGE_THRESHOLD = 80;

export default defineConfig({
  test: {
    include: ['eslint/**/*.test.ts', 'scripts/**/*.test.ts'],
    testTimeout: 60_000,
    coverage: {
      provider: 'v8',
      include: ['scripts/**/*.ts'],
      // CLI entry points: input, output and process exit code only.
      exclude: [
        '**/*.test.ts',
        'scripts/checkBarrels.ts',
        'scripts/checkBundleSize.ts',
        'scripts/printChangedAreas.ts',
      ],
      thresholds: {
        lines: COVERAGE_THRESHOLD,
        functions: COVERAGE_THRESHOLD,
        branches: COVERAGE_THRESHOLD,
        statements: COVERAGE_THRESHOLD,
      },
    },
  },
});
