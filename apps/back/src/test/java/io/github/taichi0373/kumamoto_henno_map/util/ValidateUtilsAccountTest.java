package io.github.taichi0373.kumamoto_henno_map.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** ValidateUtils のメールアドレス・パスワード検証のテスト */
class ValidateUtilsAccountTest {

    private static final String DOMAIN = "@example.com";

    @ParameterizedTest
    @ValueSource(strings = {"taro@example.com", "user.name@sub.example.co.jp", "user+tag@example.com",
            "o'brien@example.com", "a!#$%&*/=?^_`{|}~-b@example.com"})
    void 有効なメールアドレスは検証を通過する(String email) {
        assertThat(ValidateUtils.validateEmail(email)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    void メールアドレスの未入力はエラーになる(String email) {
        assertThat(ValidateUtils.validateEmail(email)).contains("メールアドレスを入力してください");
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "invalid@", "user@example", "ユーザー@example.com", "a b@example.com",
            "a,b@example.com", "<a>@example.com", "user@exa+mple.com"})
    void 形式が不正なメールアドレスはエラーになる(String email) {
        assertThat(ValidateUtils.validateEmail(email)).contains("メールアドレスの形式が正しくありません");
    }

    @Test
    void メールアドレスは200文字まで検証を通過する() {
        String email = "a".repeat(200 - DOMAIN.length()) + DOMAIN;

        assertThat(ValidateUtils.validateEmail(email)).isEmpty();
        assertThat(ValidateUtils.validateEmail("a" + email)).contains("メールアドレスは200文字以内で入力してください");
    }

    @ParameterizedTest
    @ValueSource(strings = {"password", "pass word", "!\"#$%&'()~", "12345678"})
    void 半角文字のパスワードは検証を通過する(String password) {
        assertThat(ValidateUtils.validatePassword(password)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"        ", "　　　　　　　　"})
    void パスワードの未入力や空白のみはエラーになる(String password) {
        assertThat(ValidateUtils.validatePassword(password)).contains("パスワードを入力してください");
    }

    @Test
    void パスワードの文字数が範囲外の場合はエラーになる() {
        assertThat(ValidateUtils.validatePassword("a".repeat(7))).contains("パスワードは8～64文字で入力してください");
        assertThat(ValidateUtils.validatePassword("a".repeat(65))).contains("パスワードは8～64文字で入力してください");
    }

    @ParameterizedTest
    @ValueSource(strings = {"パスワードにほんご", "ｐａｓｓｗｏｒｄ", "ﾊﾟｽﾜｰﾄﾞ12", "password😀", "passwordé"})
    void 半角文字以外を含むパスワードはエラーになる(String password) {
        assertThat(ValidateUtils.validatePassword(password)).contains("パスワードは半角文字で入力してください");
    }

    @Test
    void 最大文字数のパスワードはハッシュ化できる() {
        String password = "~".repeat(ValidateUtils.PASSWORD_MAX_LENGTH);

        assertThat(ValidateUtils.validatePassword(password)).isEmpty();
        assertThat(new BCryptPasswordEncoder(4).encode(password)).isNotBlank();
    }
}
