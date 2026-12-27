package io.github.taichi0373.kumamoto_henno_map.dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 地域ごとの天気情報DTO
 */
@Schema(description = "地域ごとの天気情報")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WeatherAreaDto implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 地域コード（気象庁の一次細分区域コード） */
    @Schema(description = "地域コード（気象庁の一次細分区域コード）", example = "430010")
    private String areaCode;

    /** 地域名 */
    @Schema(description = "地域名", example = "熊本地方")
    private String areaName;

    /** 今の気温（℃。観測値が無い場合はnull） */
    @Schema(description = "今の気温（℃。観測値が無い場合は null）", example = "4.3")
    private Double currentTemp;

    /** 今日・明日の予報 */
    @Schema(description = "今日・明日の予報")
    private List<WeatherDayDto> days;
}
