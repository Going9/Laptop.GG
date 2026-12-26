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
  // Every page is real server-rendered HTML. Block unplanned external browser traffic.
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1'
    ? route.continue() : route.abort());
});

test('home: entry points, examples, criteria and recent items', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await expect(page.locator('link[rel=canonical]')).toHaveAttribute('href', 'https://laptopgg.com/');
  await expect(page).toHaveTitle('Laptop.GG · 나에게 맞는 노트북 추천');
  await expect(page.locator('meta[name="description"]')).toHaveAttribute('content',
    '하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.');
  await expect(page.locator('meta[property="og:title"]')).toHaveAttribute('content',
    'Laptop.GG · 나에게 맞는 노트북 추천');
  await expect(page.locator('meta[property="og:description"]')).toHaveAttribute('content',
    '하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 필요하세요?');
  await expect(page.locator('.home-lead')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText(
    '하는 일과 예산을 적으면 맞는 노트북과 감수할 점을 알려 드려요.');
  const label = page.locator('label[for="needs-text"]');
  await expect(label).toHaveClass(/\bsr-only\b/);
  await expect(label).toHaveText('원하는 노트북');
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  await expect(textarea).toHaveAttribute('maxlength', '500');
  await expect(textarea).toHaveAttribute('placeholder',
    '원하는 노트북을 적어 주세요. 하는 일과 예산, 들고 다니는지까지 적으면 좋아요.');
  await expect(page.getByRole('button', { name: '노트북 추천 받기', exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: '직접 고를게요', exact: true })).toHaveAttribute('href', '/recommends');
  const examples = page.locator('[data-example-text]');
  await expect(examples).toHaveCount(3);
  for (const example of await examples.all()) await expect(example).toBeVisible();
  const firstExample = await examples.first().getAttribute('data-example-text');
  await examples.first().click();
  await expect(textarea).toHaveValue(firstExample);
  await expect(page.locator('.privacy-note')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('이름이나 연락처는 적지 마세요');
  await expect(page.locator('#main-content')).not.toContainText('적은 문장은 저장하지 않아요');
  await expect(page.locator('#main-content')).not.toContainText('OpenAI');

  const brand = page.locator('.site-brand');
  await expect(brand).toContainText('Laptop.GG');
  await expect(page.locator('.site-nav a')).toHaveText(['추천받기', '구매 전 확인', '노트북 도감']);
  for (const link of await page.locator('.site-nav a').all()) {
    await expect(link).toHaveAttribute('href', /\/(recommends|check|laptops)$/);
  }
  const navTops = await page.locator('.site-nav a').evaluateAll(nodes =>
    nodes.map(node => Math.round(node.getBoundingClientRect().top)));
  expect(new Set(navTops).size).toBe(1);
  expect(await page.evaluate(() => getComputedStyle(document.querySelector('.brand-tag')).backgroundColor))
    .toBe('rgb(255, 221, 51)');

  // Second entry.
  await page.getByLabel('상품명이나 모델명').fill('테스트 노트북');
  await page.getByRole('button', { name: '사도 되는지 확인하기', exact: true }).click();
  await expect(page).toHaveURL(/\/check\?q=/);
  await page.goto('/');
  await expect(page.locator('.home-criteria')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('추천 기준');
  await expect(page.locator('#main-content')).not.toContainText('48시간 안에 가격을 확인한 제품만 추천해요.');
  await expect(page.locator('#main-content')).not.toContainText('확인하지 못한 사양은 모른다고 알려 드려요.');
  await expect(page.getByRole('heading', { name: '가격 부담이 적은 노트북', exact: true })).toBeVisible();
  const recent = page.locator('.recent-item');
  await expect(recent).toHaveCount(4);
  for (const item of await recent.all()) {
    await expect(item.locator('[data-product-image]')).toHaveCount(1);
    await expect(item.locator('.recent-name')).not.toBeEmpty();
    await expect(item.locator('.price-tag-amount')).toHaveText(/원$/);
    await expect(item.locator('.price-tag-date')).toContainText('확인');
  }
  const recentPrices = (await page.locator('.recent-item .price-tag-amount').allTextContents())
    .map(text => Number(text.replace(/[^\d]/g, '')));
  expect(recentPrices).toEqual([...recentPrices].sort((a, b) => a - b));
  expect(await page.locator('.recent-item .price-tag').first().evaluate(node =>
    getComputedStyle(node).backgroundColor)).toBe('rgb(255, 221, 51)');
  await expect(page.getByRole('link', { name: '노트북 도감 보기', exact: true })).toHaveAttribute('href', '/laptops');
  await expect(page.locator('.site-footer')).toContainText(
    '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await expect(page.locator('.site-footer')).toContainText('수수료는 추천 순서에 쓰지 않아요.');
  await expect(page.locator('.site-footer')).not.toContainText(
    '노트북을 사기 전에 조건과 가격을 확인하도록 도와드려요.');
  await expect(page.locator('.site-footer')).not.toContainText(
    '가격과 재고는 바뀔 수 있으니 구매 전 판매 페이지에서 확인하세요.');
  await expect(page.getByRole('link', { name: '인스타그램 모음', exact: true })).toHaveAttribute('href', '/instagram');
  await layout(page);
  expect(errors).toEqual([]);
});

test('home: empty submit keeps focused input free of invalid red and form padding symmetric', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const symmetry = await page.evaluate(() => {
    const form = document.querySelector('.interpret-form');
    const textarea = document.querySelector('#needs-text');
    const style = getComputedStyle(form);
    const visibleChildren = [...form.children].filter(child => child.getClientRects().length
      && getComputedStyle(child).position !== 'absolute');
    const formBox = form.getBoundingClientRect();
    const first = textarea.getBoundingClientRect();
    const last = visibleChildren.at(-1).getBoundingClientRect();
    return {
      paddingTop: style.paddingTop,
      paddingBottom: style.paddingBottom,
      topGap: first.top - formBox.top,
      bottomGap: formBox.bottom - last.bottom,
    };
  });
  expect(symmetry.paddingTop).toBe(symmetry.paddingBottom);
  expect(Math.abs(symmetry.topGap - symmetry.bottomGap)).toBeLessThanOrEqual(1);

  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  const textarea = page.locator('#needs-text');
  await expect(textarea).toBeFocused();
  const focused = await textarea.evaluate(node => {
    const style = getComputedStyle(node);
    return {
      border: style.borderTopColor,
      outlineColor: style.outlineColor,
      outlineStyle: style.outlineStyle,
      outlineWidth: style.outlineWidth,
      invalid: node.matches(':user-invalid'),
    };
  });
  expect(focused.invalid).toBe(true);
  expect(focused.border).toBe('rgb(217, 222, 228)');
  expect(focused.outlineStyle).not.toBe('none');
  expect(focused.outlineWidth).toBe('3px');
  expect(focused.outlineColor).toBe('rgb(11, 92, 173)');

  await textarea.evaluate(node => node.blur());
  await expect.poll(() => textarea.evaluate(node => getComputedStyle(node).borderTopColor))
    .toBe('rgb(179, 38, 30)');
  await layout(page);
  expect(errors).toEqual([]);
});

test('flow: sentence input, interpreted confirmation and A+B result', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const sentence = '대학생이고 매일 통학해요. 가끔 롤도 하고 영상 편집도 배워 보고 싶어요. 예산은 120만원이에요.';
  await page.getByLabel('원하는 노트북', { exact: true }).fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\?/);
  expect(page.url()).toContain('from=text');
  expect(page.url()).not.toContain('통학');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('이렇게 이해했어요');
  await expect(page.locator('#main-content')).not.toContainText('맞는지 확인하고 고쳐 주세요.');
  await expect(page.locator('.summary-list')).toContainText('문서·강의');
  await expect(page.locator('.summary-list')).toContainText('최대 120만원');
  await expect(page.locator('.summary-list')).toContainText('매일 휴대');
  const summaryChips = await page.locator('.summary-list li').allTextContents();
  const purposeChip = summaryChips.findIndex(text => text.includes('문서·강의'));
  const carryChip = summaryChips.findIndex(text => text.includes('매일 휴대'));
  const budgetChip = summaryChips.findIndex(text => text.includes('최대 120만원'));
  expect(purposeChip).toBeGreaterThanOrEqual(0);
  expect(carryChip).toBeGreaterThan(purposeChip);
  expect(budgetChip).toBeGreaterThan(carryChip);
  const sectionOrder = await page.evaluate(() => [...document.querySelectorAll('.needs-form > fieldset, .needs-form > details')]
    .map(node => node.id || node.querySelector('legend')?.textContent.trim() || node.querySelector('summary')?.textContent.trim()));
  expect(sectionOrder).toEqual(['field-purpose', '함께 하는 일 (3개까지)', 'field-carry', 'field-budget', 'field-os', '조건 더 정하기']);
  await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('120');
  await expect(page.locator('input[name="purpose"][value="DOCUMENT"]')).toBeChecked();
  await expect(page.locator('input[name="also"][value="LIGHT_GAME"]')).toBeChecked();
  await expect(page.locator('input[name="also"][value="VIDEO_EDIT"]')).toBeChecked();
  await expect(page.locator('input[name="carry"][value="DAILY"]')).toBeChecked();
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  const askBadges = page.locator('.ask-badge');
  await expect(askBadges).toHaveCount(1);
  await expect(askBadges).toHaveText('답해 주세요');
  await expect(page.locator('#field-os')).toHaveClass(/needs-answer/);
  const jump = page.locator('.ask-jump-link');
  await expect(jump).toHaveAttribute('href', '#field-os');
  await expect(jump).toHaveText('운영체제부터 알려 주세요');
  await expect(page.locator('#field-os')).toHaveAttribute('tabindex', '-1');
  await layout(page);

  await page.getByRole('button', { name: '추천 결과 보기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  const condition = page.locator('.condition-line');
  await expect(condition).toHaveText('문서·강의, 영상 편집, 롤·발로란트 · 매일 휴대 · 120만원 · 윈도우');
  await expect(condition).not.toContainText('최대');
  await expect(condition).not.toContainText('포함');
  await expect(page.getByRole('link', { name: '조건 바꾸기', exact: true })).toHaveAttribute('href', /^\/recommends\?/);
  await expect(page.getByRole('heading', { name: 'A, 가장 경제적인 선택', exact: true })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'B, 더 낼 이유가 있는 대안', exact: true })).toBeVisible();
  await expect(page.locator('.pick-a .pick-letter')).toHaveText('A');
  await expect(page.locator('.pick-a .pick-letter')).toHaveAttribute('aria-hidden', 'true');
  await expect(page.locator('.pick-b .pick-letter')).toHaveText('B');
  await expect(page.locator('.pick-a .pick-name')).toHaveText('MSI 모던 A16 LE J1M-R7');
  await expect(page.locator('.pick-b .pick-name')).toHaveText('HP 옴니북 7 Aero 13-bg1043AU');
  await expect(page.locator('.pick-a .price-tag-amount')).toHaveText('840,000원');
  await expect(page.locator('.pick-b .price-tag-amount')).toHaveText('850,000원');
  await expect(page.locator('.pick-a .price-tag')).toContainText('가격 확인');
  await expect(page.locator('.pick-b .product-media img')).toHaveAttribute('src', '/image-placeholder.svg');
  await expect(page.locator('.pick-a .facts:not(.notes) .fact').filter({ hasText: '성능' })).toContainText('338H · Arc B370');
  await expect(page.locator('.pick-a .facts:not(.notes) .fact').filter({ hasText: '용량' })).toContainText('RAM 16GB · SSD 512GB');
  await expect(page.locator('.pick-a .facts:not(.notes) .fact').filter({ hasText: '본체' })).toContainText('14형 · 1.2kg · 윈도우 11 홈');
  await expect(page.locator('.pick-b .facts:not(.notes) .fact').filter({ hasText: '성능' })).toContainText('338H · Arc B370');
  await expect(page.locator('.pick-b .facts:not(.notes) .fact').filter({ hasText: '용량' })).toContainText('RAM 32GB · SSD 512GB');
  await expect(page.locator('.pick-b .facts:not(.notes) .fact').filter({ hasText: '본체' })).toContainText('16형 · 1.3kg · 윈도우 11 홈');
  for (const pick of ['.pick-a', '.pick-b']) {
    const fits = page.locator(`${pick} .fit-line li`);
    await expect(fits).toHaveCount(3);
    const fitTexts = (await fits.allTextContents()).map(text => text.trim().replace(/\s+/g, ' '));
    const parsedFits = fitTexts.map(text => {
      const match = text.match(/^(.+) (확인 필요|충분|가능|부족)$/);
      expect(match, text).not.toBeNull();
      return { label: match[1], verdict: match[2] };
    });
    expect(new Set(parsedFits.map(fit => fit.label))).toEqual(
      new Set(['문서·강의', '영상 편집', '롤·발로란트']));
    await expect(page.locator(`${pick} .fit-line .fit-mark`)).toHaveCount(3);
    await expect(page.locator(`${pick} .fit-line`)).not.toContainText('사진·디자인');
    await expect(page.locator(`${pick} .fit-line`)).not.toContainText('고사양 게임');
  }
  await expect(page.locator('.pick-a .pick-cautions')).toContainText('감수할 점');
  await expect(page.locator('.pick-a .pick-cautions')).toContainText('RAM을 나중에 못 늘려요.');
  await expect(page.locator('.pick-b .pick-cautions')).toContainText('RAM을 나중에 못 늘려요.');
  await expect(page.locator('.pick-a .pick-unknowns')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('확인하지 못한 점은 없어요');
  await expect(page.locator('.result-shell')).not.toContainText('감수할 점은 없어요');
  await expect(page.locator('.result-shell')).not.toContainText('윈도우가 포함되어 있어 바로 사용할 수 있어요');
  const shortReasons = new Set([
    '매일 들고 다니기 좋아요.', '가끔 들고 다니기 좋아요.', '여러 작업을 함께 하기 무난해요.',
    '저장 공간이 넉넉해요.', '색역이 넓어 사진 작업에 좋아요.', '배터리 용량이 넉넉해요.',
  ]);
  for (const pick of ['.pick-a', '.pick-b']) {
    const reasons = page.locator(`${pick} .pick-reasons li`);
    const reasonCount = await reasons.count();
    expect(reasonCount).toBeGreaterThanOrEqual(1);
    expect(reasonCount).toBeLessThanOrEqual(2);
    for (const text of await reasons.allTextContents()) {
      expect(shortReasons.has(text.trim()), text).toBe(true);
    }
    await expect(page.locator(`${pick} .pick-reasons`)).not.toContainText('윈도우가 포함되어 있어');
    await expect(page.locator(`${pick} .pick-reasons`)).not.toContainText('충분해요');
  }
  await expect(page.locator('.pick-b .delta-band')).toHaveCount(0);
  await expect(page.locator('.comparison-grid > .delta-band')).toHaveCount(1);
  await expect(page.locator('.comparison-grid > *')).toHaveCount(3);
  await expect(page.locator('.comparison-grid > .delta-band .delta-advice')).toHaveCount(1);
  await expect(page.locator('.delta-band')).toContainText('B는 10,000원 더 내면');
  await expect(page.locator('.delta-band')).toContainText('좋아져요');
  await expect(page.locator('.delta-band')).toContainText('나빠져요');
  await expect(page.locator('.delta-band')).toContainText('달라져요');
  await expect(page.locator('.delta-band')).toContainText('RAM 16 → 32GB');
  await expect(page.locator('.delta-band')).toContainText('무게 1.2 → 1.3kg');
  await expect(page.locator('.delta-band')).toContainText('화면 14 → 16형');
  await expect(page.locator('.delta-band')).not.toContainText('RAM이 16GB에서 32GB로 늘어요.');
  await expect(page.locator('.delta-advice')).toContainText(/A/);
  await expect(page.locator('.delta-advice')).toContainText(/B/);
  await expect(page.locator('.delta-advice')).not.toContainText('10,000원');
  expect(await page.locator('.delta-band').evaluate(node => getComputedStyle(node).backgroundColor))
    .toBe('rgb(255, 221, 51)');

  const buyLinks = page.locator('a[data-track-event="BUY_CLICK"]');
  await expect(buyLinks).toHaveCount(2);
  await expect(buyLinks).toHaveText(['쿠팡에서 가격 보기', '쿠팡에서 가격 보기']);
  for (const link of await buyLinks.all()) {
    await expect(link).toHaveAttribute('target', '_blank');
    await expect(link).toHaveAttribute('rel', 'nofollow sponsored noopener');
  }
  const topNote = page.locator('.top-note');
  await expect(topNote).toHaveCount(1);
  await expect(topNote).toHaveText('이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await expect(page.locator('.pick .affiliate-note')).toHaveCount(0);
  const noteBox = await topNote.boundingBox();
  for (const [card, slot] of [['.pick-a', 'A'], ['.pick-b', 'B']]) {
    const buy = page.locator(`${card} a[data-track-event="BUY_CLICK"]`);
    await expect(buy).toHaveAttribute('data-track-slot', slot);
    const buyBox = await buy.boundingBox();
    expect(noteBox.y).toBeLessThan(buyBox.y);
  }
  await expect(page.locator('.pick-a .buy-row .button-secondary')).toHaveText('자세히 보기');
  await expect(page.locator('.pick-a .buy-row .button-secondary')).toHaveAttribute('href',
    '/laptops/4?budget=120&purpose=DOCUMENT&also=VIDEO_EDIT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&priority=BALANCED');
  await expect(page.locator('.pick-b .buy-row .button-secondary')).toHaveText('자세히 보기');
  await expect(page.locator('.pick-b .buy-row .button-secondary')).toHaveAttribute('href',
    '/laptops/5?budget=120&purpose=DOCUMENT&also=VIDEO_EDIT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&priority=BALANCED');

  await expect(page.locator('.adjustments')).toHaveCount(0);
  expect(await page.locator('.pick-a .product-media').first().evaluate(node => getComputedStyle(node).backgroundColor))
    .toBe('rgb(255, 255, 255)');
  await expect(page.locator('.pick-b .pick-heading')).toContainText('더 낼 이유가 있는 대안');
  await expect(page.locator('.pick-a #a-reasons-title')).toHaveText('맞는 이유');
  await expect(page.locator('.pick-b #b-reasons-title')).toHaveText('맞는 이유');
  const deltaCost = page.locator('.delta-cost');
  const deltaStyle = await deltaCost.evaluate(node => ({
    fontSize: parseFloat(getComputedStyle(node).fontSize),
    fontWeight: Number(getComputedStyle(node).fontWeight),
    whiteSpace: getComputedStyle(node).whiteSpace,
  }));
  expect(deltaStyle.fontSize).toBeGreaterThanOrEqual(19.5);
  expect(deltaStyle.fontSize).toBeLessThanOrEqual(20.5);
  expect(deltaStyle.fontWeight).toBeGreaterThanOrEqual(800);
  expect(deltaStyle.whiteSpace).toBe('nowrap');
  const deltaLongFit = await deltaCost.evaluate(node => {
    const original = node.textContent;
    node.textContent = 'B는 1,250,000원 더 내면';
    const style = getComputedStyle(node);
    const result = {
      scrollWidth: node.scrollWidth, clientWidth: node.clientWidth,
      height: node.getBoundingClientRect().height, lineHeight: parseFloat(style.lineHeight),
    };
    node.textContent = original;
    return result;
  });
  expect(deltaLongFit.scrollWidth).toBeLessThanOrEqual(deltaLongFit.clientWidth + 1);
  expect(deltaLongFit.height).toBeLessThanOrEqual(deltaLongFit.lineHeight + 1);
  await expect(page.getByRole('button', { name: '결과 공유하기', exact: true })).toBeVisible();
  await expect(page.locator('.result-top [data-share-result]')).toHaveCount(0);
  const shareBox = await page.getByRole('button', { name: '결과 공유하기', exact: true }).boundingBox();
  const gridBox = await page.locator('.comparison-grid').boundingBox();
  expect(shareBox.y).toBeGreaterThanOrEqual(gridBox.y + gridBox.height - 1);
  const aBox = await page.locator('.pick-a').boundingBox();
  const bBox = await page.locator('.pick-b').boundingBox();
  const deltaBox = await page.locator('.delta-band').boundingBox();
  if (info.project.use.viewport.width === 360) {
    expect(deltaBox.y).toBeGreaterThanOrEqual(aBox.y + aBox.height - 1);
    expect(bBox.y).toBeGreaterThanOrEqual(deltaBox.y + deltaBox.height - 1);
    const firstScreen = await page.evaluate(() => {
      const selectors = [
        '.pick-a .pick-name', '.pick-a .price-tag-amount',
        '.pick-a .fit-line', '.pick-a .buy-row a[data-track-event="BUY_CLICK"]',
      ];
      return {
        scrollY: window.scrollY,
        boxes: selectors.map(selector => {
          const rect = document.querySelector(selector).getBoundingClientRect();
          return { selector, top: rect.top, bottom: rect.bottom };
        }),
      };
    });
    expect(firstScreen.scrollY).toBe(0);
    for (const box of firstScreen.boxes) {
      expect(box.top, box.selector).toBeGreaterThanOrEqual(0);
      expect(box.bottom, box.selector).toBeLessThanOrEqual(800);
    }
  } else {
    expect(Math.abs(aBox.y - bBox.y)).toBeLessThan(5);
    expect(bBox.x).toBeGreaterThanOrEqual(aBox.x + aBox.width - 1);
    expect(deltaBox.y).toBeGreaterThanOrEqual(Math.max(aBox.y + aBox.height, bBox.y + bBox.height) - 1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('form: presets, limits, details, keyboard and share/tracking', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 조건을 골라 주세요');
  await expect(page.locator('.form-heading .section-lead')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText(
    '예산과 하는 일, 들고 다니는 빈도를 알려 주시면 맞는 제품을 골라 드려요.');
  await expect(page.getByText('윈도우를 따로 사서 설치할게요', { exact: true })).toBeVisible();
  const budget = page.getByLabel('최대 예산 (만원)');
  await expect(budget).toHaveValue('150');
  const preset = page.getByRole('button', { name: '120만원', exact: true });
  await expect(preset).toBeVisible();
  await preset.click();
  await expect(budget).toHaveValue('120');
  await expect(preset).toHaveAttribute('aria-pressed', 'true');

  const details = page.locator('details.more-conditions');
  expect(await details.evaluate(node => node.open)).toBe(false);
  await details.locator('summary').focus();
  await page.keyboard.press('Enter');
  expect(await details.evaluate(node => node.open)).toBe(true);
  await expect(page.getByRole('checkbox', { name: '최대 무게 꼭 필요해요' })).toBeVisible();
  await expect(page.getByRole('checkbox', { name: '최소 메모리 꼭 필요해요' })).toBeVisible();
  await expect(page.getByRole('checkbox', { name: '메모리 추가 가능 꼭 필요해요' })).toBeVisible();
  await expect(page.getByRole('checkbox', { name: '최소 저장 공간 꼭 필요해요' })).toBeVisible();
  await expect(page.getByRole('checkbox', { name: '화면 크기 꼭 필요해요' })).toBeVisible();

  const also = value => page.locator(`input[name="also"][value="${value}"]`);
  await also('CODING').check();
  await also('PHOTO_DESIGN').check();
  await also('VIDEO_EDIT').check();
  await expect(also('LIGHT_GAME')).toBeDisabled();
  await also('VIDEO_EDIT').uncheck();
  await expect(also('LIGHT_GAME')).toBeEnabled();

  await page.goto('/recommends?budget=120&purpose=CODING&carry=DAILY&os=WINDOWS_PREINSTALLED&maxWeight=1.4&must=weight');
  expect(await page.locator('details.more-conditions').evaluate(node => node.open)).toBe(true);
  await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('120');
  await expect(page.locator('input[name="purpose"][value="CODING"]')).toBeChecked();
  await expect(page.getByLabel('최대 무게 (kg)')).toHaveValue('1.4');
  await expect(page.getByRole('checkbox', { name: '최대 무게 꼭 필요해요' })).toBeChecked();

  await page.keyboard.press('Tab');
  await expect(page.getByRole('link', { name: '본문으로 건너뛰기' })).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.locator('#main-content')).toBeFocused();
  await page.locator('#main-content').focus();
  for (let step = 0; step < 40; step++) {
    await page.keyboard.press('Tab');
    const onPurpose = await page.evaluate(() =>
      document.activeElement?.matches('input[name="purpose"][value="CODING"]'));
    if (onPurpose) break;
  }
  await expect(page.locator('input[name="purpose"][value="CODING"]')).toBeFocused();
  expect(await page.locator('input[name="purpose"][value="CODING"]').evaluate(node =>
    node.matches(':focus-visible') && getComputedStyle(node).outlineStyle !== 'none')).toBe(true);
  await page.keyboard.press('ArrowDown');
  await expect(page.locator('input[name="purpose"][value="PHOTO_DESIGN"]')).toBeChecked();
  expect(await page.locator('input[name="purpose"][value="PHOTO_DESIGN"]').evaluate(node =>
    getComputedStyle(node).outlineStyle)).not.toBe('none');

  await page.goto('/recommends/result?budget=150&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('button', { name: '결과 공유하기', exact: true })).toBeVisible();
  await page.evaluate(() => {
    window.__shared = null;
    Object.defineProperty(navigator, 'share', {
      configurable: true,
      value: async data => { window.__shared = data; },
    });
    window.__beacons = [];
    navigator.sendBeacon = (url, blob) => {
      const entry = { url, type: blob.type };
      window.__beacons.push(entry);
      blob.text().then(text => { entry.body = JSON.parse(text); });
      return true;
    };
  });
  await page.getByRole('button', { name: '결과 공유하기', exact: true }).click();
  await expect(page.locator('[data-share-status]')).toHaveText('공유했어요.');
  expect(await page.evaluate(() => window.__shared && window.__shared.url)).toContain('/recommends/result?');

  await page.evaluate(() => {
    Object.defineProperty(navigator, 'share', { configurable: true, value: undefined });
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText: async text => { window.__copied = text; } },
    });
  });
  await page.getByRole('button', { name: '결과 공유하기', exact: true }).click();
  await expect(page.locator('[data-share-status]')).toHaveText('주소를 복사했어요.');
  expect(await page.evaluate(() => window.__copied)).toContain('/recommends/result?');

  await page.locator('.pick-a a[data-track-event="BUY_CLICK"]').evaluate(node => {
    node.addEventListener('click', event => event.preventDefault(), { once: true });
    node.click();
  });
  await page.waitForFunction(() => window.__beacons.length === 1 && window.__beacons[0].body);
  expect(await page.evaluate(() => window.__beacons[0])).toMatchObject({
    url: '/api/events',
    type: 'application/json',
    body: {
      event: 'BUY_CLICK', slot: 'A', laptopId: 4, purpose: 'DOCUMENT',
      budget: 1500000, carry: 'SOMETIMES', os: ['WINDOWS_PREINSTALLED'],
    },
  });
  await page.goto('/recommends/result?budget=150&purpose=HEAVY_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED');
  const adjust = page.locator('.adjust-link').first();
  await expect(adjust).toContainText('게임을 하지 않으면');
  await expect(adjust).toContainText('MSI 모던 A16 LE J1M-R7');
  await expect(adjust).not.toContainText('WIN11');
  await expect(adjust).not.toContainText('(16GB/512GB)');
  await expect(adjust.locator('.adjust-result')).toContainText('MSI 모던 A16 LE J1M-R7 · 840,000원');
  await expect(adjust).not.toContainText('으로 바뀌어요');
  await expect(page.locator('.adjust-list')).not.toContainText('결과가 같아요');
  await expect(page.locator('.adjust-list')).not.toContainText('비교하지 못해요');
  const adjustAmount = adjust.locator('.adjust-amount');
  await expect(adjustAmount).toHaveText(/원$/);
  expect(await adjustAmount.evaluate(node => getComputedStyle(node).whiteSpace)).toBe('nowrap');
  await expect(adjust).toHaveAttribute('data-track-event', 'ADJUST_CLICK');
  await expect(adjust).toHaveAttribute('data-track-slot', 'A');
  await expect(adjust).toHaveAttribute('data-track-purpose', 'HEAVY_GAME');
  await expect(adjust).toHaveAttribute('data-track-budget', '1500000');
  await expect(adjust).toHaveAttribute('data-track-carry', 'DAILY');
  await expect(adjust).toHaveAttribute('data-track-os', 'WINDOWS_PREINSTALLED');
  await expect(adjust).toHaveAttribute('data-track-laptop-id', '3');
  await page.evaluate(() => {
    window.__beacons = [];
    navigator.sendBeacon = (url, blob) => {
      const entry = { url, type: blob.type };
      window.__beacons.push(entry);
      blob.text().then(text => { entry.body = JSON.parse(text); });
      return true;
    };
  });
  await adjust.evaluate(node => {
    node.addEventListener('click', event => event.preventDefault(), { once: true });
    node.click();
  });
  await page.waitForFunction(() => window.__beacons.length === 1 && window.__beacons[0].body);
  const adjustBeacon = await page.evaluate(() => window.__beacons[0].body);
  expect(adjustBeacon).toMatchObject({
    event: 'ADJUST_CLICK', slot: 'A', laptopId: 3, purpose: 'HEAVY_GAME',
    budget: 1500000, carry: 'DAILY', os: ['WINDOWS_PREINSTALLED'],
  });
  await layout(page);
  expect(errors).toEqual([]);
});

test('home: pending submit state blocks double submit and restores after back', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.evaluate(() => {
    window.__holdSubmit = true;
    window.__submits = [];
    const form = document.querySelector('.interpret-form');
    form.addEventListener('submit', event => {
      const button = document.querySelector('.home-submit');
      window.__submits.push({
        defaultPrevented: event.defaultPrevented,
        text: button.textContent,
        status: document.querySelector('[data-interpret-status]').textContent,
        busy: form.getAttribute('aria-busy'),
      });
      if (window.__holdSubmit) event.preventDefault();
    });
  });
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  const button = page.locator('.home-submit');
  const status = page.locator('[data-interpret-status]');
  await expect(button).toHaveText('노트북 추천 받기');

  await button.click();
  await expect(page).toHaveURL(/\/$/);
  await expect(button).toHaveText('노트북 추천 받기');
  await expect(status).toHaveText('');
  expect(await page.evaluate(() => window.__submits.length)).toBe(0);

  await textarea.fill('대학생이고 매일 통학해요. 문서 작업을 하고 가끔 롤도 해요. 예산은 120만원이에요.');
  await button.click();
  await expect(page).toHaveURL(/\/$/);
  await expect(button).toHaveText('노트북을 찾고 있어요');
  await expect(button).toHaveAttribute('aria-disabled', 'true');
  await expect(status).toHaveText('노트북을 찾고 있어요');
  await expect(status).toHaveAttribute('role', 'status');
  await expect(status).toHaveAttribute('aria-live', 'polite');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');

  await button.evaluate(node => node.click());
  await button.evaluate(node => node.focus());
  await page.keyboard.press('Enter');
  const submits = await page.evaluate(() => window.__submits);
  expect(submits).toHaveLength(3);
  expect(submits[0]).toEqual({
    defaultPrevented: false,
    text: '노트북을 찾고 있어요',
    status: '노트북을 찾고 있어요',
    busy: 'true',
  });
  for (const blocked of submits.slice(1)) {
    expect(blocked.defaultPrevented).toBe(true);
    expect(blocked.text).toBe('노트북을 찾고 있어요');
    expect(blocked.status).toBe('노트북을 찾고 있어요');
  }

  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(button).toHaveText('노트북 추천 받기');
  await expect(button).not.toHaveAttribute('aria-disabled', 'true');
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');

  await page.evaluate(() => { window.__holdSubmit = false; });
  await button.click();
  await expect(page).toHaveURL(/\/recommends\?/);
  await page.goBack();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.locator('.home-submit')).toHaveText('노트북 추천 받기');
  await expect(page.locator('.home-submit')).not.toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('[data-interpret-status]')).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  expect(errors).toEqual([]);
});

