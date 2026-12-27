import { readFileSync } from 'node:fs';

import { findChangedAreas } from './findChangedAreas.ts';

const STANDARD_INPUT = 0;

const files = readFileSync(STANDARD_INPUT, 'utf8').split('\n').filter(Boolean);

// `name=value` lines, the format GitHub Actions reads as job outputs.
Object.entries(findChangedAreas(files)).forEach(([area, changed]) => {
  console.log(`${area}=${String(changed)}`);
});
