<template>
  <div class="page">
    <!-- サイドバー -->
    <div class="sidebar" id="sidebar" :class="{ collapsed: sidebarCollapsed }">
      <div v-show="!sidebarCollapsed" class="sidebar-content">
        <AppTab :tabs="tabs" :modelValue="activeTabIndex" @update:modelValue="handleTabChange" />

        <!-- 経路案内ページ -->
        <div class="sidebar-page" v-show="activeTab === 'route-guidance'">
          <AppRouteGuidance
            :startSuggestions="startSuggestions"
            :endSuggestions="endSuggestions"
            :routes="routeResults"
            :isLoading="routeSearchLoading"
            :mapSelectedLocation="mapSelectedLocation"
            :activeRouteIndex="activeRouteIndex"
            @set-marker="setMarker"
            @remove-marker="removeMarker"
            @select-on-map="selectOnMap"
            @search-route="handleSearchRoute"
            @clear-routes="handleClearRoutes"
            @fetch-suggestions="fetchSuggestions"
            @fetch-current-location="setCurrentLocation"
            @clear-suggestions="clearSuggestions"
            @select-route="setActiveRoute"
          />
        </div>

        <!-- 利用できる特典ページ -->
        <div class="sidebar-page" v-show="activeTab === 'users-benefit'">
          <AppUsersBenefit
            :users-benefits="usersBenefits"
            @show-benefit-on-map="handleShowBenefitOnMap"
          />
        </div>

        <!-- 特典を探すページ -->
        <div class="sidebar-page" v-show="activeTab === 'search-benefit'">
          <AppSearchBenefit
            :sharedBenefits="sharedBenefits"
            @update-benefit-markers="handleUpdateBenefitMarkers"
            @clear-benefit-markers="handleClearBenefitMarkers"
            @show-benefit-on-map="handleShowBenefitOnMap"
            @clear-shared-benefits="handleClearSharedBenefits"
          />
        </div>

        <!-- サイドバー下部ボタン -->
        <div class="sidebar-bottom">
          <AppButton
            label="問い合わせ"
            icon="pi pi-envelope"
            @click="isFeedbackModalVisible = true"
          />
          <AppButton
            label="ライセンス情報"
            icon="pi pi-info-circle"
            @click="isLicenseModalVisible = true"
          />
        </div>
      </div>
    </div>

    <!-- フィードバックモーダル -->
    <AppFeedbackModal v-model="isFeedbackModalVisible" />
    <!-- ライセンス情報モーダル -->
    <AppLicenseModal v-model="isLicenseModalVisible" />

    <!-- トーストメッセージ -->
    <AppToastMessage />

    <!-- マップ -->
    <div id="map">
      <!-- サイドバー開閉ボタン -->
      <div class="sidebar-toggle-container">
        <AppButton :label="''" :icon="sidebarCollapsed ? 'pi pi-caret-right' : 'pi pi-caret-left'"
          tooltip="サイドバーの表示切替" aria-label="サイドバーの表示切替" class="sidebar-toggle-btn" @click="toggleSidebar" />
      </div>
      <!-- マップ上のコントロール -->
      <div class="map-control-container">
        <div class="map-control-item">
          <i class="pi pi-shop map-control-icon"></i>
          <span class="map-control-label">店舗</span>
          <AppToggleSwitch v-model="isBenefitMarkersVisible" @update:modelValue="toggleBenefitMarkers" />
        </div>
        <AppWeather :isOpen="isWeatherOpen" @update:isOpen="handleWeatherOpenChange" />
      </div>
      <!-- クロスヘア -->
      <div v-if="showCrossHair" class="map-select-ui">
        <div class="crosshair"></div>
        <div class="map-select-controls">
          <AppButton :label="'戻る'" :primary="false" @click="clearMapSelect" />
          <AppButton :label="'選択'" :primary="true" @click="clickMapSelect" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import 'maplibre-gl/dist/maplibre-gl.css'
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppRouteGuidance from '@/components/organisms/AppRouteGuidance.vue'
import AppUsersBenefit from '@/components/organisms/AppUsersBenefit.vue'
import AppSearchBenefit from '@/components/organisms/AppSearchBenefit.vue'
import AppWeather from '@/components/organisms/AppWeather.vue'
import AppTab from '@/components/atoms/AppTab.vue'
import AppLicenseModal from '@/components/organisms/AppLicenseModal.vue'
import AppFeedbackModal from '@/components/organisms/AppFeedbackModal.vue'
import AppButton from '@/components/atoms/AppButton.vue'
import AppToggleSwitch from '@/components/atoms/AppToggleSwitch.vue'
import AppToastMessage from '@/components/atoms/AppToastMessage.vue'
import { useMap } from '@/utils/useMap'
import { useAuthStore } from '@/stores/auth'
import apiClient from '@/utils/api'
import { createRouteMarker, createBenefitMarker, type RouteMarkerType } from '@/utils/markerConfig'
import { ValidateUtils } from '@/utils/validateUtils'
import type { AxiosError } from 'axios'
import { RouteRequestDto } from '@/dto/routeRequestDto'
import { BenefitDetailDto } from '@/dto/benefitDetailDto'
import { MarkerDto } from '@/dto/markerDto'
import { SuggestionDto } from '@/dto/suggestionDto'
import { RouteDto } from '@/dto/routeDto'
import { TabDto } from '@/dto/tabDto'
import type { RouteInterface } from '@/dto/routeDto'
import { codeConstant } from '@/utils/codeConstant'
import { TypeConvertUtils } from '@/utils/typeConvertUtils'
import { ToastMessageUtils } from '@/utils/toastMessageUtils'
import { responseStatusConstant } from '@/utils/responseStatusConstant'
import { API_RESPONSE_MESSAGE, GEOLOCATION_MESSAGE } from '@/utils/messageConstant'

