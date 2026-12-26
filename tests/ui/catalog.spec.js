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

test('catalog: search, compare selection limit and compare table', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/laptops');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 도감');
  await expect(page.getByLabel('이름 검색')).toBeVisible();
  await expect(page.getByLabel('정렬')).toBeVisible();
  await page.getByLabel('이름 검색').fill('도감 노트북 29');
  await page.getByRole('button', { name: '찾기', exact: true }).click();
  await expect(page).toHaveURL(/q=/);
  await expect(page.locator('.catalog-card')).toHaveCount(1);
  await expect(page.locator('.catalog-card')).toContainText('도감 노트북 29');
  await layout(page);

  await page.goto('/laptops?q=없는상품검색어');
  await expect(page.locator('.empty-state')).toContainText('찾는 노트북이 도감에 없어요');
  await expect(page.getByRole('link', { name: '내 조건으로 추천받기', exact: true })).toHaveAttribute('href', '/recommends');
  await expect(page.locator('[data-compare-bar]')).toHaveCount(0);

  await page.goto('/laptops?q=%ED%85%8C%EC%8A%A4%ED%8A%B8');
  const cards = page.locator('.catalog-card');
  const checkboxes = page.locator('[data-compare-checkbox]');
  const bar = page.locator('[data-compare-bar]');
  const status = page.locator('[data-compare-status]');
  await expect(checkboxes.first()).toBeVisible();
  await expect(checkboxes.first()).toHaveAccessibleName(
    (await cards.first().locator('h2').textContent()).trim() + ' 비교에 담기');
  await expect(bar).toBeHidden();
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeHidden();

  await checkboxes.nth(0).check();
  await expect(bar).toBeVisible();
  await expect(status).toContainText('1대 골랐어요');
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeDisabled();
  await checkboxes.nth(1).check();
  await expect(status).toContainText('2대 골랐어요');
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeEnabled();
  await checkboxes.nth(2).check();
  await expect(status).toContainText('3대 골랐어요');
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeEnabled();
  await expect(checkboxes.nth(3)).toBeDisabled();
  await checkboxes.nth(2).uncheck();
  await expect(status).toContainText('2대 골랐어요');
  await expect(checkboxes.nth(3)).toBeEnabled();
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeEnabled();
  const chosenNames = (await cards.locator('h2').allTextContents()).slice(0, 2).map(name => name.trim());
  await page.getByRole('button', { name: '비교하기', exact: true }).click();
  await expect(page).toHaveURL(/\/compare\?ids=/);
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 비교');
  await expect(page.locator('.compare-product')).toHaveCount(2);
  await expect(page.locator('.compare-product .compare-name')).toHaveText(chosenNames);
  await expect(page.locator('.compare-table thead th')).toHaveText(['', ...chosenNames]);
  await expect(page.locator('.compare-product .product-price')).toHaveCount(2);
  await expect(page.locator('.compare-product .button-primary')).toHaveCount(2);
  await expect(page.locator('.compare-summary, .compare-diff-group, .delta')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('첫 번째 제품과 비교하면');
  await expect(page.locator('#main-content')).not.toContainText('와의 차이');
  await expect(page.locator('#main-content')).not.toContainText('판매가 기준');
  await expect(page.locator('.compare-table tbody tr')).toHaveCount(10);
  await expect(page.locator('.compare-table')).toContainText('확인되지 않았어요');
  const sticky = await page.locator('.compare-table tbody th').first().evaluate(node => getComputedStyle(node).position);
  expect(sticky).toBe('sticky');
  const win = page.locator('.compare-table .win').first();
  const lose = page.locator('.compare-table .lose').first();
  await expect(win).toBeVisible();
  await expect(lose).toBeVisible();
  expect(await win.evaluate(node => {
    const style = getComputedStyle(node);
    return { background: style.backgroundColor, color: style.color, weight: Number(style.fontWeight) };
  })).toEqual({ background: 'rgb(232, 245, 238)', color: 'rgb(10, 107, 69)', weight: 800 });
  expect(await lose.evaluate(node => {
    const style = getComputedStyle(node);
    return { background: style.backgroundColor, color: style.color, weight: Number(style.fontWeight) };
  })).toEqual({ background: 'rgb(252, 239, 238)', color: 'rgb(179, 38, 30)', weight: 500 });
  await expect(page.locator('.compare-table .win .sr-only').first()).toHaveText('우세');
  await expect(page.locator('.compare-table .lose .sr-only').first()).toHaveText('열세');
  const disclosure = page.locator('.compare-shell > .affiliate-note');
  const [disclosureBox, firstCard] = await Promise.all([
    disclosure.boundingBox(), page.locator('.compare-product').first().boundingBox(),
  ]);
  expect(disclosureBox.y + disclosureBox.height).toBeLessThanOrEqual(firstCard.y);
  await layout(page);
  expect(errors).toEqual([]);
});

