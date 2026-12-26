const { expect } = require('@playwright/test');

async function ready(page) {
  await expect(page.locator('h1')).toBeVisible();
  await page.waitForLoadState('load');
  // An error response can display its heading before CSS registers its font faces.
  await page.evaluate(async () => {
    await document.fonts.load('16px "Pretendard Variable"', '노트북');
    await document.fonts.ready;
  });
  expect(await page.evaluate(() => document.fonts.check('16px "Pretendard Variable"', '노트북'))).toBe(true);
  for (const image of await page.locator('[data-product-image]').all()) {
    await image.scrollIntoViewIfNeeded();
    await expect.poll(() => image.evaluate(node => node.complete && node.naturalWidth > 0)).toBe(true);
  }
}

async function layout(page) {
  await ready(page);
  const overflow = await page.evaluate(() => ({ viewport: innerWidth, width: document.documentElement.scrollWidth }));
  expect(overflow.width, JSON.stringify(overflow)).toBeLessThanOrEqual(overflow.viewport);
  const collisions = await page.evaluate(() => {
    const groups = [
      '.recent-grid > .recent-item', '.purpose-list > label', '.choice-list > label',
      '.example-prompts > button', '.preset-list > button', '.interpret-actions > *',
      '.result-actions > *', '.buy-row > *', '.comparison-grid > *', '.adjust-list > li',
      '.reason-list > li', '.footer-inner > *', '.metric-band > .metric-card',
      '.comment-form-grid > label', '.detail-actions > *', '.input-grid > .field-block',
      '.pagination-shell > .page-chip, .pagination-shell > .page-chip-form',
      '.sort-pills > form', '.action-row > *',
    ];
    return groups.flatMap(selector => {
      const nodes = [...document.querySelectorAll(selector)].filter(node => node.getClientRects().length);
      const failures = [];
      for (let i = 0; i < nodes.length; i++) for (let j = i + 1; j < nodes.length; j++) {
        if (nodes[i].parentElement !== nodes[j].parentElement) continue;
        const a = nodes[i].getBoundingClientRect(), b = nodes[j].getBoundingClientRect();
        if (Math.min(a.right, b.right) - Math.max(a.left, b.left) > 1
          && Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top) > 1)
          failures.push({ selector, a: a.toJSON(), b: b.toJSON() });
      }
      return failures;
    });
  });
  expect(collisions, 'Sibling cards/controls overlap').toEqual([]);
  const clipped = await page.locator(
    'h1, h2, h3, .recent-name, .price-tag-amount, .delta-cost, .delta-group li, .spec-line, ' +
    '.site-brand-mark, .site-nav a, button, .button, .primary-button, .secondary-button, .ghost-button, ' +
    '.adjust-link, .metric-value, .spec-desc, .detail-price, .catalog-price'
  ).evaluateAll(nodes =>
    nodes.filter(node => node.getClientRects().length && !node.closest('.sr-only') &&
      getComputedStyle(node).display !== 'inline' &&
      (node.scrollWidth > node.clientWidth + 1 || node.scrollHeight > node.clientHeight + 1))
      .map(node => ({ text: node.textContent, width: node.clientWidth, scrollWidth: node.scrollWidth, height: node.clientHeight, scrollHeight: node.scrollHeight })));
  expect(clipped, 'Text/control clipping').toEqual([]);
  const images = await page.locator('[data-product-image]').evaluateAll(nodes => nodes.map(node => {
    const box = node.getBoundingClientRect();
    return {
      complete: node.complete, naturalWidth: node.naturalWidth, ratio: box.width / box.height,
      fit: getComputedStyle(node).objectFit,
    };
  }));
  for (const image of images) {
    expect(image.complete).toBe(true);
    expect(image.naturalWidth).toBeGreaterThan(0);
    expect(image.ratio).toBeCloseTo(1.6, 1);
    expect(image.fit).toBe('contain');
  }
  // Hit-test named navigation/actions, not every DOM node or intentional label/input nesting.
  // WebKit may still dismiss a native validation bubble on the first animation frame
  // after Escape/Tab. Recheck the same hit target without relaxing any size or coverage assertion.
  await expect(async () => {
    const hits = await page.locator(
      'button:not(:disabled), a.button, a.primary-button, a.secondary-button, a.ghost-button, ' +
      '.site-nav a, .site-brand, .sort-button, .page-chip, summary'
    ).evaluateAll(nodes =>
      nodes.filter(node => node.checkVisibility() && getComputedStyle(node).visibility === 'visible').map(node => {
        node.scrollIntoView({ block: 'center', inline: 'nearest', behavior: 'instant' });
        const rect = node.getBoundingClientRect();
        const target = document.elementFromPoint(rect.x + rect.width / 2, rect.y + rect.height / 2);
        return {
          visible: node === target || node.contains(target), height: rect.height,
          text: node.textContent, brand: node.classList.contains('site-brand'),
        };
      }));
    for (const hit of hits) {
      expect(hit.visible, `Covered control: ${hit.text}`).toBe(true);
      if (!hit.brand) expect(hit.height).toBeGreaterThanOrEqual(44);
    }
  }).toPass({ timeout: 3500, intervals: [75, 150, 300] });
  await page.evaluate(() => window.scrollTo(0, 0));
}

