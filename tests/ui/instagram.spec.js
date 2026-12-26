const {test,expect}=require('@playwright/test');
const {layout}=require('./layout');
test('instagram: stable bio link retains post positions and only links to public product details',async({page})=>{
  await page.goto('/instagram#design-fixture');
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href','https://laptopgg.com/instagram');
  await expect(page.locator('h1')).toHaveText('인스타에서 본 노트북');
  await expect(page.locator('.ig-intro .section-lead')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('@IT.MUNG 게시물에서 소개한 노트북을 게시물 순서대로 모았어요.');
  const section=page.locator('#design-fixture');
  await expect(section.locator('h2')).toHaveText('디자인과 노트북 테스트');
  await expect(section.locator('li')).toHaveCount(3);
  await expect(section.locator('.ig-product').first()).toHaveAttribute('href','/laptops/28');
  await expect(section.locator('li').nth(1)).toHaveText('2번 제품은 현재 공개되지 않습니다.');
  await expect(section.locator('li').nth(1).locator('a,img')).toHaveCount(0);
  await expect(section.locator('li').last().locator('a')).toHaveAttribute('href','/laptops/29');
  await expect(section.locator('.ig-price')).toHaveCount(2); // last verified price, with date
  await expect(section.locator('.catalog-image img')).toHaveCount(2);
  await expect(page.locator('.ig-disclosure')).toContainText('쿠팡 파트너스');
  const cta = section.locator('.ig-cta').first();
  await expect(cta).toHaveText('제품 상세 보기 →');
  await expect(cta).toHaveClass(/secondary-button/);
  expect(await cta.evaluate(node => getComputedStyle(node).textDecorationLine)).toBe('none');
  await layout(page);
  await section.locator('.ig-product').first().click();
  await expect(page).toHaveURL(/\/laptops\/28$/);
});
