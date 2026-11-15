import { join } from 'node:path';

/** @type {import('prettier').Config} */
const prettierConfig = {
  singleQuote: true,
  trailingComma: 'all',
  printWidth: 100,
  plugins: ['prettier-plugin-tailwindcss'],
  tailwindStylesheet: join(import.meta.dirname, '..', 'tailwind', 'prettierStylesheet.css'),
};

export default prettierConfig;
