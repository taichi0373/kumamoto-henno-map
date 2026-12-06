package io.github.taichi0373.kumamoto_henno_map.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * ヘルスチェックコントローラー
 * k3s の startup / liveness / readiness プローブから稼働確認するためのエンドポイントを提供する。
 */
@RestController
@RequestMapping("/health")
public class HealthController {

    /**
     * ヘルスチェック
     * @return 200 OK
     */
    @GetMapping
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }
}