/** nominatim api url */
const NOMINATIM_API_URL = 'https://nominatim.openstreetmap.org'

/** サイドバー表示フラグ */
const sidebarCollapsed = ref(false)
/** 特典マーカー表示フラグ */
const isBenefitMarkersVisible = ref(false)
/** フィードバックモーダル表示フラグ */
const isFeedbackModalVisible = ref(false)
/** ライセンス情報モーダル表示フラグ */
const isLicenseModalVisible = ref(false)
/** 天気カード表示フラグ */
const isWeatherOpen = ref(false)
/** アクティブタブ */
const activeTab = ref('route-guidance')
const auth = useAuthStore()
/** ログイン状態（Piniaストアから導出） */
const isLoggedIn = computed(() => auth.isLoggedIn)

/** ユーザー特典データ */
const usersBenefits = ref<BenefitDetailDto[]>([])

/** シェアURLから読み込んだ特典リスト */
const sharedBenefits = ref<BenefitDetailDto[]>([])

/** ルート情報 */
const route = useRoute()
const router = useRouter()

// マップ選択モードのタイプ（'start' or 'end'）
const mapSelectMode = ref<string | null>(null)

/** 出発地の候補リスト */
const startSuggestions = ref<SuggestionDto[]>([])
/** 目的地の候補リスト */
const endSuggestions = ref<SuggestionDto[]>([])
/** 経路検索結果 */
const routeResults = ref<RouteDto[]>([])
/** 経路検索ローディング状態 */
const routeSearchLoading = ref(false)
/** マップ上から選択された地点 */
const mapSelectedLocation = ref<MarkerDto | null>(null)

/** 現在地キャッシュ（初回取得後に保持） */
const currentUserLocation = ref<{ lat: number; lon: number } | null>(null)

/** マップ */
const { mapInstance, markerManager, activeRouteIndex, initializeMap, addRouteLines, setActiveRoute, cleanup } = useMap()

// クロスヘア表示フラグ
const showCrossHair = computed(() => !ValidateUtils.isNullOrEmpty(mapSelectMode.value))


/** タブ */
const tabs = ref<TabDto[]>([
  { id: 'route-guidance', label: 'ルート案内' },
  { id: 'users-benefit', label: '利用できる特典' },
  { id: 'search-benefit', label: '特典を探す' },
])

/** タブのインデックス */
const activeTabIndex = computed(() =>
  tabs.value.findIndex(tab => tab.id === activeTab.value)
)

