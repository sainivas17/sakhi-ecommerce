import { Outlet } from '@tanstack/react-router';
import type { ReactElement } from 'react';

export function AppShell(): ReactElement {
  return (
    <div className="min-h-dvh bg-surface font-sans text-ink">
      <main className="mx-auto flex max-w-5xl flex-col gap-6 p-4 md:p-8">
        <Outlet />
      </main>
    </div>
  );
}
