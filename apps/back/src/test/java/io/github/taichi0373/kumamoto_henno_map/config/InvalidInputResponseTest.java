package io.github.taichi0373.kumamoto_henno_map.config;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import io.github.taichi0373.kumamoto_henno_map.constants.CodeConstants;
import io.github.taichi0373.kumamoto_henno_map.controller.BenefitController;
import io.github.taichi0373.kumamoto_henno_map.controller.RouteController;
import io.github.taichi0373.kumamoto_henno_map.controller.UsersController;
import io.github.taichi0373.kumamoto_henno_map.controller.admin.AdminBenefitController;
import io.github.taichi0373.kumamoto_henno_map.dto.UserResponseDto;
import io.github.taichi0373.kumamoto_henno_map.repository.entity.UsersEntity;
import io.github.taichi0373.kumamoto_henno_map.security.CustomUserDetails;
import io.github.taichi0373.kumamoto_henno_map.service.AuthService;
import io.github.taichi0373.kumamoto_henno_map.service.BenefitService;
import io.github.taichi0373.kumamoto_henno_map.service.FeedbackService;
import io.github.taichi0373.kumamoto_henno_map.service.LoginAttemptService;
import io.github.taichi0373.kumamoto_henno_map.service.RouteService;
import io.github.taichi0373.kumamoto_henno_map.service.UsersService;
import io.github.taichi0373.kumamoto_henno_map.service.admin.AdminBenefitService;
import io.github.taichi0373.kumamoto_henno_map.service.admin.GeocodingService;
import io.github.taichi0373.kumamoto_henno_map.util.JwtUtil;

/**
 * 不正な入力に対するレスポンスの統合テスト
 * <p>
 * Controller と SecurityConfig を組み合わせ、不正な入力が 400 / 409 になることを検証する。
 * </p>
 */
@ExtendWith(SpringExtension.class)
@WebAppConfiguration
@ContextConfiguration(classes = InvalidInputResponseTest.Config.class)
@TestPropertySource(properties = {
    "cors.allowed-origins=http://localhost:3000",
    "cors.allowed-methods=GET,POST,PUT,DELETE,OPTIONS",
    "cors.allowed-headers=*",
    "cors.allow-credentials=true"
})
class InvalidInputResponseTest {

