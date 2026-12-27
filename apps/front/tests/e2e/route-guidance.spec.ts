import { test, expect, type Page } from '@playwright/test';

/** 地点検索API（Nominatim）が返す地点（キーは入力欄に入れる文字） */
const PLACES: Record<string, { name: string; display_name: string; lat: string; lon: string }> = {
  熊本駅: { name: '熊本駅', display_name: '熊本駅, 西区, 熊本市, 熊本県, 日本', lat: '32.7904', lon: '130.6886' },
  熊本城: { name: '熊本城', display_name: '熊本城, 中央区, 熊本市, 熊本県, 日本', lat: '32.8062', lon: '130.7058' },
  水前寺: { name: '水前寺', display_name: '水前寺, 中央区, 熊本市, 熊本県, 日本', lat: '32.7917', lon: '130.7345' },
};

/** 地点検索APIと経路検索APIをモックし、経路検索の送信内容を記録する配列を返す */
const mockApis = async (page: Page): Promise<Record<string, unknown>[]> => {
  const routeRequests: Record<string, unknown>[] = [];
  await page.route('https://nominatim.openstreetmap.org/search?*', (route) => {
    const query = new URL(route.request().url()).searchParams.get('q') ?? '';
    return route.fulfill({
      headers: { 'Access-Control-Allow-Origin': '*' },
      json: Object.keys(PLACES).filter((key) => query.startsWith(key)).map((key) => PLACES[key]),
    });
  });
  await page.route('**/route/search', (route) => {
    routeRequests.push(route.request().postDataJSON());
    return route.fulfill({ json: { success: true, data: [] } });
  });
  return routeRequests;
};

/** 地点名を入力し、表示された候補を選ぶ */
const selectPlace = async (page: Page, inputId: string, name: string) => {
  await page.locator(`input#${inputId}`).fill(name);
  await page.locator('.app-suggestion-list .item', { hasText: name }).click();
  await expect(page.locator('.app-suggestion-list .item')).toHaveCount(0);
};

/**
 * 経路検索の地点入力テスト
 * 入力欄の地点名と、検索に使う座標が食い違わないことを確認する
 */
test.describe('経路検索の地点入力', () => {

  const targets = [
    { label: '出発地', inputId: 'start-location' },
    { label: '目的地', inputId: 'end-location' },
  ];

  for (const { label, inputId } of targets) {
    test(`${label}を選んだ後に書き換えると、候補の選択を求めて検索しない`, async ({ page }) => {
      const routeRequests = await mockApis(page);
      await page.goto('/');
      await selectPlace(page, 'start-location', '熊本駅');
      await selectPlace(page, 'end-location', '熊本城');

      await page.locator(`input#${inputId}`).fill('水前寺');
      await page.locator(`input#${inputId}`).press('Enter');

      await expect(page.locator('.error-message')).toHaveText([`${label}を候補から選択してください`]);
      expect(routeRequests).toHaveLength(0);
    });
  }

  test('書き換えた後に候補を選び直すと、選び直した地点の座標で検索する', async ({ page }) => {
    const routeRequests = await mockApis(page);
    await page.goto('/');
    await selectPlace(page, 'start-location', '熊本駅');
    await selectPlace(page, 'end-location', '熊本城');

    await selectPlace(page, 'start-location', '水前寺');
    await page.getByRole('button', { name: '経路を検索' }).click();

    await expect.poll(() => routeRequests).toHaveLength(1);
    expect(routeRequests[0]).toMatchObject({
      startLocation: '水前寺', startLat: 32.7917, startLon: 130.7345,
      endLocation: '熊本城', endLat: 32.8062, endLon: 130.7058,
    });
  });
});
