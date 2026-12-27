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
  await expect(page.locator('link[rel="icon"]')).toHaveCount(2);
  const icoHref = await page.locator('link[rel="icon"][sizes="32x32"]').getAttribute('href');
  expect(icoHref).toMatch(/^\/favicon.*\.ico$/);
  const faviconHref = await page.locator('link[rel="icon"][type="image/svg+xml"]').getAttribute('href');
  expect(faviconHref).toMatch(/^\/favicon.*\.svg$/);
  const touchHref = await page.locator('link[rel="apple-touch-icon"]').getAttribute('href');
  expect(touchHref).toMatch(/^\/apple-touch-icon.*\.png$/);
  const favicon = await page.request.get(faviconHref);
  expect(favicon.ok()).toBe(true);
  expect(await favicon.text()).toContain('#FFDD33');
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
  await expect(textarea).toHaveAttribute('placeholder', '원하는 노트북을 적어 주세요');
  await expect(page.getByRole('button', { name: '노트북 추천 받기', exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: '직접 고를게요', exact: true })).toHaveAttribute('href', '/recommends');
  const examples = page.locator('[data-example-text]');
  await expect(examples).toHaveCount(3);
  await expect(examples).toHaveText(['100만원 대학생', '170만원 코딩', '150만원 사진']);
  await expect(examples.nth(0)).toHaveAttribute('data-example-text',
    '대학생이고 매일 통학해요. 문서 작업과 가끔 롤을 해요. 예산은 100만원이에요.');
  await expect(examples.nth(1)).toHaveAttribute('data-example-text',
    '재택근무를 주로 하고 가끔 출장을 가요. 코딩을 해요. 예산은 170만원이에요.');
  await expect(examples.nth(2)).toHaveAttribute('data-example-text',
    '사진 보정을 자주 해요. 가끔 들고 다녀요. 예산은 150만원이에요.');
  for (const example of await examples.all()) await expect(example).toBeVisible();
  await textarea.fill('내가 직접 적은 문장');
  for (const example of await examples.all()) await expect(example).toBeHidden();
  await textarea.fill('');
  for (const example of await examples.all()) await expect(example).toBeVisible();
  await expect(page.locator('.privacy-note')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('이름이나 연락처는 적지 마세요');
  await expect(page.locator('#main-content')).not.toContainText('적은 문장은 저장하지 않아요');
  await expect(page.locator('#main-content')).not.toContainText('OpenAI');

  const brand = page.locator('.site-brand');
  await expect(brand).toContainText('Laptop.GG');
  await expect(page.locator('.brand-tag')).toHaveCount(0);
  await expect(brand.locator('svg')).toHaveCount(1);
  await expect(page.locator('.site-header')).toHaveCSS('background-color', 'rgb(255, 221, 51)');
  await expect(page.locator('.site-nav a')).toHaveText(['추천받기', '노트북 도감']);
  for (const link of await page.locator('.site-nav a').all()) {
    await expect(link).toHaveAttribute('href', /\/(recommends|laptops)$/);
  }
  const navTops = await page.locator('.site-nav a').evaluateAll(nodes =>
    nodes.map(node => Math.round(node.getBoundingClientRect().top)));
  expect(new Set(navTops).size).toBe(1);

  const seenInput = await page.locator('#check-q').boundingBox();
  const seenButton = await page.locator('.seen .button').boundingBox();
  expect(Math.abs((seenInput.y + seenInput.height / 2) - (seenButton.y + seenButton.height / 2)))
    .toBeLessThanOrEqual(1.5);
  expect(seenButton.x).toBeGreaterThanOrEqual(seenInput.x + seenInput.width - 1);

  // Second entry.
  await page.locator('#check-q').fill('테스트 노트북');
  await page.getByRole('button', { name: '찾기', exact: true }).click();
  await expect(page).toHaveURL(/\/laptops\?q=/);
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
    await expect(item.locator('.goods-spec')).toHaveText(/^\d+형 · \d+GB · \d+GB$/);
    await expect(item.locator('.goods-price')).toHaveText(/원$/);
    await expect(item.locator('.goods-date')).toHaveText(/^\d+월 \d+일 확인$/);
  }
  const recentPrices = (await page.locator('.recent-item .goods-price').allTextContents())
    .map(text => Number(text.replace(/[^\d]/g, '')));
  expect(recentPrices).toEqual([...recentPrices].sort((a, b) => a - b));
  const freedosCard = page.locator('.recent-item').filter({ hasText: 'MSI 프리도스 게이밍 15' });
  await expect(freedosCard.locator('.goods-note')).toHaveText('윈도우 직접 설치 필요');
  const freedosPrice = await freedosCard.locator('.goods-price').boundingBox();
  const freedosNote = await freedosCard.locator('.goods-note').boundingBox();
  expect(freedosNote.y).toBeGreaterThanOrEqual(freedosPrice.y + freedosPrice.height - 1);
  const trimmedNameCard = page.locator('.recent-item').filter({ hasText: 'MSI 모던 A16 LE J1M-R7' });
  await expect(trimmedNameCard.locator('.recent-name')).toHaveText('MSI 모던 A16 LE J1M-R7');
  await expect(trimmedNameCard.locator('.goods-note')).toHaveCount(0);
  await expect(page.locator('.price-tag')).toHaveCount(0);
  const priceStyle = await page.locator('.recent-item .goods-price').first().evaluate(node => ({
    size: parseFloat(getComputedStyle(node).fontSize), weight: Number(getComputedStyle(node).fontWeight),
  }));
  expect(priceStyle.size).toBeGreaterThanOrEqual(18);
  expect(priceStyle.weight).toBeGreaterThanOrEqual(800);
  await expect(page.getByRole('link', { name: '모두 보기', exact: true })).toHaveAttribute('href', '/laptops');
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