test('home: pending submit state recovers after 15 seconds', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.evaluate(() => {
    window.__holdSubmit = true;
    window.__submits = [];
    const form = document.querySelector('.interpret-form');
    form.addEventListener('submit', event => {
      window.__submits.push({
        defaultPrevented: event.defaultPrevented,
      });
      if (window.__holdSubmit) event.preventDefault();
    });
  });
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  const button = page.locator('.home-submit');
  const status = page.locator('[data-interpret-status]');
  const sentence = '대학생이고 매일 통학해요. 문서 작업을 하고 가끔 롤도 해요. 예산은 120만원이에요.';
  await textarea.fill(sentence);
  await button.click();
  await expect(button).toHaveText('노트북을 찾고 있어요');
  await expect(button).toHaveAttribute('aria-disabled', 'true');
  await expect(status).toHaveText('노트북을 찾고 있어요');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');

  await page.clock.fastForward(14999);
  await expect(button).toHaveText('노트북을 찾고 있어요');
  await expect(button).toHaveAttribute('aria-disabled', 'true');
  await expect(status).toHaveText('노트북을 찾고 있어요');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');
  await button.evaluate(node => node.click());
  await button.evaluate(node => node.focus());
  await page.keyboard.press('Enter');
  const submits = await page.evaluate(() => window.__submits);
  expect(submits).toHaveLength(3);
  for (const blocked of submits.slice(1)) {
    expect(blocked.defaultPrevented).toBe(true);
  }

  await page.clock.fastForward(1);
  await expect(button).toHaveText('노트북 추천 받기');
  await expect(button).not.toHaveAttribute('aria-disabled', 'true');
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(textarea).toHaveValue(sentence);

  await page.evaluate(() => { window.__holdSubmit = false; });
  await button.click();
  await expect(page).toHaveURL(/\/recommends\?/);
  expect(errors).toEqual([]);
});

