import { compareToBudget } from './compareToBudget.ts';
import { measureInitialScripts } from './measureInitialScripts.ts';

// First-load JavaScript, gzipped. Raise a budget only with a reason in the pull request.
const BUDGETS = [
  {
    app: 'admin',
    budgetKb: 130,
    htmlFile: 'apps/admin/dist/index.html',
    urlPrefix: '/assets/',
    assetDirectory: 'apps/admin/dist/assets',
  },
  {
    app: 'storefront',
    budgetKb: 160,
    htmlFile: 'apps/storefront/.next/server/app/index.html',
    urlPrefix: '/_next/',
    assetDirectory: 'apps/storefront/.next',
  },
];

BUDGETS.forEach(({ app, budgetKb, ...page }) => {
  const { isOverBudget, summary } = compareToBudget(measureInitialScripts(page), budgetKb);
  console.log(`${app}: ${summary}`);
  if (isOverBudget) process.exitCode = 1;
});
