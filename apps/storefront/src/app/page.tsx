import type { Metadata } from 'next';
import type { ReactElement } from 'react';

import { HomePage } from '@features/home/HomePage/HomePage';
import { SITE_STRINGS } from '@lib/siteStrings';

export const metadata: Metadata = {
  description: SITE_STRINGS.description,
};

export default function Page(): ReactElement {
  return <HomePage />;
}