test('sentence cards: AI complete goes straight to result and edit keeps full form prefilled', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const sentence = '가짜AI:완료 대학생이고 매일 통학해요.';
  await page.getByLabel('원하는 노트북', { exact: true }).fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).not.toContain('/recommends/ask');
  expect(decodeURIComponent(page.url())).not.toContain('가짜AI');
  expect(decodeURIComponent(page.url())).not.toContain('통학');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toHaveText(
    '문서·강의, 영상 편집, 롤·발로란트 · 매일 휴대 · 120만원 · 윈도우');
  await expect(page.locator('#main-content')).not.toContainText('가짜AI');
  await expect(page.locator('#main-content')).not.toContainText('통학');
  await layout(page);

  await page.getByRole('link', { name: '조건 바꾸기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 조건을 골라 주세요');
  await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('120');
  await expect(page.locator('input[name="purpose"][value="DOCUMENT"]')).toBeChecked();
  await expect(page.locator('input[name="also"][value="VIDEO_EDIT"]')).toBeChecked();
  await expect(page.locator('input[name="also"][value="LIGHT_GAME"]')).toBeChecked();
  await expect(page.locator('input[name="carry"][value="DAILY"]')).toBeChecked();
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await layout(page);
  expect(errors).toEqual([]);
});

test('sentence cards: one missing item skips progress and budget presets and direct input work', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.getByLabel('원하는 노트북', { exact: true }).fill('가짜AI:예산빼기 통학 문장');
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await expect(page.locator('.card-progress')).toHaveCount(0);
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '80만원', '100만원', '120만원', '150만원', '200만원', '300만원']);
  await expect(page.getByRole('button', { name: '확인', exact: true })).toBeVisible();
  await expect(page.getByLabel('예산 직접 입력 (만원)')).toBeVisible();
  expect(page.url()).not.toContain('통학');
  await layout(page);

  const budgetInput = page.getByLabel('예산 직접 입력 (만원)');
  await budgetInput.fill('130');
  await page.getByRole('button', { name: '확인', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toHaveText(
    '문서·강의, 영상 편집, 롤·발로란트 · 매일 휴대 · 130만원 · 윈도우');

  await page.goto('/recommends/ask?purpose=DOCUMENT&budget=&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await expect(page.locator('.card-progress')).toHaveCount(0);
  await page.getByRole('button', { name: '150만원', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.locator('.condition-line')).toHaveText(
    '문서·강의 · 매일 휴대 · 150만원 · 윈도우');
  await layout(page);
  expect(errors).toEqual([]);
});

test('sentence cards: four missing questions in order with progress, back and prefilled edit form', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const raw = '가짜AI:넷빼기 아무 조건도 없는 문장';
  await page.getByLabel('원하는 노트북', { exact: true }).fill(raw);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('주로 무엇을 하세요?');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.locator('.card-progress')).toHaveText('1 / 4');
  await expect(page.locator('.card-choice-form button')).toHaveCount(7);
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '문서·강의', '코딩', '사진·디자인', '영상 편집', '롤·발로란트', '고사양 게임', 'CAD·3D']);
  await expect(page.locator('meta[name="robots"]')).toHaveAttribute('content', 'noindex,nofollow');
  await expect(page.locator('#main-content')).not.toContainText('아무 조건도 없는 문장');
  const choiceHeights = await page.locator('.card-choices button').evaluateAll(nodes =>
    nodes.map(node => node.getBoundingClientRect().height));
  expect(choiceHeights.length).toBe(7);
  for (const height of choiceHeights) expect(height).toBeGreaterThanOrEqual(48);
  await layout(page);

  await page.getByRole('button', { name: '코딩', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.locator('.card-progress')).toHaveText('2 / 4');
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '80만원', '100만원', '120만원', '150만원', '200만원', '300만원']);
  const budgetHeights = await page.locator('.card-choices button, .card-budget-form button').evaluateAll(nodes =>
    nodes.map(node => node.getBoundingClientRect().height));
  for (const height of budgetHeights) expect(height).toBeGreaterThanOrEqual(48);
  await layout(page);

  await page.getByLabel('예산 직접 입력 (만원)').fill('130');
  await page.getByRole('button', { name: '확인', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('얼마나 들고 다니세요?');
  await expect(page.locator('.card-progress')).toHaveText('3 / 4');
  await expect(page.locator('input[name="budget"]').first()).toHaveValue('130');
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '매일 들고 다녀요', '가끔 들고 다녀요', '거의 집에서 써요']);
  await layout(page);

  await page.goBack();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.locator('.card-progress')).toHaveText('2 / 4');
  await page.getByRole('button', { name: '150만원', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('얼마나 들고 다니세요?');
  await expect(page.locator('.card-progress')).toHaveText('3 / 4');
  await page.getByRole('button', { name: '가끔 들고 다녀요', exact: true }).click();

  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await expect(page.locator('.card-progress')).toHaveText('4 / 4');
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '윈도우 노트북', '맥북', '둘 다 괜찮아요', '윈도우를 따로 사서 설치할게요']);
  await layout(page);

  await page.goBack();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('얼마나 들고 다니세요?');
  await page.getByRole('button', { name: '거의 집에서 써요', exact: true }).click();
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await page.getByRole('button', { name: '윈도우를 따로 사서 설치할게요', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toHaveText(
    '코딩 · 거의 집에서 · 150만원 · 윈도우 직접 설치');
  expect(page.url()).not.toContain('가짜AI');
  expect(decodeURIComponent(page.url())).not.toContain('아무 조건도');
  await layout(page);

  await page.getByRole('link', { name: '조건 바꾸기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 조건을 골라 주세요');
  await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('150');
  await expect(page.locator('input[name="purpose"][value="CODING"]')).toBeChecked();
  await expect(page.locator('input[name="carry"][value="HOME"]')).toBeChecked();
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await expect(page.locator('input[name="os"][value="WINDOWS_SELF_INSTALL"]')).toBeChecked();
  await layout(page);
  expect(errors).toEqual([]);
});

test('sentence cards: option grid is one column at 360 and two equal single-line columns at 768 and 1440', async ({ page }) => {
  const errors = guardConsole(page);
  const cards = [
    { url: '/recommends/ask', title: '주로 무엇을 하세요?', choices: 7 },
    { url: '/recommends/ask?purpose=DOCUMENT', title: '예산은 얼마까지 괜찮으세요?', choices: 6 },
    { url: '/recommends/ask?purpose=DOCUMENT&budget=1200000', title: '얼마나 들고 다니세요?', choices: 3 },
    { url: '/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=DAILY', title: '어떤 노트북이 좋으세요?', choices: 4 },
  ];
  for (const viewport of [
    { width: 360, height: 800, columns: 1 },
    { width: 768, height: 900, columns: 2 },
    { width: 1440, height: 900, columns: 2 },
  ]) {
    await page.setViewportSize({ width: viewport.width, height: viewport.height });
    for (const card of cards) {
      await page.goto(card.url);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(card.title);
      const metrics = await page.locator('.card-choices .card-choice').evaluateAll(nodes =>
        nodes.map(node => {
          const box = node.getBoundingClientRect();
          const range = document.createRange();
          range.selectNodeContents(node);
          const rects = [...range.getClientRects()].filter(rect => rect.width > 0 && rect.height > 0);
          return {
            text: node.textContent.trim(),
            left: Math.round(box.left),
            height: Math.round(box.height),
            lines: new Set(rects.map(rect => Math.round(rect.top))).size,
          };
        }));
      expect(metrics, `${viewport.width} ${card.title}`).toHaveLength(card.choices);
      expect(new Set(metrics.map(item => item.left)).size, `${viewport.width} ${card.title} columns`)
        .toBe(viewport.columns);
      if (viewport.width >= 768) {
        expect(new Set(metrics.map(item => item.height)).size, `${viewport.width} ${card.title} heights`)
          .toBe(1);
        for (const item of metrics) {
          expect(item.lines, `${viewport.width} ${card.title}: ${item.text}`).toBe(1);
        }
      }
      await layout(page);
    }
  }
  expect(errors).toEqual([]);
});

test('sentence cards: example prompt asks only the OS card', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const example = page.locator('[data-example-text]').first();
  const sentence = await example.getAttribute('data-example-text');
  await example.click();
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  await expect(textarea).toHaveValue(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.locator('.card-progress')).toHaveCount(0);
  await expect(page.locator('.card-choice-form button')).toHaveText([
    '윈도우 노트북', '맥북', '둘 다 괜찮아요', '윈도우를 따로 사서 설치할게요']);
  expect(decodeURIComponent(page.url())).not.toContain(sentence);
  await expect(page.locator('#main-content')).not.toContainText(sentence);
  await layout(page);

  await page.getByRole('button', { name: '윈도우 노트북', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toHaveText(
    '문서·강의, 롤·발로란트 · 매일 휴대 · 100만원 · 윈도우');
  await layout(page);
  expect(errors).toEqual([]);
});

test('sentence cards: invalid edited value reasks that question and keeps valid conditions', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=BAD_CARRY&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('얼마나 들고 다니세요?');
  await expect(page.locator('input[name="budget"]').first()).toHaveValue('1200000');
  await expect(page.locator('input[name="os"]').first()).toHaveValue('WINDOWS_PREINSTALLED');
  await page.goto('/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=DAILY&os=NOT_AN_OS');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await expect(page.locator('input[name="carry"]').first()).toHaveValue('DAILY');
  await page.goto('/recommends/ask?purpose=NOT_A_PURPOSE&budget=1200000&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('주로 무엇을 하세요?');
  await expect(page.locator('input[name="budget"]').first()).toHaveValue('1200000');
  await expect(page.locator('input[name="carry"]').first()).toHaveValue('DAILY');
  await layout(page);
  expect(errors).toEqual([]);
});

test('sentence cards: GET forms work without JavaScript', async ({ browser }) => {
  const context = await browser.newContext({
    baseURL: 'http://127.0.0.1:18080', javaScriptEnabled: false, locale: 'ko-KR',
    viewport: { width: 360, height: 800 },
  });
  try {
    const page = await context.newPage();
    await page.goto('/');
    await page.getByLabel('원하는 노트북', { exact: true }).fill('가짜AI:둘빼기');
    await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('얼마나 들고 다니세요?');
    await page.getByRole('button', { name: '매일 들고 다녀요', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
    await page.getByRole('button', { name: '맥북', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
    await expect(page.locator('.condition-line')).toHaveText(
      '문서·강의, 영상 편집, 롤·발로란트 · 매일 휴대 · 120만원 · 맥');
  } finally {
    await context.close();
  }
});

test('form: sticky submit bar stays reachable and clears controls at 360x800', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends');
  const submit = page.getByRole('button', { name: '추천 결과 보기', exact: true });
  await expect(submit).toHaveCount(1);
  const initial = await submit.boundingBox();
  expect(initial.y).toBeGreaterThanOrEqual(0);
  expect(initial.y + initial.height).toBeLessThanOrEqual(800);
  const bar = page.locator('.form-submit-bar');
  const barStyle = await bar.evaluate(node => {
    const style = getComputedStyle(node);
    return {
      position: style.position,
      bottom: style.bottom,
      background: style.backgroundColor,
      borderTop: style.borderTopWidth,
    };
  });
  expect(barStyle.position).toBe('sticky');
  expect(barStyle.bottom).toBe('0px');
  expect(barStyle.background).toBe('rgb(255, 255, 255)');
  expect(barStyle.borderTop).toBe('1px');
  await expect(bar.locator('button')).toHaveCount(1);
  await expect(bar.locator('a')).toHaveCount(0);
  const restart = page.locator('.form-restart a');
  await expect(restart).toHaveText('처음부터 다시 고르기');
  expect((await restart.boundingBox()).y).toBeGreaterThanOrEqual(initial.y + initial.height - 1);

  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
  await expect.poll(async () => {
    const barBox = await bar.boundingBox();
    const restartBox = await restart.boundingBox();
    return restartBox.y - (barBox.y + barBox.height);
  }).toBeGreaterThanOrEqual(-1);
  const settled = await page.evaluate(() => {
    const form = document.querySelector('.needs-form').getBoundingClientRect();
    const barBox = document.querySelector('.form-submit-bar').getBoundingClientRect();
    const restartBox = document.querySelector('.form-restart').getBoundingClientRect();
    return { formBottom: form.bottom, barBottom: barBox.bottom, restartTop: restartBox.top };
  });
  expect(settled.barBottom).toBeLessThanOrEqual(settled.formBottom + 1);
  expect(settled.restartTop).toBeGreaterThanOrEqual(settled.barBottom - 1);

  await page.goto('/recommends');
  await page.evaluate(() => window.scrollTo(0, 0));
  const lastOs = page.locator('input[name="os"]').last();
  await lastOs.evaluate(node => node.focus());
  const [lastOsBox, barBox] = await Promise.all([lastOs.boundingBox(), bar.boundingBox()]);
  expect(lastOsBox.y + lastOsBox.height).toBeLessThanOrEqual(barBox.y + 1);
  expect(await page.evaluate(() =>
    parseFloat(getComputedStyle(document.documentElement).scrollPaddingBottom))).toBeGreaterThan(0);

  await page.goto('/recommends?from=text&ask=BUDGET&budget=&purpose=LIGHT_GAME&carry=SOMETIMES');
  await page.locator('.ask-jump-link').click();
  await expect(page).toHaveURL(/#field-budget$/);
  const [budgetBox, stickyTop] = await Promise.all([
    page.locator('#field-budget').boundingBox(),
    bar.boundingBox(),
  ]);
  expect(budgetBox.y).toBeGreaterThanOrEqual(-1);
  expect(budgetBox.y + budgetBox.height).toBeLessThanOrEqual(stickyTop.y + 1);
  expect(errors).toEqual([]);
});

test('form: blocks submit when no OS is selected and clears on selection', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends');
  const osBoxes = page.locator('input[name="os"]');
  await expect(osBoxes).toHaveCount(3);
  for (const box of await osBoxes.all()) {
    if (await box.isChecked()) await box.uncheck();
  }
  await page.getByRole('button', { name: '추천 결과 보기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends$/);
  const error = page.locator('#os-error');
  await expect(error).toBeVisible();
  await expect(error).toHaveAttribute('role', 'alert');
  await expect(error).toHaveText('운영체제를 하나 이상 골라 주세요.');
  await expect(page.locator('#field-os')).toBeFocused();
  await expect(page.locator('#field-os')).toHaveAttribute('aria-invalid', 'true');
  await expect(page.locator('#field-os')).toHaveAttribute('aria-describedby', 'os-error');
  const [errorBox, barBox] = await Promise.all([
    error.boundingBox(),
    page.locator('.form-submit-bar').boundingBox(),
  ]);
  expect(errorBox.y).toBeGreaterThanOrEqual(0);
  expect(errorBox.y + errorBox.height).toBeLessThanOrEqual(barBox.y + 1);

  await osBoxes.nth(2).check();
  await expect(error).toBeHidden();
  await expect(page.locator('#field-os')).not.toHaveAttribute('aria-invalid', 'true');
  await page.getByRole('button', { name: '추천 결과 보기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await expect(page.locator('.condition-line')).toContainText('맥');
  await expect(page.locator('.error-panel')).toHaveCount(0);

  await page.goto('/recommends?budget=120&purpose=DOCUMENT&carry=HOME');
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await layout(page);
  expect(errors).toEqual([]);
});

test('form: question order, option cards and layout at 360 and 1440', async ({ page }, info) => {
  const errors = guardConsole(page);
  const mobile = info.project.use.viewport.width === 360;
  await page.goto('/recommends');
  const sectionOrder = await page.evaluate(() => [...document.querySelectorAll('.needs-form > fieldset, .needs-form > details')]
    .map(node => node.id || node.querySelector('legend')?.textContent.trim() || node.querySelector('summary')?.textContent.trim()));
  expect(sectionOrder).toEqual([
    'field-purpose', '함께 하는 일 (3개까지)', 'field-carry', 'field-budget', 'field-os', '조건 더 정하기',
  ]);
  await expect(page.locator('#field-os .choice-copy strong')).toHaveText([
    '윈도우가 설치된 제품만', '윈도우를 따로 사서 설치할게요', '맥북도 괜찮아요',
  ]);
  for (const description of [
    '과제, 인강, 사무처럼 문서를 주로 다뤄요.', '개발 도구를 쓰고 여러 작업을 함께 해요.',
    '포토샵이나 피그마 같은 도구를 써요.', '영상을 자르고 색을 다듬어요.',
    '롤이나 발로란트처럼 가벼운 게임을 해요.', '배그처럼 무거운 게임을 해요.',
    '도면이나 3D 모델을 만들어요.', '가벼운 무게를 우선해요.', '무게와 성능을 함께 봐요.',
    '무게 부담을 덜 봐요.', '윈도우가 포함된 제품만 봐요.', '프리도스 제품도 괜찮아요.',
    'macOS 제품도 함께 봐요.',
  ]) {
    await expect(page.locator('#main-content')).not.toContainText(description);
  }
  const metrics = await page.evaluate(() => {
    const group = selector => {
      const cards = [...document.querySelectorAll(selector)];
      const rects = cards.map(card => card.getBoundingClientRect());
      const tops = rects.map(rect => Math.round(rect.top));
      const heights = rects.map(rect => rect.height);
      const centerOffsets = cards.map(card => {
        const box = card.getBoundingClientRect();
        const radio = card.querySelector('input').getBoundingClientRect();
        const text = card.querySelector('strong').getBoundingClientRect();
        return {
          radio: Math.abs((radio.top + radio.bottom) / 2 - (box.top + box.bottom) / 2),
          text: Math.abs((text.top + text.bottom) / 2 - (box.top + box.bottom) / 2),
          gap: text.left - radio.right,
        };
      });
      const nameLines = cards.map(card => {
        const range = document.createRange();
        range.selectNodeContents(card.querySelector('strong'));
        return new Set([...range.getClientRects()].map(rect => Math.round(rect.top))).size;
      });
      return {
        rowCount: tops.filter(top => top === tops[0]).length,
        minHeight: Math.min(...heights),
        maxHeight: Math.max(...heights),
        centerOffsets,
        nameLines,
      };
    };
    return {
      purpose: group('#field-purpose .choice-card'),
      carry: group('#field-carry .choice-inline'),
      operatingSystem: group('#field-os .choice-inline'),
    };
  });
  expect(metrics.purpose.rowCount).toBe(mobile ? 2 : 4);
  expect(metrics.carry.rowCount).toBe(mobile ? 1 : 3);
  expect(metrics.operatingSystem.rowCount).toBe(mobile ? 1 : 3);
  for (const [name, group] of Object.entries(metrics)) {
    expect(group.minHeight, name).toBeGreaterThanOrEqual(44);
    expect(group.maxHeight - group.minHeight, name).toBeLessThanOrEqual(1);
    for (const offset of group.centerOffsets) {
      expect(offset.radio, name).toBeLessThanOrEqual(1.5);
      expect(offset.text, name).toBeLessThanOrEqual(1.5);
      expect(offset.gap, name).toBeGreaterThanOrEqual(8);
      expect(offset.gap, name).toBeLessThanOrEqual(12);
    }
    if (mobile) {
      for (const lines of group.nameLines) expect(lines, name).toBe(1);
    }
  }
  await page.locator('details.more-conditions > summary').click();
  const screenRange = await page.evaluate(() => {
    const range = document.querySelector('.screen-range');
    const label = range.querySelector('.must-check');
    const checkbox = label.querySelector('input');
    const inputs = [...range.querySelectorAll('input[type="number"]')].map(input => input.getBoundingClientRect());
    return {
      rangeLeft: range.getBoundingClientRect().left,
      labelLeft: label.getBoundingClientRect().left,
      checkboxLeft: checkbox.getBoundingClientRect().left,
      checkboxWidth: checkbox.getBoundingClientRect().width,
      labelTop: label.getBoundingClientRect().top,
      inputsBottom: Math.max(...inputs.map(rect => rect.bottom)),
    };
  });
  expect(screenRange.checkboxWidth).toBeLessThanOrEqual(18.5);
  expect(Math.abs(screenRange.checkboxLeft - screenRange.labelLeft)).toBeLessThanOrEqual(1);
  if (screenRange.labelTop >= screenRange.inputsBottom - 1) {
    expect(Math.abs(screenRange.labelLeft - screenRange.rangeLeft)).toBeLessThanOrEqual(1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('forms: selected primary purpose is hidden from 함께 하는 일 and spacing matches other groups', async ({ page }) => {
  const errors = guardConsole(page);
  for (const path of ['/recommends', '/check']) {
    await page.goto(path);
    if (path === '/check') {
      // The check form renders directly when no result is present.
    }
    const formSelector = path === '/check' ? '.check-form' : '.needs-form';
    const checkHidden = async value => {
      const label = page.locator(`${formSelector} .compact-list label[data-also-label="${value}"]`);
      await expect(label).toBeHidden();
      const box = await label.boundingBox();
      expect(box).toBeNull();
    };
    await checkHidden('DOCUMENT');
    await page.locator(`${formSelector} input[name="purpose"][value="CODING"]`).check();
    await checkHidden('CODING');
    await expect(page.locator(`${formSelector} .compact-list label[data-also-label="DOCUMENT"]`)).toBeVisible();
    const firstGroup = path === '/check' ? '#field-purpose' : null;
    const metrics = await page.evaluate(selector => {
      const purpose = document.querySelector(`${selector} input[name="purpose"]`).closest('.choice-list');
      const also = document.querySelector(`${selector} .compact-list`);
      const purposeHeading = document.querySelector(`${selector} input[name="purpose"]`).closest('fieldset, .check-choice-block').querySelector('legend, .field-label');
      const alsoHeading = also.closest('fieldset, .check-choice-block').querySelector('legend, .field-label');
      const visibleAlso = [...also.querySelectorAll('label')].find(label => !label.hidden && label.getClientRects().length);
      const purposeBox = purpose.querySelector('label').getBoundingClientRect();
      const alsoBox = visibleAlso.getBoundingClientRect();
      return {
        purposeGap: Math.round(purposeBox.top - purposeHeading.getBoundingClientRect().bottom),
        alsoGap: Math.round(alsoBox.top - alsoHeading.getBoundingClientRect().bottom),
      };
    }, formSelector);
    expect(Math.abs(metrics.alsoGap - metrics.purposeGap), path).toBeLessThanOrEqual(1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: 내 조건 uses the same purpose-to-OS question order', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check');
  await expect(page.locator('.page-heading .section-lead')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText(
    '사려는 상품을 고르고 내 조건을 넣으면, 사도 되는지와 판매자에게 물어볼 점을 정리해 드려요.');
  await expect(page.locator('.direct-input .field-note')).toHaveText(
    '상품 소개나 판매 옵션 문구를 붙여넣으면 이름·가격·사양 칸을 채워 드려요.');
  const order = await page.evaluate(() => {
    const legend = [...document.querySelectorAll('.check-form legend')]
      .find(node => node.textContent.trim() === '내 조건');
    const fieldset = legend.closest('fieldset');
    return {
      labels: [...fieldset.querySelectorAll('.check-choice-block .field-label')].map(node => node.textContent.trim()),
      osLabels: [...fieldset.querySelectorAll('input[name="os"]')]
        .map(input => input.closest('label').querySelector('strong').textContent.trim()),
    };
  });
  expect(order.labels).toEqual([
    '주로 하는 일', '함께 하는 일 (3개까지)', '얼마나 들고 다니세요', '최대 예산 (만원)', '운영체제',
  ]);
  expect(order.osLabels).toEqual([
    '윈도우가 설치된 제품만', '윈도우를 따로 사서 설치할게요', '맥북도 괜찮아요',
  ]);
  await expect(page.locator('#main-content')).not.toContainText('등록 상품으로 점검해요');
  await expect(page.locator('#main-content')).not.toContainText('3개까지 고를 수 있어요');
  await layout(page);
  expect(errors).toEqual([]);
});

test('copy: removed copy stays gone and fee disclosure remains on public screens', async ({ page }) => {
  const errors = guardConsole(page);
  const removed = [
    '하는 일과 예산을 알려 주시면 사도 되는 제품과 감수할 점을 함께 알려 드려요.',
    '이름이나 연락처는 적지 마세요.', '적은 문장은 저장하지 않아요.',
    'AI가 조건을 정리할 때 OpenAI로 전송될 수 있어요.',
    '48시간 안에 가격을 확인한 제품만 추천해요.', '확인하지 못한 사양은 모른다고 알려 드려요.',
    '추천 기준', '예산과 하는 일, 들고 다니는 빈도를 알려 주시면 맞는 제품을 골라 드려요.',
    '맞는지 확인하고 고쳐 주세요.', '예산을 알려 주시면 그 안에서 골라 드려요.',
    '꼭 필요해요를 체크하지 않은 조건은 되도록 맞춰 드려요.',
    '과제, 인강, 사무처럼 문서를 주로 다뤄요.', '개발 도구를 쓰고 여러 작업을 함께 해요.',
    '포토샵이나 피그마 같은 도구를 써요.', '영상을 자르고 색을 다듬어요.',
    '롤이나 발로란트처럼 가벼운 게임을 해요.', '배그처럼 무거운 게임을 해요.',
    '도면이나 3D 모델을 만들어요.', '가벼운 무게를 우선해요.', '무게와 성능을 함께 봐요.',
    '무게 부담을 덜 봐요.', '윈도우가 포함된 제품만 봐요.', '프리도스 제품도 괜찮아요.',
    'macOS 제품도 함께 봐요.', '윈도우를 직접 설치할 수 있어요.',
    '3개까지 고를 수 있어요. 주로 하는 일은 빼고 보여 드려요.',
    '사려는 상품을 고르고 내 조건을 넣으면, 사도 되는지와 판매자에게 물어볼 점을 정리해 드려요.',
    '등록 상품으로 점검해요.', '적은 문구는 저장하지 않고 주소에도 남기지 않아요.',
    'AI가 켜져 있으면 입력한 문구를 OpenAI로 전송할 수 있어요.',
    '공개 중인 노트북을 찾고, 마음에 드는 제품은 최대 3개까지 비교해 보세요.',
    '고른 제품의 가격과 사양을 나란히 놓고 달라지는 값만 굵게 표시했어요.',
    '@IT.MUNG 게시물에서 소개한 노트북을 게시물 순서대로 모았어요.',
    '노트북을 사기 전에 조건과 가격을 확인하도록 도와드려요.',
    '가격과 재고는 바뀔 수 있으니 구매 전 판매 페이지에서 확인하세요.',
  ];
  for (const path of ['/', '/recommends', '/check', '/laptops', '/compare?ids=4&ids=5', '/instagram']) {
    await page.goto(path);
    const text = await page.locator('body').innerText();
    for (const phrase of removed) expect(text, `${path}: ${phrase}`).not.toContain(phrase);
    await expect(page.locator('.site-footer')).toContainText('수수료는 추천 순서에 쓰지 않아요.');
    await expect(page.locator('.site-footer')).toContainText(
      '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  }
  await page.goto('/recommends?from=text&ask=BUDGET&budget=&purpose=LIGHT_GAME&carry=SOMETIMES');
  await expect(page.locator('#field-budget .field-note')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('예산을 알려 주시면 그 안에서 골라 드려요.');
  await page.goto('/check?id=4&budget=120&purpose=DOCUMENT&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.check-result .affiliate-note')).toHaveText(
    '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await page.goto('/compare?ids=4&ids=5');
  await expect(page.locator('.compare-shell > .affiliate-note')).toHaveText(
    '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await page.goto('/recommends/result?budget=150&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.top-note')).toHaveText(
    '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await page.goto('/instagram');
  await expect(page.locator('.ig-disclosure')).toContainText('쿠팡 파트너스');
  expect(errors).toEqual([]);
});

test('result: windows cost unknown uses sale price label and hides duplicate unknown', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&carry=HOME&os=WINDOWS_SELF_INSTALL');
  const pick = page.locator('.pick-a');
  await expect(pick).toContainText('프리도스');
  await expect(pick.locator('.price-tag-label')).toHaveText('판매가');
  await expect(pick.locator('.price-tag')).toContainText('윈도우 구입비 별도');
  expect((await pick.locator('.pick-unknowns').allTextContents()).join(' ')).not.toContain('윈도우 구입비');
  await expect(pick).not.toContainText('총비용');

  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a .price-tag-label')).toHaveText('총비용');
  await expect(page.locator('.pick-b .price-tag-label')).toHaveText('총비용');
  await expect(page.locator('.pick .price-tag-note')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('errors: unknown path shows Korean error screen with 404 status', async ({ page }) => {
  const errors = guardConsole(page);
  const response = await page.goto('/nope');
  expect(response.status()).toBe(404);
  await expect(page.locator('.error-code')).toHaveText('404');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('요청한 정보를 찾을 수 없어요');
  await expect(page.locator('#main-content')).toContainText('대상이 삭제되었거나 주소가 바뀌었을 수 있어요.');
  await expect(page.locator('body')).not.toContainText('Whitelabel Error Page');
  await expect(page.locator('body')).not.toContainText('No static resource');
  await expect(page.locator('.site-header')).toBeVisible();
  await expect(page.locator('.site-footer')).toContainText('수수료는 추천 순서에 쓰지 않아요.');
  const apiError = await page.request.get('/api/not-a-route', { headers: { Accept: 'application/json' } });
  expect(apiError.status()).toBe(404);
  expect(apiError.headers()['content-type']).toContain('application/json');
  const apiBody = await apiError.json();
  expect(apiBody).toMatchObject({ status: 404, error: 'Not Found', path: '/api/not-a-route' });
  expect(apiBody).not.toHaveProperty('errorTitle');
  await layout(page);
  expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
});

test('results: B absent, empty proposal link and long error screens', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=84&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.delta-none')).toHaveText('더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.');
  await expect(page.locator('.delta-band')).toHaveCount(0);
  await expect(page.locator('.pick')).toHaveCount(1);
  await expect(page.locator('.pick-a .pick-letter')).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '가장 경제적인 선택', exact: true })).toBeVisible();
  await expect(page.locator('.pick-a .price-tag-amount')).toHaveText('840,000원');
  await expect(page.locator('.condition-line')).toContainText('84만원');
  await expect(page.locator('.top-note')).toHaveCount(1);
  const noneStyle = await page.locator('.delta-none').evaluate(node => {
    const style = getComputedStyle(node);
    return { background: style.backgroundColor, padding: style.paddingTop, border: style.borderTopWidth };
  });
  expect(noneStyle.background).toBe('rgba(0, 0, 0, 0)');
  expect(noneStyle.padding).toBe('0px');
  expect(noneStyle.border).toBe('0px');
  if (info.project.use.viewport.width === 1440) {
    const card = await page.locator('.pick-a').boundingBox();
    const media = await page.locator('.pick-a .product-media').boundingBox();
    const price = await page.locator('.pick-a .price-tag').boundingBox();
    const label = await page.locator('.pick-a .fact h4').first().boundingBox();
    const content = await page.locator('.pick-a .fact ul').first().boundingBox();
    const note = await page.locator('.delta-none').boundingBox();
    expect(card.width).toBeGreaterThan(900);
    expect(media.width).toBeLessThanOrEqual(88.5);
    expect(Math.abs(media.x - label.x)).toBeLessThanOrEqual(1);
    expect(Math.abs(price.x - content.x)).toBeLessThanOrEqual(1);
    expect(content.x - label.x).toBeGreaterThan(50);
    expect(note.y).toBeGreaterThanOrEqual(card.y + card.height - 1);

    const title = await page.locator('.pick-a .pick-title').boundingBox();
    const hero = await page.locator('.pick-a .pick-hero').boundingBox();
    const facts = await page.locator('.pick-a .facts:not(.notes)').boundingBox();
    const buy = await page.locator('.pick-a .buy-row').boundingBox();
    const buyButton = await page.locator('.pick-a .buy-row .button-primary').boundingBox();
    const notes = await page.locator('.pick-a .facts.notes').boundingBox();
    for (const leftItem of [hero, facts, buy]) {
      expect(Math.abs(leftItem.x - title.x)).toBeLessThanOrEqual(1);
      expect(Math.abs(leftItem.width - title.width)).toBeLessThanOrEqual(1);
    }
    expect(Math.abs(notes.width - title.width)).toBeLessThanOrEqual(1);
    const columnGap = notes.x - (title.x + title.width);
    expect(columnGap).toBeGreaterThanOrEqual(19);
    expect(columnGap).toBeLessThanOrEqual(21);
    expect(Math.abs(notes.y - title.y)).toBeLessThanOrEqual(1);
    expect(buyButton.width).toBeLessThan(card.width / 2);
    expect(await page.locator('.pick-a .facts.notes').evaluate(node =>
      getComputedStyle(node).borderTopWidth)).toBe('0px');
  }
  await layout(page);

  await page.goto('/recommends/result?budget=10&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toContainText('10만원');
  await expect(page.locator('.condition-line')).not.toContainText('최대');
  await expect(page.locator('.top-note')).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '조건에 맞는 제품을 찾지 못했어요' })).toBeVisible();
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('조건을 바꿔 보면');
  await expect(page.locator('.result-shell')).not.toContainText('그래도 맞는 제품이 없어요');
  const reasons = page.locator('.reason-list li');
  const reasonCount = await reasons.count();
  expect(reasonCount).toBeGreaterThanOrEqual(1);
  expect(reasonCount).toBeLessThanOrEqual(3);
  const counts = await page.locator('.reason-list .reason-count').allTextContents();
  const numbers = counts.map(text => Number(text.replace(/[^\d]/g, '')));
  expect(numbers).toEqual([...numbers].sort((a, b) => b - a));
  await expect(page.locator('.relaxation-title')).toHaveText('이렇게 바꾸면 있어요');
  const proposal = page.locator('.empty-result .relaxation-link').first();
  await expect(proposal).toHaveAttribute('href', /^\/recommends\/result\?/);
  await expect(page.locator('.empty-footer')).toContainText('노트북 도감 보기');
  await expect(page.locator('.empty-footer [data-share-result]')).toBeAttached();
  const catalogLink = page.getByRole('link', { name: '노트북 도감 보기', exact: true });
  await expect(catalogLink).toHaveAttribute('href', '/laptops');
  const footer = await page.locator('.empty-footer').evaluate(node => {
    const style = getComputedStyle(node);
    return { columnGap: parseFloat(style.columnGap), rowGap: parseFloat(style.rowGap) };
  });
  expect(footer.columnGap).toBe(16);
  expect(footer.rowGap).toBe(16);
  await proposal.click();
  await expect(page.locator('.pick-a .price-tag-amount')).toHaveText('840,000원');
  await expect(page.locator('.delta-none')).toBeVisible();

  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&also=HEAVY_GAME&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { name: '조건에 맞는 제품을 찾지 못했어요' })).toBeVisible();
  await expect(page.locator('.relaxation-link')).toHaveCount(3);
  const dropPurpose = page.locator('.relaxation-link').filter({ hasText: '고사양 게임 빼기' });
  await expect(dropPurpose).toContainText('840,000원');
  await expect(dropPurpose).toHaveAttribute('href', /purpose=DOCUMENT/);
  await expect(dropPurpose).not.toHaveAttribute('href', /also=HEAVY_GAME/);
  await expect(page.locator('.top-note')).toHaveCount(0);
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('조건을 바꿔 보면');
  if (info.project.use.viewport.width === 1440) {
    const reasonList = await page.locator('.reason-list').boundingBox();
    const relaxationPanel = await page.locator('.relaxation-panel').boundingBox();
    const emptyTitle = await page.locator('#empty-title').boundingBox();
    expect(Math.abs(reasonList.width - 530)).toBeLessThanOrEqual(1);
    expect(Math.abs(relaxationPanel.width - 530)).toBeLessThanOrEqual(1);
    expect(Math.abs(reasonList.x - emptyTitle.x)).toBeLessThanOrEqual(1);
    expect(Math.abs(relaxationPanel.x - emptyTitle.x)).toBeLessThanOrEqual(1);
  }
  await layout(page);

  for (const [path, status] of [['/laptops/999999', 404], ['/laptops/invalid-id', 400]]) {
    const response = await page.goto(path);
    expect(response.status()).toBe(status);
    await expect(page.locator('.error-code')).toHaveText(String(status));
    await layout(page);
    await page.getByRole('link', { name: '추천으로 돌아가기' }).click();
    await expect(page).toHaveURL(/\/recommends$/);
  }
  await page.goto('/recommends/result?budget=0&purpose=NOPE');
  await expect(page.locator('.error-panel[role="alert"]')).toBeVisible();
  await expect(page.getByRole('heading', { name: '입력한 조건을 확인해 주세요' })).toBeVisible();
  await expect(page.locator('.error-panel')).toContainText('예산은 0원보다 커야 해요');
  await layout(page);
  expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
});

test('empty result suggestions: three single-line links with aligned amounts at 360px', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&also=HEAVY_GAME&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { name: '조건에 맞는 제품을 찾지 못했어요' })).toBeVisible();
  await expect(page.locator('.relaxation-title')).toHaveText('이렇게 바꾸면 있어요');
  const links = page.locator('.relaxation-link');
  await expect(links).toHaveCount(3);
  await expect(links.locator('.relaxation-label')).toHaveText([
    '윈도우 직접 설치하기', '고사양 게임 빼기', '예산 올리기',
  ]);
  await expect(links.locator('.relaxation-amount')).toHaveText([
    '700,000원 + 윈도우 구입비', '840,000원', '1,050,000원',
  ]);
  for (const link of await links.all()) {
    await expect(link).toHaveAttribute('data-track-event', 'ADJUST_CLICK');
    await expect(link).toHaveAttribute('data-track-slot', 'A');
    await expect(link).toHaveAttribute('data-track-purpose', 'DOCUMENT');
    await expect(link).toHaveAttribute('data-track-budget', '900000');
    await expect(link).toHaveAttribute('data-track-carry', 'HOME');
    await expect(link).toHaveAttribute('data-track-os', 'WINDOWS_PREINSTALLED');
    await expect(link).toHaveAttribute('href', /^\/recommends\/result\?/);
    await expect(link).not.toHaveAttribute('data-track-laptop-id', /\d+/);
  }
  const metrics = await page.locator('.relaxation-link').evaluateAll(nodes => nodes.map(link => {
    const rect = link.getBoundingClientRect();
    const label = link.querySelector('.relaxation-label');
    const amount = link.querySelector('.relaxation-amount');
    const labelStyle = getComputedStyle(label);
    const labelRange = document.createRange();
    labelRange.selectNodeContents(label);
    const amountRange = document.createRange();
    amountRange.selectNodeContents(amount);
    return {
      height: rect.height,
      labelLeft: label.getBoundingClientRect().left,
      labelWeight: Number(labelStyle.fontWeight),
      labelDecoration: labelStyle.textDecorationLine,
      labelLines: new Set([...labelRange.getClientRects()].map(item => Math.round(item.top))).size,
      amountLines: new Set([...amountRange.getClientRects()].map(item => Math.round(item.top))).size,
      amountRight: amount.getBoundingClientRect().right,
      amountWhiteSpace: getComputedStyle(amount).whiteSpace,
      divider: getComputedStyle(link.parentElement).borderBottomWidth,
    };
  }));
  for (const row of metrics) {
    expect(row.height).toBeGreaterThanOrEqual(48);
    expect(row.labelWeight).toBeGreaterThanOrEqual(700);
    expect(row.labelDecoration).toBe('underline');
    expect(row.labelLines).toBe(1);
    expect(row.amountLines).toBe(1);
    expect(row.amountWhiteSpace).toBe('nowrap');
    expect(row.divider).toBe('1px');
    expect(Math.abs(row.labelLeft - metrics[0].labelLeft)).toBeLessThanOrEqual(1);
    expect(Math.abs(row.amountRight - metrics[0].amountRight)).toBeLessThanOrEqual(1);
  }
  const structure = await page.evaluate(() => ({
    section: [...document.querySelector('.empty-result').children].map(node => node.className || node.id),
    footer: [...document.querySelector('.empty-footer').children].map(node => node.className || node.tagName.toLowerCase()),
  }));
  expect(structure.section).toEqual(['empty-title', 'relaxation-panel', 'reason-panel', 'empty-footer']);
  expect(structure.footer).toEqual(['p', 'result-share']);
  await expect(page.locator('.reason-title')).toHaveText('맞지 않은 이유');
  const emptyOrder = await page.evaluate(() => {
    const rect = selector => document.querySelector(selector).getBoundingClientRect();
    return {
      titleBottom: rect('#empty-title').bottom,
      relaxationTop: rect('.relaxation-panel').top,
      relaxationBottom: rect('.relaxation-panel').bottom,
      reasonTop: rect('.reason-panel').top,
    };
  });
  expect(emptyOrder.relaxationTop).toBeGreaterThanOrEqual(emptyOrder.titleBottom - 1);
  expect(emptyOrder.reasonTop).toBeGreaterThanOrEqual(emptyOrder.relaxationBottom + 7);
  for (const panel of ['.relaxation-panel', '.reason-panel']) {
    await expect(page.locator(`${panel} h3`)).toHaveCount(1);
    await expect(page.locator(`${panel} ul li`)).not.toHaveCount(0);
  }
  await expect(page.locator('.top-note')).toHaveCount(0);
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('result alignment: label/content columns, spacing and shared desktop rows', async ({ page }, info) => {
  const errors = guardConsole(page);
  const mobile = info.project.use.viewport.width === 360;
  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&also=VIDEO_EDIT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a')).toBeVisible();
  await expect(page.locator('.pick-b')).toBeVisible();
  await expect(page.locator('.pick-a .fit-line li')).toHaveCount(3);
  await expect(page.locator('.pick-b .fit-line li')).toHaveCount(3);
  await expect(page.locator('.pick-a .pick-cautions')).toBeVisible();
  await expect(page.locator('.pick-a .pick-unknowns')).toBeVisible();
  await expect(page.locator('.pick-b .pick-cautions')).toBeVisible();
  await expect(page.locator('.pick-b .pick-unknowns')).toBeVisible();
  await layout(page);

  const childClasses = await page.locator('.comparison-grid > *').evaluateAll(nodes =>
    nodes.map(node => node.className.split(/\s+/).filter(Boolean).join(' ')));
  expect(childClasses).toEqual(['pick pick-a', 'delta-band', 'pick pick-b']);

  const alignment = await page.evaluate(() => {
    const spread = values => Math.max(...values) - Math.min(...values);
    const px = value => parseFloat(value);
    const cards = ['.pick-a', '.pick-b'].map(card => {
      const root = document.querySelector(card);
      const labels = [...root.querySelectorAll('.pick-hero > .product-media, .fact > h4')]
        .map(node => node.getBoundingClientRect().left);
      const contents = [...root.querySelectorAll('.pick-hero > .price-tag, .fact > :not(h4)')]
        .map(node => node.getBoundingClientRect().left);
      const full = [...root.querySelectorAll(
        ':scope > .pick-title, :scope > .pick-title .pick-heading, :scope > .pick-title .pick-name, ' +
        ':scope > .buy-row, :scope > .buy-row .button-primary')]
        .map(node => node.getBoundingClientRect().left);
      const cardRect = root.getBoundingClientRect();
      const style = getComputedStyle(root);
      const innerRight = cardRect.right - px(style.borderRightWidth) - px(style.paddingRight);
      const buy = root.querySelector('.buy-row .button-primary').getBoundingClientRect();
      const detail = root.querySelector('.buy-row .button-secondary').getBoundingClientRect();
      const factsStyle = getComputedStyle(root.querySelector('.facts'));
      const factStyle = getComputedStyle(root.querySelector('.fact'));
      const fitList = root.querySelector('.fit-line');
      const fitStyle = getComputedStyle(fitList);
      const fitItems = [...fitList.querySelectorAll('li')];
      const markTextGaps = fitItems.map(item => {
        const mark = item.querySelector('.fit-mark').getBoundingClientRect();
        const text = item.querySelector('span:last-child').getBoundingClientRect();
        return text.left - mark.right;
      });
      const fitItemGaps = fitItems.slice(1).map((item, index) => {
        const previous = fitItems[index].getBoundingClientRect();
        const current = item.getBoundingClientRect();
        return Math.abs(previous.top - current.top) < 1 ? current.left - previous.right : null;
      }).filter(gap => gap !== null);
      return {
        card,
        labelSpread: spread(labels), labelLeft: Math.min(...labels),
        contentSpread: spread(contents), contentLeft: Math.min(...contents),
        fullSpread: spread(full), fullLeft: Math.min(...full),
        buyHeight: buy.height, detailHeight: detail.height,
        detailRightGap: innerRight - detail.right,
        top: cardRect.top, bottom: cardRect.bottom,
        spacing: {
          padding: px(style.paddingTop),
          rowGap: px(style.rowGap),
          titleGap: px(getComputedStyle(root.querySelector('.pick-title')).rowGap),
          factsGap: px(factsStyle.rowGap),
          notesPadding: px(getComputedStyle(root.querySelector('.facts.notes')).paddingTop),
          buyGap: px(getComputedStyle(root.querySelector('.buy-row')).columnGap),
          labelGap: px(factStyle.columnGap),
        },
        fits: {
          rowGap: px(fitStyle.rowGap),
          columnGap: px(fitStyle.columnGap),
          markTextGaps,
          fitItemGaps,
        },
      };
    });
    const delta = document.querySelector('.delta-band');
    const deltaStyle = getComputedStyle(delta);
    const deltaFactsStyle = getComputedStyle(delta.querySelector('.facts'));
    const deltaFactStyle = getComputedStyle(delta.querySelector('.fact'));
    const deltaLabels = [...delta.querySelectorAll('.fact > h4')].map(node => node.getBoundingClientRect().left);
    const deltaContents = [...delta.querySelectorAll('.fact > ul')].map(node => node.getBoundingClientRect().left);
    const deltaFull = [delta.querySelector('.delta-cost'), delta.querySelector('.delta-advice')]
      .map(node => node.getBoundingClientRect().left);
    const deltaRect = delta.getBoundingClientRect();
    const deltaGroups = [...delta.querySelectorAll('.delta-group')].map(node => {
      const rect = node.getBoundingClientRect();
      const label = node.querySelector('h4').getBoundingClientRect();
      const content = node.querySelector('ul').getBoundingClientRect();
      return { top: rect.top, left: rect.left, width: rect.width, labelLeft: label.left, contentLeft: content.left };
    });
    const deltaItems = [delta.querySelector('.delta-cost'), ...delta.querySelectorAll('.delta-group')].map(node => {
      const rect = node.getBoundingClientRect();
      return {
        left: rect.left, right: rect.right, top: rect.top, bottom: rect.bottom,
        width: rect.width, centerY: (rect.top + rect.bottom) / 2,
      };
    });
    const deltaHeadingTops = [delta.querySelector('.delta-cost'), ...delta.querySelectorAll('.delta-group h4')]
      .map(node => node.getBoundingClientRect().top);
    const result = document.querySelector('.result-shell');
    const top = document.querySelector('.result-top');
    const grid = document.querySelector('.comparison-grid');
    return {
      cards,
      delta: {
        labelSpread: spread(deltaLabels), labelLeft: Math.min(...deltaLabels),
        contentSpread: spread(deltaContents), contentLeft: Math.min(...deltaContents),
        fullSpread: spread(deltaFull), fullLeft: Math.min(...deltaFull),
        groups: deltaGroups,
        items: deltaItems,
        headingTops: deltaHeadingTops,
        right: deltaRect.right,
        top: deltaRect.top, bottom: deltaRect.bottom,
        flexWrap: deltaStyle.flexWrap,
        factsDisplay: deltaFactsStyle.display,
        adviceBorderColor: getComputedStyle(delta.querySelector('.delta-advice')).borderTopColor,
        spacing: {
          padding: px(deltaStyle.paddingTop),
          rowGap: px(deltaStyle.rowGap),
          columnGap: px(deltaStyle.columnGap),
          factsGap: px(deltaFactsStyle.rowGap),
          factGap: px(deltaFactStyle.columnGap),
          marginTop: px(deltaStyle.marginTop),
        },
      },
      spacing: {
        resultShellGap: px(getComputedStyle(result).rowGap),
        resultTopGap: px(getComputedStyle(top).rowGap),
        comparisonRowGap: px(getComputedStyle(grid).rowGap),
        comparisonColumnGap: px(getComputedStyle(grid).columnGap),
      },
    };
  });
  for (const card of alignment.cards) {
    expect(card.labelSpread, card.card).toBeLessThanOrEqual(1);
    expect(card.contentSpread, card.card).toBeLessThanOrEqual(1);
    expect(card.fullSpread, card.card).toBeLessThanOrEqual(1);
    expect(Math.abs(card.fullLeft - card.labelLeft), card.card).toBeLessThanOrEqual(1);
    expect(card.contentLeft - card.labelLeft, card.card).toBeGreaterThan(50);
    expect(Math.abs(card.buyHeight - card.detailHeight), card.card).toBeLessThanOrEqual(1);
    expect(card.detailRightGap, card.card).toBeLessThanOrEqual(1);
    expect(card.detailRightGap, card.card).toBeGreaterThanOrEqual(-1);
    expect(card.spacing.padding).toBe(mobile ? 16 : 20);
    expect(card.spacing.rowGap).toBe(16);
    expect(card.spacing.titleGap).toBe(8);
    expect(card.spacing.factsGap).toBe(8);
    expect(card.spacing.notesPadding).toBe(16);
    expect(card.spacing.buyGap).toBe(8);
    expect(card.spacing.labelGap).toBe(mobile ? 8 : 16);
    expect(card.fits.rowGap).toBe(8);
    expect(card.fits.columnGap).toBe(16);
    expect(card.fits.markTextGaps.length).toBeGreaterThan(0);
    for (const gap of card.fits.markTextGaps) {
      expect(gap, `${card.card} fit mark-text gap`).toBeGreaterThanOrEqual(3);
      expect(gap, `${card.card} fit mark-text gap`).toBeLessThanOrEqual(5);
    }
    for (const gap of card.fits.fitItemGaps) {
      expect(gap, `${card.card} fit item gap`).toBeGreaterThanOrEqual(15);
      expect(gap, `${card.card} fit item gap`).toBeLessThanOrEqual(17);
    }
  }
  expect(alignment.delta.fullSpread).toBeLessThanOrEqual(1);
  expect(Math.abs(alignment.delta.fullLeft - alignment.cards[0].fullLeft)).toBeLessThanOrEqual(1);
  expect(alignment.delta.groups.length).toBeGreaterThanOrEqual(2);
  expect(alignment.delta.spacing.padding).toBe(mobile ? 16 : 20);
  expect(alignment.delta.spacing.rowGap).toBe(16);
  expect(alignment.delta.spacing.factGap).toBe(8);
  expect(alignment.spacing.resultShellGap).toBe(16);
  expect(alignment.spacing.resultTopGap).toBe(8);
  if (mobile) {
    expect(alignment.delta.labelSpread).toBeLessThanOrEqual(1);
    expect(alignment.delta.contentSpread).toBeLessThanOrEqual(1);
    expect(Math.abs(alignment.delta.labelLeft - alignment.cards[0].labelLeft)).toBeLessThanOrEqual(1);
    expect(Math.abs(alignment.delta.contentLeft - alignment.cards[0].contentLeft)).toBeLessThanOrEqual(1);
    for (const group of alignment.delta.groups) {
      expect(Math.abs(group.left - alignment.delta.groups[0].left)).toBeLessThanOrEqual(1);
    }
    expect(alignment.delta.groups[1].top).toBeGreaterThan(alignment.delta.groups[0].top);
    expect(alignment.delta.top - alignment.cards[0].bottom).toBeGreaterThanOrEqual(15);
    expect(alignment.delta.top - alignment.cards[0].bottom).toBeLessThanOrEqual(17);
    expect(alignment.cards[1].top - alignment.delta.bottom).toBeGreaterThanOrEqual(15);
    expect(alignment.cards[1].top - alignment.delta.bottom).toBeLessThanOrEqual(17);
    expect(alignment.delta.spacing.factsGap).toBe(8);
    expect(alignment.spacing.comparisonRowGap).toBe(16);
  } else {
    expect(alignment.delta.flexWrap).toBe('wrap');
    expect(alignment.delta.factsDisplay).toBe('contents');
    expect(alignment.delta.groups).toHaveLength(3);
    expect(alignment.delta.spacing.columnGap).toBe(32);
    expect(alignment.delta.spacing.rowGap).toBe(16);
    expect(alignment.delta.items).toHaveLength(4);
    expect(Math.max(...alignment.delta.headingTops) - Math.min(...alignment.delta.headingTops))
      .toBeLessThanOrEqual(1);
    for (let index = 0; index < alignment.delta.items.length - 1; index++) {
      const current = alignment.delta.items[index];
      const next = alignment.delta.items[index + 1];
      expect(next.left - current.right).toBeGreaterThanOrEqual(31);
      expect(next.left - current.right).toBeLessThanOrEqual(33);
      expect(Math.abs(next.top - current.top)).toBeLessThanOrEqual(1);
    }
    expect(alignment.delta.items[0].left).toBeGreaterThanOrEqual(alignment.cards[0].fullLeft - 1);
    expect(alignment.delta.items[0].left).toBeLessThanOrEqual(alignment.cards[0].fullLeft + 1);
    for (const item of alignment.delta.items.slice(1)) {
      expect(item.width).toBeLessThan(300);
    }
    expect(alignment.delta.adviceBorderColor).not.toBe('rgb(217, 222, 228)');
    expect(alignment.delta.adviceBorderColor).not.toBe('rgb(23, 32, 43)');
    expect(alignment.delta.spacing.marginTop).toBe(20);
    expect(alignment.delta.top - Math.max(alignment.cards[0].bottom, alignment.cards[1].bottom))
      .toBeGreaterThanOrEqual(19);
    expect(alignment.delta.top - Math.max(alignment.cards[0].bottom, alignment.cards[1].bottom))
      .toBeLessThanOrEqual(21);
    expect(alignment.spacing.comparisonColumnGap).toBe(20);
  }

  await page.evaluate(() => {
    document.querySelector('.pick-a .pick-name').textContent =
      'MSI 모던 A16 LE J1M-R7 WIN11 (16GB/512GB) 16형 대학생 코딩 노트북 정품';
  });
  const wrapped = await page.evaluate(() => {
    const nameLines = selector => {
      const node = document.querySelector(`${selector} .pick-name`);
      const range = document.createRange();
      range.selectNodeContents(node);
      return new Set([...range.getClientRects()].map(rect => Math.round(rect.top))).size;
    };
    return {
      aNameLines: nameLines('.pick-a'),
      bNameLines: nameLines('.pick-b'),
      overflow: document.documentElement.scrollWidth <= innerWidth,
    };
  });
  expect(wrapped.aNameLines).toBeGreaterThanOrEqual(2);
  expect(wrapped.overflow).toBe(true);

  if (!mobile) {
    const rows = await page.evaluate(() => {
      const rect = selector => document.querySelector(selector).getBoundingClientRect();
      const childTops = selector => [...document.querySelectorAll(`${selector} > *`)]
        .map(node => node.getBoundingClientRect().top);
      return {
        aRows: childTops('.pick-a'), bRows: childTops('.pick-b'),
        aNameTop: rect('.pick-a .pick-name').top, bNameTop: rect('.pick-b .pick-name').top,
        aPriceTop: rect('.pick-a .price-tag').top, bPriceTop: rect('.pick-b .price-tag').top,
        aBuyTop: rect('.pick-a .buy-row .button-primary').top,
        bBuyTop: rect('.pick-b .buy-row .button-primary').top,
        aDividerTop: rect('.pick-a .facts.notes').top,
        bDividerTop: rect('.pick-b .facts.notes').top,
        aBottom: rect('.pick-a').bottom, bBottom: rect('.pick-b').bottom,
      };
    });
    expect(wrapped.bNameLines).toBe(1);
    expect(rows.aRows).toHaveLength(5);
    expect(rows.bRows).toHaveLength(5);
    for (let index = 0; index < 5; index++) {
      expect(Math.abs(rows.aRows[index] - rows.bRows[index])).toBeLessThanOrEqual(1);
    }
    expect(Math.abs(rows.aNameTop - rows.bNameTop)).toBeLessThanOrEqual(1);
    expect(Math.abs(rows.aPriceTop - rows.bPriceTop)).toBeLessThanOrEqual(1);
    expect(Math.abs(rows.aBuyTop - rows.bBuyTop)).toBeLessThanOrEqual(1);
    expect(Math.abs(rows.aDividerTop - rows.bDividerTop)).toBeLessThanOrEqual(1);
    expect(Math.abs(rows.aBottom - rows.bBottom)).toBeLessThanOrEqual(1);

    const wrappedDelta = await page.evaluate(() => {
      const facts = document.querySelector('.delta-band > .facts');
      const first = facts.querySelector('.delta-group');
      facts.append(first.cloneNode(true), first.cloneNode(true));
      const items = [...facts.querySelectorAll('.delta-group')].map(node => Math.round(node.getBoundingClientRect().top));
      return {
        rows: new Set(items).size,
        overflow: document.documentElement.scrollWidth <= innerWidth,
      };
    });
    expect(wrappedDelta.rows).toBeGreaterThanOrEqual(2);
    expect(wrappedDelta.overflow).toBe(true);
  }
  await layout(page);

  await page.goto('/recommends/result?budget=170&purpose=CODING&also=DOCUMENT&also=PHOTO_DESIGN&also=VIDEO_EDIT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED&charger=true');
  await expect(page.locator('.pick-a .fit-line li')).toHaveCount(4);
  await expect(page.locator('.pick-b .fit-line li')).toHaveCount(4);
  const fitLayout = await page.evaluate(() => [...document.querySelectorAll('.pick .fit-line')].map(list => {
    const listRect = list.getBoundingClientRect();
    const items = [...list.querySelectorAll('li')].map(li => li.getBoundingClientRect());
    return {
      lines: new Set(items.map(rect => Math.round(rect.top))).size,
      overflow: items.some(rect => rect.right > listRect.right + 1 || rect.left < listRect.left - 1),
    };
  }));
  for (const fit of fitLayout) {
    expect(fit.overflow).toBe(false);
    expect(fit.lines).toBeGreaterThanOrEqual(mobile ? 2 : 1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('result one-line copy at 360px', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a')).toBeVisible();
  await expect(page.locator('.pick-b')).toBeVisible();
  await expect(page.locator('.pick-a .fit-line li')).toHaveCount(2);
  await expect(page.locator('.pick-b .fit-line li')).toHaveCount(2);
  for (const card of ['.pick-a', '.pick-b']) {
    await expect(page.locator(`${card} .pick-cautions`)).toBeVisible();
    await expect(page.locator(`${card} .pick-unknowns`)).toBeVisible();
    await expect(page.locator(`${card} .pick-reasons`)).toBeVisible();
  }
  const fitGeometry = await page.evaluate(() => [...document.querySelectorAll('.pick .fit-line')].map(list => {
    const items = [...list.querySelectorAll('li')];
    return {
      texts: items.map(item => item.textContent.trim().replace(/\s+/g, ' ')),
      rows: new Set(items.map(item => Math.round(item.getBoundingClientRect().top))).size,
      between: items[1].getBoundingClientRect().left - items[0].getBoundingClientRect().right,
      markText: items.map(item =>
        item.querySelector('span:last-child').getBoundingClientRect().left
        - item.querySelector('.fit-mark').getBoundingClientRect().right),
    };
  }));
  expect(fitGeometry).toHaveLength(2);
  for (const fits of fitGeometry) {
    expect(new Set(fits.texts)).toEqual(new Set(['코딩 충분', '사진·디자인 가능']));
    expect(fits.rows).toBe(1);
    expect(fits.between).toBeGreaterThanOrEqual(15);
    expect(fits.between).toBeLessThanOrEqual(17);
    for (const gap of fits.markText) {
      expect(gap).toBeGreaterThanOrEqual(3);
      expect(gap).toBeLessThanOrEqual(5);
    }
  }
  await layout(page);
  const copy = await page.evaluate(() => {
    const items = selector => [...document.querySelectorAll(selector)].map(element => {
      const rect = element.getBoundingClientRect();
      const lineHeight = parseFloat(getComputedStyle(element).lineHeight);
      return { text: element.textContent.trim(), height: rect.height, lineHeight };
    });
    return {
      condition: items('.condition-line'),
      fits: items('.pick .fit-line li'),
      fitRows: [...document.querySelectorAll('.pick .fit-line')].map(list =>
        new Set([...list.querySelectorAll('li')].map(li => Math.round(li.getBoundingClientRect().top))).size),
      specs: items('.pick .facts:not(.notes) .spec-line'),
      cautions: items('.pick .pick-cautions li'),
      unknowns: items('.pick .unknown-line'),
      reasons: items('.pick .pick-reasons li'),
      delta: items('.delta-band .delta-group li'),
    };
  });
  expect(copy.specs).toHaveLength(6);
  expect(copy.cautions.length).toBeGreaterThanOrEqual(2);
  expect(copy.reasons.length).toBeGreaterThanOrEqual(2);
  expect(copy.delta.length).toBeGreaterThanOrEqual(2);
  for (const group of ['condition', 'fits', 'specs', 'cautions', 'unknowns', 'reasons', 'delta']) {
    expect(copy[group].length, group).toBeGreaterThan(0);
    for (const item of copy[group]) {
      expect(item.height, `${group}: ${item.text}`).toBeLessThanOrEqual(item.lineHeight + 1);
    }
  }
  for (const rows of copy.fitRows) {
    expect(rows).toBe(1);
  }

  await page.goto('/recommends/result?budget=150&purpose=HEAVY_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED');
  const adjustResult = page.locator('.adjust-link .adjust-result').first();
  await expect(adjustResult).toContainText(' · 840,000원');
  await expect(adjustResult).not.toContainText('으로 바뀌어요');
  const adjustCopy = await adjustResult.evaluate(node => {
    const rect = node.getBoundingClientRect();
    const lineHeight = parseFloat(getComputedStyle(node).lineHeight);
    return { height: rect.height, lineHeight, text: node.textContent.trim() };
  });
  expect(adjustCopy.height, adjustCopy.text).toBeLessThanOrEqual(adjustCopy.lineHeight + 1);
  await layout(page);
  expect(errors).toEqual([]);
});

test.describe('without JavaScript', () => {
  test.use({ javaScriptEnabled: false });

  test('direct selection still produces a result and JS-only controls stay hidden', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByLabel('원하는 노트북', { exact: true })).toBeVisible();
    await expect(page.locator('[data-example-text]')).toHaveCount(3);
    for (const button of await page.locator('[data-example-text]').all()) await expect(button).toBeHidden();
    await page.getByLabel('원하는 노트북', { exact: true })
      .fill('대학생이고 매일 통학해요. 예산은 120만원이에요.');
    await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
    await expect(page).toHaveURL(/\/recommends\?/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('이렇게 이해했어요');

    await page.goto('/recommends');
    await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('150');
    await expect(page.locator('[data-budget-preset]').first()).toBeHidden();
    await page.getByLabel('최대 예산 (만원)').fill('84');
    await page.getByRole('radio', { name: /문서·강의/ }).check();
    await page.getByRole('radio', { name: /거의 집에서 써요/ }).check();
    await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
    await page.getByRole('button', { name: '추천 결과 보기', exact: true }).click();
    await expect(page).toHaveURL(/\/recommends\/result\?/);
    await expect(page.locator('.pick-a .price-tag-amount')).toHaveText('840,000원');
    await expect(page.locator('.delta-none')).toHaveText('더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.');
    await expect(page.getByRole('button', { name: '결과 공유하기', exact: true })).toBeHidden();
    await layout(page);
  });
});

test('stress: long text, breakpoint edges and mobile header row', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await expect(page.locator('.site-nav a')).toHaveCount(3);
  if (info.project.use.viewport.width === 360) {
    const rows = await page.locator('.site-nav a').evaluateAll(nodes =>
      nodes.map(node => Math.round(node.getBoundingClientRect().top)));
    expect(new Set(rows).size).toBe(1);
    const navGap = await page.locator('.site-nav').evaluate(node => parseFloat(getComputedStyle(node).columnGap));
    expect(navGap).toBeGreaterThanOrEqual(10);
    expect(navGap).toBeLessThanOrEqual(12);
    await layout(page);
  }
  await page.goto('/recommends/result?budget=150&purpose=DOCUMENT&carry=SOMEDAYS&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.error-panel')).toBeVisible();
  const injectLongResultText = async () => {
    await page.locator('.pick-a .pick-name').evaluate(node => {
      node.textContent = '테스트 노트북 긴 제품명 문서 작업과 이동을 위한 가벼운 모델 2026 한글EnglishLongProductNameWithoutSpaces';
    });
    await page.locator('.delta-advice').evaluate(node => {
      node.textContent = '긴 안내 문장도 끝까지 읽을 수 있어야 합니다. '.repeat(12)
        + 'https://example.invalid/' + 'longurl'.repeat(30);
    });
  };
  const resultUrl = '/recommends/result?budget=170&purpose=DOCUMENT&also=CODING&carry=SOMETIMES&os=WINDOWS_PREINSTALLED&charger=true';
  await page.goto(resultUrl);
  await injectLongResultText();
  await layout(page);
  if (info.project.use.viewport.width === 1440) {
    for (const state of ['home', 'form', 'result']) {
      if (state === 'home') await page.goto('/');
      else if (state === 'form') await page.goto('/recommends');
      else {
        await page.goto(resultUrl);
        await injectLongResultText();
      }
      for (const width of [599, 600, 899, 900]) {
        await page.setViewportSize({ width, height: 900 });
        await layout(page);
      }
    }
  }
  expect(errors).toEqual([]);
});
