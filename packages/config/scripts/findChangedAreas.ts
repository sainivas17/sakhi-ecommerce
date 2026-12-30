export interface ChangedAreas {
  backend: boolean;
  frontend: boolean;
}

const BACKEND_PATHS = [/^backend\//];

const FRONTEND_PATHS = [
  /^(?:apps|packages)\//,
  /^(?:package\.json|pnpm-lock\.yaml|pnpm-workspace\.yaml|\.npmrc)$/,
  /^(?:eslint|prettier)\.config\.js$/,
];

/** Documentation and Claude Code settings: neither build reads them. */
const NEUTRAL_PATHS = [/^docs\//, /^\.claude\//, /^[^/]+\.md$/];

/** Written by the backend and read by the frontend, so each side checks its half. */
const SHARED_PATHS = [/^packages\/api-client\/openapi\.json$/];

const matchesAny = (file: string, patterns: readonly RegExp[]): boolean =>
  patterns.some((pattern) => pattern.test(file));

/**
 * Decides which CI jobs a change needs. A path no rule knows (such as the workflow itself) selects
 * both, so a new kind of file can cost time but never skip a check.
 */
export function findChangedAreas(files: readonly string[]): ChangedAreas {
  const relevant = files.filter((file) => !matchesAny(file, NEUTRAL_PATHS));
  return {
    backend: relevant.some(
      (file) => !matchesAny(file, FRONTEND_PATHS) || matchesAny(file, SHARED_PATHS),
    ),
    frontend: relevant.some((file) => !matchesAny(file, BACKEND_PATHS)),
  };
}
