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
  const notice = page.locator('.card-notice');
  await expect(notice).toHaveText('문장을 읽지 못했어요. 쓰는 일을 골라 주세요.');
  await expect(page.locator('.card-choice')).toHaveCount(11);
  const noticeStyle = await page.evaluate(() => {
    const title = document.querySelector('.ask h1').getBoundingClientRect();
    const box = document.querySelector('.card-notice');
    const rect = box.getBoundingClientRect();
    const choices = document.querySelector('.choices').getBoundingClientRect();
    const css = getComputedStyle(box);
    return {
      above: rect.top - title.bottom,
      below: choices.top - rect.bottom,
      background: css.backgroundColor,
      color: css.color,
      borderTop: css.borderTopStyle,
    };
  });
  expect(Math.abs(noticeStyle.above - 12)).toBeLessThanOrEqual(1.5);
  expect(Math.abs(noticeStyle.below - 12)).toBeLessThanOrEqual(1.5);
  expect(noticeStyle.background).toBe('rgb(255, 243, 223)');
  expect(noticeStyle.color).toBe('rgb(138, 75, 0)');
  expect(noticeStyle.borderTop).toBe('none');
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: conditions, fold, remove and edit links', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?category=COMMUTER&budget=1500000&set=weight:MUST:1.3&set=asTier:MUST:2');
  await expect(page.locator('.result-title')).toHaveText('추천 결과');
  const top = page.locator('.result-top ul[aria-label="추천에 쓴 조건"]');
  await expect(top).toContainText('이동 많은 직장인');
  await expect(top).toContainText('150만원 이하');
  await expect(top).toContainText('1.3kg 이하 꼭');
  await expect(top).toContainText('AS 편한 제조사 꼭');
  const details = page.locator('details.base');
  await expect(details).toContainText('기본 조건');
  await details.locator('summary').click();
  const baseList = page.locator('.base-list');
  await expect(baseList.locator('.cond-base')).not.toHaveCount(0);
  const remove = page.getByRole('link', { name: '1.3kg 이하 꼭 빼기' });
  const href = await remove.getAttribute('href');
  expect(href).toContain('set=asTier:MUST:2');
  expect(href).not.toContain('weight');
  expect(href).not.toContain('OFF');
  await remove.click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).not.toContain('weight');
  await expect(top).not.toContainText('1.3kg 이하');
  await expect(top).toContainText('AS 편한 제조사 꼭');
  await page.locator('details.base summary').click();
  await expect(page.locator('.base-list')).toContainText('1.4kg 이하 꼭');
  await expect(page.locator('.base-list')).toContainText('1.2kg 이하 되도록');
  await expect(page.locator('.result-shell')).not.toContainText('티어');
  await layout(page);
  expect(errors).toEqual([]);
});

test('result: desktop base summary shares the condition row and expands below', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 1440) return;
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto('/recommends/result?category=OFFICE&budget=1500000&set=weight:WANT:1.4&set=storage:WANT:512&set=brightness:WANT:300');
  await expect(page.locator('.picks .pick')).toHaveCount(2);
  const geometry = await page.evaluate(() => {
    const summary = document.querySelector('details.base summary').getBoundingClientRect();
    const chips = [...document.querySelectorAll('.condition-line > .conds2:first-child .cond')].map(n => n.getBoundingClientRect());
    const line = document.querySelector('.condition-line').getBoundingClientRect();
    return { summary, chips, line };
  });
  for (const chip of geometry.chips) {
    expect(Math.abs(chip.top - geometry.summary.top)).toBeLessThanOrEqual(2);
  }
  await page.locator('details.base summary').click();
  const expanded = await page.evaluate(() => {
    const list = document.querySelector('.base-list').getBoundingClientRect();
    const line = document.querySelector('.condition-line').getBoundingClientRect();
    const top = document.querySelector('.result-top ul[aria-label="추천에 쓴 조건"]').getBoundingClientRect();
    return { list: { top: list.top, left: list.left, width: list.width }, line: { left: line.left, width: line.width }, top: { bottom: top.bottom } };
  });
  expect(expanded.list.left).toBeGreaterThanOrEqual(expanded.line.left - 1);
  expect(expanded.list.width).toBeLessThanOrEqual(expanded.line.width + 1);
  expect(expanded.list.top).toBeGreaterThanOrEqual(expanded.top.bottom - 1);
});

