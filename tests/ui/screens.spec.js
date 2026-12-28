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
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort());
});

const publicScreens = [
  ['home', '/', 200],
  ['recommend-form', '/recommends', 200],
  ['recommend-ask', '/recommends/ask?category=STUDENT', 200],
  ['recommend-result', '/recommends/result?category=COMMUTER&budget=1500000&set=weight:MUST:1.3', 200],
  ['recommend-empty', '/recommends/result?category=OFFICE&budget=100000', 200],
  ['catalog', '/laptops', 200],
  ['detail', '/laptops/29', 200],
  ['compare', '/compare?ids=4&ids=5', 200],
  ['instagram', '/instagram', 200],
  ['error', '/laptops/999999', 404],
  ['missing-route', '/nope', 404],
];

for (const [name, path, status] of publicScreens) {
  test(`screen ${name}: no overflow, no console errors, headings and named controls`, async ({ page }) => {
    const errors = guardConsole(page);
    const response = await page.goto(path);
    expect(response.status()).toBe(status);
    await layout(page);

    await expect(page.locator('h1')).toHaveCount(1);
    const levels = await page.locator('h1, h2, h3, h4, h5, h6').evaluateAll(nodes =>
      nodes.filter(node => node.checkVisibility()).map(node => Number(node.tagName.slice(1))));
    expect(levels[0], 'heading structure starts at h1').toBe(1);
    for (let i = 1; i < levels.length; i++) {
      expect(levels[i], `heading step ${levels.slice(0, i + 1).join('>')}`).toBeLessThanOrEqual(levels[i - 1] + 1);
    }

    const unnamed = await page.locator('a[href], button, summary, input:not([type=hidden]), select, textarea').evaluateAll(nodes =>
      nodes.filter(node => node.checkVisibility()).map(node => {
        const labelled = node.getAttribute('aria-label') || node.getAttribute('aria-labelledby') || node.getAttribute('title');
        if (node.tagName === 'INPUT' || node.tagName === 'SELECT' || node.tagName === 'TEXTAREA') {
          const type = (node.getAttribute('type') || '').toLowerCase();
          const named = labelled || (node.labels && node.labels.length > 0)
            || ((type === 'submit' || type === 'button' || type === 'reset') && node.value);
          return named ? null : `${node.tagName.toLowerCase()} name=${node.getAttribute('name')} type=${type}`;
        }
        const text = (node.textContent || '').trim() || labelled;
        return text ? null : `${node.tagName.toLowerCase()} ${node.className} ${node.outerHTML.slice(0, 120)}`;
      }).filter(Boolean));
    expect(unnamed, 'Controls need accessible names').toEqual([]);

    await expect(page.locator('[style]')).toHaveCount(0);
    await expect(page.locator('script:not([src]):not([type="application/ld+json"])')).toHaveCount(0);
    expect(errors.filter(message => !message.includes('Failed to load resource'))).toEqual([]);
  });
}
