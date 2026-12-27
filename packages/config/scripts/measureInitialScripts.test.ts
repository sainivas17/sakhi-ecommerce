import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';

import { afterEach, beforeEach, describe, expect, it } from 'vitest';

import { measureInitialScripts } from './measureInitialScripts.ts';

const ENTRY = 'console.log("entry");';
const SHARED = 'export const shared = "shared";';

const gzipSize = (source: string): number => gzipSync(source).byteLength;

describe('measureInitialScripts', () => {
  let root = '';

  beforeEach(() => {
    root = mkdtempSync(join(tmpdir(), 'bundle-'));
    mkdirSync(join(root, 'assets'));
    writeFileSync(join(root, 'assets/entry.js'), ENTRY);
    writeFileSync(join(root, 'assets/shared.js'), SHARED);
  });

  afterEach(() => {
    rmSync(root, { recursive: true, force: true });
  });

  const measure = (html: string): number => {
    const htmlFile = join(root, 'index.html');
    writeFileSync(htmlFile, html);
    return measureInitialScripts({
      htmlFile,
      urlPrefix: '/assets/',
      assetDirectory: join(root, 'assets'),
    });
  };

  it('adds up the gzipped size of scripts and preloaded modules', () => {
    const size = measure(
      '<link rel="modulepreload" href="/assets/shared.js"><script src="/assets/entry.js"></script>',
    );

    expect(size).toBe(gzipSize(ENTRY) + gzipSize(SHARED));
  });

  it('counts a script once when it is both preloaded and run', () => {
    const size = measure(
      '<link rel="preload" as="script" href="/assets/entry.js?v=1"><script src="/assets/entry.js"></script>',
    );

    expect(size).toBe(gzipSize(ENTRY));
  });

  it('ignores legacy polyfills, styles and scripts from other origins', () => {
    const size = measure(
      '<script src="/assets/shared.js" noModule=""></script><link rel="stylesheet" href="/assets/a.css">' +
        '<script src="https://example.com/x.js"></script><script src="/assets/entry.js"></script>',
    );

    expect(size).toBe(gzipSize(ENTRY));
  });

  it('fails when the page has no scripts, so a changed build cannot pass as zero bytes', () => {
    expect(() => measure('<p>Empty</p>')).toThrow('No scripts under /assets/');
  });

  it('fails when a referenced script is missing', () => {
    expect(() => measure('<script src="/assets/missing.js"></script>')).toThrow('missing.js');
  });
});