test('catalog: category defaults, count and selected chip visibility', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops?category=DOCUMENT');
  await expect(page.locator('.catalog-filters [aria-current="page"]')).toHaveText(/^문서·강의 \d+$/);
  await expect(page.getByLabel('정렬')).toHaveValue('price');
  await expect(page.locator('.catalog-filters a[href*="category=CODING"]')).not.toHaveAttribute('href', /sort=/);
  await page.goto('/laptops?category=LIGHTWEIGHT');
  await expect(page.getByLabel('정렬')).toHaveValue('weight');
  await expect(page.locator('.catalog-filters [aria-current="page"]')).toHaveText(/^가벼운 노트북 \d+$/);
  const active = page.locator('.catalog-filters [aria-current="page"]');
  const box = await active.boundingBox();
  const viewport = page.viewportSize();
  expect(box.x).toBeGreaterThanOrEqual(0);
  expect(box.x + box.width).toBeLessThanOrEqual(viewport.width);
  expect(box.y).toBeGreaterThanOrEqual(0);
  expect(box.y + box.height).toBeLessThanOrEqual(viewport.height);
  await layout(page);
  expect(errors).toEqual([]);
});

test('catalog: compare bar stays visible near deep selections without covering the last card', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/laptops');
  const bar = page.locator('[data-compare-bar]');
  const submit = page.getByRole('button', { name: /비교하기$/ });
  const cards = page.locator('.catalog-card');
  const cardCount = await cards.count();
  const lastCard = cards.nth(cardCount - 1);
  const lastCheckbox = lastCard.locator('[data-compare-checkbox]');
  const secondLastCard = cards.nth(cardCount - 2);
  await lastCheckbox.scrollIntoViewIfNeeded();
  await lastCheckbox.focus();
  await page.keyboard.press('Space');
  await expect(lastCheckbox).toBeChecked();
  await expect(bar).toBeVisible();
  const barBox = await bar.boundingBox();
  const viewport = page.viewportSize();
  expect(barBox.y).toBeGreaterThanOrEqual(0);
  expect(barBox.y + barBox.height).toBeLessThanOrEqual(viewport.height);
  await expect(page.locator('[data-compare-status]')).toContainText('1대 골랐어요');

  const secondCheckbox = secondLastCard.locator('[data-compare-checkbox]');
  await secondCheckbox.scrollIntoViewIfNeeded();
  await secondCheckbox.focus();
  await page.keyboard.press('Space');
  await expect(secondCheckbox).toBeChecked();
  await expect(bar).toBeVisible();
  await expect(submit).toBeEnabled();
  await expect(submit).toHaveText('비교하기');

  await page.evaluate(() => window.scrollTo(0, document.documentElement.scrollHeight));
  await expect(bar).toBeVisible();
  const geometry = await page.evaluate(() => {
    const rect = node => {
      const box = node.getBoundingClientRect();
      return { left: box.left, right: box.right, top: box.top, bottom: box.bottom };
    };
    const barNode = document.querySelector('[data-compare-bar]');
    const card = [...document.querySelectorAll('.catalog-card')].at(-1);
    const checkbox = card.querySelector('[data-compare-checkbox]');
    const label = checkbox.closest('label');
    const buy = card.querySelector('.catalog-buy');
    const overlap = (a, b) => !(a.bottom <= b.top || a.top >= b.bottom || a.right <= b.left || a.left >= b.right);
    return {
      bar: rect(barNode),
      checkbox: rect(checkbox),
      label: rect(label),
      buy: rect(buy),
      overlapsCheckbox: overlap(rect(barNode), rect(checkbox)),
      overlapsLabel: overlap(rect(barNode), rect(label)),
      overlapsBuy: overlap(rect(barNode), rect(buy)),
      checkboxHit: document.elementFromPoint(
        rect(checkbox).left + (rect(checkbox).right - rect(checkbox).left) / 2,
        rect(checkbox).top + (rect(checkbox).bottom - rect(checkbox).top) / 2) === checkbox,
      submitHit: (() => {
        const button = document.querySelector('[data-compare-submit]');
        const box = button.getBoundingClientRect();
        const hit = document.elementFromPoint(box.left + box.width / 2, box.top + box.height / 2);
        return hit === button || button.contains(hit);
      })(),
    };
  });
  expect(geometry.overlapsCheckbox).toBe(false);
  expect(geometry.overlapsLabel).toBe(false);
  expect(geometry.overlapsBuy).toBe(false);
  expect(geometry.checkboxHit).toBe(true);
  expect(geometry.submitHit).toBe(true);
  await layout(page);
  expect(errors).toEqual([]);
});