async function expectPriceOneLine(locator) {
  const items = await locator.evaluateAll(nodes => nodes.map(node => {
    const range = document.createRange();
    range.selectNodeContents(node);
    const rects = [...range.getClientRects()].filter(rect => rect.width > 0 && rect.height > 0);
    const tag = node.closest('.price-tag');
    const card = node.closest('.compare-product');
    return {
      text: node.textContent.trim(),
      lines: new Set(rects.map(rect => Math.round(rect.top))).size,
      left: rects.length ? Math.min(...rects.map(rect => rect.left)) : 0,
      right: rects.length ? Math.max(...rects.map(rect => rect.right)) : 0,
      whiteSpace: getComputedStyle(node).whiteSpace,
      tag: tag ? tag.getBoundingClientRect().toJSON() : null,
      card: card ? card.getBoundingClientRect().toJSON() : null,
    };
  }));
  expect(items.length, 'Expected at least one price element').toBeGreaterThan(0);
  for (const item of items) {
    expect(item.lines, `${item.text} stays on one line`).toBe(1);
    expect(item.whiteSpace, `${item.text} white-space`).toBe('nowrap');
    if (item.tag) {
      expect(item.left, `${item.text} within price tag left`).toBeGreaterThanOrEqual(item.tag.left - 1);
      expect(item.right, `${item.text} within price tag right`).toBeLessThanOrEqual(item.tag.right + 1);
    }
    if (item.card) {
      expect(item.left, `${item.text} within compare card left`).toBeGreaterThanOrEqual(item.card.left - 1);
      expect(item.right, `${item.text} within compare card right`).toBeLessThanOrEqual(item.card.right + 1);
    }
  }
}

async function expectParenthesesGrouped(locator) {
  const items = await locator.evaluateAll(nodes => nodes.map(node => {
    const chars = [];
    const walker = document.createTreeWalker(node, NodeFilter.SHOW_TEXT);
    let textNode;
    while ((textNode = walker.nextNode())) {
      const text = textNode.textContent;
      for (let index = 0; index < text.length; index++) {
        const ch = text[index];
        if (!ch.trim()) continue;
        const range = document.createRange();
        range.setStart(textNode, index);
        range.setEnd(textNode, index + 1);
        const rect = [...range.getClientRects()].find(box => box.width > 0 && box.height > 0);
        if (rect) chars.push({ ch, top: Math.round(rect.top) });
      }
    }
    const tops = [...new Set(chars.map(char => char.top))].sort((a, b) => a - b);
    return {
      text: node.textContent.trim(),
      lines: tops.map(top => chars.filter(char => char.top === top).map(char => char.ch).join('')),
    };
  }));
  expect(items.length, 'Expected at least one product name element').toBeGreaterThan(0);
  for (const item of items) {
    for (const line of item.lines) {
      expect(line.endsWith('('), `${item.text} leaves "(" at line end: ${JSON.stringify(item.lines)}`).toBe(false);
      let depth = 0;
      for (const ch of line) {
        if (ch === '(') depth += 1;
        if (ch === ')') depth -= 1;
        expect(depth, `${item.text} splits parentheses: ${JSON.stringify(item.lines)}`).toBeGreaterThanOrEqual(0);
      }
      expect(depth, `${item.text} splits parentheses: ${JSON.stringify(item.lines)}`).toBe(0);
    }
  }
}

module.exports = { layout, ready, expectPriceOneLine, expectParenthesesGrouped };
