import { WeatherUtils } from './weatherUtils';
import type { WeatherAreaInterface, WeatherDayInterface } from '../dto/weatherDto';

/** テスト用の1日分の予報を作る */
const createDay = (tempMax: number | null, tempMin: number | null): WeatherDayInterface => ({
    date: '2026-12-28',
    weather: '曇',
    tempMax,
    tempMin,
});

/** テスト用の地域を作る */
const createArea = (areaCode: string): WeatherAreaInterface => ({
    areaCode,
    areaName: areaCode,
    currentTemp: 4.3,
    days: [],
});

/**
 * WeatherUtilsのテストクラス
 */
describe('WeatherUtils', () => {

    describe('getIconName', () => {

        test.each([
            ['晴', 'sunny'],
            ['晴時々曇', 'partly-cloudy'],
            ['曇後晴', 'partly-cloudy'],
            ['曇', 'cloudy'],
            ['霧', 'cloudy'],
            ['曇一時雨か雪', 'cloudy-rain'],
            ['晴一時雨', 'cloudy-rain'],
            ['曇一時雪か雨', 'cloudy-snow'],
            ['晴後雪', 'cloudy-snow'],
            ['雨', 'rain'],
            ['雨時々晴', 'rain'],
            ['大雨', 'rain'],
            ['雪', 'snow'],
            ['雪後雨', 'snow'],
            ['暴風雪', 'snow'],
        ])('「%s」は %s のアイコンにする', (weather, expected) => {
            expect(WeatherUtils.getIconName(weather)).toBe(expected);
        });
    });

    describe('formatTemp', () => {

        test('小数を四捨五入して度を付ける', () => {
            expect(WeatherUtils.formatTemp(4.3)).toBe('4°');
            expect(WeatherUtils.formatTemp(4.5)).toBe('5°');
        });

        test('0度未満の小数が「-0°」にならない', () => {
            expect(WeatherUtils.formatTemp(-0.3)).toBe('0°');
        });

        test('気温が無い場合は「－」を返す', () => {
            expect(WeatherUtils.formatTemp(null)).toBe('－');
        });
    });

    describe('formatDayTemp', () => {

        test('最高と最低がある場合は並べて返す', () => {
            expect(WeatherUtils.formatDayTemp(createDay(10, 1))).toBe('10° / 1°');
        });

        test('最高だけの場合は「最高」を付ける', () => {
            expect(WeatherUtils.formatDayTemp(createDay(6, null))).toBe('最高 6°');
        });

        test('最低だけの場合は「最低」を付ける', () => {
            expect(WeatherUtils.formatDayTemp(createDay(null, -5))).toBe('最低 -5°');
        });

        test('どちらも無い場合は空文字を返す', () => {
            expect(WeatherUtils.formatDayTemp(createDay(null, null))).toBe('');
        });
    });

    describe('formatReportTime', () => {

        test('発表日時を「月/日 時」で返す', () => {
            expect(WeatherUtils.formatReportTime('2026-12-27T11:00:00+09:00')).toBe('12/27 11時');
            expect(WeatherUtils.formatReportTime('2027-01-05T05:00:00+09:00')).toBe('1/5 5時');
        });
    });

    describe('findArea', () => {

        const areas = [createArea('430010'), createArea('430020')];

        test('選択中の地域を返す', () => {
            expect(WeatherUtils.findArea(areas, '430020')?.areaCode).toBe('430020');
        });

        test('未選択や存在しない地域の場合は先頭の地域を返す', () => {
            expect(WeatherUtils.findArea(areas, null)?.areaCode).toBe('430010');
            expect(WeatherUtils.findArea(areas, '999999')?.areaCode).toBe('430010');
        });
    });
});