test('catalog: back from detail restores selection, count, button and compared products within one visit', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/laptops?q=%ED%85%8C%EC%8A%A4%ED%8A%B8');
  const cards = page.locator('.catalog-card');
  const boxes = page.locator('[data-compare-checkbox]');
  const status = page.locator('[data-compare-status]');
  const names = (await cards.locator('h2').allTextContents()).slice(0, 2).map(name => name.trim());
  await boxes.nth(0).check();
  await boxes.nth(1).check();
  await cards.nth(0).locator('.catalog-card-link').click();
  await expect(page).toHaveURL(/\/laptops\/\d+$/);
  await page.goBack();
  await expect(page).toHaveURL(/\/laptops\?q=/);
  await expect(boxes.nth(0)).toBeChecked();
  await expect(boxes.nth(1)).toBeChecked();
  await expect(boxes.nth(2)).not.toBeChecked();
  await expect(status).toContainText('2대 골랐어요');
  const submit = page.getByRole('button', { name: '비교하기', exact: true });
  await expect(submit).toBeEnabled();
  await submit.click();
  await expect(page).toHaveURL(/\/compare\?ids=/);
  await expect(page.locator('.compare-product .compare-name')).toHaveText(names);
  await expect(page.locator('.compare-table thead th')).toHaveText(['', ...names]);

  await page.goBack();
  await expect(page).toHaveURL(/\/laptops\?q=/);
  await expect(boxes.nth(0)).toBeChecked();
  await expect(boxes.nth(1)).toBeChecked();
  await boxes.nth(1).uncheck();
  await expect(status).toContainText('1대 골랐어요');
  await expect(page.getByRole('button', { name: '비교하기', exact: true })).toBeDisabled();
  await page.reload();
  await expect(boxes.nth(0)).toBeChecked();
  await expect(boxes.nth(1)).not.toBeChecked();
  await expect(status).toContainText('1대 골랐어요');

  await page.getByLabel('정렬').selectOption('price');
  await page.getByRole('button', { name: '찾기', exact: true }).click();
  await expect(page).toHaveURL(/sort=price/);
  await expect(page.locator('[data-compare-checkbox]').first()).not.toBeChecked();
  await expect(page.locator('[data-compare-bar]')).toBeHidden();
  await expect(status).toContainText('0대 골랐어요');

  await page.goto('/laptops?q=%ED%85%8C%EC%8A%A4%ED%8A%B8');
  const staleId = await page.evaluate(() => {
    const first = document.querySelector('[data-compare-checkbox]');
    const current = history.state && typeof history.state === 'object' ? history.state : {};
    history.replaceState({ ...current, catalogCompareIds: [first.value, '999999'] }, '');
    return first.value;
  });
  await page.reload();
  await expect(page.locator('[data-compare-checkbox]').first()).toBeChecked();
  await expect(page.locator('[data-compare-status]')).toContainText('1대 골랐어요');
  expect(await page.evaluate(() => history.state.compareIds ?? history.state.catalogCompareIds)).toEqual([staleId]);
  await layout(page);
  expect(errors).toEqual([]);
});

