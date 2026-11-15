// eslint-plugin-jsx-a11y ships no type declarations; this covers the parts createConfig.js uses.
declare module 'eslint-plugin-jsx-a11y' {
  import type { ESLint, Linter } from 'eslint';

  const plugin: ESLint.Plugin & {
    flatConfigs: Record<'recommended' | 'strict', Linter.Config>;
  };
  export = plugin;
}
