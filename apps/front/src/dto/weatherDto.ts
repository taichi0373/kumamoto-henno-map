/**
 * 1日分の天気予報インタフェース
 */
interface WeatherDayInterface {
    /** 日付（yyyy-MM-dd） */
    date: string;
    /** 天気 */
    weather: string;
    /** 最高気温（℃） */
    tempMax: number | null;
    /** 最低気温（℃） */
    tempMin: number | null;
}

/**
 * 地域ごとの天気情報インタフェース
 */
interface WeatherAreaInterface {
    /** 地域コード */
    areaCode: string;
    /** 地域名 */
    areaName: string;
    /** 今の気温（℃） */
    currentTemp: number | null;
    /** 今日・明日の予報 */
    days: WeatherDayInterface[];
}

/**
 * 天気情報インタフェース
 */
interface WeatherInterface {
    /** 予報の発表日時（ISO 8601） */
    reportDatetime: string;
    /** 地域ごとの天気情報 */
    areas: WeatherAreaInterface[];
}

export type { WeatherDayInterface, WeatherAreaInterface, WeatherInterface };
