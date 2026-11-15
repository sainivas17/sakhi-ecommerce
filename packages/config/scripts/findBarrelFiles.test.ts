import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { findBarrelFiles } from './findBarrelFiles.ts';

describe('findBarrelFiles', () => {
  let root = '';

  beforeEach(() => {
    root = mkdtempSync(join(tmpdir(), 'barrels-'));
  });

  afterEach(() => {
    rmSync(root, { recursive: true, force: true });
  });

  const touch = (relativePath: string): void => {
    const fullPath = join(root, relativePath);
    mkdirSync(join(fullPath, '..'), { recursive: true });
    writeFileSync(fullPath, '');
  };

  it('reports index source files in any folder', () => {
    touch('src/components/index.ts');
    touch('src/features/products/index.tsx');
    touch('src/utils/index.js');

    expect(findBarrelFiles([root])).toEqual([
      join(root, 'src/components/index.ts'),
      join(root, 'src/features/products/index.tsx'),
      join(root, 'src/utils/index.js'),
    ]);
  });

  it('ignores non-source index files, other names and build folders', () => {
    touch('index.html');
    touch('src/components/Button/Button.tsx');
    touch('src/indexHelpers.ts');
    touch('node_modules/pkg/index.js');
    touch('.next/server/index.js');
    touch('dist/index.js');

    expect(findBarrelFiles([root])).toEqual([]);
  });

  it('allows index route files inside a configured file-route folder', () => {
    touch('apps/admin/src/routes/index.tsx');
    touch('apps/admin/src/routes/index.lazy.tsx');
    touch('apps/admin/src/routes/products/index.tsx');

    expect(
      findBarrelFiles([root], { fileRouteDirectories: [join(root, 'apps/admin/src/routes')] }),
    ).toEqual([]);
  });

  it('still reports non-route index files there, and routes folders that are not configured', () => {
    touch('apps/admin/src/routes/index.ts');
    touch('apps/storefront/src/routes/index.tsx');
    touch('packages/ui/src/routes/index.tsx');

    expect(
      findBarrelFiles([root], { fileRouteDirectories: [join(root, 'apps/admin/src/routes')] }),
    ).toEqual([
      join(root, 'apps/admin/src/routes/index.ts'),
      join(root, 'apps/storefront/src/routes/index.tsx'),
      join(root, 'packages/ui/src/routes/index.tsx'),
    ]);
  });
});
