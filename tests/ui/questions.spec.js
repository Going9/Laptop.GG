const { test, expect } = require('@playwright/test');
const { layout } = require('./layout');
const path = require('node:path');

test.use({ trace: 'off' });

test.beforeEach(async ({ context }) => {
  await context.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort());
});

async function submitOnce(page, form, busyLabel, confirmText) {
  const button = form.locator('button[type=submit]');
  const label = await button.textContent();
  await form.evaluate(node => {
    node.__submits = [];
    node.__holdSubmit = event => {
      node.__submits.push(event.defaultPrevented);
      event.preventDefault();
    };
    node.addEventListener('submit', node.__holdSubmit);
  });
  const accept = () => page.once('dialog', async dialog => {
    expect(dialog.message()).toBe(confirmText);
    await dialog.accept();
  });
  if (confirmText) accept();
  await button.click();
  await expect(button).toBeDisabled();
  await expect(button).toHaveText(busyLabel);
  await form.evaluate(node => node.requestSubmit());
  expect(await form.evaluate(node => node.__submits)).toEqual([false, true]);
  await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
  await expect(button).toBeEnabled();
  await expect(button).toHaveText(label);
  await form.evaluate(node => node.removeEventListener('submit', node.__holdSubmit));
  if (confirmText) accept();
  await button.click();
}

async function cancelDelete(page, form, message, label) {
  let count = 0;
  const countPosts = request => { if (request.method() === 'POST') count++; };
  page.on('request', countPosts);
  page.once('dialog', async dialog => {
    expect(dialog.message()).toBe(message);
    await dialog.dismiss();
  });
  await form.getByRole('button', { name: label, exact: true }).click();
  await expect(form.getByRole('button', { name: label, exact: true })).toBeEnabled();
  expect(count).toBe(0);
  page.off('request', countPosts);
}

async function adminAlignment(page, content) {
  await expect(page.locator('body')).toHaveClass('page-admin');
  await expect(page.locator('main')).toHaveClass('page-shell admin-shell');
  const nav = await page.locator('.admin-nav').boundingBox();
  const body = await content.boundingBox();
  expect(Math.abs(nav.x - body.x)).toBeLessThanOrEqual(1);
}

