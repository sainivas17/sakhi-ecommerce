import { describe, expect, it } from 'vitest';

import { findChangedAreas } from './findChangedAreas.ts';

describe('findChangedAreas', () => {
  it.each([
    'apps/admin/src/main.tsx',
    'packages/ui/package.json',
    'pnpm-lock.yaml',
    'eslint.config.js',
  ])('selects only the frontend for %s', (file) => {
    expect(findChangedAreas([file])).toEqual({ backend: false, frontend: true });
  });

  it('selects only the backend for backend files', () => {
    expect(findChangedAreas(['backend/pom.xml'])).toEqual({ backend: true, frontend: false });
  });

  it('selects both when both sides changed', () => {
    expect(findChangedAreas(['backend/pom.xml', 'apps/admin/index.html'])).toEqual({
      backend: true,
      frontend: true,
    });
  });

  it.each(['.github/workflows/ci.yml', '.nvmrc', 'docker-compose.yml', 'something-new.txt'])(
    'selects both for the shared or unknown file %s',
    (file) => {
      expect(findChangedAreas([file])).toEqual({ backend: true, frontend: true });
    },
  );

  it('selects both for the API description, which each side checks', () => {
    expect(findChangedAreas(['packages/api-client/openapi.json'])).toEqual({
      backend: true,
      frontend: true,
    });
  });

  it('selects neither for documentation', () => {
    expect(findChangedAreas(['docs/ROADMAP.md', 'CLAUDE.md'])).toEqual({
      backend: false,
      frontend: false,
    });
  });

  it('ignores documentation changed next to code', () => {
    expect(findChangedAreas(['docs/ROADMAP.md', 'apps/admin/index.html'])).toEqual({
      backend: false,
      frontend: true,
    });
  });

  it('is not fooled by folder names that only start the same', () => {
    expect(findChangedAreas(['backend-tools/run.sh'])).toEqual({ backend: true, frontend: true });
  });
});
