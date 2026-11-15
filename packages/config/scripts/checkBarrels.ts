import { join } from 'node:path';

import { findBarrelFiles } from './findBarrelFiles.ts';

const FILE_ROUTE_DIRECTORIES = [join('apps', 'admin', 'src', 'routes')];

const barrelFiles = findBarrelFiles(process.argv.slice(2), {
  fileRouteDirectories: FILE_ROUTE_DIRECTORIES,
});

if (barrelFiles.length > 0) {
  console.error('Barrel files are not allowed (STANDARDS §3.3). Import the file directly instead:');
  barrelFiles.forEach((file) => {
    console.error(`  ${file}`);
  });
  process.exitCode = 1;
}
