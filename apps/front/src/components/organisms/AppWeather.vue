<template>
  <template v-if="weather && area && today">
    <!-- チップ（今の気温） -->
    <button v-if="!isOpen" ref="chipButton" type="button" class="weather-chip" aria-expanded="false"
      :aria-label="chipLabel" @click="emit('update:isOpen', true)">
      <AppWeatherIcon :name="WeatherUtils.getIconName(today.weather)" />
      {{ WeatherUtils.formatTemp(area.currentTemp) }}
    </button>

    <!-- カード（今の気温と今日・明日の予報） -->
    <section v-else class="weather-card" aria-label="天気予報" @keydown.esc="closeCard">
      <div class="weather-card__header">
        <div class="weather-card__area">
          <select v-model="selectedAreaCode" class="weather-card__area-select" aria-label="地域">
            <option v-for="option in weather.areas" :key="option.areaCode" :value="option.areaCode">
              {{ option.areaName }}
            </option>
          </select>
          <i class="pi pi-chevron-down weather-card__area-icon"></i>
        </div>
        <button ref="closeButton" type="button" class="weather-card__close" aria-label="天気を閉じる" @click="closeCard">
          <i class="pi pi-times"></i>
        </button>
      </div>

      <div class="weather-card__current">
        <AppWeatherIcon :name="WeatherUtils.getIconName(today.weather)" :size="52" />
        <span class="weather-card__current-temp">{{ WeatherUtils.formatTemp(area.currentTemp) }}</span>
        <span class="weather-card__note">現在の気温</span>
      </div>

      <ul class="weather-card__days">
        <li v-for="(day, index) in area.days" :key="day.date" class="weather-card__day">
          <div class="weather-card__day-header">
            {{ DAY_LABELS[index] }}
            <AppWeatherIcon :name="WeatherUtils.getIconName(day.weather)" />
          </div>
          <div>{{ day.weather }}</div>
          <div class="weather-card__day-temp">{{ WeatherUtils.formatDayTemp(day) }}</div>
        </li>
      </ul>

      <div class="weather-card__source">
        出典：<a :href="SOURCE_URL" target="_blank" rel="noopener noreferrer">気象庁ホームページ</a><br>
        {{ WeatherUtils.formatReportTime(weather.reportDatetime) }}発表の予報を転載
      </div>
    </section>
  </template>
</template>

<script setup lang="ts">
import { ref, computed, watch, nextTick } from 'vue'
import AppWeatherIcon from '@/components/atoms/AppWeatherIcon.vue'
import { useWeather } from '@/utils/useWeather'
import { WeatherUtils } from '@/utils/weatherUtils'

const props = defineProps<{
  /** カードの表示フラグ */
  isOpen: boolean
}>()

const emit = defineEmits<{
  (e: 'update:isOpen', value: boolean): void
}>()

/** 予報の日付ラベル（APIは今日・明日の順に返す） */
const DAY_LABELS = ['今日', '明日']
/** 出典のURL */
const SOURCE_URL = 'https://www.jma.go.jp/bosai/forecast/'

const { weather, area, selectArea } = useWeather()

/** チップのボタン要素 */
const chipButton = ref<HTMLButtonElement | null>(null)
/** カードを閉じるボタン要素 */
const closeButton = ref<HTMLButtonElement | null>(null)

/** 今日の予報 */
const today = computed(() => area.value?.days[0])

/** 選択中の地域コード */
const selectedAreaCode = computed({
  get: () => area.value?.areaCode ?? '',
  set: (areaCode: string) => selectArea(areaCode),
})

/** チップの読み上げ用ラベル */
const chipLabel = computed(() =>
  `今の気温 ${WeatherUtils.formatTemp(area.value?.currentTemp ?? null)}、${today.value?.weather}。天気をくわしく見る`
)

/** カードを開いたら、キーボード操作を続けられるよう閉じるボタンにフォーカスを移す */
watch(() => props.isOpen, (isOpen) => {
  if (isOpen) closeButton.value?.focus({ preventScroll: true })
}, { flush: 'post' })

/** カードを閉じてチップにフォーカスを戻す */
const closeCard = async () => {
  emit('update:isOpen', false)
  await nextTick()
  chipButton.value?.focus({ preventScroll: true })
}
</script>

<style scoped lang="scss">
@use "@/assets/scss/base";

/** 地図が透けるガラス風の背景 */
@mixin glass {
  background: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.9);
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.18);
  -webkit-backdrop-filter: blur(16px) saturate(1.6);
  backdrop-filter: blur(16px) saturate(1.6);
  color: base.$text-primary;
}

/* スマートフォンでサイドバーを開いているときの地図の帯（幅360pxで約50px）に収まる幅にする */
.weather-chip {
  @include glass;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 1px;
  width: 40px;
  height: 60px;
  padding: 0;
  border-radius: 20px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.2;
  cursor: pointer;
}

.weather-card {
  @include glass;
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 280px;
  box-sizing: border-box;
  padding: 4px 14px 14px;
  border-radius: 20px;
  font-size: base.$fontsize-medium;
}

.weather-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.weather-card__area {
  position: relative;
  display: flex;
  align-items: center;
}

.weather-card__area-select {
  appearance: none;
  field-sizing: content;
  height: 44px;
  padding: 0 24px 0 0;
  border: 0;
  background: transparent;
  color: inherit;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;
}

.weather-card__area-icon {
  position: absolute;
  right: 4px;
  font-size: 12px;
  pointer-events: none;
}

.weather-card__close {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  margin-right: -10px;
  padding: 0;
  border: 0;
  border-radius: 50%;
  background: transparent;
  color: inherit;
  cursor: pointer;
}

.weather-card__current {
  display: flex;
  align-items: center;
  gap: 10px;
}

.weather-card__current-temp {
  font-size: 44px;
  line-height: 1;
}

.weather-card__note {
  font-size: 13px;
}

.weather-card__days {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.weather-card__day {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding: 10px 12px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.75);
}

.weather-card__day-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 700;
}

.weather-card__day-temp {
  font-size: 15px;
  font-weight: 700;
}

.weather-card__source {
  font-size: 11px;

  a {
    color: inherit;
  }
}
</style>