test('compare: two products fit 360 without overflow; three scroll cards and table together with sticky first column', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/compare?ids=4&ids=10');
  await layout(page);
  const wrap = page.locator('.compare-table-wrap');
  const two = await wrap.evaluate(node => ({ scrollWidth: node.scrollWidth, clientWidth: node.clientWidth }));
  expect(two.scrollWidth).toBeLessThanOrEqual(two.clientWidth);
  const scroller = page.locator('.compare-scroll');
  const twoScroller = await scroller.evaluate(node => ({ scrollWidth: node.scrollWidth, clientWidth: node.clientWidth }));
  expect(twoScroller.scrollWidth).toBeLessThanOrEqual(twoScroller.clientWidth);
  const table = await page.locator('.compare-table').evaluate(node => {
    const style = getComputedStyle(node);
    const headers = [...node.querySelectorAll('thead th')].map(cell => {
      const range = document.createRange();
      range.selectNodeContents(cell);
      const lines = new Set([...range.getClientRects()].map(rect => Math.round(rect.top))).size;
      const box = cell.getBoundingClientRect();
      return { width: box.width, height: box.height, lines, text: cell.textContent };
    });
    return { fontSize: parseFloat(style.fontSize), headers };
  });
  if (info.project.use.viewport.width === 360) {
    expect(table.fontSize).toBe(15);
    expect(table.headers).toHaveLength(3);
    expect(table.headers[0].width).toBeGreaterThanOrEqual(59);
    expect(table.headers[0].width).toBeLessThanOrEqual(61);
    expect(Math.abs(table.headers[1].width - table.headers[2].width)).toBeLessThanOrEqual(1);
    expect(table.headers[1].lines).toBeGreaterThan(1);
    expect(table.headers[2].lines).toBeGreaterThan(1);
  }

  await page.goto('/compare?ids=4&ids=5&ids=6');
  await layout(page);
  const outer = page.locator('.compare-wide');
  await expect(outer.locator('.versus')).toHaveCount(1);
  await expect(outer.locator('.compare-table-wrap')).toHaveCount(1);
  await expect(page.locator('#main-content')).not.toContainText('표를 옆으로');
  await expect(outer.locator('.compare-table-wrap')).toBeVisible();
  const sticky = await page.locator('.compare-table tbody th').first()
    .evaluate(node => getComputedStyle(node).position);
  expect(sticky).toBe('sticky');
  if (info.project.use.viewport.width === 360) {
    const three = await outer.evaluate(node => ({ scrollWidth: node.scrollWidth, clientWidth: node.clientWidth }));
    expect(three.scrollWidth).toBeGreaterThan(three.clientWidth);
    expect(await outer.locator('.compare-table-wrap').evaluate(node => node.scrollWidth <= node.clientWidth + 1)).toBe(true);
    const readPositions = async scrollLeft => outer.evaluate((node, target) => {
      node.scrollLeft = target;
      const scrollerBox = node.getBoundingClientRect();
      const card = node.querySelector('.compare-product').getBoundingClientRect();
      const firstColumn = node.querySelector('.compare-table thead th:first-child').getBoundingClientRect();
      const secondColumn = node.querySelector('.compare-table thead th:nth-child(2)').getBoundingClientRect();
      return {
        scrollLeft: node.scrollLeft,
        paddingLeft: parseFloat(getComputedStyle(node).paddingLeft),
        cardLeft: card.left - scrollerBox.left,
        firstLeft: firstColumn.left - scrollerBox.left,
        firstRight: firstColumn.right - scrollerBox.left,
        secondLeft: secondColumn.left - scrollerBox.left,
      };
    }, scrollLeft);
    const beforeScroll = await readPositions(0);
    const scrollState = await readPositions(160);
    expect(scrollState.scrollLeft).toBeGreaterThan(0);
    expect(scrollState.cardLeft).toBeLessThan(0);
    expect(Math.abs(scrollState.firstLeft - scrollState.paddingLeft)).toBeLessThanOrEqual(1);
    expect(scrollState.firstRight - scrollState.firstLeft).toBeGreaterThanOrEqual(59);
    expect(scrollState.secondLeft).toBeLessThan(beforeScroll.secondLeft - 100);
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(360);
  }
  expect(errors).toEqual([]);
});

