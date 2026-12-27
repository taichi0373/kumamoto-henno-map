import { test, expect, type Page } from '@playwright/test';

/** 天気情報APIのURLパターン */
const WEATHER_API_URL = '**/kumamoto-henno-map/api/weather';

/** スマートフォンの画面サイズ */
const PHONE_SIZE = { width: 360, height: 740 };

/** 天気情報APIの応答を作る */
const createWeather = (currentTemp = 4.3) => ({
  success: true,
  data: {
    reportDatetime: '2026-12-27T11:00:00+09:00',
    areas: [
      {
        areaCode: '430010',
        areaName: '熊本地方',
        currentTemp,
        days: [
          { date: '2026-12-27', weather: '曇', tempMax: 6, tempMin: null },
          { date: '2026-12-28', weather: '曇一時雨か雪', tempMax: 10, tempMin: 1 },
        ],
      },
      {
        areaCode: '430020',
        areaName: '阿蘇地方',
        currentTemp: 0.3,
        days: [
          { date: '2026-12-27', weather: '曇', tempMax: 1, tempMin: null },
          { date: '2026-12-28', weather: '雪', tempMax: 5, tempMin: -5 },
        ],
      },
    ],
  },
});

/** 天気チップ */
const getChip = (page: Page) => page.getByRole('button', { name: /^今の気温/ });
/** 天気カード */
const getCard = (page: Page) => page.getByRole('region', { name: '天気予報' });

/**
 * 天気表示テスト
 */
test.describe('天気表示', () => {

  test('スマートフォンの最初の画面で、今の気温のチップが地図の帯に収まって表示される', async ({ page }) => {
    await page.setViewportSize(PHONE_SIZE);
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather() }));
    await page.goto('/');

    await expect(getChip(page)).toHaveText('4°');
    await expect(getChip(page)).toBeInViewport({ ratio: 1 });
    await expect(getCard(page)).toBeHidden();
  });

  test('チップを押すと今日と明日の予報が開き、閉じるとチップに戻る', async ({ page }) => {
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather() }));
    await page.goto('/');
    await getChip(page).click();

    const days = getCard(page).getByRole('listitem');
    await expect(days.nth(0)).toContainText('今日');
    await expect(days.nth(0)).toContainText('最高 6°');
    await expect(days.nth(1)).toContainText('明日');
    await expect(days.nth(1)).toContainText('曇一時雨か雪');
    await expect(days.nth(1)).toContainText('10° / 1°');
    await expect(getCard(page)).toContainText('12/27 11時発表の予報を転載');
    await expect(getCard(page).getByRole('link', { name: '気象庁ホームページ' })).toBeVisible();

    await page.getByRole('button', { name: '天気を閉じる' }).click();
    await expect(getCard(page)).toBeHidden();
    await expect(getChip(page)).toBeFocused();
  });

  test('スマートフォンでは、チップを押すとサイドバーが閉じ、サイドバーを開くとカードが閉じる', async ({ page }) => {
    await page.setViewportSize(PHONE_SIZE);
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather() }));
    await page.goto('/');
    await getChip(page).click();

    await expect(page.locator('.sidebar')).toHaveClass(/collapsed/);
    await expect(getCard(page)).toBeInViewport({ ratio: 1 });

    await page.locator('.sidebar-toggle-btn').click();
    await expect(getCard(page)).toBeHidden();
    await expect(getChip(page)).toBeVisible();
  });

  test('カードを開いても、店舗スイッチの大きさは変わらない', async ({ page }) => {
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather() }));
    await page.goto('/');
    await expect(getChip(page)).toBeVisible();
    const before = await page.locator('.map-control-item').boundingBox();
    await getChip(page).click();
    await expect(getCard(page)).toBeVisible();

    expect(await page.locator('.map-control-item').boundingBox()).toEqual(before);
  });

  test('地域を切り替えると表示が変わり、再読み込み後も選んだ地域を表示する', async ({ page }) => {
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather() }));
    await page.goto('/');
    await getChip(page).click();
    await getCard(page).getByRole('combobox', { name: '地域' }).selectOption('阿蘇地方');

    await expect(getCard(page)).toContainText('5° / -5°');

    await page.reload();
    await expect(getChip(page)).toHaveText('0°');
  });

  test('天気を取得できないときは、エラーを出さずに天気の表示だけを隠す', async ({ page }) => {
    await page.route(WEATHER_API_URL, (route) => route.fulfill({
      status: 503,
      json: { success: false, data: null, message: '天気情報を取得できませんでした' },
    }));
    const response = page.waitForResponse(WEATHER_API_URL);
    await page.goto('/');
    await response;

    await expect(page.locator('.map-control-item')).toBeVisible();
    await expect(getChip(page)).toHaveCount(0);
    await expect(page.locator('.p-toast-message-error')).toHaveCount(0);
  });

  test('10分以上たってから画面に戻ると、天気を取り直す', async ({ page }) => {
    let currentTemp = 4.3;
    await page.clock.install();
    await page.route(WEATHER_API_URL, (route) => route.fulfill({ json: createWeather(currentTemp) }));
    await page.goto('/');
    await expect(getChip(page)).toHaveText('4°');

    currentTemp = 8.1;
    const returnToPage = () => page.evaluate(() => document.dispatchEvent(new Event('visibilitychange')));
    await page.clock.fastForward('05:00');
    await returnToPage();
    await expect(getChip(page)).toHaveText('4°');

    await page.clock.fastForward('06:00');
    await returnToPage();
    await expect(getChip(page)).toHaveText('8°');
  });
});
