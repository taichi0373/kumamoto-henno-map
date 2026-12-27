import AppWeatherIcon from './AppWeatherIcon.vue';

/** 天気アイコン名の一覧 */
const ICON_NAMES = ['sunny', 'partly-cloudy', 'cloudy', 'cloudy-rain', 'cloudy-snow', 'rain', 'snow'];

export default {
  title: 'Design System/Atoms/AppWeatherIcon',
  component: AppWeatherIcon,
  parameters: {
    layout: 'centered',
  },
  tags: ['autodocs'],
  argTypes: {
    name: {
      control: 'select',
      options: ICON_NAMES,
      description: '天気アイコン名',
    },
    size: {
      control: 'number',
      description: '表示サイズ（px）',
    },
  },
};

/** デフォルト */
export const Default = {
  args: { name: 'sunny', size: 52 },
};

/** 全種類 */
export const AllIcons = {
  render: () => ({
    components: { AppWeatherIcon },
    setup() {
      return { names: ICON_NAMES };
    },
    template: `
      <div style="display: flex; gap: 16px;">
        <div v-for="name in names" :key="name" style="text-align: center; font-size: 12px;">
          <AppWeatherIcon :name="name" :size="52" />
          <div>{{ name }}</div>
        </div>
      </div>
    `,
  }),
};
