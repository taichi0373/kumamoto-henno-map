package io.github.taichi0373.kumamoto_henno_map.dto;

import java.io.Serial;
import java.io.Serializable;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 1日分の天気予報DTO
 */
@Schema(description = "1日分の天気予報")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WeatherDayDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 日付（yyyy-MM-dd） */
    @Schema(description = "日付（yyyy-MM-dd）", example = "2026-12-28")
    private String date;

    /** 天気 */
    @Schema(description = "天気", example = "曇一時雨か雪")
    private String weather;

    /** 最高気温（℃。発表に含まれない場合はnull） */
    @Schema(description = "最高気温（℃。発表に含まれない場合は null）", example = "10")
    private Integer tempMax;

    /** 最低気温（℃。発表に含まれない場合はnull） */
    @Schema(description = "最低気温（℃。発表に含まれない場合は null）", example = "1")
    private Integer tempMin;
}