// 初期表示
onMounted(() => {
  // ログイン済みの場合はユーザー特典を取得
  if (auth.isLoggedIn) {
    fetchUserBenefits()
  }
  // マップの初期化
  initializeMap('map')
  // シェアURLのクエリパラメータを監視（同一ページ内での遷移にも対応）
  watch(() => route.query.benefitId, (benefitId) => {
    if (typeof benefitId === 'string' && benefitId) {
      fetchSharedBenefit(benefitId)
    }
  }, { immediate: true })
})

// 画面離脱時にマップを破棄（再訪問のたびに WebGL コンテキストやマーカーが残り続けるのを防ぐ）
onBeforeUnmount(() => {
  cleanup()
})

/** マップ中心座標を取得 */
const getMapCenter = (): { lat: number; lon: number } | null => {
  if (!mapInstance.value) return null
  const center = mapInstance.value.getCenter()
  return { lat: center.lat, lon: center.lng }
}

/** 逆ジオコーディング（取得に失敗した場合は例外を投げる） */
const reverseGeocoding = async (marker: MarkerDto): Promise<MarkerDto> => {
  const url = `${NOMINATIM_API_URL}/reverse?format=json&lat=${marker.lat}&lon=${marker.lon}&accept-language=ja&addressdetails=1`
  const res = await fetch(url)
  if (!res.ok) throw new Error(`Nominatim reverse geocoding error: ${res.status}`)
  const data = await res.json();
  const name = data.name || data.display_name?.split(',')[0]?.trim() || null
  const address = formatAddress(data.display_name || '')
  return new MarkerDto({ type: marker.type, name, address, lat: marker.lat, lon: marker.lon });
}

/** ジオコーディング */
const geocoding = async (marker: MarkerDto) => {
  // 未入力の場合
  if (ValidateUtils.isNullOrEmpty(marker.name)) {
    clearSuggestions();
    return
  }
  try {
    const url = `${NOMINATIM_API_URL}/search?format=json&addressdetails=1&limit=5&countrycodes=jp&q=${encodeURIComponent(marker.name + ' 熊本県')}`
    const response = await fetch(url)
    const data = await response.json()
    // 検索結果を候補リストに格納
    const suggestions = data.map((item: { name: string; display_name: string; lat: string; lon: string }, index: number) =>
      new SuggestionDto({
        id: index,
        name: item.name || formatPlace(item.display_name),
        address: formatAddress(item.display_name),
        lat: parseFloat(item.lat),
        lon: parseFloat(item.lon),
      })
    );
    // 入力欄を更新
    if (marker.type === codeConstant.SEARCH_TYPE.START) {
      startSuggestions.value = suggestions
    } else {
      endSuggestions.value = suggestions
    }
  } catch (error) {
    console.error('Nominatim location search error:', error)
  }
}

/** 表示用に地点名を変換 */
const formatPlace = (name: string) => {
  if (!name) return ''
  const parts = name.split(',')
  return parts[0].trim()
}

/** 表示用に住所を変換 */
const formatAddress = (address: string) => {
  if (!address) return ''

  const parts = address.split(',').map(part => part.trim())
  if (parts[parts.length - 1] === '日本') {
    parts.pop()
  }
  const postalCodeRegex = /^\d{3}-\d{4}$/
  let postalCodeIndex = -1
  for (let i = 0; i < parts.length; i++) {
    if (postalCodeRegex.test(parts[i])) {
      postalCodeIndex = i
      break
    }
  }

  let formattedParts: string[] = []
  if (postalCodeIndex >= 0) {
    formattedParts.push(`〒${parts[postalCodeIndex]}`)
    parts.splice(postalCodeIndex, 1)
  }
  const reversedParts = parts.reverse()
  formattedParts = formattedParts.concat(reversedParts)

  return formattedParts.join(', ')
}

