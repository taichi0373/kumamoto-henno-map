import { ref, computed, onMounted, onBeforeUnmount, type ComputedRef } from 'vue'
import apiClient from '@/utils/api'
import { WeatherUtils } from '@/utils/weatherUtils'
import type { WeatherAreaInterface, WeatherInterface } from '@/dto/weatherDto'

export interface UseWeatherReturn {
  /** 天気情報（取得できない場合はnull） */
  weather: ComputedRef<WeatherInterface | null>
  /** 表示中の地域 */
  area: ComputedRef<WeatherAreaInterface | undefined>
  /** 表示する地域を切り替える関数 */
  selectArea: (areaCode: string) => void
}

/** 選択した地域を保存するキー */
const WEATHER_AREA_KEY = 'weather_area'
/** 画面に戻ったときに天気を取り直すまでの時間（ミリ秒） */
const REFRESH_INTERVAL = 10 * 60 * 1000

/**
 * 天気情報の取得と、表示する地域の選択を管理する
 */
export const useWeather = (): UseWeatherReturn => {
  /** 天気情報 */
  const weather = ref<WeatherInterface | null>(null)
  /** 選択中の地域コード */
  const selectedAreaCode = ref<string | null>(localStorage.getItem(WEATHER_AREA_KEY))
  /** 最後に取得した日時（ミリ秒） */
  let fetchedAt = 0

  const area = computed(() => WeatherUtils.findArea(weather.value?.areas ?? [], selectedAreaCode.value))

  /** 天気情報を取得（補助的な情報のため、失敗してもエラーは表示せず天気だけを隠す） */
  const fetchWeather = async () => {
    fetchedAt = Date.now()
    try {
      const response = await apiClient.get<{ data: WeatherInterface | null }>('/weather')
      weather.value = response.data.data
    } catch {
      weather.value = null
    }
  }

  /** アプリを開いたままにしていた場合、画面に戻ったときに古い天気を取り直す */
  const handleVisibilityChange = () => {
    if (document.visibilityState === 'visible' && Date.now() - fetchedAt >= REFRESH_INTERVAL) {
      fetchWeather()
    }
  }

  /** 表示する地域を切り替えて保存 */
  const selectArea = (areaCode: string) => {
    selectedAreaCode.value = areaCode
    localStorage.setItem(WEATHER_AREA_KEY, areaCode)
  }

  onMounted(() => {
    fetchWeather()
    document.addEventListener('visibilitychange', handleVisibilityChange)
  })

  onBeforeUnmount(() => {
    document.removeEventListener('visibilitychange', handleVisibilityChange)
  })

  return { weather: computed(() => weather.value), area, selectArea }
}
