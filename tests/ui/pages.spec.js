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

test.beforeEach(async ({ context }) => {
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1'
    ? route.continue() : route.abort());
});

test('home: category entries replace example buttons and show start prices', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 필요하세요?');
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  await expect(textarea).toHaveAttribute('placeholder',
    '예) 개발자예요. 램 32GB에 1.5kg 이하, 예산은 180만원이에요');
  await expect(page.locator('[data-example-text]')).toHaveCount(0);
  await expect(page.locator('.examples')).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '쓰는 일로 바로 고르기' })).toBeVisible();
  const categoryLinks = page.locator('.cats .cat');
  await expect(categoryLinks).toHaveCount(12);
  await expect(categoryLinks.nth(0)).toContainText('대학생 과제');
  await expect(categoryLinks.nth(2)).toContainText('이동 많은 직장인');
  await expect(categoryLinks.nth(11)).toContainText('직접 고를게요');
  await expect(page.locator('.cats a[href="/recommends/ask?category=COMMUTER"]')).toBeVisible();
  await expect(page.locator('.cats a[href="/recommends"]')).toContainText('직접 고를게요');
  const prices = await page.locator('.cats .cat small').allTextContents();
  expect(prices.some(text => /^\d+만원부터$/.test(text))).toBe(true);
  await expect(page.locator('.site-header')).toHaveCSS('background-color', 'rgb(255, 221, 51)');
  await expect(page.locator('.seen')).toBeVisible();
  await expect(page.locator('.recent-item')).toHaveCount(4);
  await expect(page.locator('.site-footer')).toContainText('쿠팡 파트너스 활동');
  await layout(page);
  expect(errors).toEqual([]);
});

test('home: narrow category cards keep the longest label on one line', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  for (const width of [360, 380]) {
    await page.setViewportSize({ width, height: 800 });
    await page.goto('/');
    const metrics = await page.evaluate(() => {
      const card = [...document.querySelectorAll('.cat')].find(node => node.textContent.includes('이동 많은 직장인'));
      const strong = card.querySelector('strong');
      const rect = card.getBoundingClientRect();
      const textRect = strong.getBoundingClientRect();
      const lineHeight = parseFloat(getComputedStyle(strong).lineHeight) || parseFloat(getComputedStyle(strong).fontSize) * 1.3;
      return { height: rect.height, textHeight: textRect.height, lineHeight, fontSize: getComputedStyle(strong).fontSize };
    });
    expect(metrics.textHeight, `width ${width}`).toBeLessThan(metrics.lineHeight * 1.35);
    expect(metrics.fontSize).toBe('14px');
  }
});

test('question card: budget card shows the chosen category badge', async ({ page }) => {
  await page.goto('/recommends/ask?category=DEVELOPER');
  await expect(page.locator('.card-category')).toHaveText('개발');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
});

test('result: desktop header spans full width and two cards are 550px wide', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 1440) return;
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto('/recommends/result?category=OFFICE&budget=1500000');
  await expect(page.locator('.picks .pick')).toHaveCount(2);
  const metrics = await page.evaluate(() => {
    const result = document.querySelector('.result-in').getBoundingClientRect();
    const top = document.querySelector('.result-top').getBoundingClientRect();
    const cards = [...document.querySelectorAll('.picks .pick')].map(card => card.getBoundingClientRect().width);
    return { resultWidth: result.width, topLeft: top.left, topWidth: top.width, cards };
  });
  expect(Math.abs(metrics.topWidth - metrics.resultWidth)).toBeLessThanOrEqual(1);
  expect(metrics.topLeft).toBeGreaterThanOrEqual(79);
  expect(metrics.cards).toHaveLength(2);
  for (const width of metrics.cards) expect(Math.abs(width - 550)).toBeLessThanOrEqual(1);

  await page.goto('/recommends/result?category=OFFICE&budget=100000');
  const emptyTop = await page.evaluate(() => {
    const result = document.querySelector('.result-in').getBoundingClientRect();
    return { resultWidth: result.width, topWidth: document.querySelector('.result-top').getBoundingClientRect().width };
  });
  expect(Math.abs(emptyTop.topWidth - emptyTop.resultWidth)).toBeLessThanOrEqual(1);
});

test('result: mobile top padding is 24px and base count has no inner space', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  await page.goto('/recommends/result?category=OFFICE&budget=1500000');
  const metrics = await page.evaluate(() => ({
    paddingTop: getComputedStyle(document.querySelector('.result')).paddingTop,
    innerMarginTop: getComputedStyle(document.querySelector('.result-in')).marginTop,
    summary: document.querySelector('details.base summary').textContent.trim(),
  }));
  expect(metrics.paddingTop).toBe('24px');
  expect(metrics.innerMarginTop).toBe('0px');
  expect(metrics.summary).toMatch(/^기본 조건 \d+개$/);
});

