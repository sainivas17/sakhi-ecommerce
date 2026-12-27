import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';

export interface BuiltPage {
  /** Built HTML of the page to measure. */
  htmlFile: string;
  /** URL prefix of the page's own scripts, such as `/_next/`. */
  urlPrefix: string;
  /** Folder that `urlPrefix` is served from. */
  assetDirectory: string;
}

const TAG_PATTERN = /<(?:script|link)\b[^>]*>/gi;
const URL_PATTERN = /\b(?:src|href)="([^"?]+\.js)(?:\?[^"]*)?"/i;
// Polyfills marked `nomodule` are never downloaded by current browsers.
const LEGACY_PATTERN = /\bnomodule\b/i;

/**
 * Gzipped bytes of JavaScript a browser downloads to open the page. Lazy routes are not counted,
 * so splitting code out of the first load is rewarded.
 */
export function measureInitialScripts({ htmlFile, urlPrefix, assetDirectory }: BuiltPage): number {
  const tags = readFileSync(htmlFile, 'utf8').match(TAG_PATTERN) ?? [];
  const urls = new Set(
    tags
      .filter((tag) => !LEGACY_PATTERN.test(tag))
      .flatMap((tag) => URL_PATTERN.exec(tag)?.[1] ?? [])
      .filter((url) => url.startsWith(urlPrefix)),
  );
  if (urls.size === 0) {
    throw new Error(`No scripts under ${urlPrefix} found in ${htmlFile}. Did the build change?`);
  }
  return [...urls]
    .map((url) => readFileSync(join(assetDirectory, url.slice(urlPrefix.length))))
    .reduce((total, script) => total + gzipSync(script).byteLength, 0);
}
