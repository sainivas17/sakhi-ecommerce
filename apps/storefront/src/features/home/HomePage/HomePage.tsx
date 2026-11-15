import type { ReactElement } from 'react';

import { Button } from '@sakhi/ui/Button/Button';

import { HOME_STRINGS } from '@features/home/homeStrings';
import { SITE_STRINGS } from '@lib/siteStrings';

export function HomePage(): ReactElement {
  return (
    <main className="mx-auto flex max-w-5xl flex-col items-start gap-4 p-4 md:p-8">
      <h1 className="font-serif text-3xl text-brand-800">{SITE_STRINGS.name}</h1>
      <p className="text-ink-muted">{HOME_STRINGS.intro}</p>
      <Button>{HOME_STRINGS.primaryAction}</Button>
    </main>
  );
}