/** 経路検索 */
const handleSearchRoute = async (routeRequest: RouteRequestDto) => {
  routeSearchLoading.value = true
  try {
    const response = await apiClient.post('/route/search', {
      startLocation: routeRequest.startLocation,
      startLat: routeRequest.startLat,
      startLon: routeRequest.startLon,
      endLocation: routeRequest.endLocation,
      endLat: routeRequest.endLat,
      endLon: routeRequest.endLon,
      transportMode: routeRequest.transport,
      date: TypeConvertUtils.toStringFromDate(routeRequest.date) ?? '',
      time: routeRequest.time instanceof Date
        ? routeRequest.time.toTimeString().split(' ')[0].slice(0, 5)
        : '',
      arriveBy: routeRequest.departureArrival === codeConstant.DEPARTURE_ARRIVAL.ARRIVAL ? true : false,
    })
    if (response.status === responseStatusConstant.OK) {
      const routes = ((response.data as unknown) as { data: RouteInterface[] }).data || []
      // 経路探索結果（サイドバー表示用）
      routeResults.value = routes
      // 全経路を色分けして地図に描画
      const routeLegs = routes.map(r => r.legs ?? [])
      const sidebar = document.getElementById('sidebar')
      if (window.innerWidth <= 768 && sidebar && !sidebarCollapsed.value) {
        // 768px以下の場合、サイドバーを折りたたんだ後、地図に描画
        let isDrawn = false
        const drawAfterCollapse = () => {
          if (isDrawn) return
          isDrawn = true
          sidebar.removeEventListener('transitionend', onTransitionEnd)
          clearTimeout(fallbackTimer)
          mapInstance.value?.resize()
          addRouteLines(routeLegs)
        }
        /** 子要素からバブリングしたイベントは無視し、サイドバー自身の幅の変化完了のみ扱う */
        const onTransitionEnd = (event: TransitionEvent) => {
          if (event.target === sidebar && event.propertyName === 'width') {
            drawAfterCollapse()
          }
        }
        // transitionend が発火しない場合（アニメーション無効設定等）に備えたフォールバック
        const fallbackTimer = setTimeout(drawAfterCollapse, 500)
        sidebar.addEventListener('transitionend', onTransitionEnd)
        sidebarCollapsed.value = true
      } else if (window.innerWidth <= 768) {
        // すでに折りたたまれている場合は幅が変わらず transitionend が発火しないため、即時に描画
        sidebarCollapsed.value = true
        mapInstance.value?.resize()
        addRouteLines(routeLegs)
      } else {
        addRouteLines(routeLegs)
      }
    } else {
      addRouteLines([])
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.ROUTE_SEARCH_FAILED)
    }
  } catch {
    addRouteLines([])
    ToastMessageUtils.error(API_RESPONSE_MESSAGE.ROUTE_SEARCH_FAILED)
  } finally {
    routeSearchLoading.value = false
  }
}

/** 経路探索結果のクリア */
const handleClearRoutes = () => {
  markerManager.value.removeMarker('route-start')
  markerManager.value.removeMarker('route-end')
  routeResults.value = []
  addRouteLines([])
}

/** ユーザー特典データを取得 */
const fetchUserBenefits = async () => {
  const userId = auth.user?.id;
  // ログイン状態でない、またはユーザーIDが取得できない場合は処理しない
  if (!isLoggedIn.value || ValidateUtils.isNullOrEmpty(userId)) {
    return
  }

  try {
    const response = await apiClient.get(`/benefit/users/${userId}`)
    if ((response.data as { success: boolean }).success) {
      usersBenefits.value = ((response.data as unknown) as { data: BenefitDetailDto[] }).data || []
    } else {
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.BENEFIT_NOT_FOUND)
      usersBenefits.value = []
    }
  } catch (error: unknown) {
    ToastMessageUtils.error(API_RESPONSE_MESSAGE.API_ERROR)
    // 401時のログアウトは apiClient の共通ハンドラーで実施済みのため、表示のみクリアする
    if ((error as AxiosError).response?.status === 401) {
      usersBenefits.value = []
    }
  }
}

