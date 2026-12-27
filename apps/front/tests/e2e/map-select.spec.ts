import { test, expect, type Page, type Route } from '@playwright/test';

/** 逆ジオコーディングAPI（Nominatim）のURLパターン */
const REVERSE_GEOCODING_URL = 'https://nominatim.openstreetmap.org/reverse?*';

/** 別オリジンへの fetch に応答を返すために必要なヘッダー */
const CORS_HEADERS = { 'Access-Control-Allow-Origin': '*' };

/** 出発地の地図選択モードを開始し、「選択」を押す */
const selectStartOnMap = async (page: Page) => {
  await page.goto('/');
  await page.locator('.search-input-container').first().getByRole('button').click();
  await expect(page.locator('.crosshair')).toBeVisible();
  await page.getByRole('button', { name: '選択', exact: true }).click();
};

/**
 * 地図選択モードテスト
 * 逆ジオコーディングの成否にかかわらず、選択モードが終了することを確認する
 */
test.describe('地図選択モード', () => {

  const failures: { name: string; respond: (route: Route) => Promise<void> }[] = [
    { name: '通信エラー', respond: (route) => route.abort('failed') },
    { name: 'HTTPエラー', respond: (route) => route.fulfill({ status: 429, headers: CORS_HEADERS, body: 'Too Many Requests' }) },
    { name: '不正な形式の応答', respond: (route) => route.fulfill({ status: 200, headers: CORS_HEADERS, body: '<html></html>' }) },
  ];

  for (const { name, respond } of failures) {
    test(`逆ジオコーディングが${name}になると、エラーを表示して選択モードを終了する`, async ({ page }) => {
      await page.route(REVERSE_GEOCODING_URL, respond);

      await selectStartOnMap(page);

      await expect(page.locator('.crosshair')).toBeHidden();
      await expect(page.locator('.p-toast-message-error')).toBeVisible();
      await expect(page.locator('input#start-location')).toHaveValue('');
    });
  }

  test('逆ジオコーディングが成功すると、出発地を設定して選択モードを終了する', async ({ page }) => {
    await page.route(REVERSE_GEOCODING_URL, (route) => route.fulfill({
      status: 200,
      headers: CORS_HEADERS,
      json: { name: '熊本城', display_name: '熊本城, 本丸, 中央区, 熊本市, 熊本県, 860-0002, 日本' },
    }));

    await selectStartOnMap(page);

    await expect(page.locator('input#start-location')).toHaveValue('熊本城');
    await expect(page.locator('.crosshair')).toBeHidden();
    await expect(page.locator('.p-toast-message-error')).toHaveCount(0);
  });
});
