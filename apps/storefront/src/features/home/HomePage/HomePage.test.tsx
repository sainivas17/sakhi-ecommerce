import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';

import { HomePage } from './HomePage';

describe('HomePage', () => {
  it('renders the store heading and the shared button', () => {
    render(<HomePage />);

    expect(screen.getByRole('main')).toBeInTheDocument();
    expect(screen.getByRole('heading', { level: 1, name: 'Saree Store' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Browse sarees' })).toHaveAttribute('type', 'button');
  });
});