/** シェアURLの benefitId から特典詳細を取得し「特典を探す」タブに表示・地図上に表示する */
const fetchSharedBenefit = async (benefitId: string) => {
  try {
    const response = await apiClient.get(`/benefit/${encodeURIComponent(benefitId)}`)
    if ((response.data as { success: boolean }).success) {
      sharedBenefits.value = ((response.data as unknown) as { data: BenefitDetailDto[] }).data || []
      setActiveTab('search-benefit')
      sidebarCollapsed.value = false
      // 座標を持つ特典があれば地図上に表示
      const target = sharedBenefits.value.find((b) => b.latitude != null && b.longitude != null)
      if (target) {
        handleShowBenefitOnMap(target)
      }
    } else {
      ToastMessageUtils.error('特典が見つかりませんでした')
    }
  } catch (error: unknown) {
    if ((error as AxiosError).response?.status === responseStatusConstant.NOT_FOUND) {
      ToastMessageUtils.error('特典が見つかりませんでした')
    } else {
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.API_ERROR)
    }
  }
}

/** シェアされた特典表示をクリアし、URLから benefitId を除去する */
const handleClearSharedBenefits = () => {
  sharedBenefits.value = []
  if (route.query.benefitId) {
    const query = { ...route.query }
    delete query.benefitId
    router.replace({ query })
  }
}

/** ログイン状態の変化を監視してユーザー特典を更新 */
watch(() => auth.isLoggedIn, (newVal) => {
  if (newVal) {
    fetchUserBenefits()
  } else {
    usersBenefits.value = []
  }
})

/** サイドバーの表示/非表示切替 */
const toggleSidebar = () => {
  sidebarCollapsed.value = !sidebarCollapsed.value
}

/** 天気カードの開閉（スマートフォンではサイドバーに隠れるため、開くときにサイドバーを閉じる） */
const handleWeatherOpenChange = (isOpen: boolean) => {
  isWeatherOpen.value = isOpen
  if (isOpen && window.innerWidth <= 768) {
    sidebarCollapsed.value = true
  }
}

/** スマートフォンでサイドバーを開いたら、隠れてしまう天気カードを閉じる */
watch(sidebarCollapsed, (isCollapsed) => {
  if (!isCollapsed && window.innerWidth <= 768) {
    isWeatherOpen.value = false
  }
})

/** アクティブタブの設定 */
const setActiveTab = (tab: string) => {
  activeTab.value = tab
  if (tab === 'users-benefit' && isLoggedIn.value && usersBenefits.value.length === 0) {
    fetchUserBenefits()
  }
}

/** AppTabからのタブ変更ハンドラ */
const handleTabChange = (index: number) => {
  const tab = tabs.value[index]
  if (tab) {
    setActiveTab(tab.id)
  }
}

/** マップ：「選択」ボタン押下時 */
const clickMapSelect = async () => {
  // マップの中心座標を取得
  const center = getMapCenter()
  // 中心座標が取得できない場合
  if (ValidateUtils.isNullOrEmpty(center)) {
    return
  }
  try {
    // 逆ジオコーディングで地点情報を取得
    const result = await reverseGeocoding(new MarkerDto({ name: null, address: null, lat: TypeConvertUtils.toNumberNullorEmptyToZero(center.lat), lon: TypeConvertUtils.toNumberNullorEmptyToZero(center.lon), type: mapSelectMode.value }));
    result.type = mapSelectMode.value
    mapSelectedLocation.value = result
  } catch {
    ToastMessageUtils.error(API_RESPONSE_MESSAGE.REVERSE_GEOCODING_FAILED)
  } finally {
    // マップ選択モード終了
    clearMapSelect();
  }
}

/** マップ：「戻る」ボタン押下時 */
const clearMapSelect = () => {
  mapSelectMode.value = null
}

/** マーカー設置 */
const setMarker = (marker: MarkerDto) => {
  if (!mapInstance.value) return
  markerManager.value.removeMarker(`route-${marker.type}`);
  const newMarker = createRouteMarker(marker.lat!, marker.lon!, marker.type as RouteMarkerType);
  markerManager.value.addMarker(`route-${marker.type}`, newMarker, mapInstance.value)
  mapInstance.value.flyTo({ center: [marker.lon!, marker.lat!], zoom: 16 })
}


/** マーカー削除 */
const removeMarker = (type: string) => {
  markerManager.value.removeMarker(`route-${type}`)
}

/** マップ選択モード開始 */
const selectOnMap = (type: string) => {
  mapSelectMode.value = type
}

