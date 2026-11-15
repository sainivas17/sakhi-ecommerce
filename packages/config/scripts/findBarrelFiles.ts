import { readdirSync } from 'node:fs';
import { join, sep } from 'node:path';

const BARREL_FILE_PATTERN = /^index\.(?:[cm]?[jt]s|[jt]sx)$/;
const FILE_ROUTE_INDEX_PATTERN = /^index(?:\.lazy)?\.tsx$/;
const SKIPPED_DIRECTORIES = new Set(['node_modules', '.next', 'dist', 'coverage']);

interface FindBarrelFilesOptions {
  /** TanStack file-route folders, where `index.tsx` / `index.lazy.tsx` is a route, not a barrel. */
  fileRouteDirectories?: readonly string[];
}

/** Returns every `index.*` source file under the given directories (STANDARDS §3.3: no barrels). */
export function findBarrelFiles(
  directories: readonly string[],
  { fileRouteDirectories = [] }: FindBarrelFilesOptions = {},
): string[] {
  const isInFileRoutes = (directory: string): boolean =>
    fileRouteDirectories.some(
      (routes) => directory === routes || directory.startsWith(`${routes}${sep}`),
    );
  const found: string[] = [];
  const walk = (directory: string): void => {
    for (const entry of readdirSync(directory, { withFileTypes: true })) {
      const entryPath = join(directory, entry.name);
      if (entry.isDirectory()) {
        if (!SKIPPED_DIRECTORIES.has(entry.name)) walk(entryPath);
      } else if (
        BARREL_FILE_PATTERN.test(entry.name) &&
        !(isInFileRoutes(directory) && FILE_ROUTE_INDEX_PATTERN.test(entry.name))
      ) {
        found.push(entryPath);
      }
    }
  };
  directories.forEach(walk);
  return found.sort();
}
