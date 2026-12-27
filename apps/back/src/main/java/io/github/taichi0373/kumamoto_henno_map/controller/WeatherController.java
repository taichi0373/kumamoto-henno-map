package io.github.taichi0373.kumamoto_henno_map.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.taichi0373.kumamoto_henno_map.dto.ApiResponseDto;
import io.github.taichi0373.kumamoto_henno_map.dto.WeatherDto;
import io.github.taichi0373.kumamoto_henno_map.service.WeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 天気情報コントローラー
 * <p>
 * 熊本県内の天気情報の取得に関するエンドポイントを提供する。
 * </p>
 */
@Tag(name = "天気", description = "熊本県内の天気情報取得")
@RestController
@RequestMapping("/weather")
public class WeatherController {

    /** 天気情報サービス */
    private final WeatherService weatherService;

    /**
     * コンストラクタ
     *
     * @param weatherService 天気情報サービス
     */
    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    /**
     * 天気情報を取得
     *
     * @return 県内4地域の天気情報
     */
    @Operation(summary = "天気情報取得", description = "熊本県内4地域の今の気温と今日・明日の予報を取得する。認証は不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "取得成功"),
            @ApiResponse(responseCode = "503", description = "気象庁から天気情報を取得できない",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @GetMapping
    public ResponseEntity<ApiResponseDto<WeatherDto>> getWeather() {
        return weatherService.getWeather()
                .map(weather -> ResponseEntity.ok(ApiResponseDto.success(weather)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(ApiResponseDto.error("天気情報を取得できませんでした")));
    }
}