test('questions: saved flow, submit locking, confirmations and six review screens', async ({ page, browser }, info) => {
  const secret = require('node:crypto').randomBytes(24).toString('hex');
  const title = '합성 문의 ' + info.project.name;
  const shot = name => path.resolve('output/ui/questions-review/' + name + '-' + info.project.name + '.png');
  await page.goto('/questions');
  await page.getByLabel('제목', { exact: true }).fill(title);
  await page.getByLabel('본문', { exact: true }).fill('수업과 문서 작업에 사용할 노트북을 찾고 있어요.\n' + '긴내용'.repeat(45));
  await page.getByLabel('비밀번호', { exact: true }).fill(secret);
  await submitOnce(page, page.locator('.board-form'), '올리는 중이에요');
  await expect(page).toHaveURL(/\/questions\/\d+$/);
  const thread = new URL(page.url()).pathname;
  await expect(page.locator('h1')).toHaveText(title);
  await page.goBack();
  await expect(page.locator('.board-form button')).toBeEnabled();
  await expect(page.locator('.board-form button')).toHaveText('문의 남기기');
  await page.goto(thread);
  await page.getByLabel('답글 본문').fill('추가 질문이에요.');
  await page.getByLabel('글 비밀번호', { exact: true }).fill(secret + 'wrong');
  await page.getByRole('button', { name: '답글 남기기' }).click();
  await expect(page.getByRole('alert')).toHaveText('글 비밀번호가 맞지 않아요.');
  await expect(page.getByLabel('답글 본문')).toHaveValue('추가 질문이에요.');
  await expect(page.getByLabel('글 비밀번호', { exact: true })).toHaveValue('');
  await page.getByLabel('글 비밀번호', { exact: true }).fill(secret);
  await submitOnce(page, page.locator('.card .reply-form'), '올리는 중이에요');
  await expect(page.locator('.reply-who b')).toHaveText(['글쓴이']);

  const admin = await browser.newContext({
    baseURL: 'http://127.0.0.1:18080', viewport: info.project.use.viewport, locale: 'ko-KR',
    httpCredentials: { username: 'fixture-admin', password: process.env.UI_TEST_ADMIN_PASSWORD },
  });
  await admin.route('**/*', route => new URL(route.request().url()).hostname === '127.0.0.1' ? route.continue() : route.abort());
  const manage = await admin.newPage();
  await manage.goto('/admin' + thread);
  await manage.getByLabel('큐레이터 답글').fill('문서 작업에 맞는 제품이에요.\n/laptops/5?from=question\nhttps://laptopgg.com/laptops/4\n/laptops/5\n/laptops/1');
  await submitOnce(manage, manage.locator('.reply-form'), '올리는 중이에요');
  await expect(manage.locator('.reply-who b')).toHaveText(['글쓴이', '큐레이터']);
  await cancelDelete(manage, manage.locator('.reply-delete').first(), '이 답글을 지울까요?', '답글 지우기');
  await cancelDelete(manage, manage.locator('form.thread-del'), '이 글을 지울까요? 답글도 함께 지워져요.', '글 지우기');
  await expect(manage.locator('.reply-who b')).toHaveCount(2);
  await adminAlignment(manage, manage.locator('.admin-thread'));
  const card = manage.locator('article').nth(1);
  const textBox = await card.locator('.thread-text').boundingBox();
  const deleteBox = await card.locator('.reply-delete button').boundingBox();
  expect(deleteBox.y - (textBox.y + textBox.height)).toBeGreaterThanOrEqual(16);
  const cardBox = await card.boundingBox();
  expect(deleteBox.x + deleteBox.width).toBeGreaterThan(cardBox.x + cardBox.width / 2);
  await layout(manage);
  await manage.screenshot({ path: shot('admin-thread'), fullPage: true });
  await manage.goto('/admin/questions');
  await expect(manage.getByRole('link', { name: new RegExp(title) })).toBeVisible();
  await adminAlignment(manage, manage.locator('.board-list'));
  await layout(manage);
  await manage.screenshot({ path: shot('admin-list'), fullPage: true });

  await page.goto(thread);
  await expect(page.locator('.reply-picks a')).toHaveCount(2);
  await expect(page.locator('.reply-picks a').nth(0)).toHaveAttribute('href', '/laptops/5');
  await expect(page.locator('.reply-picks a').nth(1)).toHaveAttribute('href', '/laptops/4');
  await expect(page.locator('.reply-curator .thread-text')).toHaveText('문서 작업에 맞는 제품이에요.');
  await layout(page);
  const summary = page.locator('.thread-del summary');
  await expect(summary).toHaveClass('button button-small');
  expect(await summary.evaluate(node => getComputedStyle(node).listStyleType)).toBe('none');
  await summary.focus();
  await page.keyboard.press('Enter');
  await expect(page.locator('details.thread-del')).toHaveJSProperty('open', true);
  await page.keyboard.press('Enter');
  await expect(page.locator('details.thread-del')).toHaveJSProperty('open', false);
  await page.goto('/questions');
  await expect(page.getByRole('link', { name: new RegExp(title) })).toBeVisible();
  await expect(page.locator('.site-nav a')).toHaveCount(3);
  const boxes = await page.locator('.site-nav a').evaluateAll(nodes => nodes.map(node => node.getBoundingClientRect().y));
  expect(new Set(boxes).size).toBe(1);
  await layout(page);
  await page.screenshot({ path: shot('list'), fullPage: true });

  await manage.goto('/admin' + thread);
  await submitOnce(manage, manage.locator('.reply-delete').first(), '지우는 중이에요', '이 답글을 지울까요?');
  await expect(manage.locator('.reply-who b')).toHaveText(['큐레이터']);
  await page.goto(thread);
  await page.locator('.thread-del summary').click();
  await page.getByLabel('삭제할 글 비밀번호').fill(secret + 'wrong');
  await submitOnce(page, page.locator('.thread-del form'), '지우는 중이에요');
  await expect(page.getByRole('alert')).toHaveText('글 비밀번호가 맞지 않아요.');
  await page.getByLabel('삭제할 글 비밀번호').fill(secret);
  await page.locator('.thread-del button').click();
  await expect(page).toHaveURL('/questions');
  await admin.close();
});
