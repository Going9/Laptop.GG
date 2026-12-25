const path = require('node:path');
const root = path.resolve(__dirname, '../..');
const { defineConfig } = require('@playwright/test');
// Test process and its local H2 server share a fresh, synthetic Basic credential.
process.env.UI_TEST_ADMIN_PASSWORD ||= require('node:crypto').randomBytes(32).toString('hex');
module.exports = defineConfig({
  testDir: __dirname, testMatch: '*.spec.js', fullyParallel: true, workers: 4,
  timeout: 45000, expect: { timeout: 7000 }, retries: 0,
  reporter: [['list'], ['html', { outputFolder: path.join(root, 'output/ui/report'), open: 'never' }], ['json', { outputFile: path.join(root, 'output/ui/results.json') }]],
  outputDir: path.join(root, 'output/ui/results'),
  use: { baseURL: 'http://127.0.0.1:18080', locale: 'ko-KR', timezoneId: 'Asia/Seoul',
    colorScheme: 'light', reducedMotion: 'reduce', trace: 'retain-on-failure', screenshot: 'only-on-failure' },
  projects: [
    { name: 'chromium-1440', use: { browserName: 'chromium', viewport: {width:1440,height:900} } },
    { name: 'webkit-360', use: { browserName: 'webkit', viewport: {width:360,height:800} } },
  ],
  webServer: { command: 'node tests/ui/server.mjs', cwd: root, url: 'http://127.0.0.1:18080/actuator/health/readiness',
    timeout: 180000, reuseExistingServer: false, gracefulShutdown: {signal: 'SIGTERM', timeout: 10000} },
});
