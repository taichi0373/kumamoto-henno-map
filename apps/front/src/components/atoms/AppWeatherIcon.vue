<template>
  <svg class="weather-icon" :width="size" :height="size" viewBox="0 0 32 32" aria-hidden="true">
    <!-- 太陽 -->
    <template v-if="name === 'sunny'">
      <circle cx="16" cy="16" r="6.5" class="sun" />
      <path d="M16 3v3.5M16 25.5V29M3 16h3.5M25.5 16H29M6.8 6.8l2.5 2.5M22.7 22.7l2.5 2.5M25.2 6.8l-2.5 2.5M9.3 22.7l-2.5 2.5" class="sun-ray" />
    </template>
    <circle v-else-if="name === 'partly-cloudy'" cx="21" cy="11" r="6.5" class="sun" />

    <!-- 雲（雨や雪を伴う場合は、下に粒を描くため上に寄せる） -->
    <g v-if="name !== 'sunny'" :transform="hasPrecipitation ? 'translate(0 -4)' : undefined">
      <path v-if="name !== 'partly-cloudy'" d="M14 20h10a5 5 0 0 0 .6-9.96A7.5 7.5 0 0 0 10.4 8.6 4.7 4.7 0 0 0 14 20z" class="cloud-back" />
      <path d="M8 25h12a5 5 0 0 0 .5-9.97A7 7 0 0 0 7.2 12.6 4.3 4.3 0 0 0 8 25z" :class="isMainPrecipitation ? 'cloud-dark' : 'cloud-front'" />
    </g>

    <!-- 雨・雪 -->
    <path v-if="name === 'rain' || name === 'cloudy-rain'" d="M9.5 24l-1.3 4.5M15 24l-1.3 4.5M20.5 24l-1.3 4.5" class="rain" />
    <template v-if="name === 'snow' || name === 'cloudy-snow'">
      <circle cx="8.5" cy="25" r="1.7" class="snow" />
      <circle cx="14.2" cy="28" r="1.7" class="snow" />
      <circle cx="20" cy="25" r="1.7" class="snow" />
    </template>
  </svg>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import type { WeatherIconName } from '@/utils/weatherUtils'

const props = withDefaults(defineProps<{
  /** 天気アイコン名 */
  name: WeatherIconName
  /** 表示サイズ（px） */
  size?: number
}>(), {
  size: 28,
})

/** 雨・雪が主となる天気か */
const isMainPrecipitation = computed(() => props.name === 'rain' || props.name === 'snow')
/** 雨・雪を伴う天気か */
const hasPrecipitation = computed(() => isMainPrecipitation.value || props.name === 'cloudy-rain' || props.name === 'cloudy-snow')
</script>

<style scoped lang="scss">
@use "@/assets/scss/base";

.weather-icon {
  flex-shrink: 0;
}

.sun {
  fill: #f5a524;
}

.sun-ray {
  stroke: #f5a524;
  stroke-width: 2.4;
  stroke-linecap: round;
}

.cloud-back {
  fill: #8fa6bf;
}

.cloud-front {
  fill: #dce6f0;
}

.cloud-dark {
  fill: #b3c3d4;
}

.rain {
  stroke: #3b8fe0;
  stroke-width: 2.2;
  stroke-linecap: round;
}

.snow {
  fill: #6fb7f2;
}
</style>
