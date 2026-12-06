package io.github.taichi0373.kumamoto_henno_map.controller;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

import io.github.taichi0373.kumamoto_henno_map.dto.ApiResponseDto;
import io.github.taichi0373.kumamoto_henno_map.dto.BenefitCategoryDto;
import io.github.taichi0373.kumamoto_henno_map.dto.BenefitEligibilityDto;
import io.github.taichi0373.kumamoto_henno_map.dto.BenefitListResponse;
import io.github.taichi0373.kumamoto_henno_map.security.CustomUserDetails;
import io.github.taichi0373.kumamoto_henno_map.service.BenefitService;
import io.github.taichi0373.kumamoto_henno_map.service.FeedbackService;
import io.github.taichi0373.kumamoto_henno_map.service.LoginAttemptService;
import io.github.taichi0373.kumamoto_henno_map.repository.entity.BenefitDetailEntity;
import io.github.taichi0373.kumamoto_henno_map.util.DbExceptionUtils;
import io.github.taichi0373.kumamoto_henno_map.util.RequestUtils;
import io.github.taichi0373.kumamoto_henno_map.util.ValidateUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 特典情報コントローラー
 * <p>
 * 特典の検索・取得に関するエンドポイントを提供する。
 * </p>
 */
@Tag(name = "特典", description = "特典情報の検索・取得")
@RestController
@RequestMapping("/benefit")
public class BenefitController {

    /**
     * 特典情報サービス
     */
    @Autowired
    private BenefitService benefitService;

    /**
     * フィードバックサービス
     */
    @Autowired
    private FeedbackService feedbackService;

    /**
     * 試行回数管理サービス（Slackへの大量送信防止）
     */
    @Autowired
    private LoginAttemptService loginAttemptService;

