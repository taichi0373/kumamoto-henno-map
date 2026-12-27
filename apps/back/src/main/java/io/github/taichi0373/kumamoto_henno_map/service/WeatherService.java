package io.github.taichi0373.kumamoto_henno_map.service;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.github.benmanes.caffeine.cache.Ticker;

import io.github.taichi0373.kumamoto_henno_map.constants.WeatherCodeConstants;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherAreaDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDayDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDto;

/**
 * 天気情報サービス
 * <p>
 * 気象庁ホームページの天気予報とアメダスの観測値から、熊本県内4地域の天気情報を取得する。
 * いずれも気象庁サイトの表示用データで形式が予告なく変わりうるため、
 * 取得や解析に失敗した場合は例外を投げず空を返す。
 * </p>
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    /** 熊本県の天気予報 */
    private static final String FORECAST_URL = "https://www.jma.go.jp/bosai/forecast/data/forecast/430000.json";
    /** アメダスの最新観測時刻 */
    private static final String AMEDAS_LATEST_TIME_URL = "https://www.jma.go.jp/bosai/amedas/data/latest_time.txt";
    /** アメダスの観測値（観測時刻を埋め込む） */
    private static final String AMEDAS_MAP_URL = "https://www.jma.go.jp/bosai/amedas/data/map/%s.json";
    /** アメダスのURLに使う観測時刻の書式 */
    private static final DateTimeFormatter AMEDAS_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 地域コードごとの、気温を代表する観測所（熊本・阿蘇乙姫・牛深・人吉） */
    private static final Map<String, String> AREA_STATIONS = Map.of(
            "430010", "86141",
            "430020", "86111",
            "430030", "86491",
            "430040", "86467");

    /** 最低気温（朝）を表す時刻 */
    private static final String TEMP_MIN_TIME = "T00:00:00+09:00";
    /** 最高気温（日中）を表す時刻 */
    private static final String TEMP_MAX_TIME = "T09:00:00+09:00";

    /** 返却する予報の日数（今日・明日） */
    private static final int FORECAST_DAYS = 2;

    /** 取得成功時のキャッシュ期間（アメダスの更新間隔に合わせる） */
    private static final Duration SUCCESS_TTL = Duration.ofMinutes(10);
    /** 取得失敗時のキャッシュ期間（気象庁が応答しない間、リクエストごとにタイムアウトを待つのを防ぐ） */
    private static final Duration FAILURE_TTL = Duration.ofMinutes(1);
    /** キャッシュのキー（全利用者で共通のため1件のみ） */
    private static final String CACHE_KEY = "weather";

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** HTTPクライアント */
    private final RestTemplate restTemplate;

    /** 今日の日付を判定する時計 */
    private final Clock clock;

    /** 天気情報のキャッシュ */
    private final LoadingCache<String, Optional<WeatherDto>> cache;

    /**
     * コンストラクタ
     *
     * @param restTemplate HTTPクライアント
     */
    @Autowired
    public WeatherService(RestTemplate restTemplate) {
        this(restTemplate, Clock.system(ZoneId.of("Asia/Tokyo")), Ticker.systemTicker());
    }

    /**
     * 時刻を指定できるコンストラクタ（テスト用）
     *
     * @param restTemplate HTTPクライアント
     * @param clock        今日の日付を判定する時計
     * @param ticker       キャッシュの経過時間を測る時計
     */
    WeatherService(RestTemplate restTemplate, Clock clock, Ticker ticker) {
        this.restTemplate = restTemplate;
        this.clock = clock;
        this.cache = Caffeine.newBuilder()
                .ticker(ticker)
                .expireAfter(Expiry.<String, Optional<WeatherDto>>creating(
                        (key, weather) -> weather.isPresent() ? SUCCESS_TTL : FAILURE_TTL))
                .build(key -> fetchWeather());
    }

    /**
     * 熊本県内4地域の今の気温と、今日・明日の予報を取得する
     *
     * @return 天気情報（取得できない場合は空）
     */
    public Optional<WeatherDto> getWeather() {
        // キャッシュ中に日付が変わっても前日の予報を「今日」として返さないよう、返却時に絞り込む
        String today = LocalDate.now(clock).toString();
        return cache.get(CACHE_KEY).map(weather -> new WeatherDto(weather.getReportDatetime(),
                weather.getAreas().stream()
                        .map(area -> new WeatherAreaDto(area.getAreaCode(), area.getAreaName(), area.getCurrentTemp(),
                                area.getDays().stream()
                                        .filter(day -> day.getDate().compareTo(today) >= 0)
                                        .limit(FORECAST_DAYS)
                                        .toList()))
                        .toList()));
    }

    /**
     * 気象庁から天気情報を取得する
     *
     * @return 天気情報（取得や解析に失敗した場合は空）
     */
    private Optional<WeatherDto> fetchWeather() {
        try {
            JsonNode forecast = fetchJson(FORECAST_URL).path(0);
            JsonNode weatherSeries = forecast.path("timeSeries").path(0);
            JsonNode tempSeries = forecast.path("timeSeries").path(2);
            if (weatherSeries.path("areas").isEmpty()) {
                throw new IllegalStateException("天気予報の形式が想定と異なります");
            }
            String reportDatetime = forecast.path("reportDatetime").asText();
            JsonNode observations = fetchObservations();

            List<WeatherAreaDto> areas = new ArrayList<>();
            for (JsonNode area : weatherSeries.path("areas")) {
                String areaCode = area.path("area").path("code").asText();
                String stationCode = AREA_STATIONS.get(areaCode);
                if (stationCode == null) {
                    continue;
                }
                areas.add(new WeatherAreaDto(areaCode, area.path("area").path("name").asText(),
                        toDouble(observations.path(stationCode).path("temp").path(0)),
                        buildDays(weatherSeries.path("timeDefines"), area,
                                buildTemps(tempSeries, stationCode), toDate(reportDatetime))));
            }
            return Optional.of(new WeatherDto(reportDatetime, areas));
        } catch (IOException | RuntimeException e) {
            log.warn("天気情報の取得に失敗しました", e);
            return Optional.empty();
        }
    }

    /**
     * アメダスの最新の観測値を取得する
     *
     * @return 観測所コードをキーとする観測値
     * @throws IOException JSONの解析に失敗した場合
     */
    private JsonNode fetchObservations() throws IOException {
        String latestTime = restTemplate.getForObject(AMEDAS_LATEST_TIME_URL, String.class);
        return fetchJson(AMEDAS_MAP_URL.formatted(
                OffsetDateTime.parse(latestTime.trim()).format(AMEDAS_TIME_FORMATTER)));
    }

    /**
     * JSONを取得する
     *
     * @param url 取得先
     * @return 解析したJSON
     * @throws IOException JSONの解析に失敗した場合
     */
    private JsonNode fetchJson(String url) throws IOException {
        return objectMapper.readTree(restTemplate.getForObject(url, byte[].class));
    }

    /**
     * 日ごとの予報を組み立てる
     *
     * @param timeDefines 予報の対象日時
     * @param area        地域の天気
     * @param temps       対象日時ごとの予想気温
     * @param reportDate  発表日
     * @return 日ごとの予報
     */
    private List<WeatherDayDto> buildDays(JsonNode timeDefines, JsonNode area, Map<String, Integer> temps,
            String reportDate) {
        List<WeatherDayDto> days = new ArrayList<>();
        for (int i = 0; i < timeDefines.size(); i++) {
            String date = toDate(timeDefines.get(i).asText());
            // 発表日の最低気温には最高気温と同じ値が入っているため使わない
            Integer tempMin = date.equals(reportDate) ? null : temps.get(date + TEMP_MIN_TIME);
            days.add(new WeatherDayDto(date,
                    toWeatherName(area.path("weatherCodes").path(i).asText(), area.path("weathers").path(i).asText()),
                    temps.get(date + TEMP_MAX_TIME), tempMin));
        }
        return days;
    }

    /**
     * 観測所の予想気温を、対象日時をキーとするMapに変換する
     *
     * @param tempSeries  気温の予報
     * @param stationCode 観測所コード
     * @return 対象日時ごとの予想気温
     */
    private Map<String, Integer> buildTemps(JsonNode tempSeries, String stationCode) {
        Map<String, Integer> temps = new HashMap<>();
        for (JsonNode station : tempSeries.path("areas")) {
            if (!stationCode.equals(station.path("area").path("code").asText())) {
                continue;
            }
            for (int i = 0; i < station.path("temps").size(); i++) {
                String temp = station.path("temps").get(i).asText();
                if (!temp.isEmpty()) {
                    temps.put(tempSeries.path("timeDefines").path(i).asText(), Integer.valueOf(temp));
                }
            }
        }
        return temps;
    }

    /**
     * 天気コードを短い天気表現に変換する
     *
     * @param weatherCode 天気コード
     * @param weatherText 天気文（未知の天気コードの場合に空白を除いて使う）
     * @return 天気表現
     */
    private String toWeatherName(String weatherCode, String weatherText) {
        String name = WeatherCodeConstants.WEATHER_NAMES.get(weatherCode);
        return name != null ? name : weatherText.replace("　", "");
    }

    /**
     * 日時（ISO 8601）から日付部分を取り出す
     *
     * @param dateTime 日時
     * @return 日付（yyyy-MM-dd）
     */
    private String toDate(String dateTime) {
        return OffsetDateTime.parse(dateTime).toLocalDate().toString();
    }

    /**
     * 数値のノードをDoubleに変換する
     *
     * @param node JSONノード
     * @return 数値（数値でない場合はnull）
     */
    private Double toDouble(JsonNode node) {
        return node.isNumber() ? node.asDouble() : null;
    }
}