test('flow: home category to budget question card to result', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.locator('.cat').filter({ hasText: '이동 많은 직장인' }).click();
  await expect(page).toHaveURL(/\/recommends\/ask\?category=COMMUTER$/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  const choices = page.locator('.ask .choice');
  await expect(page.locator('.card-choices .choice')).toHaveCount(4);
  await expect(choices.first()).toContainText('90만원');
  await choices.first().click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('category=COMMUTER');
  expect(page.url()).toContain('budget=900000');
  await expect(page.locator('.cond-cat').first()).toContainText('이동 많은 직장인');
  await expect(page.locator('.result-top ul[aria-label="추천에 쓴 조건"]')).toContainText('90만원 이하');
  await expect(page.locator('.pick').first()).toBeVisible();
  await layout(page);
  expect(errors).toEqual([]);
});

test('flow: sentence to result with unmatched one-time message and no raw sentence in URL', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const sentence = '가짜AI:완료';
  await page.getByLabel('원하는 노트북', { exact: true }).fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('category=STUDENT');
  expect(page.url()).toContain('budget=1200000');
  expect(page.url()).toContain('set=weight:MUST:1.3');
  expect(page.url()).not.toContain('가짜AI');
  expect(page.url()).not.toContain('터치');
  await expect(page.locator('.result-top')).toContainText('대학생 과제');
  await expect(page.locator('.result-top')).toContainText('120만원 이하');
  await expect(page.locator('.result-top')).toContainText('1.3kg 이하');
  await expect(page.locator('.miss')).toHaveText('「터치」는 아직 반영하지 못했어요.');
  await expect(page.locator('.result-shell')).not.toContainText('티어');
  await expect(page.locator('.result-shell')).not.toContainText('등급');
  await expect(page.locator('.pick')).not.toHaveCount(0);
  const currentUrl = page.url();
  await page.goto(currentUrl);
  await expect(page.locator('.miss')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('flow: sentence missing budget asks budget card and keeps changes', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.getByLabel('원하는 노트북', { exact: true }).fill('가짜AI:예산빼기');
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  expect(page.url()).toContain('category=STUDENT');
  expect(page.url()).toContain('set=weight:MUST:1.3');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await page.locator('.ask .choice').first().click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('category=STUDENT');
  expect(page.url()).toContain('budget=900000');
  expect(page.url()).toContain('set=weight:MUST:1.3');
  await expect(page.locator('.cond-cat').first()).toContainText('대학생 과제');
  await layout(page);
  expect(errors).toEqual([]);
});

test('flow: failed sentence asks category with notice', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.getByLabel('원하는 노트북', { exact: true }).fill('가짜AI:실패');
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  expect(page.url()).toContain('failed=interpret');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('주로 무엇을 하세요?');
  await expect(page.locator('.card-notice')).toHaveText('문장을 읽지 못했어요. 쓰는 일을 골라 주세요.');
  await expect(page.locator('.card-choice')).toHaveCount(11);
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: conditions, fold, remove and edit links', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?category=COMMUTER&budget=1500000&set=weight:MUST:1.3&set=asTier:MUST:2');
  await expect(page.locator('.result-title')).toHaveText('추천 결과');
  const top = page.locator('.result-top .conds2').first();
  await expect(top).toContainText('이동 많은 직장인');
  await expect(top).toContainText('150만원 이하');
  await expect(top).toContainText('1.3kg 이하 꼭');
  await expect(top).toContainText('AS 편한 제조사 꼭');
  const details = page.locator('details.base');
  await expect(details).toContainText('기본 조건');
  await details.locator('summary').click();
  await expect(details.locator('.cond-base')).not.toHaveCount(0);
  const remove = page.getByRole('link', { name: '1.3kg 이하 꼭 빼기' });
  await expect(remove).toHaveAttribute('href', /set=weight:OFF/);
  await remove.click();
  await expect(page).toHaveURL(/set=weight:OFF/);
  await expect(page.locator('.result-top .conds2').first()).not.toContainText('1.3kg 이하');
  await expect(page.locator('.result-shell')).not.toContainText('티어');
  await layout(page);
  expect(errors).toEqual([]);
});

test('picker: category change keeps user-changed fields and resets others', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends?category=COMMUTER&budget=1500000&set=weight:MUST:1.3');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('조건 고르기');
  await expect(page.locator('.tpl .card')).toHaveCount(5);
  await expect(page.locator('#field-weight select[name="must_weight"]')).toHaveValue('1.3');
  await expect(page.locator('#field-battery select[name="want_battery"]')).toHaveValue('65');
  await page.getByRole('radio', { name: '대학생 과제' }).check();
  await expect(page.locator('#field-weight select[name="must_weight"]')).toHaveValue('1.3');
  await expect(page.locator('#field-battery select[name="want_battery"]')).toHaveValue('55');
  await expect(page.locator('#field-weight')).toContainText('무게');
  await page.getByRole('button', { name: '노트북 추천 받기' }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('category=STUDENT');
  expect(page.url()).toContain('budget=1500000');
  expect(page.url()).toContain('set=weight:MUST:1.3');
  expect(page.url()).not.toContain('battery');
  await expect(page.locator('.cond-cat').first()).toContainText('대학생 과제');
  await layout(page);
  expect(errors).toEqual([]);
});