test('compare: names, labels and amount wrapping use the comparison rules at 360 and 320', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/compare?ids=27&ids=4&ids=5');
  await expect(page.locator('.compare-product')).toHaveCount(3);
  await expect(page.locator('.compare-product .compare-name')).toHaveText([
    '레노버 LOQ 15IRX10 83JE01BHKR', 'MSI 모던 A16 LE J1M-R7', 'HP 옴니북 7 Aero 13-bg1043AU']);
  await expect(page.locator('.compare-summary, .compare-diff-group, .delta')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('WIN11');
  await expect(page.locator('#main-content')).not.toContainText('(16GB/512GB)');
  await expect(page.locator('.compare-table tbody th')).toHaveText([
    '가격', '무게', 'CPU', '그래픽', '메모리', '저장 공간', '화면', '배터리', '운영체제', '색역']);
  await expect(page.locator('.compare-table tbody tr').nth(2).locator('td')).toHaveText(['Core Ultra 5', '338H', '338H']);
  await expect(page.locator('.compare-product .price-amount').first()).toHaveText('12,345,000원');
  await expectPriceOneLine(page.locator('.compare-product .price-amount'));

  await page.setViewportSize({ width: 320, height: 800 });
  await expect(page.locator('.compare-product')).toHaveCount(3);
  await expectPriceOneLine(page.locator('.compare-product .price-amount'));
  const cardFits = await page.locator('.compare-product .product-price').evaluateAll(tags => tags.map(tag => {
    const card = tag.closest('.compare-product').getBoundingClientRect();
    const box = tag.getBoundingClientRect();
    return box.left >= card.left - 1 && box.right <= card.right + 1;
  }));
  expect(cardFits).toEqual([true, true, true]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(320);

  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto('/compare?ids=27&ids=4');
  await expect(page.locator('.compare-product')).toHaveCount(2);
  await layout(page);
  await expectPriceOneLine(page.locator('.compare-product .price-amount'));
  const priceCells = page.locator('.compare-table tbody tr').first().locator('td');
  await expect(priceCells).toHaveCount(2);
  for (const cell of await priceCells.all()) {
    await expect(cell).toContainText('원');
    const fitted = await cell.evaluate(node => {
      const target = node.querySelector('span') || node;
      const rects = [];
      const walker = document.createTreeWalker(target, NodeFilter.SHOW_TEXT);
      let textNode;
      while ((textNode = walker.nextNode())) {
        if (textNode.parentElement.closest('.sr-only')) continue;
        const range = document.createRange();
        range.selectNodeContents(textNode);
        rects.push(...range.getClientRects());
      }
      const lines = new Set(rects.filter(rect => rect.width > 0 && rect.height > 0)
        .map(rect => Math.round(rect.top))).size;
      return { lines, whiteSpace: getComputedStyle(node).whiteSpace };
    });
    expect(fitted).toEqual({ lines: 1, whiteSpace: 'nowrap' });
  }
  expect(errors).toEqual([]);
});

test('catalog and compare: separate Windows cost note appears only for freedos sale prices', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/laptops?q=' + encodeURIComponent('프리도스'));
  const freedosCard = page.locator('.catalog-card');
  await expect(freedosCard).toHaveCount(1);
  await expect(freedosCard.locator('.price-note')).toHaveText('윈도우 직접 설치 필요');
  await expect(page.getByRole('checkbox', { name: 'MSI 프리도스 게이밍 15 비교에 담기' })).toBeVisible();
  await layout(page);

  await page.goto('/laptops?q=' + encodeURIComponent('도감 노트북 29'));
  await expect(page.locator('.catalog-card')).toHaveCount(1);
  await expect(page.locator('.catalog-card .price-note')).toHaveCount(0);

  await page.goto('/laptops?q=' + encodeURIComponent('테스트 노트북 06'));
  await expect(page.locator('.catalog-card')).toHaveCount(1);
  await expect(page.locator('.catalog-card .price-note')).toHaveCount(0);

  await page.goto('/compare?ids=2&ids=3');
  const products = page.locator('.compare-product');
  await expect(products).toHaveCount(2);
  await expect(products.nth(0).locator('.price-note')).toHaveText('윈도우 직접 설치 필요');
  await expect(products.nth(1).locator('.price-note')).toHaveCount(0);
  const priceRow = page.locator('.compare-table tbody tr').filter({ has: page.locator('th', { hasText: /^가격$/ }) });
  await expect(priceRow.locator('td').nth(0).locator('.compare-price-note')).toHaveText('윈도우 직접 설치 필요');
  await expect(priceRow.locator('td').nth(1).locator('.compare-price-note')).toHaveCount(0);
  const priceCell = priceRow.locator('td').nth(0);
  const [priceBox, noteBox] = await Promise.all([
    priceCell.locator('span').first().boundingBox(),
    priceCell.locator('.compare-price-note').boundingBox(),
  ]);
  expect(Math.abs(noteBox.x - priceBox.x)).toBeLessThanOrEqual(1);
  expect(noteBox.y).toBeGreaterThanOrEqual(priceBox.y + priceBox.height - 1);
  await expect(priceRow.locator('.win, .lose')).toHaveCount(0);
  await expect(page.locator('.compare-summary, .compare-diff-group, .compare-price-basis')).toHaveCount(0);
  await expect(page.locator('#main-content')).not.toContainText('판매가 기준');
  await page.goto('/compare?ids=4&ids=5');
  await expect(page.locator('.compare-price-basis')).toHaveCount(0);
  const twoPriceRow = page.locator('.compare-table tbody tr').first();
  await expect(twoPriceRow.locator('.win')).toHaveCount(1);
  await expect(twoPriceRow.locator('.lose')).toHaveCount(1);
  await layout(page);
  expect(errors).toEqual([]);
});

