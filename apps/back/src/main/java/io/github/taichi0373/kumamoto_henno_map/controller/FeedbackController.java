package io.github.taichi0373.kumamoto_henno_map.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.taichi0373.kumamoto_henno_map.dto.ApiResponseDto;
import io.github.taichi0373.kumamoto_henno_map.dto.FeedbackRequestDto;
import io.github.taichi0373.kumamoto_henno_map.security.CustomUserDetails;
import io.github.taichi0373.kumamoto_henno_map.service.FeedbackService;
import io.github.taichi0373.kumamoto_henno_map.service.LoginAttemptService;
import io.github.taichi0373.kumamoto_henno_map.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

/**
 * フィードバックコントローラー
 * <p>
 * ユーザーからのご意見・ご要望を受け付け、Slackへ通知するエンドポイントを提供する。
 * 認証不要（未ログインユーザーも送信可能）。
 * </p>
 */
@Tag(name = "フィードバック", description = "ご意見・ご要望の送信")
@RestController
@RequestMapping("/feedback")
public class FeedbackController {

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

    /** お名前の最大文字数（フロントの入力上限と同じ） */
    private static final int NAME_MAX_LENGTH = 100;

    /** メールアドレスの最大文字数（フロントの入力上限と同じ） */
    private static final int EMAIL_MAX_LENGTH = 255;

    /** フィードバック内容の最大文字数（フロントの入力上限と同じ） */
    private static final int CONTENT_MAX_LENGTH = 2000;

    /**
     * フィードバックを送信する
     * <p>
     * ログイン済みの場合はユーザー名をSlackメッセージに含める。
     * 認証不要のエンドポイント（anyRequest().permitAll() でカバー）。
     * </p>
     *
     * @param request     フィードバックリクエスト
     * @param auth        認証情報（未ログイン時はnull）
     * @param httpRequest HTTPリクエスト（送信元IPの取得に使用）
     * @return 送信結果
     */
    @Operation(summary = "フィードバック送信", description = "ご意見・ご要望をSlackへ送信する。認証不要。")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "送信成功",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "400", description = "リクエスト不正",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "429", description = "送信回数の上限超過",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class))),
            @ApiResponse(responseCode = "500", description = "サーバー内部エラー",
                    content = @Content(schema = @Schema(implementation = ApiResponseDto.class)))
    })
    @PostMapping
    public ResponseEntity<ApiResponseDto<Void>> sendFeedback(
            @RequestBody FeedbackRequestDto request,
            Authentication auth,
            HttpServletRequest httpRequest) {
        try {
            if (request.getContent() == null || request.getContent().isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponseDto.error("内容は必須です"));
            }
            if (request.getContent().length() > CONTENT_MAX_LENGTH
                    || (request.getName() != null && request.getName().length() > NAME_MAX_LENGTH)
                    || (request.getEmail() != null && request.getEmail().length() > EMAIL_MAX_LENGTH)) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(ApiResponseDto.error("入力文字数が上限を超えています"));
            }

            String clientIp = RequestUtils.getClientIp(httpRequest);
            if (loginAttemptService.isSlackNotifyBlocked(clientIp)) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                        .body(ApiResponseDto.error("送信回数が上限を超えました。しばらく時間をおいて再度お試しください。"));
            }
            loginAttemptService.recordSlackNotifyAttempt(clientIp);

            String username = (auth != null && auth.getPrincipal() instanceof CustomUserDetails principal)
                    ? principal.getUsername() : null;

            feedbackService.sendFeedback(request, username);
            return ResponseEntity.ok(ApiResponseDto.success(null));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(ApiResponseDto.error("フィードバックの送信に失敗しました"));
        }
    }
}