/** 候補リストの取得（ジオコーディング） */
const fetchSuggestions = (marker: MarkerDto) => {
  // 入力が空の場合は位置情報を取得せず「現在地」候補のみ表示
  if (ValidateUtils.isNullOrEmpty(marker.name)) {
    const suggestion = new SuggestionDto({
      id: -1,
      name: '現在地',
      address: null,
      lat: null,
      lon: null,
    })
    if (marker.type === codeConstant.SEARCH_TYPE.START) {
      startSuggestions.value = [suggestion]
    } else {
      endSuggestions.value = [suggestion]
    }
    return
  }
  geocoding(new MarkerDto({ name: marker.name, type: marker.type, lat: null, lon: null, address: null }))
}

/** 現在地を取得してマーカーを設置 */
const setCurrentLocation = (type: string) => {
  const applyLocation = (lat: number, lon: number) => {
    mapSelectedLocation.value = new MarkerDto({
      type,
      name: '現在地',
      address: null,
      lat,
      lon,
    })
  }
  if (currentUserLocation.value) {
    applyLocation(currentUserLocation.value.lat, currentUserLocation.value.lon)
    return
  }
  if (!navigator.geolocation) {
    clearSuggestions()
    ToastMessageUtils.error(GEOLOCATION_MESSAGE.NOT_SUPPORTED);
    return
  }
  navigator.geolocation.getCurrentPosition(
    (position) => {
      currentUserLocation.value = {
        lat: position.coords.latitude,
        lon: position.coords.longitude,
      }
      applyLocation(currentUserLocation.value.lat, currentUserLocation.value.lon)
    },
    (error) => {
      clearSuggestions()
      if (error.code === error.PERMISSION_DENIED) {
        ToastMessageUtils.error(GEOLOCATION_MESSAGE.PERMISSION_DENIED);
      } else if (error.code === error.TIMEOUT) {
        ToastMessageUtils.error(GEOLOCATION_MESSAGE.TIMEOUT);
      } else {
        ToastMessageUtils.error(GEOLOCATION_MESSAGE.UNKNOWN_ERROR);
      }
    },
    { timeout: 10000 }
  )
}

/** 特典マーカーの表示/非表示切替 */
const toggleBenefitMarkers = async (value: boolean) => {
  if (!value) {
    handleClearBenefitMarkers()
    return
  }
  try {
    const response = await apiClient.get('/benefit/markers')
    if ((response.data as { success: boolean }).success) {
      const benefits = ((response.data as unknown) as { data: BenefitDetailDto[] }).data || []
      handleUpdateBenefitMarkers(benefits.map((b: BenefitDetailDto) => new BenefitDetailDto(b)))
    } else {
      isBenefitMarkersVisible.value = false
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.BENEFIT_NOT_FOUND)
    }
  } catch (error) {
    isBenefitMarkersVisible.value = false
    if ((error as AxiosError).response?.status === responseStatusConstant.NOT_FOUND) {
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.BENEFIT_LOCATION_NOT_FOUND)
    } else {
      ToastMessageUtils.error(API_RESPONSE_MESSAGE.API_ERROR)
    }
  }
}

/** 特典マーカーの更新（検索結果を地図にマーカー表示） */
const handleUpdateBenefitMarkers = (benefits: BenefitDetailDto[]) => {
  if (!mapInstance.value) return
  // 既存の特典マーカーを削除
  markerManager.value.removeMarkersByType('benefit-')
  // benefitIdで重複排除し、座標を持つ特典のみマーカーを追加
  const seen = new Set<string>()
  for (const benefit of benefits) {
    if (benefit.latitude == null || benefit.longitude == null || benefit.benefitId == null) continue
    if (seen.has(benefit.benefitId)) continue
    seen.add(benefit.benefitId)
    const marker = createBenefitMarker(
      benefit.latitude,
      benefit.longitude,
      benefit.benefitName ?? '',
      benefit.benefitDetail ?? '',
      benefit.phoneNumber,
      benefit.benefitUrl,
      benefit.address
    )
    markerManager.value.addMarker(`benefit-${benefit.benefitId}`, marker, mapInstance.value)
  }
  isBenefitMarkersVisible.value = true
}

/** 特典マーカーの全削除 */
const handleClearBenefitMarkers = () => {
  markerManager.value.removeMarkersByType('benefit-')
  isBenefitMarkersVisible.value = false
}