test('compare: table uses short names and engine direction marks for two products', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/compare?ids=4&ids=5');
  await expect(page.locator('.compare-table tbody th')).toHaveText([
    '가격', '무게', 'CPU', '그래픽', '메모리', '저장 공간', '화면', '배터리', '운영체제', '색역']);
  const row = label => page.locator('.compare-table tbody tr').filter({ has: page.locator('th', { hasText: new RegExp('^' + label + '$') }) });
  await expect(row('CPU').locator('td')).toHaveText(['338H', '338H']);
  await expect(row('그래픽').locator('td')).toHaveText(['Arc B370', 'Arc B370']);
  await expect(row('CPU').locator('.win, .lose')).toHaveCount(0);
  await expect(row('그래픽').locator('.win, .lose')).toHaveCount(0);
  await expect(row('화면').locator('td')).toHaveText(['14형', '16형']);
  await expect(row('화면').locator('.win, .lose')).toHaveCount(0);
  await expect(row('색역').locator('.win, .lose')).toHaveCount(0);
  await expect(row('가격').locator('.win')).toHaveCount(1);
  await expect(row('가격').locator('.lose')).toHaveCount(1);
  await expect(row('가격').locator('td').nth(0).locator('.win')).toContainText('840,000원');
  await expect(row('가격').locator('td').nth(0).locator('.win .sr-only')).toHaveText('우세');
  await expect(row('가격').locator('td').nth(1).locator('.lose .sr-only')).toHaveText('열세');
  await expect(row('메모리').locator('td').nth(0).locator('.lose')).toContainText('16GB');
  await expect(row('메모리').locator('td').nth(1).locator('.win')).toContainText('32GB');
  await layout(page);
  expect(errors).toEqual([]);
});

test('catalog: keyboard can add products to compare', async ({ page }) => {
  await page.goto('/laptops');
  const checkboxes = page.locator('[data-compare-checkbox]');
  const submit = page.getByRole('button', { name: '비교하기', exact: true });
  await checkboxes.nth(0).focus();
  await page.keyboard.press('Space');
  await expect(checkboxes.nth(0)).toBeChecked();
  await expect(page.locator('[data-compare-status]')).toContainText('1대 골랐어요');
  await expect(submit).toBeDisabled();
  await checkboxes.nth(1).focus();
  await page.keyboard.press('Space');
  await expect(checkboxes.nth(1)).toBeChecked();
  await expect(submit).toBeVisible();
  await expect(submit).toBeEnabled();
  await expect(page.locator('[data-compare-status]')).toContainText('2대 골랐어요');
  await submit.focus();
  await page.keyboard.press('Enter');
  await expect(page).toHaveURL(/\/compare\?ids=/);
});

test.describe('without JavaScript', () => {
  test.use({ javaScriptEnabled: false });

  test('catalog: compare form submits selected products without JavaScript', async ({ page }) => {
    await page.goto('/laptops');
    const bar = page.locator('[data-compare-bar]');
    await expect(bar).toBeVisible();
    expect(await bar.evaluate(node => getComputedStyle(node).position)).not.toBe('fixed');
    const checkboxes = page.locator('[data-compare-checkbox]');
    await checkboxes.nth(0).check();
    await checkboxes.nth(1).check();
    await page.getByRole('button', { name: '비교하기', exact: true }).click();
    await expect(page).toHaveURL(/\/compare\?ids=/);
    await expect(page.getByRole('heading', { level: 1 })).toHaveText('노트북 비교');
  });
});


