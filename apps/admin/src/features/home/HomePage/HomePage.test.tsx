import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { HomePage } from './HomePage';

describe('HomePage', () => {
  it('renders the admin heading and the shared button', () => {
    render(<HomePage />);

    expect(
      screen.getByRole('heading', { level: 1, name: 'Saree Store Admin' }),
    ).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Get started' })).toHaveAttribute('type', 'button');
  });
});
