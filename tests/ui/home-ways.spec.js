const { test, expect } = require('@playwright/test');
const { layout } = require('./layout');
const path = require('node:path');

test.use({ trace: 'off' });
test.beforeEach(async ({ context }) => {
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort());
});

test('home ways: mouse, keyboard, copy boundaries and review screens', async ({ page }, info) => {
  await page.goto('/');
  const ai = page.locator('#home-ai');
  const curator = page.locator('#home-curator');
  const sentence = page.locator('#needs-text');
  const content = page.getByLabel('본문', { exact: true });
  await expect(ai).toBeChecked();
  await layout(page);
  await page.screenshot({ path: path.resolve('output/ui/home-ways/ai-' + info.project.name + '.png'), fullPage: true });
  await sentence.fill('매일 들고 다닐 노트북을 찾고 있어요.');
  await page.locator('[for=home-curator]').click();
  await expect(curator).toBeChecked();
  await expect(content).toHaveValue('매일 들고 다닐 노트북을 찾고 있어요.');
  await expect(sentence).toBeHidden();
  await expect(page.locator('.board-public')).toHaveText('글과 답글은 누구나 볼 수 있어요.');
  await layout(page);
  await page.screenshot({ path: path.resolve('output/ui/home-ways/curator-' + info.project.name + '.png'), fullPage: true });
  const lines = await page.locator('.way b, .way small, .home-curator button').evaluateAll(nodes => nodes.map(node => {
    const range = document.createRange(); range.selectNodeContents(node);
    return range.getClientRects().length;
  }));
  expect(lines).toEqual([1, 1, 1, 1, 1]);
  await curator.focus();
  await page.keyboard.press('ArrowLeft');
  await expect(ai).toBeChecked();
  await expect(ai).toBeFocused();
  await page.keyboard.press('Tab');
  await page.keyboard.press('Shift+Tab');
  await expect(ai).toBeFocused();
  expect(await ai.evaluate(node => getComputedStyle(node.nextElementSibling).outlineStyle)).toBe('solid');
  await sentence.fill('AI에 적어 둔 내용');
  await ai.focus();
  await page.keyboard.press('ArrowRight');
  await expect(content).toHaveValue('매일 들고 다닐 노트북을 찾고 있어요.');
  await content.fill('큐레이터에 적어 둔 내용');
  await page.locator('[for=home-ai]').click();
  await expect(sentence).toHaveValue('AI에 적어 둔 내용');
  await sentence.fill('');
  await page.locator('[for=home-curator]').click();
  await content.fill('가'.repeat(501));
  await page.locator('[for=home-ai]').click();
  await expect(sentence).toHaveValue('');
  await page.locator('[for=home-curator]').click();
  await content.fill('가'.repeat(500));
  await page.locator('[for=home-ai]').click();
  await expect(sentence).toHaveValue('가'.repeat(500));
});

test('home ways: curator posts to the real local database and opens thread', async ({ page }, info) => {
  await page.goto('/');
  await page.locator('[for=home-curator]').click();
  const title = '홈 합성 문의 ' + info.project.name;
  await page.getByLabel('제목', { exact: true }).fill(title);
  await page.getByLabel('본문', { exact: true }).fill('수업과 문서 작업에 사용할 노트북이 필요해요.');
  await page.getByLabel('비밀번호', { exact: true }).fill(require('node:crypto').randomBytes(24).toString('hex'));
  await page.getByRole('button', { name: '큐레이터에게 물어보기' }).click();
  await expect(page).toHaveURL(/\/questions\/\d+$/);
  await expect(page.locator('h1')).toHaveText(title);
  await expect(page.locator('.thread-text').first()).toHaveText('수업과 문서 작업에 사용할 노트북이 필요해요.');
  await page.reload();
  await expect(page.locator('h1')).toHaveText(title);
});

test('home ways: session storage records submission and storage failure still submits', async ({ page }) => {
  await page.goto('/');
  await page.locator('#needs-text').fill('가짜AI:예산빼기');
  await page.getByRole('button', { name: 'AI 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  expect(await page.evaluate(() => sessionStorage.getItem('laptopgg.needs-text'))).toBe('가짜AI:예산빼기');
  await page.goBack();
  await expect(page.locator('#needs-text')).toHaveValue('가짜AI:예산빼기');
  await page.evaluate(() => { Storage.prototype.setItem = () => { throw new Error('storage unavailable'); }; });
  await page.locator('#needs-text').fill('가짜AI:실패');
  await page.getByRole('button', { name: 'AI 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  expect(page.url()).toContain('failed=interpret');
});

test.describe('home ways without JavaScript', () => {
  test.use({ javaScriptEnabled: false });
  test('CSS radio switching works with mouse and keyboard', async ({ page }) => {
    await page.goto('/');
    await expect(page.locator('.interpret-form')).toBeVisible();
    await page.locator('[for=home-curator]').click();
    await expect(page.locator('.board-form')).toBeVisible();
    await expect(page.locator('.interpret-form')).toBeHidden();
    await page.locator('#home-curator').focus();
    await page.keyboard.press('ArrowLeft');
    await expect(page.locator('#home-ai')).toBeChecked();
    await expect(page.locator('.interpret-form')).toBeVisible();
    await expect(page.locator('.board-form')).toBeHidden();
    await layout(page);
  });
});
