const { test, expect } = require('@playwright/test');
const { layout } = require('./layout');

function guardConsole(page) {
  const errors = [];
  page.on('console', message => {
    if (message.type() === 'error') errors.push(message.text());
  });
  page.on('pageerror', error => errors.push(String(error)));
  return errors;
}

test.describe('admin screens', () => {
  test.use({ httpCredentials: { username: 'fixture-admin', password: process.env.UI_TEST_ADMIN_PASSWORD, origin: 'http://127.0.0.1:18080' } });

  test('admin: login, menu, quality, demand and AI usage screens', async ({ page }) => {
    const errors = guardConsole(page);
    await page.goto('/admin/laptops');
    const nav = page.locator('.admin-nav a');
    await expect(nav).toHaveText(['문의', '상품', '품질 점검', '수요', 'AI 사용량']);
    await expect(page.locator('meta[name=robots]')).toHaveAttribute('content', /noindex/);
    await expect(page.locator('.admin-nav a[aria-current="page"]')).toHaveText('상품');
    await layout(page);

    await page.getByRole('link', { name: '품질 점검', exact: true }).click();
    await expect(page).toHaveURL(/\/admin\/quality$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('품질 점검');
    await expect(page.locator('.admin-nav a[aria-current="page"]')).toHaveText('품질 점검');
    await expect(page.getByRole('heading', { name: '종류별 개수' })).toBeVisible();
    await expect(page.locator('table.inventory').first().locator('tbody tr')).toHaveCount(9);
    await layout(page);

    await page.getByRole('link', { name: '수요', exact: true }).click();
    await expect(page).toHaveURL(/\/admin\/demand$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('수요');
    await expect(page.getByLabel('기간 (일, 1~180)')).toHaveValue('14');
    await expect(page.getByRole('heading', { name: '결과가 비었던 조건' })).toBeVisible();
    await expect(page.getByRole('heading', { name: '용도 분포' })).toBeVisible();
    await expect(page.getByRole('heading', { name: '예산 분포' })).toBeVisible();
    await expect(page.getByRole('heading', { name: '구매 클릭 전환' })).toBeVisible();
    await page.getByLabel('기간 (일, 1~180)').fill('7');
    await page.getByRole('button', { name: '기간 바꾸기', exact: true }).click();
    await expect(page).toHaveURL(/days=7/);
    await expect(page.locator('.search-count').first()).toContainText('최근 7일');
    await layout(page);

    const invalid = await page.goto('/admin/demand?days=0');
    expect(invalid.status()).toBe(400);
    await expect(page.locator('.form-error')).toContainText('1일에서 180일');

    await page.goto('/admin/demand?days=14');
    await page.getByRole('link', { name: 'AI 사용량', exact: true }).click();
    await expect(page).toHaveURL(/\/admin\/ai-usage$/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('AI 사용량');
    await expect(page.getByRole('heading', { name: /오늘/ })).toBeVisible();
    await expect(page.getByRole('heading', { name: /이번 달/ })).toBeVisible();
    await expect(page.getByRole('heading', { name: '비용 한도' })).toBeVisible();
    await expect(page.locator('.admin-nav a[aria-current="page"]')).toHaveText('AI 사용량');
    await layout(page);
    expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
  });

  test('admin: all new admin screens require authentication and carry noindex', async ({ page }) => {
    for (const path of ['/admin/laptops', '/admin/quality', '/admin/demand', '/admin/ai-usage']) {
      const response = await fetch(`http://127.0.0.1:18080${path}`, { redirect: 'manual' });
      expect(response.status, path).toBe(401);
    }
    await page.goto('/admin/quality');
    await expect(page.locator('meta[name=robots]')).toHaveAttribute('content', /noindex/);
  });
});
