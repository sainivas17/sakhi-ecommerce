import type { ComponentPropsWithoutRef, ReactElement } from 'react';

const BASE_CLASSES =
  'inline-flex items-center justify-center gap-2 rounded-md px-4 py-2 text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-700 disabled:cursor-not-allowed disabled:opacity-60';

const VARIANT_CLASSES = {
  primary: 'bg-brand-700 text-white hover:bg-brand-800',
  secondary: 'border border-brand-700 bg-surface text-brand-700 hover:bg-brand-50',
} as const;

export interface ButtonProps extends ComponentPropsWithoutRef<'button'> {
  variant?: keyof typeof VARIANT_CLASSES;
}

export function Button({
  variant = 'primary',
  type = 'button',
  className,
  ...buttonProps
}: ButtonProps): ReactElement {
  const classes = [BASE_CLASSES, VARIANT_CLASSES[variant], className].filter(Boolean).join(' ');
  return <button type={type} className={classes} {...buttonProps} />;
}
