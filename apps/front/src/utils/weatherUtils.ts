import type { WeatherAreaInterface, WeatherDayInterface } from '../dto/weatherDto'

/** 天気アイコン名 */
export type WeatherIconName = 'sunny' | 'partly-cloudy' | 'cloudy' | 'cloudy-rain' | 'cloudy-snow' | 'rain' | 'snow'

/**
 * 天気情報の表示用ユーティリティ
 */
export class WeatherUtils {

  /**
   * 天気表現からアイコン名を取得する
   * @param weather 天気表現（例: 曇一時雨か雪）
   * @returns アイコン名
   */
  static getIconName(weather: string): WeatherIconName {
    // 雨と雪の両方を含む場合は、先に書かれている方を優先する
    const precipitation = weather.match(/[雨雪]/)?.[0]
    if (precipitation) {
      const isMain = /^(大|暴風|風)?[雨雪]/.test(weather)
      if (precipitation === '雨') return isMain ? 'rain' : 'cloudy-rain'
      return isMain ? 'snow' : 'cloudy-snow'
    }
    if (weather.includes('晴')) {
      return weather.includes('曇') ? 'partly-cloudy' : 'sunny'
    }
    return 'cloudy'
  }

  /**
   * 気温を表示用に変換する
   * @param temp 気温（℃）
   * @returns 四捨五入した気温（例: 4°）。気温が無い場合は「－」
   */
  static formatTemp(temp: number | null): string {
    return temp == null ? '－' : `${Math.round(temp)}°`
  }

  /**
   * 1日分の予想気温を表示用に変換する
   * @param day 1日分の予報
   * @returns 予想気温（例: 10° / 1°）。どちらも無い場合は空文字
   */
  static formatDayTemp(day: WeatherDayInterface): string {
    const { tempMax, tempMin } = day
    if (tempMax != null && tempMin != null) {
      return `${this.formatTemp(tempMax)} / ${this.formatTemp(tempMin)}`
    }
    if (tempMax != null) return `最高 ${this.formatTemp(tempMax)}`
    if (tempMin != null) return `最低 ${this.formatTemp(tempMin)}`
    return ''
  }

  /**
   * 予報の発表日時を表示用に変換する
   * @param reportDatetime 発表日時（日本時間の ISO 8601）
   * @returns 発表日時（例: 12/27 11時）
   */
  static formatReportTime(reportDatetime: string): string {
    // 端末のタイムゾーンに左右されないよう、文字列から直接取り出す
    const [, month, date, hour] = reportDatetime.match(/^\d+-(\d+)-(\d+)T(\d+)/) ?? []
    return `${Number(month)}/${Number(date)} ${Number(hour)}時`
  }

  /**
   * 表示する地域を取得する
   * @param areas 地域の一覧
   * @param areaCode 選択中の地域コード
   * @returns 選択中の地域。見つからない場合は先頭の地域
   */
  static findArea(areas: WeatherAreaInterface[], areaCode: string | null): WeatherAreaInterface | undefined {
    return areas.find(area => area.areaCode === areaCode) ?? areas[0]
  }
}
