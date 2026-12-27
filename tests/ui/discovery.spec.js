const { test, expect } = require('@playwright/test');
const { layout } = require('./layout');

test.use({ trace: 'off' });

test('catalog: discovery, canonical URL and dated affiliate prices', async ({ page }, info) => {
  await page.goto('/');
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href', 'https://laptopgg.com/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 필요하세요?');
  await expect(page.locator('.recent-item')).toHaveCount(4);
  await page.getByRole('link', { name: '노트북 도감', exact: true }).click();
  await expect(page).toHaveURL(/\/laptops$/);
  async function checkCatalogImages() {
    const cards = page.locator('.catalog-card');
    const images = cards.locator('img');
    await expect(images).toHaveCount(await cards.count());
    await expect(cards.locator('img[alt=""]')).toHaveCount(await cards.count()); // Adjacent title names the same link.
    await expect(images.first()).toHaveAttribute('loading', 'eager');
    await expect(images.first()).toHaveAttribute('fetchpriority', 'high');
    await expect(cards.locator('img[loading=lazy]:not([fetchpriority=high])')).toHaveCount((await cards.count()) - 1);
    await expect(cards.first().getByRole('link')).toHaveAccessibleName(/도감 노트북 29/);
  }
  await checkCatalogImages();
  await layout(page);
  // Large fallback system fonts on a small phone must not break the wordmark or nav labels.
  if (info.project.use.viewport.width === 360) {
    await page.setViewportSize({ width: 320, height: 800 });
    for (const label of await page.locator('.site-brand-mark, .site-nav a').all()) {
      const lines = await label.evaluate(el => { const range = document.createRange(); range.selectNodeContents(el); return range.getClientRects().length; });
      expect(lines).toBe(1);
    }
    const header = page.locator('.site-header');
    expect(await header.evaluate(el => el.scrollWidth)).toBeLessThanOrEqual(320);
    await page.setViewportSize({ width: 360, height: 800 });
  }
  await page.getByRole('link', { name: '문서·강의', exact: true }).click();
  await expect(page).toHaveURL(/category=DOCUMENT/);
  await expect(page.getByRole('link', { name: /^문서·강의 \d+$/ })).toHaveAttribute('aria-current', 'page');
  await layout(page);
  await page.getByRole('link', { name: '전체', exact: true }).click();
  await expect(page.locator('.catalog-card').first()).toContainText('29');
  await page.locator('.catalog-card a').first().click();
  await expect(page).toHaveTitle('도감 노트북 29 사양·확인 가격 | LaptopGG');
  await expect(page.locator('meta[name="description"]')).toHaveAttribute('content',
    '도감 노트북 29 · Core Ultra 5 · 메모리 16GB · 저장공간 512GB');
  await expect(page.locator('script[type="application/ld+json"]')).toHaveCount(0);
  await expect(page.locator('.detail-price')).toHaveText('1,000,000원');
  await expect(page.locator('.field-note time')).toHaveText('10월 1일 확인');
  await expect(page.locator('.field-note time')).toHaveAttribute('datetime', '2026-10-01');
  await expect(page.locator('.price-stale-note'))
    .toHaveText('가격을 확인한 지 48시간이 넘었어요. 현재 가격과 다를 수 있어요.');
  await expect(page.getByRole('link', { name: '쿠팡에서 보기' })).toHaveCount(0);
  await expect(page.locator('.detail-actions .unavailable-reason'))
    .toHaveText('최근에 확인한 가격이 없어 다시 확인하는 중이에요.');
  await expect(page.locator('.detail-sticky-bar')).toHaveCount(0);
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href', 'https://laptopgg.com/laptops/29');
  expect((await page.request.get('/laptops?page=9999')).status()).toBe(404);
});

test.describe('admin UI', () => {
  test.use({ httpCredentials: { username: 'fixture-admin', password: process.env.UI_TEST_ADMIN_PASSWORD, origin: 'http://127.0.0.1:18080' } });
  test('inventory: active list, image, search scope, detail and editor', async ({ page }) => {
    await page.goto('/admin/laptops');
    const rows = page.locator('tbody tr');
    await expect(rows.first()).toBeVisible();
    await expect(rows.first()).toContainText('도감 노트북 29');
    await expect(page.locator('meta[name=robots]')).toHaveAttribute('content', /noindex/);
    const first = rows.first();
    await expect(first.locator('img')).toHaveAttribute('src', '/ui/laptop.svg');
    await layout(page);
    page.once('dialog', dialog => dialog.dismiss());
    await first.getByRole('button', { name: '노출 중단' }).click();
    await expect(first).toBeVisible();
    await first.locator('.admin-product a').click();
    await expect(page.locator('h1')).toHaveText('도감 노트북 29');
    await expect(page.locator('.detail-media-stage img')).toHaveAttribute('src', '/ui/laptop.svg');
    await page.getByRole('link', { name: '화면 색 사양 수정' }).click();
    await expect(page.getByLabel('색역 (표준과 원문 수치)')).toBeVisible();
    await expect(page.getByLabel('색 정확도 (ΔE)', { exact: true })).toBeVisible();
    await expect(page.locator('#price')).toHaveCount(0);
    await layout(page);
    await page.getByRole('link', { name: '상품 상세' }).click();
    await page.getByRole('link', { name: '상품 수정' }).click();
    await expect(page.locator('#price')).toHaveValue('1000000');
    await page.locator('#imageUrl').fill('');
    await page.locator('#imageUrl').press('Tab');
    await expect(page.locator('.edit-preview img')).toHaveAttribute('src', '/image-placeholder.svg');
    await page.goto('/admin/laptops?scope=all&q=테스트%20노트북%2026');
    await expect(page.locator('tbody tr')).toHaveCount(1);
    await expect(page.locator('tbody img')).toHaveAttribute('src', '/image-placeholder.svg');
  });
});