test('catalog: display names drop matching capacity, 4/2-column cards, pickbox overlay and disclosure', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/laptops?q=' + encodeURIComponent('MSI 모던'));
  const card = page.locator('.catalog-card');
  await expect(card).toHaveCount(1);
  await expect(card.locator('.catalog-name')).toHaveText('MSI 모던 A16 LE J1M-R7');
  await expect(card.locator('.product-price, .goods-price')).toContainText('840,000원');
  await expect(card.locator('.price-note')).toHaveCount(0);
  await expect(card.locator('.catalog-buy')).toHaveText('쿠팡에서 보기');
  await expect(card.locator('.catalog-buy')).toHaveAttribute('rel', /sponsored/);
  await expect(card.locator('.catalog-buy')).toHaveAttribute('data-track-slot', 'catalog');
  const pick = card.locator('.compare-check');
  const photo = card.locator('.photo');
  const [pickBox, photoBox] = await Promise.all([pick.boundingBox(), photo.boundingBox()]);
  expect(pickBox.x + pickBox.width).toBeLessThanOrEqual(photoBox.x + photoBox.width + 1);
  expect(pickBox.y).toBeLessThan(photoBox.y + photoBox.height / 2);

  await page.goto('/laptops');
  await expect(page.locator('.catalog-disclosure')).toHaveCount(1);
  await expect(page.locator('.catalog-disclosure')).toHaveText(
    '이 사이트는 쿠팡 파트너스 활동의 일환으로, 이에 따른 일정액의 수수료를 제공받습니다.');
  await page.goto('/laptops?q=' + encodeURIComponent('없는상품검색어'));
  await expect(page.locator('.catalog-disclosure')).toHaveCount(0);

  await page.goto('/laptops');
  const cards = page.locator('.catalog-card');
  const firstBox = await cards.nth(0).boundingBox();
  const positions = await cards.evaluateAll(nodes => nodes.slice(0, 4).map(node => {
    const box = node.getBoundingClientRect();
    return { left: Math.round(box.left), top: Math.round(box.top) };
  }));
  if (info.project.use.viewport.width === 1440) {
    expect(new Set(positions.map(p => p.top)).size).toBe(1);
    expect(positions[3].left).toBeGreaterThan(positions[0].left);
  } else {
    expect(positions[1].left).toBeGreaterThan(positions[0].left);
    expect(positions[2].top).toBeGreaterThan(positions[0].top);
    expect(Math.abs(firstBox.width - (await cards.nth(1).boundingBox()).width)).toBeLessThanOrEqual(1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('catalog and instagram: compact specs fit on one line at 360px', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  const metrics = async selector => page.locator(selector).evaluateAll(nodes => nodes.map(node => {
    const range = document.createRange();
    range.selectNodeContents(node);
    return {
      text: node.textContent.trim(),
      lines: new Set([...range.getClientRects()].map(rect => Math.round(rect.top))).size,
      width: node.clientWidth,
      scrollWidth: node.scrollWidth,
    };
  }));
  await page.goto('/laptops?q=' + encodeURIComponent('도감 노트북'));
  const catalog = await metrics('.catalog-card .catalog-specs');
  expect(catalog.length).toBeGreaterThan(0);
  for (const row of catalog) {
    expect(row.text).toBe('Core Ultra 5 · 16GB/512GB');
    expect(row.text).not.toContain('RAM');
    expect(row.text).not.toContain('SSD');
    expect(row.lines).toBe(1);
    expect(row.scrollWidth).toBeLessThanOrEqual(row.width + 1);
  }
  const catalogFont = await page.locator('.catalog-card .catalog-specs').first()
    .evaluate(node => parseFloat(getComputedStyle(node).fontSize));
  expect(catalogFont).toBeGreaterThanOrEqual(13.5);
  await page.goto('/instagram');
  const instagram = await metrics('.ig-copy .catalog-specs');
  expect(instagram.length).toBeGreaterThan(0);
  for (const row of instagram) {
    expect(row.text).toBe('Core Ultra 5 · 16GB/512GB');
    expect(row.lines).toBe(1);
    expect(row.scrollWidth).toBeLessThanOrEqual(row.width + 1);
  }
  await layout(page);
  expect(errors).toEqual([]);
});
