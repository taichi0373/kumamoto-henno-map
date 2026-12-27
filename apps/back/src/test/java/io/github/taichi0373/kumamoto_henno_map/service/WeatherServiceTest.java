package io.github.taichi0373.kumamoto_henno_map.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import io.github.taichi0373.kumamoto_henno_map.dto.WeatherAreaDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDayDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDto;

/**
 * WeatherService のテスト
 * <p>
 * 気象庁の実際の応答（2026-12-27 11時発表・13時10分観測）をもとに検証する。
 * </p>
 */
class WeatherServiceTest {

    private static final String FORECAST_URL = "https://www.jma.go.jp/bosai/forecast/data/forecast/430000.json";
    private static final String LATEST_TIME_URL = "https://www.jma.go.jp/bosai/amedas/data/latest_time.txt";
    private static final String AMEDAS_URL = "https://www.jma.go.jp/bosai/amedas/data/map/20261227131000.json";

    private MockRestServiceServer server;
    private MutableClock clock;
    private WeatherService weatherService;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        clock = new MutableClock("2026-12-27T13:15:00+09:00");
        weatherService = new WeatherService(restTemplate, clock, () -> clock.millis() * 1_000_000);
    }

    @Test
    void 県内4地域の今の気温を返す() throws IOException {
        respond(read("forecast.json"), read("amedas.json"));

        WeatherDto weather = weatherService.getWeather().orElseThrow();

        assertThat(weather.getReportDatetime()).isEqualTo("2026-12-27T11:00:00+09:00");
        assertThat(weather.getAreas())
                .extracting(WeatherAreaDto::getAreaCode, WeatherAreaDto::getAreaName, WeatherAreaDto::getCurrentTemp)
                .containsExactly(
                        tuple("430010", "熊本地方", 4.3),
                        tuple("430020", "阿蘇地方", 0.3),
                        tuple("430030", "天草・芦北地方", 4.6),
                        tuple("430040", "球磨地方", 6.3));
    }

    @Test
    void 今日と明日の予報を短い天気表現で返し_今日の最低気温は返さない() throws IOException {
        respond(read("forecast.json"), read("amedas.json"));

        WeatherDto weather = weatherService.getWeather().orElseThrow();

        assertThat(weather.getAreas().get(0).getDays())
                .extracting(WeatherDayDto::getDate, WeatherDayDto::getWeather, WeatherDayDto::getTempMax, WeatherDayDto::getTempMin)
                .containsExactly(
                        tuple("2026-12-27", "曇", 6, null),
                        tuple("2026-12-28", "曇一時雨か雪", 10, 1));
        assertThat(weather.getAreas().get(1).getDays().get(1).getTempMin()).isEqualTo(-5);
    }

    @Test
    void 夕方の発表では今日の最高気温を返さない() {
        clock.set("2026-12-27T17:30:00+09:00");
        respond(eveningForecast("200"), amedas("[4.3, 0]"));

        assertThat(weatherService.getWeather().orElseThrow().getAreas().get(0).getDays())
                .extracting(WeatherDayDto::getDate, WeatherDayDto::getTempMax, WeatherDayDto::getTempMin)
                .containsExactly(tuple("2026-12-27", null, null), tuple("2026-12-28", 10, 1));
    }

    @Test
    void 日付が変わると前日の予報を除いて返す() {
        clock.set("2026-12-27T23:55:00+09:00");
        respond(eveningForecast("200"), amedas("[4.3, 0]"));
        weatherService.getWeather();

        // キャッシュが有効なまま日付が変わった場合
        clock.set("2026-12-28T00:01:00+09:00");

        assertThat(weatherService.getWeather().orElseThrow().getAreas().get(0).getDays())
                .extracting(WeatherDayDto::getDate)
                .containsExactly("2026-12-28", "2026-12-29");
    }

    @Test
    void 観測値が欠けている地域は今の気温をnullにする() {
        respond(eveningForecast("200"), amedas("[null, 5]"));

        assertThat(weatherService.getWeather().orElseThrow().getAreas().get(0).getCurrentTemp()).isNull();
    }

    @Test
    void 未知の天気コードは空白を除いた天気文で返す() {
        respond(eveningForecast("999"), amedas("[4.3, 0]"));

        assertThat(weatherService.getWeather().orElseThrow().getAreas().get(0).getDays().get(0).getWeather())
                .isEqualTo("くもり所により雨");
    }

    @Test
    void 十分以内の再取得では気象庁にアクセスしない() throws IOException {
        respond(read("forecast.json"), read("amedas.json"));
        weatherService.getWeather();

        clock.advance(Duration.ofMinutes(9));

        // 2回目のリクエストは期待値に無いため、アクセスすると空が返る
        assertThat(weatherService.getWeather()).isPresent();
        server.verify();
    }

    @Test
    void 取得に失敗すると空を返し_1分間は再アクセスしない() throws IOException {
        server.expect(once(), requestTo(FORECAST_URL)).andRespond(withServerError());
        respond(read("forecast.json"), read("amedas.json"));

        assertThat(weatherService.getWeather()).isEmpty();
        clock.advance(Duration.ofSeconds(50));
        assertThat(weatherService.getWeather()).isEmpty();
        clock.advance(Duration.ofSeconds(20));
        assertThat(weatherService.getWeather()).isPresent();
    }

    @Test
    void 応答の形式が変わった場合は空を返す() {
        server.expect(once(), requestTo(FORECAST_URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(weatherService.getWeather()).isEqualTo(Optional.empty());
    }

    /** 予報 → 最新観測時刻 → 観測値 の順に応答を設定する */
    private void respond(String forecast, String amedas) {
        server.expect(once(), requestTo(FORECAST_URL)).andRespond(withSuccess(forecast, MediaType.APPLICATION_JSON));
        server.expect(once(), requestTo(LATEST_TIME_URL))
                .andRespond(withSuccess("2026-12-27T13:10:00+09:00\n", MediaType.TEXT_PLAIN));
        server.expect(once(), requestTo(AMEDAS_URL)).andRespond(withSuccess(amedas, MediaType.APPLICATION_JSON));
    }

    /** 17時発表の予報（今日の気温を含まない）を組み立てる */
    private String eveningForecast(String todayCode) {
        return """
                [{"reportDatetime": "2026-12-27T17:00:00+09:00", "timeSeries": [
                  {"timeDefines": ["2026-12-27T17:00:00+09:00", "2026-12-28T00:00:00+09:00", "2026-12-29T00:00:00+09:00"],
                   "areas": [{"area": {"name": "熊本地方", "code": "430010"},
                              "weatherCodes": ["%s", "206", "200"],
                              "weathers": ["くもり　所により　雨", "くもり　一時　雨か雪", "くもり"]}]},
                  {"timeDefines": [], "areas": []},
                  {"timeDefines": ["2026-12-28T00:00:00+09:00", "2026-12-28T09:00:00+09:00"],
                   "areas": [{"area": {"name": "熊本", "code": "86141"}, "temps": ["1", "10"]}]}
                ]}]
                """.formatted(todayCode);
    }

    private String amedas(String temp) {
        return "{\"86141\": {\"temp\": %s}}".formatted(temp);
    }

    private String read(String fileName) throws IOException {
        return new ClassPathResource("weather/" + fileName).getContentAsString(StandardCharsets.UTF_8);
    }

    /** 時刻を進められるテスト用の時計 */
    private static class MutableClock extends Clock {

        private Instant now;

        MutableClock(String dateTime) {
            set(dateTime);
        }

        void set(String dateTime) {
            now = OffsetDateTime.parse(dateTime).toInstant();
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Tokyo");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