test('home: empty submit keeps focus on input and shows the focus/invalid ring', async ({ page }) => {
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
  const form = page.locator('.interpret-form');
  await expect(textarea).toBeFocused();
  expect(await textarea.evaluate(node => node.matches(':user-invalid'))).toBe(true);
  expect(await form.evaluate(node => getComputedStyle(node).boxShadow)).toContain('rgb(23, 32, 43)');

  await textarea.evaluate(node => node.blur());
  await expect.poll(() => form.evaluate(node => getComputedStyle(node).boxShadow))
    .toContain('rgb(179, 38, 30)');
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
  await expect(page.locator('.pick-a .badge')).toHaveText('A 가장 잘 맞는 추천');
  await expect(page.locator('.pick-b .badge')).toHaveText('B RAM이 더 넉넉한 선택');
  await expect(page.locator('.pick-a .pick-name')).toHaveText('MSI 모던 A16 LE J1M-R7');
  await expect(page.locator('.pick-b .pick-name')).toHaveText('HP 옴니북 7 Aero 13-bg1043AU');
  await expect(page.locator('.pick-a .price strong')).toHaveText('840,000원');
  await expect(page.locator('.pick-b .price strong')).toHaveText('850,000원');
  await expect(page.locator('.pick-a .price')).toContainText('총비용');
  await expect(page.locator('.pick-a .price')).toContainText('확인');
  await expect(page.locator('.pick-b .photo img')).toHaveAttribute('src', '/image-placeholder.svg');
  for (const [pick, rows] of [['.pick-a', {
    cpu: '338H', gpu: 'Arc B370', os: '윈도우 11 홈', weight: '1.2kg', screen: '14형', ram: '16GB', ssd: '512GB',
  }], ['.pick-b', {
    cpu: '338H', gpu: 'Arc B370', os: '윈도우 11 홈', weight: '1.3kg', screen: '16형', ram: '32GB', ssd: '512GB',
  }]]) {
    const rowTexts = await page.locator(`${pick} .rows div`).allTextContents();
    expect(rowTexts.map(text => text.replace(/\s+/g, ' ').trim())).toEqual([
      `CPU${rows.cpu}`, `그래픽${rows.gpu}`, `운영체제${rows.os}`]);
    expect(rowTexts.join(' ')).not.toContain('인텔 338H');
    const tiles = page.locator(`${pick} .tiles div`);
    await expect(tiles).toHaveCount(4);
    await expect(tiles).toHaveText([
      `무게${rows.weight}`, `화면${rows.screen}`, `RAM${rows.ram}`, `SSD${rows.ssd}`]);
    const fits = page.locator(`${pick} .fits li`);
    await expect(fits).toHaveCount(3);
    await expect(fits.locator('svg')).toHaveCount(3);
    const fitTexts = (await fits.allTextContents()).map(text => text.trim().replace(/\s+/g, ' '));
    const parsedFits = fitTexts.map(text => {
      const match = text.match(/^(.+) (확인 필요|충분|가능|부족)$/);
      expect(match, text).not.toBeNull();
      return { label: match[1], verdict: match[2] };
    });
    expect(new Set(parsedFits.map(fit => fit.label))).toEqual(
      new Set(['문서·강의', '영상 편집', '롤·발로란트']));
    await expect(page.locator(`${pick} .fits`)).not.toContainText('사진·디자인');
    await expect(page.locator(`${pick} .fits`)).not.toContainText('고사양 게임');
    await expect(page.locator(`${pick} .notes h4`)).toHaveCount(0);
    for (const li of await page.locator(`${pick} .notes li`).all()) {
      await expect(li.locator('svg')).toHaveCount(1);
      await expect(li.locator('.sr-only')).toHaveCount(1);
    }
    await expect(page.locator(`${pick} .note-caution .sr-only`).first()).toContainText('감수할 점:');
    await expect(page.locator(`${pick} .note-reason .sr-only`).first()).toContainText('맞는 이유:');
    if (await page.locator(`${pick} .note-unknown`).count()) {
      await expect(page.locator(`${pick} .note-unknown .sr-only`).first()).toContainText('확인 못 함:');
    }
  }
  await expect(page.locator('.pick-a .note-caution')).toContainText('RAM을 나중에 못 늘려요.');
  await expect(page.locator('.pick-b .note-caution')).toContainText('RAM을 나중에 못 늘려요.');
  await expect(page.locator('.result-shell')).not.toContainText('확인하지 못한 점은 없어요');
  await expect(page.locator('.result-shell')).not.toContainText('감수할 점은 없어요');
  await expect(page.locator('.result-shell')).not.toContainText('윈도우가 포함되어 있어 바로 사용할 수 있어요');
  for (const pick of ['.pick-a', '.pick-b']) {
    const reasons = page.locator(`${pick} .note-reason`);
    const reasonCount = await reasons.count();
    expect(reasonCount).toBeGreaterThanOrEqual(1);
    expect(reasonCount).toBeLessThanOrEqual(3);
    await expect(page.locator(`${pick} .notes`)).not.toContainText('윈도우가 포함되어 있어');
    await expect(page.locator(`${pick} .notes`)).not.toContainText('충분해요');
  }
  await expect(page.locator('.pick-a .notes')).toContainText('1.2kg이라 매일 들고 다니기 가벼워요.');
  await expect(page.locator('.pick-a .notes')).toContainText('예산보다 36만원 덜 들어요.');
  await expect(page.locator('.pick-b .notes')).toContainText('RAM 32GB라 여러 작업을 함께 해도 넉넉해요.');
  await expect(page.locator('.pick-b .delta')).toHaveCount(0);
  await expect(page.locator('.picks > .delta')).toHaveCount(1);
  await expect(page.locator('.picks > *')).toHaveCount(3);
  const pickClasses = await page.locator('.picks > *').evaluateAll(nodes => nodes.map(node => node.className));
  expect(pickClasses).toEqual(['delta', 'pick pick-a', 'pick pick-b']);
  await expect(page.locator('.picks > .delta .delta-advice')).toHaveCount(1);
  const delta = page.locator('.delta');
  await expect(delta).toContainText('B는 10,000원 더 내면');
  await expect(delta).toContainText('좋아져요');
  await expect(delta).toContainText('나빠져요');
  await expect(delta).toContainText('달라져요');
  await expect(delta).toContainText('RAM 16 → 32GB');
  await expect(delta).toContainText('무게 1.2 → 1.3kg');
  await expect(delta).toContainText('화면 14 → 16형');
  await expect(delta).not.toContainText('RAM이 16GB에서 32GB로 늘어요.');
  await expect(page.locator('.delta-advice')).toContainText(/A/);
  await expect(page.locator('.delta-advice')).toContainText(/B/);
  await expect(page.locator('.delta-advice')).not.toContainText('10,000원');
  expect(await delta.evaluate(node => getComputedStyle(node).backgroundColor))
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
  await expect(page.locator('.pick-a .buy .button:not(.button-primary)')).toHaveText('자세히 보기');
  await expect(page.locator('.pick-a .buy .button:not(.button-primary)')).toHaveAttribute('href',
    '/laptops/4?budget=120&purpose=DOCUMENT&also=VIDEO_EDIT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&priority=BALANCED');
  await expect(page.locator('.pick-b .buy .button:not(.button-primary)')).toHaveText('자세히 보기');
  await expect(page.locator('.pick-b .buy .button:not(.button-primary)')).toHaveAttribute('href',
    '/laptops/5?budget=120&purpose=DOCUMENT&also=VIDEO_EDIT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&priority=BALANCED');
  await expect(page.locator('.pick-a .buy .button')).toHaveCount(2);
  await expect(page.locator('.pick-b .buy .button')).toHaveCount(2);

  await expect(page.locator('.adjustments')).toHaveCount(0);
  expect(await page.locator('.pick-a .photo').evaluate(node => getComputedStyle(node).backgroundColor))
    .toBe('rgb(255, 255, 255)');
  const deltaCost = page.locator('.delta-cost');
  const deltaStyle = await deltaCost.evaluate(node => ({
    fontSize: parseFloat(getComputedStyle(node).fontSize),
    fontWeight: Number(getComputedStyle(node).fontWeight),
  }));
  expect(deltaStyle.fontSize).toBeGreaterThanOrEqual(20);
  expect(deltaStyle.fontWeight).toBeGreaterThanOrEqual(800);
  const deltaLongFit = await deltaCost.evaluate(node => {
    const original = node.textContent;
    node.textContent = 'B는 1,250,000원 더 내면';
    const result = { scrollWidth: node.scrollWidth, clientWidth: node.clientWidth };
    node.textContent = original;
    return result;
  });
  expect(deltaLongFit.scrollWidth).toBeLessThanOrEqual(deltaLongFit.clientWidth + 1);
  await expect(page.getByRole('button', { name: '결과 공유하기', exact: true })).toBeVisible();
  await expect(page.locator('.result-top [data-share-result]')).toHaveCount(0);
  const shareBox = await page.getByRole('button', { name: '결과 공유하기', exact: true }).boundingBox();
  const picksBox = await page.locator('.picks').boundingBox();
  expect(shareBox.y).toBeGreaterThanOrEqual(picksBox.y + picksBox.height - 1);
  const aBox = await page.locator('.pick-a').boundingBox();
  const bBox = await page.locator('.pick-b').boundingBox();
  const deltaBox = await delta.boundingBox();
  if (info.project.use.viewport.width === 360) {
    await expect(page.locator('.duo')).toBeVisible();
    const duoBox = await page.locator('.duo').boundingBox();
    expect(duoBox.y).toBeLessThan(deltaBox.y + deltaBox.height);
    expect(deltaBox.y + deltaBox.height).toBeLessThanOrEqual(aBox.y + 1);
    expect(bBox.y).toBeGreaterThanOrEqual(aBox.y + aBox.height - 1);
    await expect(page.locator('.duo a')).toHaveCount(2);
    await expect(page.locator('.duo a').first()).toHaveAttribute('href', '#pick-a');
    await expect(page.locator('.duo a').last()).toHaveAttribute('href', '#pick-b');
    await expect(page.locator('.duo a').first()).toContainText('A MSI 모던 A16 LE J1M-R7');
    await expect(page.locator('.duo a').last()).toContainText('B HP 옴니북 7 Aero 13-bg1043AU');
    await page.locator('.duo a').last().click();
    await expect(page.locator('#pick-b')).toBeInViewport();
  } else {
    await expect(page.locator('.duo')).toBeHidden();
    expect(aBox.y).toBeGreaterThanOrEqual(deltaBox.y + deltaBox.height - 1);
    expect(aBox.y - (deltaBox.y + deltaBox.height)).toBeLessThanOrEqual(21);
    expect(Math.abs(aBox.y - bBox.y)).toBeLessThan(2);
    expect(bBox.x).toBeGreaterThanOrEqual(aBox.x + aBox.width - 1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('form: presets, limits, details, keyboard and share/tracking', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 조건을 골라 주세요');
  const restartLink = page.locator('.form-restart a');
  await expect(restartLink).toHaveText('처음부터 다시 고르기');
  await expect(restartLink).toHaveClass(/\bbutton\b/);
  await expect(restartLink).not.toHaveClass(/text-link/);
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
    node.matches(':focus-visible') && getComputedStyle(node.closest('label')).outlineStyle !== 'none')).toBe(true);
  await page.keyboard.press('ArrowDown');
  await expect(page.locator('input[name="purpose"][value="PHOTO_DESIGN"]')).toBeChecked();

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

test('home: waiting state shows the sentence, blocks double submit and restores after back', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await page.evaluate(() => {
    window.__holdSubmit = true;
    window.__submits = [];
    const form = document.querySelector('.interpret-form');
    form.addEventListener('submit', event => {
      window.__submits.push({
        defaultPrevented: event.defaultPrevented,
        title: document.querySelector('[data-home-title]').textContent,
        sentence: document.querySelector('[data-waiting-sentence]').textContent,
        status: document.querySelector('[data-interpret-status]').textContent,
        busy: form.getAttribute('aria-busy'),
        waiting: document.querySelector('[data-home-stage]').classList.contains('is-waiting'),
      });
      if (window.__holdSubmit) event.preventDefault();
    });
  });
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  const title = page.locator('[data-home-title]');
  const stage = page.locator('[data-home-stage]');
  const waiting = page.locator('[data-waiting]');
  const waitingSentence = page.locator('[data-waiting-sentence]');
  const status = page.locator('[data-interpret-status]');
  const inputLayer = page.locator('[data-home-input]');

  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  expect(await page.evaluate(() => window.__submits.length)).toBe(0);

  const sentence = '대학생이고 매일 통학해요. 문서 작업을 하고 가끔 롤도 해요. 예산은 120만원이에요.';
  await textarea.fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(title).toHaveText('AI가 문장을 읽고 있어요');
  await expect(title).toBeFocused();
  await expect(waiting).toBeVisible();
  await expect(waitingSentence).toHaveText(sentence);
  await expect(status).toHaveText('AI가 문장을 읽고 있어요');
  await expect(status).toHaveAttribute('role', 'status');
  await expect(status).toHaveAttribute('aria-live', 'polite');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');
  await expect(stage).toHaveClass(/is-waiting/);
  await expect(inputLayer).toHaveAttribute('aria-hidden', 'true');
  await expect(waiting).not.toHaveAttribute('aria-hidden', 'true');

  await page.evaluate(() => {
    const form = document.querySelector('.interpret-form');
    form.requestSubmit();
    form.requestSubmit();
  });
  const submits = await page.evaluate(() => window.__submits);
  expect(submits).toHaveLength(3);
  expect(submits[0]).toEqual({
    defaultPrevented: false,
    title: 'AI가 문장을 읽고 있어요',
    sentence,
    status: 'AI가 문장을 읽고 있어요',
    busy: 'true',
    waiting: true,
  });
  for (const blocked of submits.slice(1)) {
    expect(blocked.defaultPrevented).toBe(true);
    expect(blocked.title).toBe('AI가 문장을 읽고 있어요');
    expect(blocked.sentence).toBe(sentence);
    expect(blocked.status).toBe('AI가 문장을 읽고 있어요');
  }

  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(stage).not.toHaveClass(/is-waiting/);
  await expect(textarea).toHaveValue(sentence);
  await expect(textarea).toBeFocused();

  await page.evaluate(() => { window.__holdSubmit = false; });
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\?/);
  await page.goBack();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.locator('[data-home-title]')).toHaveText('어떤 노트북이 필요하세요?');
  await expect(page.locator('[data-waiting]')).toBeHidden();
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(page.locator('[data-interpret-status]')).toHaveText('');
  await expect(page.locator('#needs-text')).toHaveValue(sentence);
  await expect(page.locator('.examples .pill').first()).toBeHidden();
  expect(errors).toEqual([]);
});

