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

test('check: result appears first in viewport, inputs fold, and verdict shows', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check');
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('구매 전 노트북 점검');
  await page.locator('#q').fill('HP 옴니북 7 Aero');
  await page.getByRole('button', { name: '검색', exact: true }).click();
  await expect(page).toHaveURL(/\/check\?q=/);
  await expect(page.getByRole('heading', { name: '검색 결과' })).toBeVisible();
  const candidate = page.locator('.candidate-link').filter({ hasText: 'HP 옴니북 7 Aero 13-bg1043AU' });
  await expect(candidate).toBeVisible();
  await candidate.click();
  await expect(page).toHaveURL(/id=5/);
  await expect(page.locator('.verdict-title')).toBeInViewport();
  await expect(page.locator('.verdict-mark')).toBeVisible();
  expect(await page.locator('.verdict-panel').evaluate(node => parseFloat(getComputedStyle(node).borderLeftWidth)))
    .toBeLessThanOrEqual(1);
  await expect(page.locator('.check-recheck > summary')).toHaveText('다른 상품이나 조건으로 다시 확인하기');
  expect(await page.locator('.check-recheck').evaluate(node => node.open)).toBe(false);
  await expect(page.getByLabel('최대 예산 (만원)')).toBeHidden();
  await page.locator('.check-recheck > summary').click();
  await expect(page.getByLabel('최대 예산 (만원)')).toHaveValue('150');
  await expect(page.locator('input[name="purpose"][value="DOCUMENT"]')).toBeChecked();
  await expect(page.locator('input[name="carry"][value="SOMETIMES"]')).toBeChecked();
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await page.getByRole('button', { name: '구매 전 점검하기', exact: true }).click();
  await expect(page).toHaveURL(/id=5/);
  await expect(page.locator('.verdict-title')).toHaveText(/사도 괜찮아요|조건부로 괜찮아요|다른 옵션이 나아요|정보가 부족해 판단을 미룰게요/);
  await expect(page.locator('.check-result')).toContainText('HP 옴니북 7 Aero 13-bg1043AU');
  await expect(page.locator('.check-note-block').filter({ hasText: '확인된 점' })).toBeVisible();
  await expect(page.locator('.check-note-block').filter({ hasText: '확인된 점' }).locator('button')).toHaveCount(0);
  await expect(page.locator('.check-note-block').filter({ hasText: '주의할 점' }).locator('button')).toHaveCount(0);
  await expect(page.locator('.check-note-block').filter({ hasText: '확인하지 못한 점' }).locator('button')).toHaveCount(0);

  const buy = page.locator('.check-result .buy-row a[data-track-slot="check"]');
  if (await buy.count()) {
    await expect(buy).toHaveAttribute('target', '_blank');
    await expect(buy).toHaveAttribute('rel', /sponsored/);
    await expect(buy).toHaveAttribute('rel', /noopener/);
    await expect(buy).toHaveAttribute('rel', /noreferrer/);
    if ((await page.locator('#check-result-title').innerText()).trim() === '사도 괜찮아요') {
      await expect(buy).toHaveText('쿠팡에서 보기');
      await expect(buy).toHaveClass(/button-primary/);
    } else {
      await expect(buy).toHaveText('그래도 쿠팡에서 보기');
      await expect(buy).toHaveClass(/button-secondary/);
    }
  }
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: product name parentheses and price stay intact across result and search', async ({ page }) => {
  const errors = guardConsole(page);
  const name = '레노버 LOQ 15IRX10 83JE01BHKR (16GB/512GB)';
  await page.goto('/check?id=27&budget=200&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.check-target strong')).toHaveText(name);
  await expectParenthesesGrouped(page.locator('.check-target strong'));
  await expectPriceOneLine(page.locator('.check-target .price-tag-inline'));
  await layout(page);

  await page.goto('/check?q=83JE01BHKR');
  await expect(page.locator('.candidate-name')).toHaveText(name);
  await expectParenthesesGrouped(page.locator('.candidate-name'));
  await expectPriceOneLine(page.locator('.candidate-price'));
  await layout(page);

  await page.setViewportSize({ width: 320, height: 800 });
  await page.goto('/check?id=27&budget=200&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expectParenthesesGrouped(page.locator('.check-target strong'));
  await expectPriceOneLine(page.locator('.check-target .price-tag-inline'));
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: long parenthesized direct input wraps inside without page overflow', async ({ page }) => {
  const errors = guardConsole(page);
  const name = '삼성 노트북 (윈도우11 포함 16GB 512GB 대학생 인강용 사무용 가벼운 노트북 추천 특가 당일발송)';
  const params = new URLSearchParams({
    name, price: '700000', cpu: 'N100', gpu: 'Intel Graphics', ram: '8', storage: '256',
    screen: '14', weight: '1.2', targetOs: 'Windows 11 Home', ramUpgradeable: 'false',
    budget: '150', purpose: 'DOCUMENT', carry: 'HOME', os: 'WINDOWS_PREINSTALLED',
  });
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto('/check?' + params.toString());
  await expect(page.locator('.check-target strong')).toHaveText(name);
  const group = page.locator('.check-target strong .name-group');
  await expect(group).toHaveCount(1);
  const geometry = await page.evaluate(() => {
    const strong = document.querySelector('.check-target strong');
    const group = strong.querySelector('.name-group');
    const range = document.createRange();
    range.selectNodeContents(group);
    const tops = new Set([...range.getClientRects()]
      .filter(rect => rect.width > 0 && rect.height > 0)
      .map(rect => Math.round(rect.top)));
    const box = group.getBoundingClientRect();
    return {
      pageOverflow: document.documentElement.scrollWidth > innerWidth,
      left: box.left,
      right: box.right,
      viewport: innerWidth,
      groupLines: tops.size,
      strongOverflows: strong.scrollWidth > strong.clientWidth + 1,
    };
  });
  expect(geometry.pageOverflow).toBe(false);
  expect(geometry.left).toBeGreaterThanOrEqual(0);
  expect(geometry.right).toBeLessThanOrEqual(geometry.viewport + 1);
  expect(geometry.groupLines).toBeGreaterThan(1);
  expect(geometry.strongOverflows).toBe(false);
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: seller questions are the only copy surface', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check?name=' + encodeURIComponent('직접 입력 점검')
    + '&price=900000&cpu=i5-1334U&ram=16&storage=512&screen=14'
    + '&targetOs=' + encodeURIComponent('Windows 11 Home')
    + '&budget=150&purpose=DOCUMENT&carry=HOME&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.verdict-title')).toBeInViewport();
  await expect(page.locator('.check-note-block').filter({ hasText: '확인하지 못한 점' }))
    .toContainText('화면 밝기가 확인되지 않았어요.');
  await expect(page.locator('.check-result')).not.toContainText('GPU 모델명을 알려 주세요');
  await expect(page.locator('.check-result')).not.toContainText('색역 커버리지');
  await expect(page.locator('[data-copy-block-button]')).toHaveCount(1);
  const copyAll = page.locator('[data-copy-block-button]');
  await expect(copyAll).toBeVisible();
  await expect(copyAll).toHaveText('질문 모두 복사');
  const perSentence = page.locator('.question-list [data-copy-sentence]');
  await expect(perSentence).toHaveCount(4);
  for (const blockName of ['확인된 점', '주의할 점', '확인하지 못한 점']) {
    await expect(page.locator('.check-note-block').filter({ hasText: blockName }).locator('button')).toHaveCount(0);
  }
  await page.evaluate(() => {
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText: async text => { window.__copied = text; } },
    });
  });
  await copyAll.click();
  await expect(copyAll).toHaveText('복사했어요');
  expect((await page.evaluate(() => window.__copied)).split('\n')).toHaveLength(4);
  await perSentence.first().click();
  await expect(perSentence.first()).toHaveText('복사했어요');
  expect(await page.evaluate(() => window.__copied))
    .toBe((await page.locator('.question-text').first().textContent()).trim());
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: non-BUY verdict uses secondary fallback purchase button', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check?id=6&budget=150&purpose=DOCUMENT&carry=SOMETIMES&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.verdict-title')).toContainText('조건부로 괜찮아요');
  await expect(page.locator('.verdict-title')).toBeInViewport();
  await expect(page.locator('.verdict-mark')).toBeVisible();
  const buy = page.locator('.check-result .buy-row a[data-track-slot="check"]');
  await expect(buy).toHaveText('그래도 쿠팡에서 보기');
  await expect(buy).toHaveClass(/button-secondary/);
  await expect(buy).not.toHaveClass(/button-primary/);
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: direct product text interpretation fills fields without leaking raw text', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check');
  await page.locator('details.direct-input > summary').click();
  const textarea = page.getByLabel('상품 문구 (최대 500자)');
  await expect(textarea).toHaveAttribute('maxlength', '500');
  const raw = '한정특가 재고있음 삼성 NT950XFG-KC52 i5-1334U 16GB 512GB 14인치 1.2kg 윈도우 11 80만원';
  await textarea.fill(raw);
  await page.getByRole('button', { name: '문구에서 입력칸 채우기', exact: true }).click();
  await expect(page).toHaveURL(/\/check\?/);
  const decoded = decodeURIComponent(page.url());
  expect(decoded).not.toContain('한정특가');
  expect(decoded).not.toContain('재고있음');
  await expect(page.locator('.verdict-title')).toBeInViewport();
  expect(await page.locator('.check-recheck').evaluate(node => node.open)).toBe(false);
  await page.locator('.check-recheck > summary').click();
  await expect(page.locator('.notice')).toContainText('상품 문구에서 읽은 값을 채웠어요');
  await expect(page.locator('#name')).toHaveValue(/NT950XFG/);
  await expect(page.locator('#price')).toHaveValue('800000');
  await expect(page.locator('#cpu')).toHaveValue(/i5-1334U/);
  await expect(page.locator('#ram')).toHaveValue('16');
  await expect(page.locator('#storage')).toHaveValue('512');
  await expect(page.locator('#screen')).toHaveValue('14');
  await expect(page.locator('#weight')).toHaveValue('1.2');
  await expect(page.locator('#targetOs')).not.toHaveValue('');
  await expect(page.locator('input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await page.getByRole('button', { name: '구매 전 점검하기', exact: true }).click();
  await expect(page.locator('.verdict-title')).toBeVisible();
  await expect(page.locator('.verdict-title')).toBeInViewport();
  await expect(page.locator('.check-result .buy-row a')).toHaveCount(0);
  await expect(page.locator('.error-list')).toHaveCount(0);
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: also selection and edited conditions survive search, candidate click and recheck', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check?id=5&budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await expect(page.locator('.check-condition-line'))
    .toContainText('문서·강의, 롤·발로란트 · 120만원 · 매일 휴대 · 윈도우');
  await page.locator('.check-recheck > summary').click();
  await expect(page.locator('.check-form input[name="also"][value="LIGHT_GAME"]')).toBeChecked();
  await page.locator('#budget').fill('130');
  await page.locator('.check-form input[name="also"][value="LIGHT_GAME"]').uncheck();
  await page.locator('.check-form input[name="os"][value="MACOS"]').check();
  await page.locator('.check-search input#q').fill('HP 옴니북 7 Aero');
  await page.getByRole('button', { name: '검색', exact: true }).click();

  await expect(page).toHaveURL(/\/check\?/);
  const searchUrl = new URL(page.url());
  expect(searchUrl.searchParams.getAll('budget')).toEqual(['130']);
  expect(searchUrl.searchParams.getAll('purpose')).toEqual(['DOCUMENT']);
  expect(searchUrl.searchParams.getAll('also')).toEqual([]);
  expect(searchUrl.searchParams.getAll('carry')).toEqual(['DAILY']);
  expect(searchUrl.searchParams.getAll('os')).toEqual(['WINDOWS_PREINSTALLED', 'MACOS']);
  expect(searchUrl.searchParams.getAll('q')).toEqual(['HP 옴니북 7 Aero']);
  expect(searchUrl.searchParams.getAll('priority')).toEqual(['BALANCED']);
  const candidate = page.locator('.candidate-link').filter({ hasText: 'HP 옴니북 7 Aero 13-bg1043AU' });
  await expect(candidate).toBeVisible();
  const candidateUrl = new URL(await candidate.getAttribute('href'), 'http://127.0.0.1:18080');
  expect(candidateUrl.searchParams.getAll('id')).toEqual(['5']);
  expect(candidateUrl.searchParams.getAll('budget')).toEqual(['130']);
  expect(candidateUrl.searchParams.getAll('purpose')).toEqual(['DOCUMENT']);
  expect(candidateUrl.searchParams.getAll('also')).toEqual([]);
  expect(candidateUrl.searchParams.getAll('carry')).toEqual(['DAILY']);
  expect(candidateUrl.searchParams.getAll('os')).toEqual(['WINDOWS_PREINSTALLED', 'MACOS']);
  expect(candidateUrl.searchParams.getAll('q')).toEqual(['HP 옴니북 7 Aero']);
  await candidate.click();

  await expect(page).toHaveURL(/\/check\?/);
  const resultUrl = new URL(page.url());
  expect(resultUrl.searchParams.getAll('id')).toEqual(['5']);
  expect(resultUrl.searchParams.getAll('budget')).toEqual(['130']);
  expect(resultUrl.searchParams.getAll('also')).toEqual([]);
  expect(resultUrl.searchParams.getAll('carry')).toEqual(['DAILY']);
  expect(resultUrl.searchParams.getAll('os')).toEqual(['WINDOWS_PREINSTALLED', 'MACOS']);
  await expect(page.locator('.check-condition-line'))
    .toContainText('문서·강의 · 130만원 · 매일 휴대 · 윈도우, 맥');
  await expect(page.locator('.check-condition-line')).not.toContainText('롤·발로란트');
  await page.locator('.check-recheck > summary').click();
  await expect(page.locator('#budget')).toHaveValue('130');
  await expect(page.locator('.check-form input[name="purpose"][value="DOCUMENT"]')).toBeChecked();
  await expect(page.locator('.check-form input[name="carry"][value="DAILY"]')).toBeChecked();
  await expect(page.locator('.check-form input[name="also"]:checked')).toHaveCount(0);
  await expect(page.locator('.check-form input[name="os"][value="WINDOWS_PREINSTALLED"]')).toBeChecked();
  await expect(page.locator('.check-form input[name="os"][value="MACOS"]')).toBeChecked();
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: together purposes follow three-item limit and primary purpose rules', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check?id=5&budget=120&purpose=DOCUMENT&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await page.locator('.check-recheck > summary').click();
  const also = value => page.locator(`.check-form input[name="also"][value="${value}"]`);
  await expect(page.locator('.check-form label[data-also-label="DOCUMENT"]')).toBeHidden();
  await also('CODING').check();
  await also('PHOTO_DESIGN').check();
  await also('VIDEO_EDIT').check();
  await expect(also('LIGHT_GAME')).toBeDisabled();
  await also('VIDEO_EDIT').uncheck();
  await expect(also('LIGHT_GAME')).toBeEnabled();
  await page.locator('.check-form input[name="purpose"][value="PHOTO_DESIGN"]').check();
  await expect(also('PHOTO_DESIGN')).not.toBeChecked();
  await expect(page.locator('.check-form label[data-also-label="PHOTO_DESIGN"]')).toBeHidden();
  await expect(also('CODING')).toBeChecked();
  await expect(also('LIGHT_GAME')).toBeEnabled();
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: clearing also and OS values is not restored by search or resubmit', async ({ page }) => {
  const errors = guardConsole(page);
  await page.goto('/check?id=5&budget=120&purpose=DOCUMENT&also=LIGHT_GAME&carry=DAILY&os=WINDOWS_PREINSTALLED');
  await page.locator('.check-recheck > summary').click();
  await page.locator('.check-form input[name="also"][value="LIGHT_GAME"]').uncheck();
  for (const box of await page.locator('.check-form input[name="os"]').all()) {
    await box.uncheck();
  }
  await page.locator('.check-search input#q').fill('HP 옴니북 7 Aero');
  await page.getByRole('button', { name: '검색', exact: true }).click();

  await expect(page).toHaveURL(/\/check\?/);
  const searchUrl = new URL(page.url());
  expect(searchUrl.searchParams.getAll('also')).toEqual([]);
  expect(searchUrl.searchParams.getAll('os')).toEqual(['']);
  const candidate = page.locator('.candidate-link').filter({ hasText: 'HP 옴니북 7 Aero 13-bg1043AU' });
  const candidateUrl = new URL(await candidate.getAttribute('href'), 'http://127.0.0.1:18080');
  expect(candidateUrl.searchParams.getAll('also')).toEqual([]);
  expect(candidateUrl.searchParams.getAll('os')).toEqual(['']);
  await candidate.click();

  await expect(page.locator('.error-list')).toContainText('사용할 운영체제를 하나 이상 선택해 주세요.');
  await expect(page.locator('.check-form input[name="os"]:checked')).toHaveCount(0);
  await expect(page.locator('.check-form input[name="also"]:checked')).toHaveCount(0);
  await page.getByRole('button', { name: '구매 전 점검하기', exact: true }).click();
  await expect(page).toHaveURL(/\/check\?/);
  const resubmitted = new URL(page.url());
  expect(resubmitted.searchParams.getAll('os')).toEqual(['']);
  expect(resubmitted.searchParams.getAll('also')).toEqual([]);
  await expect(page.locator('.error-list')).toContainText('사용할 운영체제를 하나 이상 선택해 주세요.');
  await layout(page);
  expect(errors).toEqual([]);
});

test('check: rejects blank, too long and cross-site interpretation', async ({ page }) => {
  const tooLong = await page.request.post('/check/interpret', { form: { text: '가'.repeat(501) } });
  expect(tooLong.status()).toBe(400);
  await expect(tooLong.text()).resolves.toContain('500자');
  const crossSite = await page.request.post('/check/interpret', {
    form: { text: '삼성 노트북' },
    headers: { 'Sec-Fetch-Site': 'cross-site' },
  });
  expect(crossSite.status()).toBe(403);
});
