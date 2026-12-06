package io.github.taichi0373.kumamoto_henno_map.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** FeedbackService の Slack 制御文字エスケープのテスト */
class FeedbackServiceEscapeTest {

    @Test
    void メンション記法がエスケープされる() {
        assertThat(FeedbackService.escapeSlackText("<!channel> 確認して"))
            .isEqualTo("&lt;!channel&gt; 確認して");
    }

    @Test
    void アンパサンドが先にエスケープされ二重エスケープにならない() {
        assertThat(FeedbackService.escapeSlackText("A&B <http://example.com|link>"))
            .isEqualTo("A&amp;B &lt;http://example.com|link&gt;");
    }

    @Test
    void 制御文字を含まない文字列はそのまま() {
        assertThat(FeedbackService.escapeSlackText("地図が表示されません"))
            .isEqualTo("地図が表示されません");
    }
}
