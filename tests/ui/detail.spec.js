const { test, expect } = require('@playwright/test');
const { layout, expectPriceOneLine, expectParenthesesGrouped } = require('./layout');

function guardConsole(page) {
  const errors = [];
  page.on('console', message => {
    if (message.type() === 'error') errors.push(message.text());
  });
  page.on('pageerror', error => errors.push(String(error)));
  return errors;
}

test.beforeEach(async ({ context }) => {
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort());
});

test('detail: long product name, price tag, legacy link and sections', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/laptops/1');
  await expect(page.locator('h1')).toContainText('EnglishLongProductNameWithoutSpaces');
  await expect(page.locator('.detail-price')).toHaveText('810,000원');
  await expect(page.locator('.eyebrow')).toHaveCount(0);
  await expect(page.getByRole('link', { name: '다나와에서 보기' })).toHaveAttribute('rel', 'noopener noreferrer');
  const judge = page.locator('.judge li');
  await expect(judge).toHaveCount(7);
  for (const row of await judge.all()) {
    await expect(row.locator('svg')).toBeVisible();
    await expect(row.locator('b')).not.toBeEmpty();
    await expect(row.locator('small')).toHaveText(/충분|가능|부족|확인 필요/);
  }
  await expect(page.locator('#detail-title')).toBeVisible();
  expect(await page.locator('.detail-media-stage').evaluate(node => {
    const style = getComputedStyle(node);
    return { background: style.backgroundColor, border: style.borderTopWidth };
  })).toEqual({ background: 'rgb(243, 245, 247)', border: '0px' });
  await layout(page);
  expect(errors).toEqual([]);
});

test('detail: product name parentheses and price stay intact at 360 and 320', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops/27');
  await expect(page.locator('.detail-title')).toHaveText('레노버 LOQ 15IRX10 83JE01BHKR');
  await expectParenthesesGrouped(page.locator('.detail-title'));
  await expectPriceOneLine(page.locator('.detail-price'));
  await expect(page.locator('.detail-sticky-bar')).toHaveCount(0);
  const photoRatio = async () => page.locator('.detail-media-stage').evaluate(node => {
    const box = node.getBoundingClientRect();
    return box.width / box.height;
  });
  if (info.project.use.viewport.width === 360) {
    expect(await photoRatio()).toBeCloseTo(1.25, 1);
  } else {
    expect(await photoRatio()).toBeCloseTo(1, 1);
  }
  await page.setViewportSize({ width: 320, height: 800 });
  await expectParenthesesGrouped(page.locator('.detail-title'));
  await expectPriceOneLine(page.locator('.detail-price'));
  expect(await photoRatio()).toBeCloseTo(1.25, 1);
  await layout(page);
  expect(errors).toEqual([]);
});