test('result: screen min and max collapse into one chip', async ({ page }) => {
  await page.goto('/recommends/result?category=COMMUTER&budget=1500000&set=screenMin:MUST:14&set=screenMax:MUST:16');
  const top = page.locator('.result-top ul[aria-label="추천에 쓴 조건"]');
  await expect(top).toContainText('화면 14~16형 꼭');
  await expect(top).not.toContainText('화면 14형 이상');
  await expect(top).not.toContainText('화면 16형 이하');
  const remove = page.getByRole('link', { name: '화면 14~16형 꼭 빼기' });
  const href = await remove.getAttribute('href');
  expect(href).not.toContain('screen');
  await remove.click();
  await expect(page).not.toHaveURL(/screen/);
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

test('picker: license and charger are checkboxes and priority is three buttons in the top card', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends?category=DEVELOPER&budget=1500000');
  const license = page.getByRole('checkbox', { name: '윈도우 라이선스가 있어요', exact: true });
  const charger = page.getByRole('checkbox', { name: '충전기도 들고 다녀요', exact: true });
  await expect(license).toBeVisible();
  await expect(charger).toBeVisible();
  await expect(page.locator('#field-category #field-priority')).toHaveCount(1);
  await expect(page.locator('#field-priority').getByRole('radio')).toHaveCount(3);
  await expect(page.locator('#field-priority')).toContainText('균형');
  await expect(page.locator('#field-priority')).toContainText('성능 먼저');
  await expect(page.locator('#field-priority')).toContainText('가벼움 먼저');
  await expect(page.locator('select[name="must_license"], select[name="must_charger"], select[name="must_priority"]')).toHaveCount(0);
  await expect(page.locator('#field-license, #field-charger')).toHaveCount(0);
  await license.check();
  await charger.check();
  await page.getByRole('radio', { name: '성능 먼저', exact: true }).check();
  await page.getByRole('button', { name: '노트북 추천 받기' }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('set=license:MUST:true');
  expect(page.url()).toContain('set=charger:MUST:true');
  expect(page.url()).toContain('set=priority:MUST:PERFORMANCE');
  await layout(page);
  expect(errors).toEqual([]);
});

test('picker: 360px name sits above half-width selects and every option label fits', async ({ page }, info) => {
  if (info.project.use.viewport.width !== 360) return;
  const errors = guardConsole(page);
  await page.goto('/recommends?category=DEVELOPER&budget=1500000');
  await page.evaluate(async () => {
    await document.fonts.load('13px "Pretendard Variable"', '문서용 이상');
    await document.fonts.ready;
  });
  const geometry = await page.evaluate(() => {
    const failures = [];
    for (const th of document.querySelectorAll('.th')) {
      const card = th.closest('.card');
      const row = card.querySelector('.tr');
      if (!row) continue;
      const kids = [...row.children];
      const name = kids[0].getBoundingClientRect();
      const fields = kids.slice(1, 3).map(node => node.getBoundingClientRect());
      const heads = [...th.querySelectorAll('b')].map(node => node.getBoundingClientRect());
      if (fields.length !== 2 || heads.length !== 2) {
        failures.push({ reason: 'missing columns', row: row.textContent.trim() });
        continue;
      }
      if (name.bottom > fields[0].top + 1 || name.bottom > fields[1].top + 1) {
        failures.push({ reason: 'name not above selects', row: row.textContent.trim(), name: name.toJSON(), fields: fields.map(r => r.toJSON()) });
      }
      if (Math.abs(fields[0].top - fields[1].top) > 1 || Math.abs(fields[0].width - fields[1].width) > 1) {
        failures.push({ reason: 'selects not side by side half width', row: row.textContent.trim(), fields: fields.map(r => r.toJSON()) });
      }
      if (Math.abs(heads[0].left - fields[0].left) > 1 || Math.abs(heads[1].left - fields[1].left) > 1) {
        failures.push({ reason: 'headers not aligned to selects', row: row.textContent.trim(), heads: heads.map(r => r.toJSON()), fields: fields.map(r => r.toJSON()) });
      }
    }
    return failures;
  });
  expect(geometry).toEqual([]);

  const fit = await page.evaluate(() => {
    const canvas = document.createElement('canvas');
    const ctx = canvas.getContext('2d');
    const failures = [];
    for (const select of document.querySelectorAll('[data-needs-form] select.sel')) {
      for (const option of [...select.options]) {
        select.value = option.value;
        select.dispatchEvent(new Event('change', { bubbles: true }));
        const css = getComputedStyle(select);
        const paddingRight = parseFloat(css.paddingRight);
        const inner = select.clientWidth - parseFloat(css.paddingLeft) - paddingRight;
        ctx.font = `${css.fontWeight} ${css.fontSize} ${css.fontFamily}`;
        const textWidth = Math.ceil(ctx.measureText(option.textContent).width);
        if (paddingRight < 28) {
          failures.push({ select: select.name, option: option.textContent, reason: 'right padding', paddingRight });
        }
        if (textWidth > inner) {
          failures.push({ select: select.name, option: option.textContent, reason: 'clipped', textWidth, inner });
        }
      }
    }
    return failures;
  });
  expect(fit).toEqual([]);

  await page.goto('/recommends/result?category=DEVELOPER&budget=1500000&set=cpuTier:MUST:3&set=gpuTier:MUST:3');
  const top = page.locator('.result-top ul[aria-label="추천에 쓴 조건"]');
  await expect(top).toContainText('CPU 무난한 성능 이상');
  await expect(top).toContainText('RTX 4050·5050급 이상');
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
  const band = page.locator('.stage-band');
  const beforeBand = await band.boundingBox();

  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  expect(await page.evaluate(() => window.__submits.length)).toBe(0);

  const sentence = '대학생이고 <b>매일</b> 통학해요. 예산은 120만원이에요.';
  await textarea.fill(sentence);
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(title).toHaveText('AI가 문장을 읽고 있어요');
  await expect(title).toBeFocused();
  await expect(waiting).toBeVisible();
  await expect(waitingSentence).toHaveText(sentence);
  await expect(waitingSentence.locator('b')).toHaveCount(0);
  await expect(status).toHaveText('AI가 문장을 읽고 있어요');
  await expect(page.locator('.interpret-form')).toHaveAttribute('aria-busy', 'true');
  await expect(stage).toHaveClass(/is-waiting/);
  await expect(inputLayer).toHaveAttribute('aria-hidden', 'true');
  const afterBand = await band.boundingBox();
  expect(Math.abs(afterBand.height - beforeBand.height)).toBeLessThanOrEqual(1);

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
  }

  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(textarea).toHaveValue(sentence);
  await expect(textarea).toBeFocused();

  await page.evaluate(() => { window.__holdSubmit = false; });
  await page.getByRole('button', { name: '노트북 추천 받기', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/ask/);
  await page.goBack();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.locator('[data-home-title]')).toHaveText('어떤 노트북이 필요하세요?');
  await expect(page.locator('[data-waiting]')).toBeHidden();
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(page.locator('[data-interpret-status]')).toHaveText('');
  await expect(page.locator('#needs-text')).toHaveValue(sentence);
  await expect(page.getByRole('button', { name: '노트북 추천 받기', exact: true })).not.toHaveAttribute('aria-disabled', 'true');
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

  await page.clock.fastForward(14999);
  await expect(title).toHaveText('AI가 문장을 읽고 있어요');
  await expect(waiting).toBeVisible();
  await page.evaluate(() => {
    const form = document.querySelector('.interpret-form');
    form.requestSubmit();
    form.requestSubmit();
  });
  const submits = await page.evaluate(() => window.__submits);
  expect(submits).toHaveLength(3);
  for (const blocked of submits.slice(1)) expect(blocked.defaultPrevented).toBe(true);

  await page.clock.fastForward(1);
  await expect(title).toHaveText('어떤 노트북이 필요하세요?');
  await expect(waiting).toBeHidden();
  await expect(status).toHaveText('');
  await expect(page.locator('.interpret-form')).not.toHaveAttribute('aria-busy', 'true');
  await expect(textarea).toHaveValue(sentence);
  await expect(textarea).toBeFocused();
  expect(errors).toEqual([]);
});

test('question card: busy spinner, blocked double press, pageshow reset and budget input', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/ask?category=DEVELOPER');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('예산은 얼마까지 괜찮으세요?');
  await page.evaluate(() => {
    window.__holdAsk = true;
    window.__askSubmits = [];
    document.querySelectorAll('[data-ask-form]').forEach(form => form.addEventListener('submit', event => {
      window.__askSubmits.push({ defaultPrevented: event.defaultPrevented });
      if (window.__holdAsk) event.preventDefault();
    }));
  });
  const choice = page.locator('.card-choices .choice').first();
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

  const budgetInput = page.getByLabel('예산 직접 입력 (만원)');
  await page.evaluate(() => { window.__holdAsk = false; });
  await budgetInput.fill('170');
  await page.getByRole('button', { name: '확인', exact: true }).click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  expect(page.url()).toContain('budget=1700000');
  await page.goBack();
  await expect(page).toHaveURL(/\/recommends\/ask\?category=DEVELOPER/);
  await expect(page.locator('.card-choices .choice').first()).not.toHaveClass(/busy/);
  await expect(page.locator('.card-choices .choice').first()).not.toHaveAttribute('aria-disabled', 'true');
  await expect(page.locator('.ask')).not.toHaveAttribute('aria-busy', 'true');
  await layout(page);
  expect(errors).toEqual([]);
});