    /**
     * 座標データを持つ特典を全件取得（マーカー表示用）
     */
    @Operation(summary = "マーカー用特典取得", description = "座標データを持つ特典を全件取得する。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "取得成功",
                    content = @Content(schema = @Schema(implementation = BenefitListResponse.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @GetMapping("/markers")
    public ResponseEntity<ApiResponseDto<List<BenefitDetailEntity>>> getMarkers() {
        try {
            List<BenefitDetailEntity> benefits = benefitService.getBenefitsWithCoordinates();
            return ResponseEntity.ok(ApiResponseDto.success(benefits));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponseDto.error("マーカー用特典の取得に失敗しました"));
        }
    }

    /**
     * 有効なカテゴリ一覧を取得
     */
    @Operation(summary = "カテゴリ一覧取得", description = "有効な特典カテゴリ一覧を表示順で取得する。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "取得成功",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @GetMapping("/categories")
    public ResponseEntity<ApiResponseDto<List<BenefitCategoryDto>>> getCategories() {
        try {
            List<BenefitCategoryDto> categories = benefitService.getCategories();
            return ResponseEntity.ok(ApiResponseDto.success(categories));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponseDto.error("カテゴリ一覧の取得に失敗しました"));
        }
    }

    /**
     * 検索条件（年齢・運転免許所持状況・自治体コード）から特典を検索
     */
    @Operation(summary = "特典検索", description = "年齢・免許状態・自治体コードを指定して特典一覧を取得する。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "検索成功",
                    content = @Content(schema = @Schema(implementation = BenefitListResponse.class))),
            @ApiResponse(responseCode = "400", description = "入力値が不正",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @PostMapping("/search")
    public ResponseEntity<ApiResponseDto<List<BenefitDetailEntity>>> searchBenefits(@RequestBody BenefitEligibilityDto request) {
        try {
            var validationError = ValidateUtils.validateBenefitSearchRequest(request);
            if (validationError.isPresent()) {
                return ResponseEntity.badRequest().body(ApiResponseDto.error(validationError.get()));
            }

            List<BenefitDetailEntity> benefits = benefitService.searchBenefits(request);
            return ResponseEntity.ok(ApiResponseDto.success(benefits));
        } catch (Exception e) {
            return DbExceptionUtils.toErrorResponse(e, "特典検索中にエラーが発生しました");
        }
    }

    /**
     * 特典IDで特典詳細一覧を取得する（利用条件が複数ある特典に対応）
     *
     * @param benefitId 特典ID
     * @return 特典詳細リスト
     */
    @Operation(summary = "特典詳細取得", description = "特典IDに紐づく特典詳細一覧を取得する。利用条件が複数ある場合は複数件返す。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "取得成功",
                    content = @Content(schema = @Schema(implementation = BenefitListResponse.class))),
            @ApiResponse(responseCode = "404", description = "特典が見つからない",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @GetMapping("/{benefitId}")
    public ResponseEntity<ApiResponseDto<List<BenefitDetailEntity>>> getBenefitDetail(@PathVariable String benefitId) {
        try {
            List<BenefitDetailEntity> benefits = benefitService.getBenefitDetailsByBenefitId(benefitId);
            if (benefits.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(ApiResponseDto.error("特典が見つかりません: " + benefitId));
            }
            return ResponseEntity.ok(ApiResponseDto.success(benefits));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponseDto.error("特典の取得に失敗しました"));
        }
    }

    /**
     * 特典情報の誤りを報告する
     *
     * @param benefitId   報告対象の特典ID
     * @param httpRequest HTTPリクエスト（送信元IPの取得に使用）
     * @return 処理結果
     */
    @Operation(summary = "特典情報の誤り報告", description = "特典情報の誤りを管理者にSlack通知で報告する。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "報告成功",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "特典が見つからない",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "429", description = "送信回数の上限超過",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @PostMapping("/{benefitId}/report")
    public ResponseEntity<ApiResponseDto<Void>> reportBenefit(@PathVariable String benefitId,
            HttpServletRequest httpRequest) {
        try {
            String clientIp = RequestUtils.getClientIp(httpRequest);
            if (loginAttemptService.isSlackNotifyBlocked(clientIp)) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ApiResponseDto.error("送信回数が上限を超えました。しばらく時間をおいて再度お試しください。"));
            }
            loginAttemptService.recordSlackNotifyAttempt(clientIp);
            Optional<BenefitDetailEntity> benefit = benefitService.getBenefitById(benefitId);
            if (benefit.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(ApiResponseDto.error("特典が見つかりません: " + benefitId));
            }
            feedbackService.sendBenefitReport(benefitId, benefit.get().getBenefitName());
            return ResponseEntity.ok(ApiResponseDto.success(null));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body(ApiResponseDto.error("報告の送信に失敗しました"));
        }
    }

    /**
     * ユーザーIDからユーザーが受けられる特典を検索
     */
    @Operation(summary = "ユーザー特典取得", description = "ユーザーのプロフィール情報（年齢・免許状態・居住自治体）を元に受けられる特典一覧を取得する。JWT 認証必須。")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "取得成功",
                    content = @Content(schema = @Schema(implementation = BenefitListResponse.class))),
            @ApiResponse(responseCode = "401", description = "未認証",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "403", description = "他ユーザーへのアクセス",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @GetMapping("/users/{userId}")
    public ResponseEntity<ApiResponseDto<List<BenefitDetailEntity>>> getUsersBenefits(@PathVariable Long userId, Authentication auth) {
        try {
            // JWT認証チェック
            if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CustomUserDetails)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(ApiResponseDto.error("認証が必要です"));
            }

            // ユーザーIDの一致確認
            CustomUserDetails principal = (CustomUserDetails) auth.getPrincipal();
            if (!userId.equals(principal.getUserId())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(ApiResponseDto.error("アクセス権限がありません"));
            }

            List<BenefitDetailEntity> benefits = benefitService.getUsersBenefits(userId);
            return ResponseEntity.ok(ApiResponseDto.success(benefits));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponseDto.error("ユーザー特典情報の取得に失敗しました"));
        }
    }
}