test('legacy result address redirects 303 to canonical new condition address', async ({ page }) => {
  const response = await page.request.get(
    '/recommends/result?budget=950000&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED', { maxRedirects: 0 });
  expect(response.status()).toBe(303);
  const location = response.headers().location;
  expect(location).toContain('/recommends/result?');
  expect(location).toContain('category=OFFICE');
  expect(location).toContain('budget=950000');
  expect(location).toContain('set=carry:MUST:HOME');
  expect(location).not.toContain('purpose=');
  await page.goto('/recommends/result?budget=950000&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page).toHaveURL(/category=OFFICE/);
  await expect(page.locator('.result-title')).toHaveText('추천 결과');
});

test('home: waiting card appears immediately with the sentence', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.evaluate(() => {
    window.__delaySubmit = true;
    document.querySelector('.interpret-form').addEventListener('submit', event => {
      if (window.__delaySubmit) event.preventDefault();
    });
  });
  const band = page.locator('.stage-band');
  const beforeBand = await band.boundingBox();
  const sentence = '대학생이고 <b>매일</b> 통학해요. 예산은 120만원이에요.';
  await page.locator('#needs-text').fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page.locator('[data-waiting]')).toBeVisible();
  await expect(page.locator('[data-home-title]')).toHaveText('AI가 문장을 읽고 있어요');
  await expect(page.locator('[data-waiting-sentence]')).toHaveText(sentence);
  await expect(page.locator('[data-waiting-sentence] b')).toHaveCount(0);
  await expect(page.locator('[data-interpret-status]')).toHaveText('AI가 문장을 읽고 있어요');
  const afterBand = await band.boundingBox();
  expect(Math.abs(afterBand.height - beforeBand.height)).toBeLessThanOrEqual(1);
  await page.evaluate(() => {
    window.__delaySubmit = false;
    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }));
  });
  await expect(page.locator('[data-waiting]')).toBeHidden();
  expect(errors).toEqual([]);
});

test('layout: no 360px horizontal overflow across key pages', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  const routes = [
    '/', '/recommends', '/recommends?category=COMMUTER&budget=1500000&set=weight:MUST:1.3',
    '/recommends/ask', '/recommends/ask?category=STUDENT',
    '/recommends/result?category=COMMUTER&budget=1500000&set=weight:MUST:1.3&set=asTier:MUST:2',
    '/recommends/result?category=OFFICE&budget=100000',
    '/recommends/result?category=NOPE&budget=0',
    '/laptops', '/laptops/4', '/compare?ids=4&ids=5', '/instagram',
  ];
  for (const path of routes) {
    await page.goto(path);
    await page.evaluate(() => document.fonts.ready);
    const widths = await page.evaluate(() => ({ scroll: document.documentElement.scrollWidth, viewport: innerWidth }));
    expect(widths.scroll, path).toBeLessThanOrEqual(widths.viewport);
  }
  expect(errors).toEqual([]);
});

test('picker: processing indicator recovers after 15 seconds or pageshow', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/recommends?category=COMMUTER&budget=1500000');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.locator('.needs-form, [data-needs-form]').evaluate(form => {
    form.addEventListener('submit', event => event.preventDefault());
  });
  const submit = page.locator('[data-submit-button]');
  const label = submit.locator('[data-submit-label]');
  const spin = submit.locator('.spin');
  await submit.evaluate(node => node.click());
  await expect(spin).toBeVisible();
  await expect(label).toHaveText('노트북을 찾고 있어요');
  await expect(submit).toHaveAttribute('aria-disabled', 'true');
  await page.clock.fastForward(15000);
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('노트북 추천 받기');
  await page.locator('[data-needs-form]').evaluate(form => form.requestSubmit());
  await expect(spin).toBeVisible();
  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(spin).toBeHidden();
  expect(errors).toEqual([]);
});

test.describe('without JavaScript', () => {
  test.use({ javaScriptEnabled: false });

  test('direct condition picker still submits and produces result', async ({ page }) => {
    await page.goto('/recommends');
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('조건 고르기');
    await page.getByRole('radio', { name: '대학생 과제' }).check();
    await page.getByLabel('예산', { exact: false }).fill('90');
    await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
    await expect(page).toHaveURL(/\/recommends\/result\?/);
    expect(page.url()).toContain('category=STUDENT');
    expect(page.url()).toContain('budget=900000');
    await expect(page.locator('.pick')).not.toHaveCount(0);
    await layout(page);
  });
});
