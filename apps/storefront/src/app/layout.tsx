import type { Metadata } from 'next';
import type { ReactElement, ReactNode } from 'react';

import { SITE_STRINGS } from '@lib/siteStrings';

import './globals.css';

export const metadata: Metadata = {
  title: { default: SITE_STRINGS.name, template: `%s | ${SITE_STRINGS.name}` },
  description: SITE_STRINGS.description,
};

interface RootLayoutProps {
  children: ReactNode;
}

export default function RootLayout({ children }: RootLayoutProps): ReactElement {
  return (
    <html lang="en">
      <body className="min-h-dvh bg-surface font-sans text-ink">{children}</body>
    </html>
  );
}
