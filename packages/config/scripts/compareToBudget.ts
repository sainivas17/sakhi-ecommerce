const BYTES_PER_KB = 1000;

interface BudgetResult {
  isOverBudget: boolean;
  summary: string;
}

/** Compares a size in bytes with a budget in kB. A size exactly on the budget is allowed. */
export function compareToBudget(sizeBytes: number, budgetKb: number): BudgetResult {
  const isOverBudget = sizeBytes > budgetKb * BYTES_PER_KB;
  const sizeKb = (sizeBytes / BYTES_PER_KB).toFixed(1);
  return {
    isOverBudget,
    summary: `${sizeKb} kB of ${String(budgetKb)} kB (${isOverBudget ? 'OVER BUDGET' : 'ok'})`,
  };
}
