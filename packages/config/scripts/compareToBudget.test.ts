import { describe, expect, it } from 'vitest';

import { compareToBudget } from './compareToBudget.ts';

describe('compareToBudget', () => {
  it('accepts a size exactly on the budget', () => {
    expect(compareToBudget(130_000, 130)).toEqual({
      isOverBudget: false,
      summary: '130.0 kB of 130 kB (ok)',
    });
  });

  it('rejects a size one byte over the budget', () => {
    expect(compareToBudget(130_001, 130)).toEqual({
      isOverBudget: true,
      summary: '130.0 kB of 130 kB (OVER BUDGET)',
    });
  });
});