test('detail: stale price hides purchase buttons and shows reason in top and bottom', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops/29');
  const reason = '최근에 확인한 가격이 없어 다시 확인하는 중이에요.';
  await expect(page.locator('h1')).toHaveText('도감 노트북 29');
  await expect(page.locator('.detail-price')).toHaveText('1,000,000원');
  const staleDate = page.locator('.detail-price-block .field-note time');
  await expect(staleDate).toHaveText('10월 1일 확인');
  await expect(staleDate).toHaveAttribute('datetime', '2026-10-01');
  await expect(page.locator('.price-stale-note'))
    .toHaveText('가격을 확인한 지 48시간이 넘었어요. 현재 가격과 다를 수 있어요.');
  await expect(page.locator('a[href*="link.coupang.com"]')).toHaveCount(0);
  await expect(page.locator('.detail-actions .unavailable-reason')).toHaveText(reason);
  await expect(page.locator('.detail-sticky-bar')).toHaveCount(0);
  await expect(page.locator('.detail-copy .affiliate-note')).toHaveCount(0);
  const recommendLink = page.getByRole('link', { name: '내 조건으로 추천받기', exact: true });
  await expect(recommendLink).toHaveAttribute('href', '/recommends');
  await expect(page.locator('.spec-table')).toContainText('확인되지 않았어요');
  await expect(page.locator('body')).not.toContainText('공개하지 않는 내부 추천 메모');
  await expect(page.locator('body')).not.toContainText('추천 이유');
  await expect(page.locator('body')).not.toContainText('색 정확도');
  await expect(page.locator('body')).not.toContainText('ΔE');
  await expect(page.locator('.detail-sticky-bar')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('detail: fresh product exposes purchase buttons with rel and disclosure', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops/4');
  await expect(page.locator('h1')).toHaveText('MSI 모던 A16 LE J1M-R7');
  await expect(page.locator('.detail-price')).toHaveText('840,000원');
  await expect(page.locator('.price-stale-note')).toHaveCount(0);
  const buy = page.locator('.detail-actions a.button-primary');
  await expect(buy).toHaveText('쿠팡에서 보기');
  await expect(buy).toHaveAttribute('href', 'https://link.coupang.com/a/ui-4');
  await expect(buy).toHaveAttribute('target', '_blank');
  await expect(buy).toHaveAttribute('rel', /nofollow/);
  await expect(buy).toHaveAttribute('rel', /sponsored/);
  await expect(buy).toHaveAttribute('rel', /noopener/);
  await expect(buy).toHaveAttribute('rel', /noreferrer/);
  await expect(buy).toHaveAttribute('data-track-event', 'BUY_CLICK');
  await expect(buy).toHaveAttribute('data-track-slot', 'detail');
  await expect(page.locator('.detail-copy .affiliate-note')).toContainText('일정액의 수수료를 제공받습니다');
  const recommendLink = page.getByRole('link', { name: '내 조건으로 추천받기', exact: true });
  await expect(recommendLink).toHaveAttribute('href', '/recommends');
  const freshPriceDate = page.locator('.detail-price-block .field-note time');
  await expect(freshPriceDate).toHaveText(/^\d+월 \d+일 확인$/);
  const actions = page.locator('.detail-actions');
  const [actionBox, primaryBox, recommendBox] = await Promise.all([
    actions.boundingBox(), buy.boundingBox(), recommendLink.boundingBox(),
  ]);
  expect(Math.round(primaryBox.height)).toBe(58);
  expect(Math.round(recommendBox.height)).toBe(58);
  expect(Math.abs(primaryBox.y - recommendBox.y)).toBeLessThanOrEqual(1);
  expect(Math.abs((primaryBox.width + recommendBox.width + 8) - actionBox.width)).toBeLessThanOrEqual(1);
  const sticky = page.locator('.detail-sticky-bar');
  if (info.project.use.viewport.width < 900) {
    await expect(sticky).toBeHidden();
    await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
    await expect(sticky).toBeVisible();
    await expect(sticky).toContainText('840,000원');
    await expect(sticky.getByRole('link', { name: '구매하러 가기' }))
      .toHaveAttribute('href', 'https://link.coupang.com/a/ui-4');
    await page.evaluate(() => window.scrollTo(0, 0));
    await expect(sticky).toBeHidden();
  } else {
    await expect(sticky).toBeHidden();
  }
  await page.setViewportSize({ width: 320, height: 800 });
  await layout(page);
  const actionFits = await page.locator('.detail-actions').evaluate(node => {
    const parent = node.getBoundingClientRect();
    return [...node.children].every(child => {
      const box = child.getBoundingClientRect();
      return box.left >= parent.left - 1 && box.right <= parent.right + 1;
    });
  });
  expect(actionFits).toBe(true);
  expect(errors).toEqual([]);
});

test('detail: sections follow the new order and are folded where asked', async ({ page }) => {
  await page.goto('/laptops/4');
  const order = await page.evaluate(() => [...document.querySelectorAll('.detail-lower .stack > *')]
    .map(node => node.className));
  const purpose = order.findIndex(name => name.includes('purpose-card'));
  const specs = order.findIndex(name => name.includes('specs-card'));
  const related = order.findIndex(name => name.includes('related-panel'));
  const comments = order.findIndex(name => name.includes('comment-panel'));
  expect(purpose).toBe(0);
  expect(specs).toBeGreaterThan(purpose);
  expect(related).toBeGreaterThan(specs);
  expect(comments).toBeGreaterThan(related);
  await expect(page.locator('.purpose-card')).toContainText('용도별 판정');
  await expect(page.locator('.purpose-card')).not.toContainText('이런 분께 맞아요');
  await expect(page.locator('details.evidence-panel')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('근거와 확인 시점');
  await expect(page.locator('.judge li.fit-insufficient svg circle').first()).toHaveAttribute('fill', '#B3261E');
  const commentPanel = page.locator('details.comment-panel');
  await expect(commentPanel).toHaveJSProperty('open', false);
  await commentPanel.locator(':scope > summary').click();
  await expect(commentPanel).toHaveJSProperty('open', true);
  const relatedImages = page.locator('.related-panel .photo img[data-product-image]');
  expect(await relatedImages.count()).toBeGreaterThan(0);
  const cautions = page.locator('.caution-list li');
  expect(await cautions.count()).toBeGreaterThan(0);
  expect(await page.locator('.caution-list li svg').count()).toBe(await cautions.count());
  await expect(page.locator('.caution-list li svg path').first()).toHaveAttribute('fill', '#8A4B00');
});

test('detail: freedos shows separate windows cost note in top price and mobile purchase bar', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops/2');
  await expect(page.locator('.detail-price')).toHaveText('700,000원');
  await expect(page.locator('.detail-price-block .price-note')).toHaveText('윈도우 직접 설치 필요');
  const sticky = page.locator('.detail-sticky-bar');
  if (info.project.use.viewport.width < 900) {
    await expect(sticky).toBeHidden();
    await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
    await expect(sticky).toBeVisible();
    await expect(sticky).toContainText('700,000원');
    const stickyNote = sticky.locator('.sticky-note');
    await expect(stickyNote).toHaveText('윈도우 직접 설치 필요');
    const bar = await sticky.boundingBox();
    const note = await stickyNote.boundingBox();
    const buy = await sticky.getByRole('link', { name: '구매하러 가기' }).boundingBox();
    expect(note.x).toBeGreaterThanOrEqual(bar.x);
    expect(note.y).toBeGreaterThanOrEqual(bar.y);
    expect(note.y + note.height).toBeLessThanOrEqual(bar.y + bar.height + 1);
    const overlaps = Math.min(note.x + note.width, buy.x + buy.width) - Math.max(note.x, buy.x) > 1
      && Math.min(note.y + note.height, buy.y + buy.height) - Math.max(note.y, buy.y) > 1;
    expect(overlaps).toBe(false);
    expect(await stickyNote.evaluate(node => node.scrollWidth <= node.clientWidth + 1)).toBe(true);
  } else {
    await expect(sticky).toBeHidden();
  }
  await layout(page);

  await page.goto('/laptops/3');
  await expect(page.locator('.price-note, .sticky-note')).toHaveCount(0);
  await page.goto('/laptops/29');
  await expect(page.locator('.price-note, .sticky-note')).toHaveCount(0);
  expect(errors).toEqual([]);
});

test('detail: valid recommendation conditions connect back to the result and recommendations', async ({ page }) => {
  const errors = guardConsole(page);
  const query = 'budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED&priority=PORTABILITY';
  await page.goto('/laptops/4?' + query);
  await expect(page.getByRole('link', { name: '추천 결과로 돌아가기', exact: true }))
    .toHaveAttribute('href', '/recommends/result?' + query);
  const recommendLink = page.getByRole('link', { name: '내 조건으로 추천받기', exact: true });
  await expect(recommendLink).toHaveAttribute('href', '/recommends?' + query);
  const actionButtons = await page.locator('.detail-actions .button').all();
  expect(actionButtons).toHaveLength(3);
  for (const action of actionButtons) {
    expect(Math.round((await action.boundingBox()).height)).toBe(58);
  }
  const actions = page.locator('.detail-actions');
  const extra = page.getByRole('link', { name: '추천 결과로 돌아가기', exact: true });
  const [actionBox, buyBox, recommendBox, extraBox] = await Promise.all([
    actions.boundingBox(), page.locator('.detail-actions .button-primary').boundingBox(),
    recommendLink.boundingBox(), extra.boundingBox(),
  ]);
  expect(Math.abs(buyBox.y - recommendBox.y)).toBeLessThanOrEqual(1);
  expect(Math.abs((buyBox.width + recommendBox.width + 8) - actionBox.width)).toBeLessThanOrEqual(1);
  expect(extraBox.y).toBeGreaterThan(buyBox.y + buyBox.height);
  expect(Math.abs(extraBox.width - actionBox.width)).toBeLessThanOrEqual(1);
  await recommendLink.click();
  await expect(page).toHaveURL(/\/recommends\?/);

  await page.goto('/laptops/4');
  await expect(page.getByRole('link', { name: '추천 결과로 돌아가기' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: '내 조건으로 추천받기', exact: true }))
    .toHaveAttribute('href', '/recommends');
  await page.goto('/laptops/4?budget=abc&purpose=DOCUMENT');
  await expect(page.getByRole('link', { name: '추천 결과로 돌아가기' })).toHaveCount(0);
  await expect(page.getByRole('link', { name: '내 조건으로 추천받기', exact: true }))
    .toHaveAttribute('href', '/recommends');
  await layout(page);
  expect(errors).toEqual([]);
});

test('detail: price trend', async ({ page }, info) => {
  await page.goto('/laptops/29');
  const trend = page.locator('.price-trend');
  await expect(trend.locator('.metric-value')).toHaveText(['1,000,000원', '950,000원', '1,200,000원']);
  const detailsSummary = trend.locator('.price-trend-details summary');
  await expect(detailsSummary).toHaveText('변동 내역 3건');
  await expect.poll(() => detailsSummary.evaluate(node => {
    const arrow = getComputedStyle(node, '::after');
    return { content: arrow.content, width: parseFloat(arrow.width), height: parseFloat(arrow.height) };
  })).toEqual({ content: '""', width: 10, height: 10 });
  if (info.project.use.viewport.width === 360) {
    const summary = await trend.locator('.price-trend-summary').evaluate(node => [...node.children].map(child => {
      const box = child.getBoundingClientRect();
      const value = child.querySelector('.metric-value');
      const range = document.createRange();
      range.selectNodeContents(value);
      const lines = new Set([...range.getClientRects()].map(rect => Math.round(rect.top))).size;
      return { top: Math.round(box.top), lines, clientWidth: value.clientWidth, scrollWidth: value.scrollWidth };
    }));
    expect(summary).toHaveLength(3);
    expect(new Set(summary.map(item => item.top)).size).toBe(1);
    for (const item of summary) {
      expect(item.lines).toBe(1);
      expect(item.scrollWidth).toBeLessThanOrEqual(item.clientWidth + 1);
    }
  }
  await expect(trend.getByRole('img', { name: /2026-09-01부터 2026-10-01까지/ })).toBeVisible();
  await expect(trend.locator('.price-chart-hit')).toHaveCount(4);
  const lineBox = await trend.locator('.price-chart-line').boundingBox();
  expect(lineBox.width).toBeGreaterThan(150);
  expect(lineBox.height).toBeGreaterThan(150);
  await trend.locator('summary').focus();
  await page.keyboard.press('Enter');
  await expect(trend.locator('tbody tr')).toHaveText([
    /2026-09-28\s*1,000,000원\s*50,000원 상승/,
    /2026-09-20\s*950,000원\s*150,000원 하락/,
    /2026-09-10\s*1,100,000원\s*100,000원 하락/,
    /2026-09-01\s*1,200,000원\s*첫 기록/,
  ]);
  await layout(page);
  await page.goto('/laptops/28');
  await expect(trend).toContainText('2026-09-20부터 가격을 기록하고 있습니다. 아직 변동이 없습니다.');
  await expect(trend.locator('svg')).toHaveCount(0);
  await page.goto('/laptops/1');
  await expect(trend).toHaveCount(0);
});

test('detail: missing image, price and specifications', async ({ page }) => {
  await page.goto('/laptops/26');
  await expect(page.locator('.detail-price')).toHaveText('가격 확인 불가');
  await expect(page.locator('.detail-media-stage [data-product-image]')).toHaveAttribute('src', '/image-placeholder.svg');
  await expect(page.locator('.spec-table')).toContainText('확인되지 않았어요');
  await expect(page.locator('.spec-table')).not.toContainText('확인 불가');
  await layout(page);
  await page.goto('/laptops/2');
  await page.locator('.detail-media-stage [data-product-image]').evaluate(node => { node.src = '/ui/unavailable-image.png'; });
  await expect(page.locator('.detail-media-stage [data-product-image]')).toHaveAttribute('src', '/image-placeholder.svg');
  await layout(page);
});