/** 特典カードクリック時に地図をパン＋ポップアップ表示（マーカー未存在時は追加） */
const handleShowBenefitOnMap = (benefit: BenefitDetailDto) => {
  if (!mapInstance.value || benefit.latitude == null || benefit.longitude == null) return
  mapInstance.value.flyTo({ center: [benefit.longitude, benefit.latitude], zoom: 16 })

  const markerId = `benefit-${benefit.benefitId}`
  let marker = markerManager.value.getMarker(markerId)
  if (!marker) {
    marker = createBenefitMarker(
      benefit.latitude,
      benefit.longitude,
      benefit.benefitName ?? '',
      benefit.benefitDetail ?? '',
      benefit.phoneNumber,
      benefit.benefitUrl,
      benefit.address
    )
    markerManager.value.addMarker(markerId, marker, mapInstance.value)
    isBenefitMarkersVisible.value = true
  }
  marker.togglePopup()
}

/** 候補リストのクリア */
const clearSuggestions = () => {
  startSuggestions.value = []
  endSuggestions.value = []
}

</script>

<style scoped lang="scss">
@use "@/assets/scss/base";

$sidebar-width: clamp(280px, 34vw, 380px);

/* レイアウト: サイドバー左 + マップ右 */
.page {
  display: flex;
  flex: 1;
  height: calc(100vh - base.$header-height);
  overflow: hidden;
  position: relative;
}

/* サイドバー */
.sidebar {
  width: min($sidebar-width, calc(100vw - 56px));
  height: 100%;
  overflow-y: auto;
  overflow-x: hidden;
  flex-shrink: 0;
  background: #fff;
  box-shadow: 2px 0 8px rgba(0, 0, 0, 0.15);
  display: flex;
  flex-direction: column;
  transition: width 0.3s ease;
  z-index: 1;

  &.collapsed {
    width: 0;
  }
}

@media (max-width: 960px) {
  .sidebar {
    width: min(86vw, 340px);
  }
}

@media (max-width: 768px) {
  .sidebar {
    width: min(86vw, 340px);
  }
}

/* サイドバーコンテンツラッパー */
.sidebar-content {
  display: flex;
  flex-direction: column;
  flex: 1;
  overflow: hidden;
}

/* サイドバー内ページ */
.sidebar-page {
  overflow-y: auto;
  flex: 1;
}

.sidebar-bottom {
  display: flex;
  justify-content: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 8px;
  border-top: 1px solid base.$base-400;
  background: base.$base-100;
}

/* マップ */
#map {
  flex: 1;
  height: 100%;
  position: relative;
}

/* サイドバー開閉ボタン */
.sidebar-toggle-container {
  position: absolute;
  inset: 0 auto 0 0;
  display: flex;
  top: 40%;
  pointer-events: none;
  z-index: 1;
}

.sidebar-toggle-btn {
  width: 30px;
  height: 46px;
  pointer-events: all;
}

/* マップ上コントロール */
.map-control-container {
  position: absolute;
  top: 12px;
  right: 10px;
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  z-index: 1;
}

.map-control-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  background: rgba(255, 255, 255, 0.92);
  border-radius: 8px;
  box-shadow: 0 2px 6px rgba(0, 0, 0, 0.2);
  font-size: 13px;
  color: base.$text-primary;
}

.map-control-icon {
  font-size: 15px;
  color: base.$text-secondary;
}

.map-control-label {
  font-weight: 500;
  white-space: nowrap;
}

/* マップ選択UI */
.map-select-ui {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
  z-index: 1;
}

.crosshair {
  width: 40px;
  height: 40px;
  position: relative;

  &::before,
  &::after {
    content: '';
    position: absolute;
    background: #333;
  }

  &::before {
    width: 2px;
    height: 100%;
    left: 50%;
    transform: translateX(-50%);
  }

  &::after {
    height: 2px;
    width: 100%;
    top: 50%;
    transform: translateY(-50%);
  }
}

.map-select-controls {
  pointer-events: all;
  display: flex;
  gap: 8px;
  margin-top: 16px;
  padding: 8px 16px;
  background: rgba(255, 255, 255, 0.9);
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.2);
}
</style>
