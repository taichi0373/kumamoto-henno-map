import { ref } from 'vue';
import apiClient from '@/utils/api';
import AppWeather from './AppWeather.vue';

/** 表示用の天気情報 */
const WEATHER = {
  reportDatetime: '2026-12-27T11:00:00+09:00',
  areas: [
    {
      areaCode: '430010',
      areaName: '熊本地方',
      currentTemp: 4.3,
      days: [
        { date: '2026-12-27', weather: '曇', tempMax: 6, tempMin: null },
        { date: '2026-12-28', weather: '曇一時雨か雪', tempMax: 10, tempMin: 1 },
      ],
    },
    {
      areaCode: '430030',
      areaName: '天草・芦北地方',
      currentTemp: 4.9,
      days: [
        { date: '2026-12-27', weather: '雪後曇', tempMax: 8, tempMin: null },
        { date: '2026-12-28', weather: '晴', tempMax: 13, tempMin: 6 },
      ],
    },
  ],
};

export default {
  title: 'Design System/Organisms/AppWeather',
  component: AppWeather,
  parameters: {
    layout: 'centered',
  },
  tags: ['autodocs'],
};

const render = (args) => ({
  components: { AppWeather },
  setup() {
    /** 天気情報APIの応答を差し替える */
    apiClient.get = async () => ({ data: { success: true, data: WEATHER } });
    const isOpen = ref(args.isOpen);
    return { isOpen };
  },
  template: `
    <div style="width: 320px; height: 320px; padding: 16px; background: #cfe3d4;">
      <AppWeather v-model:isOpen="isOpen" />
    </div>
  `,
});

/** チップ（押すとカードが開く） */
export const Chip = {
  args: { isOpen: false },
  render,
};

/** カードを開いた状態 */
export const Card = {
  args: { isOpen: true },
  render,
};
