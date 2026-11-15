import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vitest';

import { Button } from './Button';

describe('Button', () => {
  it('renders a non-submitting button by default', () => {
    render(<Button>Save</Button>);

    expect(screen.getByRole('button', { name: 'Save' })).toHaveAttribute('type', 'button');
  });

  it('lets a form opt in to submit', () => {
    render(<Button type="submit">Send</Button>);

    expect(screen.getByRole('button', { name: 'Send' })).toHaveAttribute('type', 'submit');
  });

  it('applies the primary variant unless another is chosen', () => {
    const { rerender } = render(<Button>Go</Button>);
    expect(screen.getByRole('button')).toHaveClass('bg-brand-700');

    rerender(<Button variant="secondary">Go</Button>);
    expect(screen.getByRole('button')).toHaveClass('border-brand-700');
    expect(screen.getByRole('button')).not.toHaveClass('bg-brand-700');
  });

  it('merges a caller className with the variant classes', () => {
    render(<Button className="w-full">Wide</Button>);

    expect(screen.getByRole('button')).toHaveClass('w-full', 'bg-brand-700');
  });

  it('calls onClick when pressed and not when disabled', () => {
    const handleClick = vi.fn();
    const { rerender } = render(<Button onClick={handleClick}>Tap</Button>);

    fireEvent.click(screen.getByRole('button'));
    expect(handleClick).toHaveBeenCalledTimes(1);

    rerender(
      <Button onClick={handleClick} disabled>
        Tap
      </Button>,
    );
    fireEvent.click(screen.getByRole('button'));
    expect(handleClick).toHaveBeenCalledTimes(1);
  });
});
