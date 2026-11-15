import type { ReactElement } from 'react';

import { Button } from '@sakhi/ui/Button/Button';

import { HOME_STRINGS } from '@features/home/homeStrings';

export function HomePage(): ReactElement {
  return (
    <section className="flex flex-col items-start gap-4">
      <h1 className="font-serif text-3xl text-brand-800">{HOME_STRINGS.title}</h1>
      <p className="text-ink-muted">{HOME_STRINGS.intro}</p>
      <Button>{HOME_STRINGS.primaryAction}</Button>
    </section>
  );
}
