const { test, expect } = require('@playwright/test');
const {layout,visual} = require('./layout');

test.use({trace:'off'});

test('catalog: discovery, canonical URL and dated affiliate prices', async ({page}, info) => {
  await page.goto('/');
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href','https://laptopgg.com/');
  await expect(page.getByRole('heading',{level:1})).toContainText('노트북 찾기');
  await expect(page.locator('.collection-heading .plain-link')).toHaveText('전체 보기 →');
  async function checkCatalogImages() {
    const cards = page.locator('.catalog-card');
    const images = cards.locator('img');
    await expect(cards.locator('img[alt=""]')).toHaveCount(3); // Adjacent title names the same link.
    await expect(images.first()).toHaveAttribute('loading','eager');
    await expect(images.first()).toHaveAttribute('fetchpriority','high');
    await expect(cards.locator('img[loading=lazy]:not([fetchpriority=high])')).toHaveCount(2);
    await expect(cards.first().getByRole('link')).toHaveAccessibleName(/도감 노트북 29/);
  }
  await checkCatalogImages();
  await layout(page);
  if ([360,1440].includes(info.project.use.viewport.width)) await visual(page, info, 'home');
  // Large fallback system fonts on a small phone must not break the wordmark or nav labels.
  if (info.project.use.viewport.width === 360) {
    await page.setViewportSize({width:320, height:800});
    await page.addStyleTag({content:'.site-brand-mark {font-size:1.6rem;}'});
    for (const label of await page.locator('.site-brand-mark, .main-nav a').all()) {
      const lines = await label.evaluate(el => { const range = document.createRange(); range.selectNodeContents(el); return range.getClientRects().length; });
      expect(lines).toBe(1);
    }
    const header = page.locator('.site-header');
    expect(await header.evaluate(el => el.scrollWidth)).toBeLessThanOrEqual(320);
  }
  await page.getByRole('link',{name:'전체 모델 보기',exact:true}).click();
  await expect(page.locator('.directory-head .section-lead')).toHaveCount(0);
  await checkCatalogImages();
  await page.getByRole('link',{name:'문서·학습',exact:true}).click();
  await expect(page).toHaveURL(/category=OFFICE_STUDY/);
  await expect(page.getByRole('link',{name:'문서·학습',exact:true})).toHaveAttribute('aria-current','page');
  await layout(page);
  await page.getByRole('link',{name:'전체',exact:true}).click();
  await expect(page.locator('.catalog-card').first()).toContainText('29');
  await page.locator('.catalog-card a').first().click();
  const data=JSON.parse(await page.locator('script[type="application/ld+json"]').textContent());
  expect(data.name).toBe(await page.locator('h1').innerText());
  expect(data.offers).toBeUndefined();
  await expect(page.locator('.detail-price')).toHaveText('1,000,000원');
  await expect(page.locator('.field-note time')).toHaveText('2026-10-01');
  await expect(page.getByRole('link',{name:'쿠팡에서 보기'})).toHaveAttribute('rel',/sponsored/);
  expect(data.aggregateRating).toBeUndefined();
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href','https://laptopgg.com/laptops/29');
  expect((await page.request.get('/laptops?page=9999')).status()).toBe(404);
});

test.describe('admin UI',()=>{
  test.use({httpCredentials:{username:'fixture-admin',password:process.env.UI_TEST_ADMIN_PASSWORD,origin:'http://127.0.0.1:18080'}});
  test('inventory: active list, image, search scope, detail and editor',async({page},info)=>{
    await page.goto('/admin/laptops');
    await expect(page.locator('tbody tr')).toHaveCount(3);
    await expect(page.locator('meta[name=robots]')).toHaveAttribute('content',/noindex/);
    const first=page.locator('tbody tr').first();
    await expect(first.locator('img')).toHaveAttribute('src','/ui/laptop.svg');
    await layout(page);
    if ([360,1440].includes(info.project.use.viewport.width)) await visual(page, info, 'admin-list');
    page.once('dialog', dialog => dialog.dismiss());
    await first.getByRole('button', {name:'노출 중단'}).click();
    await expect(page.locator('tbody tr')).toHaveCount(3);
    await first.locator('.admin-product a').click();
    await expect(page.locator('h1')).toHaveText('도감 노트북 29');
    await expect(page.locator('.detail-media-stage img')).toHaveAttribute('src','/ui/laptop.svg');
    await page.getByRole('link',{name:'화면 색 사양 수정'}).click();
    await expect(page.getByLabel('색역 (표준과 원문 수치)')).toBeVisible();
    await expect(page.getByLabel('색 정확도 (ΔE)',{exact:true})).toBeVisible();
    await expect(page.locator('#price')).toHaveCount(0);
    await layout(page);
    await page.getByRole('link',{name:'상품 상세'}).click();
    await page.getByRole('link',{name:'상품 수정'}).click();
    await expect(page.locator('#price')).toHaveValue('1000000');
    await page.locator('#imageUrl').fill(''); await page.locator('#imageUrl').press('Tab');
    await expect(page.locator('.edit-preview img')).toHaveAttribute('src','/image-placeholder.svg');
    await page.goto('/admin/laptops?scope=all&q=테스트%20노트북%2026');
    await expect(page.locator('tbody tr')).toHaveCount(1);
    await expect(page.locator('tbody img')).toHaveAttribute('src','/image-placeholder.svg');
  });
});
