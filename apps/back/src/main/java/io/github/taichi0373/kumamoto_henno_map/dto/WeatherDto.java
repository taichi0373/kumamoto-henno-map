package io.github.taichi0373.kumamoto_henno_map.dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 天気情報DTO
 */
@Schema(description = "天気情報")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WeatherDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 予報の発表日時（ISO 8601） */
    @Schema(description = "予報の発表日時（ISO 8601）", example = "2026-12-27T11:00:00+09:00")
    private String reportDatetime;

    /** 地域ごとの天気情報 */
    @Schema(description = "地域ごとの天気情報")
    private List<WeatherAreaDto> areas;
}
