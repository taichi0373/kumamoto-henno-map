package io.github.taichi0373.kumamoto_henno_map.config;

import java.time.Duration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

/**
 * パスワードエンコーダー設定クラス
 */
@Configuration
public class PasswordEncoderConfig {

    /**
     * BCryptパスワードエンコーダーBean
     * @return BCryptPasswordEncoder
     */
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** 外部HTTP通信の接続タイムアウト */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** 外部HTTP通信の読み取りタイムアウト */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /**
     * RestTemplate Bean（外部HTTP通信用）
     * <p>
     * 既定ではタイムアウトが無制限のため、送信先が応答しない場合に
     * リクエストスレッドが塞がり続けないよう接続・読み取りタイムアウトを設定する。
     * </p>
     * @return RestTemplate
     */
    @Bean
    public RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return new RestTemplate(requestFactory);
    }
}