test('home: waiting state recovers after 15 seconds with sentence preserved', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.evaluate(() => {
    window.__holdSubmit = true;
    window.__submits = [];
    const form = document.querySelector('.interpret-form');
    form.addEventListener('submit', event => {
      window.__submits.push({ defaultPrevented: event.defaultPrevented });
      if (window.__holdSubmit) event.preventDefault();
    });
  });
  const textarea = page.getByLabel('원하는 노트북', { exact: true });
  const title = page.locator('[data-home-title]');
  const waiting = page.locator('[data-waiting]');
  const waitingSentence = page.locator('[data-waiting-sentence]');
  const status = page.locator('[data-interpret-status]');
  const sentence = '대학생이고 매일 통학해요. 문서 작업을 하고 가끔 롤도 해요. 예산은 120만원이에요.';
  await textarea.fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(title).toHaveText('AI가 문장을 읽고 있어요');
  await expect(waiting).toBeVisible();
  await expect(waitingSentence).toHaveText(sentence);
  await expect(status).toHaveText('AI가 문장을 읽고 있어요');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');

  await page.clock.fastForward(14999);
  await expect(title).toHaveText('AI가 문장을 읽고 있어요');
  await expect(waiting).toBeVisible();
  await expect(status).toHaveText('AI가 문장을 읽고 있어요');
  await page.evaluate(() => {
    const form = document.querySelector('.interpret-form');
    form.requestSubmit();
    form.requestSubmit();
  });
  const submits = await page.evaluate(() => window.__submits);
  expect(submits).toHaveLength(3);
  for (const blocked of submits.slice(1)) {
    expect(blocked.defaultPrevented).toBe(true);
  }

  await page.clock.fastForward(1);
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(textarea).toHaveValue(sentence);
  await expect(textarea).toBeFocused();

  await page.evaluate(() => { window.__holdSubmit = false; });
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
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
  await expect(page.locator('.steps')).toHaveCount(0);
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
  await expect(page.locator('.card-progress')).toHaveClass(/\bsr-only\b/);
  await expect(page.locator('.steps i')).toHaveCount(4);
  await expect(page.locator('.steps i.on')).toHaveCount(1);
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
  await expect(page.locator('.steps i.on')).toHaveCount(2);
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

test('sentence cards: options stack in one column and equalize at wide widths', async ({ page }) => {
  const errors = guardConsole(page);
  const cards = [
    { url: '/recommends/ask', title: '주로 무엇을 하세요?', choices: 7 },
    { url: '/recommends/ask?purpose=DOCUMENT', title: '예산은 얼마까지 괜찮으세요?', choices: 6 },
    { url: '/recommends/ask?purpose=DOCUMENT&budget=1200000', title: '얼마나 들고 다니세요?', choices: 3 },
    { url: '/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=DAILY', title: '어떤 노트북이 좋으세요?', choices: 4 },
  ];
  for (const viewport of [
    { width: 360, height: 800 },
    { width: 768, height: 900 },
    { width: 1440, height: 900 },
  ]) {
    await page.setViewportSize({ width: viewport.width, height: viewport.height });
    for (const card of cards) {
      await page.goto(card.url);
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(card.title);
      const metrics = await page.locator('.card-choices .card-choice').evaluateAll(nodes =>
        nodes.map(node => {
          const box = node.getBoundingClientRect();
          const range = document.createRange();
          range.selectNodeContents(node.querySelector('span:first-child'));
          const rects = [...range.getClientRects()].filter(rect => rect.width > 0 && rect.height > 0);
          return {
            text: node.textContent.trim(),
            left: Math.round(box.left),
            width: Math.round(box.width),
            height: Math.round(box.height),
            lines: new Set(rects.map(rect => Math.round(rect.top))).size,
          };
        }));
      expect(metrics, `${viewport.width} ${card.title}`).toHaveLength(card.choices);
      expect(new Set(metrics.map(item => item.left)).size, `${viewport.width} ${card.title} columns`).toBe(1);
      expect(new Set(metrics.map(item => item.width ?? item.left)).size).toBe(1);
      for (const item of metrics) expect(item.height, `${viewport.width} ${item.text}`).toBeGreaterThanOrEqual(60);
      if (viewport.width >= 768) {
        expect(new Set(metrics.map(item => item.height)).size, `${viewport.width} ${card.title} heights`).toBe(1);
        for (const item of metrics) {
          expect(item.lines, `${viewport.width} ${card.title}: ${item.text}`).toBe(1);
        }
      }
      await layout(page);
    }
  }
  expect(errors).toEqual([]);
});

test('sentence cards: example prompt submits its full sentence and asks only the OS card', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  const example = page.locator('[data-example-text]').first();
  const sentence = await example.getAttribute('data-example-text');
  await example.click();

  await expect(page).toHaveURL(/\/recommends\/ask\?/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await expect(page.getByRole('heading', { level: 1 })).toBeFocused();
  await expect(page.locator('.card-progress')).toHaveCount(0);
  await expect(page.locator('.steps')).toHaveCount(0);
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

test('question card: chosen answer gets a busy spinner, blocks double presses and budget input matches', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=DAILY');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('어떤 노트북이 좋으세요?');
  await page.evaluate(() => {
    window.__holdAsk = true;
    window.__askSubmits = [];
    document.querySelectorAll('[data-ask-form]').forEach(form => form.addEventListener('submit', event => {
      window.__askSubmits.push({ defaultPrevented: event.defaultPrevented });
      if (window.__holdAsk) event.preventDefault();
    }));
  });
  const choice = page.getByRole('button', { name: '맥북', exact: true });
  await choice.click();
  await expect(choice).toHaveClass(/busy/);
  await expect(choice.locator('.spin')).toBeVisible();
  await expect(choice.locator('svg')).toBeHidden();
  await expect(choice).toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.ask')).toHaveAttribute('aria-busy', 'true');

  await page.evaluate(() => {
    const forms = [...document.querySelectorAll('[data-ask-form]')];
    forms[1].requestSubmit();
    forms[2].requestSubmit();
  });
  const submits = await page.evaluate(() => window.__askSubmits);
  expect(submits.length).toBeGreaterThanOrEqual(3);
  expect(submits[0].defaultPrevented).toBe(false);
  for (const blocked of submits.slice(1)) expect(blocked.defaultPrevented).toBe(true);

  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(choice).not.toHaveClass(/busy/);
  await expect(choice.locator('.spin')).toBeHidden();
  await expect(choice.locator('svg')).toBeVisible();
  await expect(choice).not.toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.ask')).not.toHaveAttribute('aria-busy', 'true');

  await page.goto('/recommends/ask?purpose=DOCUMENT');
  const budgetInput = page.getByLabel('예산 직접 입력 (만원)');
  const style = await budgetInput.evaluate(node => {
    const css = getComputedStyle(node);
    return {
      height: node.getBoundingClientRect().height,
      radius: css.borderRadius,
      fontSize: parseFloat(css.fontSize),
      fontWeight: Number(css.fontWeight),
      width: node.getBoundingClientRect().width,
    };
  });
  expect(style.height).toBeGreaterThanOrEqual(60);
  expect(style.radius).toBe('16px');
  expect(style.fontSize).toBeGreaterThanOrEqual(22);
  expect(style.fontWeight).toBeGreaterThanOrEqual(800);
  expect(style.width).toBeGreaterThanOrEqual(120);
  expect(await budgetInput.evaluate(node => node.getBoundingClientRect().right <= node.closest('.ask').getBoundingClientRect().right)).toBe(true);
  const budgetButton = page.getByRole('button', { name: '확인', exact: true });
  expect((await budgetButton.boundingBox()).height).toBeGreaterThanOrEqual(60);
  await expect(budgetButton.locator('svg')).toHaveCount(1);
  await expect(budgetButton.locator('.spin')).toBeHidden();
  await layout(page);
  expect(errors).toEqual([]);
});

test('question card: recovers after 15 seconds so the answer can be retried', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/recommends/ask?purpose=DOCUMENT&budget=1200000&carry=DAILY');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.evaluate(() => {
    window.__askHolds = [];
    document.querySelectorAll('[data-ask-form]').forEach(form => form.addEventListener('submit', event => {
      window.__askHolds.push(event.defaultPrevented);
      event.preventDefault();
    }));
  });
  const choice = page.getByRole('button', { name: '맥북', exact: true });
  await choice.click();
  await expect(choice).toHaveClass(/busy/);
  await expect(choice.locator('.spin')).toBeVisible();
  await page.clock.fastForward(14999);
  await expect(choice).toHaveClass(/busy/);
  await page.clock.fastForward(1);
  await expect(choice).not.toHaveClass(/busy/);
  await expect(choice.locator('.spin')).toBeHidden();
  await expect(choice.locator('svg')).toBeVisible();
  await expect(choice).not.toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.ask')).not.toHaveAttribute('aria-busy', 'true');

  await choice.click();
  await expect(choice).toHaveClass(/busy/);
  expect(await page.evaluate(() => window.__askHolds)).toEqual([false, false]);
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
  expect(barStyle.background).toBe('rgba(243, 245, 247, 0.94)');
  expect(barStyle.borderTop).toBe('0px');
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
  await expect.poll(async () => {
    const [lastOsBox, barBox] = await Promise.all([lastOs.boundingBox(), bar.boundingBox()]);
    return lastOsBox.y + lastOsBox.height - barBox.y;
  }).toBeLessThanOrEqual(1);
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

test('form: must checkboxes default on for empty values and empty must does not filter', async ({ page }) => {
  const errors = guardConsole(page);
  const weightMust = page.getByRole('checkbox', { name: '최대 무게 꼭 필요해요' });
  const ramMust = page.getByRole('checkbox', { name: '최소 메모리 꼭 필요해요' });
  const storageMust = page.getByRole('checkbox', { name: '최소 저장 공간 꼭 필요해요' });
  const screenMust = page.getByRole('checkbox', { name: '화면 크기 꼭 필요해요' });
  const upgradeMust = page.getByRole('checkbox', { name: '메모리 추가 가능 꼭 필요해요' });
  await page.goto('/recommends');
  await page.locator('details.more-conditions > summary').click();
  await expect(weightMust).toBeChecked();
  await expect(ramMust).toBeChecked();
  await expect(storageMust).toBeChecked();
  await expect(screenMust).toBeChecked();
  await expect(upgradeMust).not.toBeChecked();

  await page.goto('/recommends?budget=120&purpose=CODING&carry=DAILY&os=WINDOWS_PREINSTALLED&minRam=32');
  expect(await page.locator('details.more-conditions').evaluate(node => node.open)).toBe(true);
  await expect(page.getByLabel('최소 메모리 (GB)')).toHaveValue('32');
  await expect(ramMust).not.toBeChecked();
  await expect(weightMust).toBeChecked();
  await expect(storageMust).toBeChecked();
  await expect(screenMust).toBeChecked();

  await page.goto('/recommends?budget=120&purpose=CODING&carry=DAILY&os=WINDOWS_PREINSTALLED&must=ram');
  expect(await page.locator('details.more-conditions').evaluate(node => node.open)).toBe(false);

  await page.goto('/recommends');
  await page.getByRole('button', { name: '추천 결과 보기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  const submitted = new URL(page.url());
  expect(submitted.searchParams.getAll('must')).toEqual([]);
  for (const key of ['maxWeight', 'minRam', 'minStorage', 'minScreen', 'maxScreen']) {
    expect(submitted.searchParams.getAll(key).filter(Boolean)).toEqual([]);
  }
  await expect(page.locator('.error-panel')).toHaveCount(0);
  await layout(page);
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
        const input = card.querySelector('input').getBoundingClientRect();
        const text = card.querySelector('strong').getBoundingClientRect();
        return {
          input: Math.abs((input.top + input.bottom) / 2 - (box.top + box.bottom) / 2),
          text: Math.abs((text.top + text.bottom) / 2 - (box.top + box.bottom) / 2),
          gap: input.left - text.right,
          rightGap: box.right - input.right,
          rightSide: input.left >= text.right - 1,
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
  expect(metrics.purpose.rowCount).toBe(mobile ? 2 : 3);
  expect(metrics.carry.rowCount).toBe(mobile ? 1 : 3);
  expect(metrics.operatingSystem.rowCount).toBe(mobile ? 1 : 3);
  for (const [name, group] of Object.entries(metrics)) {
    expect(group.minHeight, name).toBeGreaterThanOrEqual(mobile ? 56 : 60);
    expect(group.maxHeight - group.minHeight, name).toBeLessThanOrEqual(1);
    for (const offset of group.centerOffsets) {
      expect(offset.input, name).toBeLessThanOrEqual(1.5);
      expect(offset.text, name).toBeLessThanOrEqual(1.5);
      expect(offset.rightSide, name).toBe(true);
      expect(offset.gap, name).toBeGreaterThanOrEqual(8);
      expect(offset.rightGap, name).toBeGreaterThanOrEqual(mobile ? 11 : 15);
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
  await page.goto('/recommends');
  const formSelector = '.needs-form';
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
  expect(Math.abs(metrics.alsoGap - metrics.purposeGap)).toBeLessThanOrEqual(1);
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
  for (const path of ['/', '/recommends', '/laptops', '/compare?ids=4&ids=5', '/instagram']) {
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
  await page.goto('/recommends/result?budget=70&purpose=DOCUMENT&carry=HOME&os=WINDOWS_SELF_INSTALL');
  const pick = page.locator('.pick-a');
  await expect(pick).toContainText('프리도스');
  await expect(pick.locator('.price span')).toContainText('판매가');
  await expect(pick.locator('.price b')).toHaveText('윈도우 직접 설치 필요');
  expect((await pick.locator('.note-unknown').allTextContents()).join(' ')).not.toContain('윈도우 구입비');
  await expect(pick.locator('.price')).not.toContainText('총비용');
  await layout(page);

  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a .price span')).toContainText('총비용');
  await expect(page.locator('.pick-b .price span')).toContainText('총비용');
  await expect(page.locator('.pick .price b')).toHaveCount(0);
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
  const homeLink = page.getByRole('link', { name: '홈으로 가기', exact: true });
  await expect(homeLink).toHaveClass(/\bbutton\b/);
  await expect(homeLink).toHaveClass(/button-secondary/);
  await expect(homeLink).not.toHaveClass(/text-link/);
  const errorDescription = page.locator('.error-panel .section-lead');
  await expect(errorDescription).toHaveText('대상이 삭제되었거나 주소가 바뀌었을 수 있어요.');
  expect(await errorDescription.evaluate(node => getComputedStyle(node).color)).toBe('rgb(85, 96, 110)');
  const apiError = await page.request.get('/api/not-a-route', { headers: { Accept: 'application/json' } });
  expect(apiError.status()).toBe(404);
  expect(apiError.headers()['content-type']).toContain('application/json');
  const apiBody = await apiError.json();
  expect(apiBody).toMatchObject({ status: 404, error: 'Not Found', path: '/api/not-a-route' });
  expect(apiBody).not.toHaveProperty('errorTitle');
  await layout(page);
  expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
});

test('results: B absent single card, empty proposal link and long error screens', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=84&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.result-shell')).not.toContainText('더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.');
  await expect(page.locator('.delta')).toHaveCount(0);
  await expect(page.locator('.duo')).toHaveCount(0);
  await expect(page.locator('.pick')).toHaveCount(1);
  await expect(page.locator('.pick-a .badge')).toHaveText('가장 잘 맞는 추천');
  await expect(page.locator('.pick-a .price strong')).toHaveText('840,000원');
  await expect(page.locator('.pick-a .price')).toContainText('총비용');
  await expect(page.locator('.condition-line')).toContainText('84만원');
  await expect(page.locator('.top-note')).toHaveCount(1);
  const cardOrder = await page.locator('.pick-a > *').evaluateAll(nodes =>
    nodes.map(node => node.className.split(/\s+/)[0]));
  expect(cardOrder).toEqual(['photo', 'pick-name', 'price', 'fits', 'tiles', 'rows', 'notes', 'buy']);
  if (info.project.use.viewport.width === 1440) {
    const resultIn = await page.locator('.result-in').boundingBox();
    const card = await page.locator('.pick-a').boundingBox();
    const photo = await page.locator('.pick-a .photo').boundingBox();
    const badge = page.locator('.pick-a .badge');
    const badgeBox = await badge.boundingBox();
    expect(Math.abs(resultIn.width - 600)).toBeLessThanOrEqual(1);
    expect(Math.abs(card.width - 600)).toBeLessThanOrEqual(1);
    expect(Math.abs(resultIn.x + resultIn.width / 2 - 720)).toBeLessThanOrEqual(1);
    expect(Math.abs(photo.height - 420)).toBeLessThanOrEqual(1);
    expect(badgeBox.x - card.x).toBeGreaterThanOrEqual(19);
    expect(badgeBox.x - card.x).toBeLessThanOrEqual(21);
    expect(badgeBox.y - card.y).toBeGreaterThanOrEqual(19);
    expect(badgeBox.y - card.y).toBeLessThanOrEqual(21);
    expect(await badge.evaluate(node => getComputedStyle(node).backgroundColor)).toBe('rgb(255, 221, 51)');
  }
  await layout(page);

  await page.goto('/recommends/result?budget=10&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('추천 결과');
  await expect(page.locator('.condition-line')).toContainText('10만원');
  await expect(page.locator('.condition-line')).not.toContainText('최대');
  await expect(page.locator('.top-note')).toHaveCount(1);
  await expect(page.getByRole('heading', { name: '조건에 맞는 제품이 없지만, 이건 어때요?' })).toHaveCount(0);
  await expect(page.getByRole('heading', { name: '딱 맞는 제품은 없지만, 이건 어때요?' })).toBeVisible();
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('조건을 바꿔 보면');
  await expect(page.locator('.result-shell')).not.toContainText('그래도 맞는 제품이 없어요');
  const proposalCards = page.locator('.pick-proposal');
  await expect(proposalCards).toHaveCount(2);
  await expect(proposalCards.locator('.badge')).toHaveText(['예산 840,000원이면', '직접 설치하고 예산 700,000원이면']);
  await expect(proposalCards.locator('.pick-name')).toHaveText(['MSI 모던 A16 LE J1M-R7', 'MSI 프리도스 게이밍 15']);
  await expect(proposalCards.locator('.price strong')).toHaveText(['840,000원', '700,000원']);
  await expect(page.locator('.relaxation-panel')).toHaveCount(0);
  for (const [index, slot, id] of [[0, 'A', '4'], [1, 'B', '2']]) {
    const card = proposalCards.nth(index);
    await expect(card).toHaveAttribute('id', `pick-proposal-${index + 1}`);
    const buy = card.locator('a[data-track-event="BUY_CLICK"]');
    await expect(buy).toHaveText('쿠팡에서 가격 보기');
    await expect(buy).toHaveAttribute('data-track-slot', slot);
    await expect(buy).toHaveAttribute('data-track-laptop-id', id);
    await expect(buy).toHaveAttribute('data-track-purpose', 'DOCUMENT');
    await expect(buy).toHaveAttribute('data-track-budget', '100000');
    await expect(buy).toHaveAttribute('data-track-carry', 'HOME');
    await expect(buy).toHaveAttribute('data-track-os', 'WINDOWS_PREINSTALLED');
    const resultLink = card.locator('.buy-result-link');
    await expect(resultLink).toHaveText('이 조건으로 추천 보기');
    await expect(resultLink).toHaveAttribute('href', /^\/recommends\/result\?/);
    await expect(card.locator('.buy .button')).toHaveCount(3);
  }
  const reasons = page.locator('.reason-list li');
  const reasonCount = await reasons.count();
  expect(reasonCount).toBeGreaterThanOrEqual(1);
  expect(reasonCount).toBeLessThanOrEqual(3);
  const counts = await page.locator('.reason-list .reason-count').allTextContents();
  const numbers = counts.map(text => Number(text.replace(/[^\d]/g, '')));
  expect(numbers).toEqual([...numbers].sort((a, b) => b - a));
  await expect(page.locator('.empty-footer')).toContainText('노트북 도감 보기');
  await expect(page.locator('.empty-footer [data-share-result]')).toBeAttached();
  const catalogLink = page.getByRole('link', { name: '노트북 도감 보기', exact: true });
  await expect(catalogLink).toHaveAttribute('href', '/laptops');
  await expect(catalogLink).toHaveClass(/\bbutton\b/);
  await expect(catalogLink).not.toHaveClass(/text-link/);
  const footer = await page.locator('.empty-footer').evaluate(node => {
    const style = getComputedStyle(node);
    return { columnGap: parseFloat(style.columnGap), rowGap: parseFloat(style.rowGap) };
  });
  expect(footer.columnGap).toBe(16);
  expect(footer.rowGap).toBe(16);
  await proposalCards.first().locator('.buy-result-link').click();
  await expect(page).toHaveURL(/budget=840000/);
  await expect(page.locator('.pick-a .price strong')).toHaveText('840,000원');
  await expect(page.locator('.delta')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.');

  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&also=HEAVY_GAME&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { name: '딱 맞는 제품은 없지만, 이건 어때요?' })).toBeVisible();
  await expect(page.locator('.pick-proposal')).toHaveCount(2);
  await expect(page.locator('.pick-proposal .badge')).toHaveText(['윈도우를 직접 설치하면', '고사양 게임을 빼면']);
  await expect(page.locator('.pick-proposal .pick-name')).toHaveText(['MSI 프리도스 게이밍 15', 'MSI 모던 A16 LE J1M-R7']);
  await expect(page.locator('.relaxation-link')).toHaveCount(1);
  const raiseBudget = page.locator('.relaxation-link');
  await expect(raiseBudget.locator('.relaxation-label')).toHaveText('예산 올리기');
  await expect(raiseBudget.locator('.relaxation-amount')).toHaveText('1,050,000원');
  await expect(page.locator('.top-note')).toHaveCount(1);
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await expect(page.locator('.result-shell')).not.toContainText('조건을 바꿔 보면');
  if (info.project.use.viewport.width === 1440) {
    const empty = await page.locator('.empty-result').boundingBox();
    const resultIn = await page.locator('.result-in').boundingBox();
    expect(Math.abs(empty.width - resultIn.width)).toBeLessThanOrEqual(1);
    expect(Math.abs(empty.width - 1120)).toBeLessThanOrEqual(1);
    const proposalsBox = await page.locator('.proposal-picks').boundingBox();
    const relaxationPanel = await page.locator('.relaxation-panel').boundingBox();
    const reasonPanel = await page.locator('.reason-panel').boundingBox();
    const emptyTitle = await page.locator('#empty-title').boundingBox();
    for (const box of [proposalsBox, relaxationPanel, reasonPanel]) {
      expect(Math.abs(box.width - 1120)).toBeLessThanOrEqual(1);
      expect(Math.abs(box.x - emptyTitle.x)).toBeLessThanOrEqual(1);
    }
    const sideBySide = await page.evaluate(() => {
      const cards = [...document.querySelectorAll('.pick-proposal')].map(root => {
        const box = root.getBoundingClientRect();
        const rows = ['.photo', '.pick-name', '.price', '.fits', '.tiles', '.rows', '.notes', '.buy'];
        return {
          box: { top: box.top, bottom: box.bottom, left: box.left, right: box.right, width: box.width, height: box.height },
          rows: Object.fromEntries(rows.map(row => {
            const rect = root.querySelector(`:scope > ${row}`).getBoundingClientRect();
            return [row, { top: rect.top, height: rect.height }];
          })),
          buttons: [...root.querySelectorAll('.buy .button')].map(button => {
            const rect = button.getBoundingClientRect();
            return { top: rect.top, height: rect.height };
          }),
        };
      });
      return { cards };
    });
    const [first, second] = sideBySide.cards;
    expect(Math.abs(first.box.top - second.box.top)).toBeLessThanOrEqual(1);
    expect(Math.abs(first.box.height - second.box.height)).toBeLessThanOrEqual(1);
    expect(Math.abs(first.box.width - second.box.width)).toBeLessThanOrEqual(1);
    expect(Math.abs(first.box.width - 550)).toBeLessThanOrEqual(1);
    expect(second.box.left - first.box.right).toBeGreaterThanOrEqual(19);
    expect(second.box.left - first.box.right).toBeLessThanOrEqual(21);
    for (const row of ['.photo', '.pick-name', '.price', '.fits', '.tiles', '.rows', '.notes', '.buy']) {
      expect(Math.abs(first.rows[row].top - second.rows[row].top), row).toBeLessThanOrEqual(1);
      expect(Math.abs(first.rows[row].height - second.rows[row].height), row).toBeLessThanOrEqual(1);
    }
    expect(first.buttons).toHaveLength(3);
    expect(second.buttons).toHaveLength(3);
    for (let index = 0; index < 3; index++) {
      expect(Math.abs(first.buttons[index].top - second.buttons[index].top)).toBeLessThanOrEqual(1);
      expect(Math.abs(first.buttons[index].height - second.buttons[index].height)).toBeLessThanOrEqual(1);
    }
  } else {
    const stacked = await page.evaluate(() => [...document.querySelectorAll('.pick-proposal')].map(card => {
      const box = card.getBoundingClientRect();
      return { top: box.top, bottom: box.bottom, left: box.left, right: box.right };
    }));
    expect(stacked[1].top).toBeGreaterThanOrEqual(stacked[0].bottom - 1);
    expect(Math.abs(stacked[0].left - stacked[1].left)).toBeLessThanOrEqual(1);
    expect(Math.abs(stacked[0].right - stacked[1].right)).toBeLessThanOrEqual(1);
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
  const errorRestart = page.getByRole('link', { name: '처음부터 고르기', exact: true });
  await expect(errorRestart).toHaveClass(/\bbutton\b/);
  await expect(errorRestart).not.toHaveClass(/text-link/);
  await layout(page);
  expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
});

test('empty result proposals: two cards, leftover link and reasons at 360px', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&also=HEAVY_GAME&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.getByRole('heading', { name: '딱 맞는 제품은 없지만, 이건 어때요?' })).toBeVisible();
  await expect(page.locator('.top-note')).toHaveCount(1);
  const cards = page.locator('.pick-proposal');
  await expect(cards).toHaveCount(2);
  await expect(cards.locator('.badge')).toHaveText(['윈도우를 직접 설치하면', '고사양 게임을 빼면']);
  for (const [index, slot] of [[0, 'A'], [1, 'B']]) {
    const card = cards.nth(index);
    const buttons = card.locator('.buy .button');
    await expect(buttons).toHaveText(['쿠팡에서 가격 보기', '자세히 보기', '이 조건으로 추천 보기']);
    await expect(card.locator('a[data-track-event="BUY_CLICK"]')).toHaveAttribute('data-track-slot', slot);
    const geometry = await card.evaluate(node => {
      const box = node.getBoundingClientRect();
      const controls = [...node.querySelectorAll('.buy .button')].map(control => control.getBoundingClientRect());
      const badge = node.querySelector('.badge').getBoundingClientRect();
      return {
        overflow: controls.some(control => control.left < box.left - 1 || control.right > box.right + 1),
        badgeInside: badge.left >= box.left - 1 && badge.right <= box.right + 1,
      };
    });
    expect(geometry.overflow).toBe(false);
    expect(geometry.badgeInside).toBe(true);
  }
  const links = page.locator('.relaxation-link');
  await expect(links).toHaveCount(1);
  await expect(links.locator('.relaxation-label')).toHaveText(['예산 올리기']);
  await expect(links.locator('.relaxation-amount')).toHaveText(['1,050,000원']);
  const link = links.first();
  await expect(link).toHaveAttribute('data-track-event', 'ADJUST_CLICK');
  await expect(link).toHaveAttribute('data-track-slot', 'A');
  await expect(link).toHaveAttribute('data-track-purpose', 'DOCUMENT');
  await expect(link).toHaveAttribute('data-track-budget', '900000');
  await expect(link).toHaveAttribute('data-track-carry', 'HOME');
  await expect(link).toHaveAttribute('data-track-os', 'WINDOWS_PREINSTALLED');
  await expect(link).toHaveAttribute('href', /^\/recommends\/result\?/);
  const row = await link.evaluate(node => {
    const label = node.querySelector('.relaxation-label');
    const amount = node.querySelector('.relaxation-amount');
    return { height: node.getBoundingClientRect().height, labelWeight: Number(getComputedStyle(label).fontWeight) };
  });
  expect(row.height).toBeGreaterThanOrEqual(48);
  expect(row.labelWeight).toBeGreaterThanOrEqual(700);
  const structure = await page.evaluate(() => ({
    section: [...document.querySelector('.empty-result').children].map(node => node.className || node.id),
    footer: [...document.querySelector('.empty-footer').children].map(node => node.className || node.tagName.toLowerCase()),
  }));
  expect(structure.section).toEqual(['empty-title', 'proposal-picks two-cards', 'relaxation-panel', 'reason-panel', 'empty-footer']);
  expect(structure.footer).toEqual(['p', 'result-share']);
  await expect(page.locator('.reason-title')).toHaveText('맞지 않은 이유');
  const order = await page.evaluate(() => {
    const rect = selector => document.querySelector(selector).getBoundingClientRect();
    return {
      titleBottom: rect('#empty-title').bottom,
      proposalsTop: rect('.proposal-picks').top,
      proposalsBottom: rect('.proposal-picks').bottom,
      relaxationTop: rect('.relaxation-panel').top,
      relaxationBottom: rect('.relaxation-panel').bottom,
      reasonTop: rect('.reason-panel').top,
    };
  });
  expect(order.proposalsTop).toBeGreaterThanOrEqual(order.titleBottom - 1);
  expect(order.relaxationTop).toBeGreaterThanOrEqual(order.proposalsBottom + 7);
  expect(order.reasonTop).toBeGreaterThanOrEqual(order.relaxationBottom + 7);
  await expect(page.locator('.adjustments')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: no result with a single proposal card', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=10&purpose=DOCUMENT&carry=HOME&os=WINDOWS_SELF_INSTALL');
  await expect(page.getByRole('heading', { name: '딱 맞는 제품은 없지만, 이건 어때요?' })).toBeVisible();
  const card = page.locator('.pick-proposal');
  await expect(card).toHaveCount(1);
  await expect(card.locator('.badge')).toHaveText('예산 700,000원이면');
  await expect(card.locator('.pick-name')).toHaveText('MSI 프리도스 게이밍 15');
  await expect(card.locator('.buy .button')).toHaveText([
    '쿠팡에서 가격 보기', '자세히 보기', '이 조건으로 추천 보기',
  ]);
  await expect(page.locator('.relaxation-panel')).toHaveCount(0);
  await expect(page.locator('.result-in')).not.toHaveClass(/\btwo\b/);
  const widths = await page.evaluate(() => ({
    resultIn: document.querySelector('.result-in').getBoundingClientRect().width,
    card: document.querySelector('.pick-proposal').getBoundingClientRect().width,
  }));
  expect(Math.abs(widths.resultIn - widths.card)).toBeLessThanOrEqual(1);
  if (info.project.use.viewport.width === 1440) {
    expect(Math.abs(widths.card - 600)).toBeLessThanOrEqual(1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('result alignment: shared subgrid rows, aligned price/buttons and 360px layout', async ({ page }, info) => {
  const errors = guardConsole(page);
  const mobile = info.project.use.viewport.width === 360;
  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&also=VIDEO_EDIT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a')).toBeVisible();
  await expect(page.locator('.pick-b')).toBeVisible();
  await expect(page.locator('.pick-a .fits li')).toHaveCount(3);
  await expect(page.locator('.pick-b .fits li')).toHaveCount(3);
  for (const card of ['.pick-a', '.pick-b']) {
    await expect(page.locator(`${card} .note-caution`).first()).toBeVisible();
    await expect(page.locator(`${card} .note-unknown`).first()).toBeVisible();
    await expect(page.locator(`${card} .note-unknown`)).toContainText('화면 색 범위는 확인하지 못했어요.');
    await expect(page.locator(`${card} .notes li`)).not.toHaveCount(0);
    await expect(page.locator(`${card} .notes li svg`)).toHaveCount(await page.locator(`${card} .notes li`).count());
  }
  await layout(page);

  const childClasses = await page.locator('.picks > *').evaluateAll(nodes =>
    nodes.map(node => node.className));
  expect(childClasses).toEqual(['delta', 'pick pick-a', 'pick pick-b']);

  if (mobile) {
    await expect(page.locator('.duo')).toBeVisible();
    const mobileLayout = await page.evaluate(() => {
      const rect = selector => document.querySelector(selector).getBoundingClientRect();
      const card = document.querySelector('.pick-a');
      const cardBox = card.getBoundingClientRect();
      const price = card.querySelector('.price').getBoundingClientRect();
      const buttons = [...card.querySelectorAll('.buy .button')].map(node => node.getBoundingClientRect());
      return {
        overflow: document.documentElement.scrollWidth <= innerWidth,
        deltaBottom: rect('.delta').bottom,
        cardTop: cardBox.top,
        aBottom: rect('.pick-a').bottom,
        bTop: rect('.pick-b').top,
        aWidth: rect('.pick-a').width,
        bWidth: rect('.pick-b').width,
        priceInside: price.left >= cardBox.left - 1 && price.right <= cardBox.right + 1,
        buttonsInside: buttons.every(box => box.left >= cardBox.left - 1 && box.right <= cardBox.right + 1),
        duoVisible: rect('.duo').height > 0,
      };
    });
    expect(mobileLayout.overflow).toBe(true);
    expect(mobileLayout.duoVisible).toBe(true);
    expect(mobileLayout.deltaBottom).toBeLessThanOrEqual(mobileLayout.cardTop + 1);
    expect(mobileLayout.bTop).toBeGreaterThanOrEqual(mobileLayout.aBottom - 1);
    expect(Math.abs(mobileLayout.aWidth - mobileLayout.bWidth)).toBeLessThanOrEqual(1);
    expect(mobileLayout.priceInside).toBe(true);
    expect(mobileLayout.buttonsInside).toBe(true);
  } else {
    await expect(page.locator('.duo')).toBeHidden();
    const alignment = await page.evaluate(() => {
      const rows = ['.photo', '.pick-name', '.price', '.fits', '.tiles', '.rows', '.notes', '.buy'];
      const cards = ['.pick-a', '.pick-b'].map(selector => {
        const root = document.querySelector(selector);
        const card = root.getBoundingClientRect();
        const boxes = Object.fromEntries(rows.map(row => {
          const rect = root.querySelector(`:scope > ${row}`).getBoundingClientRect();
          return [row, { top: rect.top, height: rect.height, left: rect.left, right: rect.right }];
        }));
        const buttons = [...root.querySelectorAll('.buy .button')].map(node => {
          const rect = node.getBoundingClientRect();
          return { top: rect.top, height: rect.height, width: rect.width, left: rect.left, right: rect.right };
        });
        const style = getComputedStyle(root);
        return {
          card: { top: card.top, bottom: card.bottom, left: card.left, right: card.right, width: card.width, height: card.height },
          boxes, buttons, display: style.display, gridRows: style.gridTemplateRows,
        };
      });
      const delta = document.querySelector('.delta').getBoundingClientRect();
      const picks = document.querySelector('.picks').getBoundingClientRect();
      return {
        cards,
        delta: { top: delta.top, bottom: delta.bottom, left: delta.left, right: delta.right, width: delta.width },
        picks: { left: picks.left, right: picks.right, width: picks.width },
        overflow: document.documentElement.scrollWidth <= innerWidth,
      };
    });
    expect(alignment.overflow).toBe(true);
    const [a, b] = alignment.cards;
    expect(a.display).toBe('grid');
    expect(a.gridRows).not.toBe('none');
    expect(Math.abs(a.card.top - b.card.top)).toBeLessThanOrEqual(1);
    expect(Math.abs(a.card.bottom - b.card.bottom)).toBeLessThanOrEqual(1);
    expect(Math.abs(a.card.width - b.card.width)).toBeLessThanOrEqual(1);
    expect(b.card.left - (a.card.left + a.card.width)).toBeGreaterThanOrEqual(19);
    expect(b.card.left - (a.card.left + a.card.width)).toBeLessThanOrEqual(21);
    for (const row of ['.photo', '.pick-name', '.price', '.fits', '.tiles', '.rows', '.notes', '.buy']) {
      expect(Math.abs(a.boxes[row].top - b.boxes[row].top), row).toBeLessThanOrEqual(1);
      expect(Math.abs(a.boxes[row].height - b.boxes[row].height), row).toBeLessThanOrEqual(1);
    }
    expect(Math.abs(a.boxes['.price'].height - b.boxes['.price'].height)).toBeLessThanOrEqual(1);
    expect(Math.abs(a.boxes['.buy'].height - b.boxes['.buy'].height)).toBeLessThanOrEqual(1);
    expect(a.buttons).toHaveLength(2);
    expect(b.buttons).toHaveLength(2);
    for (let index = 0; index < 2; index++) {
      expect(Math.abs(a.buttons[index].top - b.buttons[index].top)).toBeLessThanOrEqual(1);
      expect(Math.abs(a.buttons[index].height - b.buttons[index].height)).toBeLessThanOrEqual(1);
    }
    expect(a.buttons[0].height).toBeGreaterThanOrEqual(58);
    expect(alignment.delta.left).toBeGreaterThanOrEqual(alignment.picks.left - 1);
    expect(alignment.delta.right).toBeLessThanOrEqual(alignment.picks.right + 1);
    expect(a.card.top).toBeGreaterThanOrEqual(alignment.delta.bottom - 1);
    expect(a.card.top - alignment.delta.bottom).toBeLessThanOrEqual(21);
  }
  await layout(page);

  await page.goto('/recommends/result?budget=170&purpose=CODING&also=DOCUMENT&also=PHOTO_DESIGN&also=VIDEO_EDIT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED&charger=true');
  await expect(page.locator('.pick-a .fits li')).toHaveCount(4);
  await expect(page.locator('.pick-b .fits li')).toHaveCount(4);
  const fitOverflow = await page.evaluate(() => [...document.querySelectorAll('.pick .fits')].some(list => {
    const box = list.getBoundingClientRect();
    return [...list.querySelectorAll('li')].some(item => {
      const rect = item.getBoundingClientRect();
      return rect.right > box.right + 1 || rect.left < box.left - 1;
    });
  }));
  expect(fitOverflow).toBe(false);
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: two-card price and button heights align', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 1440) return;
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  const metrics = await page.evaluate(() => {
    const pick = selector => {
      const root = document.querySelector(selector);
      const rect = node => node.getBoundingClientRect();
      return {
        price: rect(root.querySelector('.price')),
        primary: rect(root.querySelector('.buy .button-primary')),
        detail: rect(root.querySelector('.buy .button:not(.button-primary)')),
        buy: rect(root.querySelector('.buy')),
      };
    };
    return { a: pick('.pick-a'), b: pick('.pick-b') };
  });
  expect(Math.abs(metrics.a.price.height - metrics.b.price.height)).toBeLessThanOrEqual(1);
  expect(Math.abs(metrics.a.price.top - metrics.b.price.top)).toBeLessThanOrEqual(1);
  expect(Math.abs(metrics.a.primary.height - metrics.b.primary.height)).toBeLessThanOrEqual(1);
  expect(Math.abs(metrics.a.primary.top - metrics.b.primary.top)).toBeLessThanOrEqual(1);
  expect(Math.abs(metrics.a.detail.height - metrics.b.detail.height)).toBeLessThanOrEqual(1);
  expect(Math.abs(metrics.a.detail.top - metrics.b.detail.top)).toBeLessThanOrEqual(1);
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: difference band groups each label once and wraps items at item boundaries', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=90&purpose=DOCUMENT&carry=HOME&os=WINDOWS_SELF_INSTALL');
  await expect(page.locator('.pick-b .badge')).toHaveText('B 더 저렴한 선택');
  const delta = page.locator('.delta');
  await expect(delta.locator('dt')).toHaveText(['좋아져요', '나빠져요', '달라져요']);
  const rows = delta.locator('dd.diff-items');
  await expect(rows).toHaveCount(3);
  await expect(rows.nth(0)).toHaveText('그래픽 크게 높아요 · 배터리 55 → 60Wh');
  await expect(rows.nth(1)).toHaveText('무게 1.2 → 1.7kg · 운영체제 미포함');
  await expect(rows.nth(2)).toHaveText('화면 14 → 15형');
  const metrics = await page.evaluate(() => {
    const deltaNode = document.querySelector('.delta');
    return [...deltaNode.querySelectorAll('dl > div')].map(row => {
      const dt = row.querySelector('dt').getBoundingClientRect();
      const dd = row.querySelector('dd');
      const ddBox = dd.getBoundingClientRect();
      const items = [...dd.querySelectorAll('.diff-item')].map(item => {
        const range = document.createRange();
        range.selectNodeContents(item);
        const rects = [...range.getClientRects()].filter(rect => rect.width > 0 && rect.height > 0);
        const box = item.getBoundingClientRect();
        return {
          text: item.textContent,
          left: box.left,
          right: box.right,
          top: box.top,
          lines: new Set(rects.map(rect => Math.round(rect.top))).size,
        };
      });
      return {
        dt: { left: dt.left, right: dt.right, top: dt.top },
        dd: { left: ddBox.left, right: ddBox.right },
        items,
      };
    });
  });
  for (const row of metrics) {
    for (const item of row.items) {
      expect(item.lines, item.text).toBe(1);
      expect(item.left).toBeGreaterThanOrEqual(row.dd.left - 1);
      expect(item.right).toBeLessThanOrEqual(row.dd.right + 1);
    }
    expect(row.dd.left).toBeGreaterThanOrEqual(row.dt.right + 1);
    expect(Math.abs(row.items[0].top - row.dt.top)).toBeLessThanOrEqual(5);
  }
  const ddLeft = metrics[0].dd.left;
  for (const row of metrics) {
    expect(Math.abs(row.dd.left - ddLeft)).toBeLessThanOrEqual(1);
  }
  if (info.project.use.viewport.width === 1440) {
    for (const row of metrics) {
      expect(new Set(row.items.map(item => Math.round(item.top))).size, row.items.map(item => item.text).join('|'))
        .toBe(1);
    }
  } else {
    const wrapped = metrics.filter(row => new Set(row.items.map(item => Math.round(item.top))).size > 1);
    expect(wrapped.length).toBeGreaterThan(0);
    for (const row of wrapped) {
      const lineTops = [...new Set(row.items.map(item => Math.round(item.top)))].sort((a, b) => a - b);
      for (const lineTop of lineTops) {
        const lineItems = row.items.filter(item => Math.round(item.top) === lineTop).sort((a, b) => a.left - b.left);
        expect(Math.abs(lineItems[0].left - row.dd.left)).toBeLessThanOrEqual(1);
      }
    }
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('result cards, copy and adjustments fit at 360px', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.pick-a')).toBeVisible();
  await expect(page.locator('.pick-b')).toBeVisible();
  await expect(page.locator('.pick-a .fits li')).toHaveCount(2);
  await expect(page.locator('.pick-b .fits li')).toHaveCount(2);
  for (const card of ['.pick-a', '.pick-b']) {
    await expect(page.locator(`${card} .note-caution`).first()).toBeVisible();
    await expect(page.locator(`${card} .note-unknown`).first()).toBeVisible();
    await expect(page.locator(`${card} .note-reason`).first()).toBeVisible();
  }
  const fitGeometry = await page.evaluate(() => [...document.querySelectorAll('.pick .fits')].map(list => {
    const items = [...list.querySelectorAll('li')];
    const rects = items.map(item => item.getBoundingClientRect());
    return {
      texts: items.map(item => item.textContent.trim().replace(/\s+/g, ' ')),
      rows: new Set(rects.map(rect => Math.round(rect.top))).size,
      markText: items.map(item => item.querySelector('span').getBoundingClientRect().left
        - item.querySelector('svg').getBoundingClientRect().right),
      inside: items.every((item, index) => {
        const box = list.getBoundingClientRect();
        return rects[index].left >= box.left - 1 && rects[index].right <= box.right + 1;
      }),
    };
  }));
  expect(fitGeometry).toHaveLength(2);
  for (const fits of fitGeometry) {
    expect(new Set(fits.texts)).toEqual(new Set(['코딩 충분', '사진·디자인 가능']));
    expect(fits.rows).toBe(1);
    expect(fits.inside).toBe(true);
    for (const gap of fits.markText) {
      expect(gap).toBeGreaterThanOrEqual(3);
      expect(gap).toBeLessThanOrEqual(7);
    }
  }
  await layout(page);

  await page.goto('/recommends/result?budget=150&purpose=HEAVY_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED');
  const adjustResult = page.locator('.adjust-link .adjust-result').first();
  await expect(adjustResult).toContainText(' · 840,000원');
  await expect(adjustResult).not.toContainText('으로 바뀌어요');
  expect(await adjustResult.evaluate(node => node.scrollWidth <= node.clientWidth + 1)).toBe(true);
  await layout(page);
  expect(errors).toEqual([]);
});

test('home: waiting card appears immediately with the sentence and stable band height', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/');
  // Hold the navigation like a delayed network response so the interim UI can be inspected.
  await page.evaluate(() => {
    window.__delaySubmit = true;
    document.querySelector('.interpret-form').addEventListener('submit', event => {
      if (window.__delaySubmit) event.preventDefault();
    });
  });
  const band = page.locator('.stage-band');
  const lower = page.locator('.seen');
  const beforeBand = await band.boundingBox();
  const beforeLower = await lower.boundingBox();
  const sentence = '대학생이고 <b>매일</b> 통학해요. 가끔 롤도 하고 영상 편집도 배워 보고 싶어요. 예산은 120만원이에요.';
  await page.locator('#needs-text').fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();

  const waiting = page.locator('[data-waiting]');
  const waitingSentence = page.locator('[data-waiting-sentence]');
  await expect(waiting).toBeVisible();
  await expect(page.locator('[data-home-title]')).toHaveText('AI가 문장을 읽고 있어요');
  await expect(page.locator('[data-home-title]')).toBeFocused();
  await expect(waitingSentence).toHaveText(sentence);
  await expect(waitingSentence.locator('b')).toHaveCount(0);
  await expect(page.locator('.examples .pill').first()).toBeHidden();
  await expect(page.locator('[data-interpret-status]')).toHaveText('AI가 문장을 읽고 있어요');
  const afterBand = await band.boundingBox();
  const afterLower = await lower.boundingBox();
  expect(Math.abs(afterBand.height - beforeBand.height)).toBeLessThanOrEqual(1);
  expect(Math.abs(afterLower.y - beforeLower.y)).toBeLessThanOrEqual(1);
  const waitingGeometry = await page.evaluate(() => ({
    scanWidth: document.querySelector('.scan').getBoundingClientRect().width,
    inputHeight: document.querySelector('[data-home-input]').getBoundingClientRect().height,
    waitingHeight: document.querySelector('[data-waiting]').getBoundingClientRect().height,
    lines: Math.round(document.querySelector('[data-waiting-sentence]').getBoundingClientRect().height
      / parseFloat(getComputedStyle(document.querySelector('[data-waiting-sentence]')).lineHeight)),
  }));
  expect(waitingGeometry.scanWidth).toBeLessThanOrEqual(100);
  expect(Math.abs(waitingGeometry.inputHeight - waitingGeometry.waitingHeight)).toBeLessThanOrEqual(1);
  expect(waitingGeometry.lines).toBeGreaterThanOrEqual(2);
  expect(await page.locator('.scan i').evaluate(node => getComputedStyle(node, '::before').animationName))
    .toBe('none');
  expect(await page.locator('.track').evaluate(node => getComputedStyle(node, '::before').animationName))
    .toBe('none');
  const animatedProps = await page.evaluate(() => {
    const props = new Set();
    for (const sheet of document.styleSheets) {
      let rules;
      try { rules = sheet.cssRules; } catch { continue; }
      for (const rule of rules) {
        if (rule.type === CSSRule.KEYFRAMES_RULE) {
          for (const frame of rule.cssRules) {
            for (const prop of frame.style) props.add(prop);
          }
        }
      }
    }
    return [...props].sort();
  });
  expect(animatedProps.every(prop => prop === 'transform' || prop === 'opacity')).toBe(true);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  await page.evaluate(() => {
    window.__delaySubmit = false;
    window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true }));
  });
  await expect(page.locator('[data-waiting]')).toBeHidden();
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\?/);
  expect(errors).toEqual([]);
});

test('layout: no 360px horizontal overflow across key pages', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  const routes = [
    '/', '/recommends', '/recommends/ask', '/recommends/ask?purpose=DOCUMENT',
    '/recommends/result?budget=170&purpose=CODING&also=PHOTO_DESIGN&carry=SOMETIMES&os=WINDOWS_PREINSTALLED',
    '/recommends/result?budget=84&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED',
    '/recommends/result?budget=10&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED',
    '/recommends/result?budget=0&purpose=NOPE',
    '/laptops', '/laptops/4', '/compare?ids=4&ids=5', '/compare?ids=4&ids=5&ids=6', '/instagram',
  ];
  for (const path of routes) {
    await page.goto(path);
    await page.evaluate(() => document.fonts.ready);
    const widths = await page.evaluate(() => ({ scroll: document.documentElement.scrollWidth, viewport: innerWidth }));
    expect(widths.scroll, path).toBeLessThanOrEqual(widths.viewport);
  }
  expect(errors).toEqual([]);
});

test('direct form shows the spinner and recovers after 15 seconds or pageshow', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/recommends?budget=150&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.locator('.needs-form').evaluate(form => {
    form.addEventListener('submit', event => event.preventDefault());
  });
  const submit = page.locator('.form-submit');
  const label = submit.locator('[data-submit-label]');
  const spin = submit.locator('.spin');
  await submit.evaluate(node => node.click());
  await expect(spin).toBeVisible();
  await expect(label).toHaveText('노트북을 찾고 있어요');
  await expect(submit).toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.needs-form')).toHaveAttribute('aria-busy', 'true');
  await expect(page.locator('[data-needs-status]')).toHaveText('노트북을 찾고 있어요');

  await page.clock.fastForward(14999);
  await expect(spin).toBeVisible();
  await expect(label).toHaveText('노트북을 찾고 있어요');
  await page.clock.fastForward(1);
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('추천 결과 보기');
  await expect(submit).not.toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.needs-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(page.locator('[data-needs-status]')).toHaveText('');

  await page.locator('.needs-form').evaluate(form => form.requestSubmit());
  await expect(spin).toBeVisible();
  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('추천 결과 보기');
  await expect(page.locator('.needs-form')).not.toHaveAttribute('aria-busy', 'true');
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
    await expect(page.locator('.pick-a .price strong')).toHaveText('840,000원');
    await expect(page.locator('.delta')).toHaveCount(0);
    await expect(page.locator('.result-shell')).not.toContainText('더 비싼 제품을 권할 뚜렷한 이유를 찾지 못했어요.');
    await expect(page.getByRole('button', { name: '결과 공유하기', exact: true })).toBeHidden();
    await layout(page);
  });
});

test('stress: long text, breakpoint edges and mobile header row', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/');
  await expect(page.locator('.site-nav a')).toHaveCount(2);
  if (info.project.use.viewport.width === 360) {
    const rows = await page.locator('.site-nav a').evaluateAll(nodes =>
      nodes.map(node => Math.round(node.getBoundingClientRect().top)));
    expect(new Set(rows).size).toBe(1);
    const navGap = await page.locator('.site-nav').evaluate(node => parseFloat(getComputedStyle(node).columnGap));
    expect(navGap).toBe(0);
    expect(await page.locator('.site-header').evaluate(node => node.getBoundingClientRect().right))
      .toBeLessThanOrEqual(360);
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