    /** テスト用最小WebMVC設定 */
    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, CorsConfig.class, AdminBenefitController.class, RouteController.class,
            BenefitController.class, UsersController.class})
    static class Config {
    }

    private static final String SQL_TEXT = "insert into benefit (benefit_id) values ('x')";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private AdminBenefitService adminBenefitService;

    @MockitoBean
    private GeocodingService geocodingService;

    @MockitoBean
    private RouteService routeService;

    @MockitoBean
    private BenefitService benefitService;

    @MockitoBean
    private FeedbackService feedbackService;

    @MockitoBean
    private UsersService usersService;

    @MockitoBean
    private LoginAttemptService loginAttemptService;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 特典登録の重複は409を返しSQL文を含まない() throws Exception {
        when(adminBenefitService.create(any()))
                .thenThrow(new DuplicateKeyException(SQL_TEXT, new SQLException(SQL_TEXT, "23505")));

        mockMvc.perform(post("/admin/benefits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"benefitId\":\"x\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("既に登録されています"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void 特典登録の文字数超過は400を返す() throws Exception {
        when(adminBenefitService.create(any()))
                .thenThrow(new DataIntegrityViolationException(SQL_TEXT, new SQLException(SQL_TEXT, "22001")));

        mockMvc.perform(post("/admin/benefits")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"benefitId\":\"x\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void クエリのNUL文字は400を返す() throws Exception {
        mockMvc.perform(get("/admin/benefits").param("municipalityCd", "a\0b"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(adminBenefitService);
    }

    @Test
    void 不正な経路探索リクエストは400を返しOTPを呼ばない() throws Exception {
        mockMvc.perform(post("/route/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transportMode\":\"transportMode\",\"startLat\":1.2,\"startLon\":1.2,\"endLat\":1.2,\"endLon\":1.2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("交通手段が正しくありません"));

        verifyNoInteractions(routeService);
    }

    @Test
    void 範囲外の座標による特典検索は400を返し検索しない() throws Exception {
        mockMvc.perform(post("/benefit/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"latitude\":1000,\"longitude\":130.74}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verifyNoInteractions(benefitService);
    }

    @Test
    void 特典検索の不正な文字によるDBエラーは400を返しSQL文を含まない() throws Exception {
        when(benefitService.searchBenefits(any()))
                .thenThrow(new DataIntegrityViolationException(SQL_TEXT, new SQLException(SQL_TEXT, "22021")));

        mockMvc.perform(post("/benefit/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keyword\":\"a\\u0000b\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString(SQL_TEXT))));
    }

    @Test
    void ユーザー更新の文字数超過は400を返しSQL文を含まない() throws Exception {
        when(usersService.updateUsersInfo(any()))
                .thenThrow(new RuntimeException("ユーザー情報の更新に失敗しました",
                        new SQLException(SQL_TEXT, "22001")));

        mockMvc.perform(put("/users")
                        .with(user(buildUserDetails()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":1,\"username\":\"taro\",\"email\":\"taro@example.com\","
                                + "\"birthDate\":\"2000-01-01\",\"address\":\"1234567\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString(SQL_TEXT))));
    }

    @Test
    void ユーザー更新のDB以外のエラーは500を返す() throws Exception {
        when(usersService.updateUsersInfo(any())).thenThrow(new RuntimeException(SQL_TEXT));

        mockMvc.perform(put("/users")
                        .with(user(buildUserDetails()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":1,\"username\":\"taro\",\"email\":\"taro@example.com\","
                                + "\"birthDate\":\"2000-01-01\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString(SQL_TEXT))));
    }

    @Test
    void 記号を含むメールアドレスで登録できる() throws Exception {
        when(usersService.signupUser(any())).thenReturn(new UserResponseDto());

        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildSignupJson("password", "user+tag@example.com")))
                .andExpect(status().isCreated());
    }

    @Test
    void 半角文字以外のパスワードでの登録は400を返し登録しない() throws Exception {
        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildSignupJson("あ".repeat(25), "taro@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("パスワードは半角文字で入力してください"));

        verify(usersService, never()).signupUser(any());
    }

    @Test
    void 文字数超過のメールアドレスでの登録は400を返し登録しない() throws Exception {
        mockMvc.perform(post("/users/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(buildSignupJson("password", "a".repeat(200) + "@example.com")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("メールアドレスは200文字以内で入力してください"));

        verify(usersService, never()).signupUser(any());
    }

    @Test
    void 文字数超過のメールアドレスへの変更は400を返し更新しない() throws Exception {
        mockMvc.perform(put("/users")
                        .with(user(buildUserDetails()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":1,\"username\":\"taro\",\"email\":\"" + "a".repeat(200)
                                + "@example.com\",\"birthDate\":\"2000-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("メールアドレスは200文字以内で入力してください"));

        verify(usersService, never()).updateUsersInfo(any());
    }

    @Test
    void 半角文字以外のパスワードへの変更は400を返し変更しない() throws Exception {
        String newPassword = "あ".repeat(25);

        mockMvc.perform(put("/users/password")
                        .with(user(buildUserDetails()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"password\",\"newPassword\":\"" + newPassword
                                + "\",\"confirmNewPassword\":\"" + newPassword + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("パスワードは半角文字で入力してください"));

        verify(usersService, never()).changePassword(any(), any(), any());
    }

    @Test
    void APIの応答にCORPヘッダーを付与する() throws Exception {
        mockMvc.perform(post("/benefit/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
    }

    /** ユーザー登録リクエストのJSONを生成するヘルパー */
    private String buildSignupJson(String password, String email) {
        return "{\"username\":\"taro\",\"password\":\"" + password + "\",\"email\":\"" + email + "\"}";
    }

    /** テスト用 CustomUserDetails を生成するヘルパー */
    private CustomUserDetails buildUserDetails() {
        UsersEntity entity = new UsersEntity();
        entity.setUserId(1L);
        entity.setIsAdmin(CodeConstants.UserType.GENERAL);
        entity.setUsername("taro");
        entity.setPasswordHash("hash");
        return new CustomUserDetails(entity);
    }
}