test('question card: recovers after 15 seconds so the answer can be retried', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/recommends/ask?category=DEVELOPER');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.evaluate(() => {
    window.__askHolds = [];
    document.querySelectorAll('[data-ask-form]').forEach(form => form.addEventListener('submit', event => {
      window.__askHolds.push(event.defaultPrevented);
      event.preventDefault();
    }));
  });
  const choice = page.locator('.card-choices .choice').first();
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

test('result: difference band groups labels once and wraps items at item boundaries', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/recommends/result?category=OFFICE&budget=1500000');
  const delta = page.locator('.delta');
  await expect(delta).toBeVisible();
  const labels = await delta.locator('dt').allTextContents();
  expect(new Set(labels).size).toBe(labels.length);
  for (const label of labels) expect(['좋아져요', '나빠져요', '달라져요']).toContain(label);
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
        return { text: item.textContent, left: box.left, right: box.right, top: box.top,
          lines: new Set(rects.map(rect => Math.round(rect.top))).size };
      });
      return { dt: { left: dt.left, right: dt.right, top: dt.top }, dd: { left: ddBox.left, right: ddBox.right }, items };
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
  await layout(page);
  expect(errors).toEqual([]);
});

test('stress: long product name and long sentence do not overflow', async ({ page }, info) => {
  const errors = guardConsole(page);
  await page.goto('/');
  if (info.project.use.viewport.width === 360) {
    const rows = await page.locator('.site-nav a').evaluateAll(nodes =>
      nodes.map(node => Math.round(node.getBoundingClientRect().top)));
    expect(new Set(rows).size).toBe(1);
    await layout(page);
  }
  const resultUrl = '/recommends/result?category=OFFICE&budget=1500000';
  const injectLongResultText = async () => {
    await page.locator('.pick-a .pick-name').evaluate(node => {
      node.textContent = '테스트 노트북 긴 제품명 문서 작업과 이동을 위한 가벼운 모델 2026 한글EnglishLongProductNameWithoutSpaces';
    });
    await page.locator('.delta-advice').evaluate(node => {
      node.textContent = '긴 안내 문장도 끝까지 읽을 수 있어야 합니다. '.repeat(12)
        + 'https://example.invalid/' + 'longurl'.repeat(30);
    });
  };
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

test('picker: busy spinner, back-navigation recovery and 15 second recovery', async ({ page }) => {
  const errors = guardConsole(page);
  await page.clock.install({ time: new Date('2026-12-26T09:00:00') });
  await page.goto('/recommends?category=COMMUTER&budget=1500000');
  await page.clock.pauseAt(new Date('2026-12-26T09:00:10'));
  await page.evaluate(() => {
    window.__holdSubmit = true;
    window.__needsSubmits = [];
    document.querySelector('[data-needs-form]').addEventListener('submit', event => {
      window.__needsSubmits.push(event.defaultPrevented);
      if (window.__holdSubmit) event.preventDefault();
    });
  });
  const form = page.locator('[data-needs-form]');
  const submit = page.locator('[data-submit-button]');
  const label = submit.locator('[data-submit-label]');
  const spin = submit.locator('.spin');
  const status = page.locator('[data-needs-status]');
  await submit.evaluate(node => node.click());
  await expect(spin).toBeVisible();
  await expect(label).toHaveText('노트북을 찾고 있어요');
  await expect(submit).toHaveAttribute('aria-disabled', 'true');
  await expect(form).toHaveAttribute('aria-busy', 'true');
  await expect(status).toHaveText('노트북을 찾고 있어요');
  await page.evaluate(() => document.querySelector('[data-needs-form]').requestSubmit());
  expect(await page.evaluate(() => window.__needsSubmits)).toEqual([false, true]);

  await page.clock.fastForward(14999);
  await expect(spin).toBeVisible();
  await expect(label).toHaveText('노트북을 찾고 있어요');
  await expect(form).toHaveAttribute('aria-busy', 'true');
  await page.clock.fastForward(1);
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('노트북 추천 받기');
  await expect(submit).not.toHaveAttribute('aria-disabled', 'true');
  await expect(form).not.toHaveAttribute('aria-busy', 'true');
  await expect(status).toHaveText('');

  await page.evaluate(() => document.querySelector('[data-needs-form]').requestSubmit());
  await expect(spin).toBeVisible();
  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('노트북 추천 받기');
  await expect(form).not.toHaveAttribute('aria-busy', 'true');

  await page.evaluate(() => { window.__holdSubmit = false; });
  await submit.click();
  await expect(page).toHaveURL(/\/recommends\/result\?/);
  await page.goBack();
  await expect(page).toHaveURL(/\/recommends\?category=COMMUTER/);
  await expect(spin).toBeHidden();
  await expect(label).toHaveText('노트북 추천 받기');
  await expect(submit).not.toHaveAttribute('aria-disabled', 'true');
  await expect(form).not.toHaveAttribute('aria-busy', 'true');
  await expect(status).toHaveText('');
  await expect(page.getByRole('radio', { name: '이동 많은 직장인' })).toBeChecked();
  await expect(page.locator('#budget')).toHaveValue('150');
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
