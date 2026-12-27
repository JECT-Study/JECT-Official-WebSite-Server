package org.ject.support.admin.mail.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioType;
import org.ject.support.admin.mail.dto.MailPreviewResponse;
import org.ject.support.admin.mail.dto.PreviewMailRequest;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.admin.mail.dto.DeleteMailScenariosRequest;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.dto.MailScenarioResponse;
import org.ject.support.admin.mail.dto.MailScenarioVariableResponse;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.admin.mail.service.MailPreviewService;
import org.ject.support.admin.mail.service.MailScenarioService;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.exception.GlobalExceptionHandler;
import org.ject.support.common.response.ResponseWrapper;
import org.ject.support.common.response.CursorPageResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminMailScenarioControllerTest extends UnitTestSupport {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Mock
    private MailScenarioService mailScenarioService;

    @Mock
    private MailPreviewService mailPreviewService;

    @InjectMocks
    private AdminMailScenarioController adminMailScenarioController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminMailScenarioController)
                .setControllerAdvice(new GlobalExceptionHandler(), new ResponseWrapper())
                .build();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("활성 여부와 관계없이 메일 템플릿 상세를 반환한다")
    void 활성_여부와_관계없이_메일_템플릿_상세를_반환한다(boolean active) throws Exception {
        // given
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 27, 10, 0);
        MailScenarioResponse response = new MailScenarioResponse(1L, "결과 안내", MailScenarioCategory.CLUB_MEMBER,
                MailScenarioType.FINAL_PASS, "{name}님 안내", "<p>{recruitment_name} 안내</p>", active, createdAt);
        given(mailScenarioService.getScenario(1L)).willReturn(response);

        // when & then
        mockMvc.perform(get("/admin/mails/scenarios/{scenarioId}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.name").value("결과 안내"))
                .andExpect(jsonPath("$.data.category").value("CLUB_MEMBER"))
                .andExpect(jsonPath("$.data.type").value("FINAL_PASS"))
                .andExpect(jsonPath("$.data.subjectTemplate").value("{name}님 안내"))
                .andExpect(jsonPath("$.data.bodyTemplate").value("<p>{recruitment_name} 안내</p>"))
                .andExpect(jsonPath("$.data.active").value(active))
                .andExpect(jsonPath("$.data.createdAt").exists());
    }

    @Test
    @DisplayName("존재하지 않는 메일 템플릿 상세 조회는 not found로 응답한다")
    void 존재하지_않는_메일_템플릿_상세_조회는_not_found로_응답한다() throws Exception {
        // given
        given(mailScenarioService.getScenario(999L)).willThrow(new MailException(MailErrorCode.SCENARIO_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/admin/mails/scenarios/{scenarioId}", 999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("MAIL-1"));
    }

    @Test
    @DisplayName("메일 템플릿 목록을 기본 커서 조건으로 조회한다")
    void 메일_템플릿_목록을_기본_커서_조건으로_조회한다() throws Exception {
        // given
        MailScenarioResponse scenarioResponse = new MailScenarioResponse(
                1L, "테스트 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.ETC,
                "[JECT] {name}", "{name}", true, LocalDateTime.now());
        given(mailScenarioService.searchScenarios(
                any(SearchMailScenarioRequest.class)
        )).willReturn(CursorPageResponse.of(List.of(scenarioResponse), 30, false, null, 1));

        // when & then
        mockMvc.perform(get("/admin/mails/scenarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].id").value(scenarioResponse.id()))
                .andExpect(jsonPath("$.data.content[0].name").value(scenarioResponse.name()))
                .andExpect(jsonPath("$.data.content[0].category").value(scenarioResponse.category().name()))
                .andExpect(jsonPath("$.data.content[0].type").value(scenarioResponse.type().name()))
                .andExpect(jsonPath("$.data.content[0].customVariables").doesNotExist())
                .andExpect(jsonPath("$.data.size").value(30))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));

        ArgumentCaptor<SearchMailScenarioRequest> requestCaptor = ArgumentCaptor.forClass(SearchMailScenarioRequest.class);
        verify(mailScenarioService).searchScenarios(
                requestCaptor.capture()
        );
        assertThat(requestCaptor.getValue().category()).isNull();
        assertThat(requestCaptor.getValue().type()).isNull();
        assertThat(requestCaptor.getValue().cursor()).isNull();
        assertThat(requestCaptor.getValue().getSizeOrDefault()).isEqualTo(30);
    }

    @Test
    @DisplayName("메일 템플릿 목록을 여러 구분과 타입으로 필터링한다")
    void 메일_템플릿_목록을_여러_구분과_타입으로_필터링한다() throws Exception {
        // given
        MailScenarioResponse scenarioResponse = new MailScenarioResponse(
                1L, "테스트 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.REJECT,
                "제목", "본문", true, LocalDateTime.now());
        given(mailScenarioService.searchScenarios(
                any(SearchMailScenarioRequest.class)
        )).willReturn(CursorPageResponse.of(List.of(scenarioResponse), 10, true, 1L, 11));

        // when & then
        mockMvc.perform(get("/admin/mails/scenarios")
                        .param("category", "CLUB_MEMBER", "MAKERS")
                        .param("type", "REJECT", "FIRST_PASS")
                        .param("cursor", "2")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].type").value(MailScenarioType.REJECT.name()))
                .andExpect(jsonPath("$.data.size").value(10))
                .andExpect(jsonPath("$.data.totalCount").value(11))
                .andExpect(jsonPath("$.data.nextCursor").value(1));

        ArgumentCaptor<SearchMailScenarioRequest> requestCaptor = ArgumentCaptor.forClass(SearchMailScenarioRequest.class);
        verify(mailScenarioService).searchScenarios(
                requestCaptor.capture()
        );
        assertThat(requestCaptor.getValue().category())
                .containsExactlyInAnyOrder(MailScenarioCategory.CLUB_MEMBER, MailScenarioCategory.MAKERS);
        assertThat(requestCaptor.getValue().type())
                .containsExactlyInAnyOrder(MailScenarioType.REJECT, MailScenarioType.FIRST_PASS);
        assertThat(requestCaptor.getValue().cursor()).isEqualTo(2L);
        assertThat(requestCaptor.getValue().size()).isEqualTo(10);
    }

    @Test
    @DisplayName("유효하지 않은 커서와 조회 개수는 거부한다")
    void 유효하지_않은_커서와_조회_개수는_거부한다() throws Exception {
        // when & then
        mockMvc.perform(get("/admin/mails/scenarios").param("cursor", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/mails/scenarios").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/mails/scenarios").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("빈 필터 목록으로 조회하면 요청을 거부한다")
    void 빈_필터_목록으로_조회하면_요청을_거부한다() throws Exception {
        // when & then
        mockMvc.perform(get("/admin/mails/scenarios").param("category", ""))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/mails/scenarios").param("type", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("시나리오를 성공적으로 생성한다")
    void createScenario() throws Exception {
        // given
        MailScenarioRequest request = new MailScenarioRequest(
                "새 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.ETC,
                "[JECT] {name}", "{name}", true);
        MailScenarioResponse response = new MailScenarioResponse(
                1L, "새 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.ETC,
                "[JECT] {name}", "{name}", true, LocalDateTime.now());
        given(mailScenarioService.createScenario(any(MailScenarioRequest.class))).willReturn(response);

        // w            hen & then
        mockMvc.perform(post("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("새 시나리오"))
                .andExpect(jsonPath("$.data.scenarioCode").doesNotExist())
                .andExpect(jsonPath("$.data.category").value(MailScenarioCategory.CLUB_MEMBER.name()))
                .andExpect(jsonPath("$.data.type").value(MailScenarioType.ETC.name()));
    }

    @Test
    @DisplayName("시나리오를 성공적으로 수정한다")
    void updateScenario() throws Exception {
        // given
        Long scenarioId = 1L;
        MailScenarioRequest request = new MailScenarioRequest(
                "수정 시나리오", MailScenarioCategory.MAKERS, MailScenarioType.FINAL_PASS,
                "[JECT] {name}", "{name}", false);
        MailScenarioResponse response = new MailScenarioResponse(
                scenarioId, "수정 시나리오", MailScenarioCategory.MAKERS, MailScenarioType.FINAL_PASS,
                "[JECT] {name}", "{name}", false, LocalDateTime.now());
        given(mailScenarioService.updateScenario(eq(scenarioId), any(MailScenarioRequest.class))).willReturn(response);

        // when & then
        mockMvc.perform(put("/admin/mails/scenarios/{scenarioId}", scenarioId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("수정 시나리오"))
                .andExpect(jsonPath("$.data.scenarioCode").doesNotExist())
                .andExpect(jsonPath("$.data.category").value(MailScenarioCategory.MAKERS.name()))
                .andExpect(jsonPath("$.data.type").value(MailScenarioType.FINAL_PASS.name()))
                .andExpect(jsonPath("$.data.customVariables").doesNotExist());
    }

    @Test
    @DisplayName("시나리오를 성공적으로 삭제한다")
    void deleteScenario() throws Exception {
        // when & then
        mockMvc.perform(delete("/admin/mails/scenarios/{scenarioId}", 1L))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("시나리오 변수 목록을 성공적으로 반환한다")
    void getVariablesByScenario() throws Exception {
        // given
        Long scenarioId = 1L;
        MailScenarioVariableResponse response = new MailScenarioVariableResponse(
                scenarioId,
                "일반 구성원 - 예비 합격 통지",
                List.of("name", "recruitment_name")
        );

        given(mailScenarioService.getScenarioVariables(scenarioId)).willReturn(response);

        // when & then
        mockMvc.perform(get("/admin/mails/scenarios/{scenarioId}/variables", scenarioId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scenarioId").value(scenarioId))
                .andExpect(jsonPath("$.data.name").value("일반 구성원 - 예비 합격 통지"))
                .andExpect(jsonPath("$.data.customVariables").doesNotExist())
                .andExpect(jsonPath("$.data.personalVariables[0]").value("name"))
                .andExpect(jsonPath("$.data.personalVariables[1]").value("recruitment_name"));
    }

    @Test
    @DisplayName("지원자 기준으로 메일 미리보기 결과를 반환한다")
    void 지원자_기준으로_메일_미리보기_결과를_반환한다() throws Exception {
        // given
        PreviewMailRequest request = new PreviewMailRequest(
                1L, 20L, "수정 제목", "<p>" + "가".repeat(501) + "</p>");
        MailPreviewResponse response = new MailPreviewResponse(
                1L, 20L, "applicant@ject.kr", "홍길동님 안내", "안내 내용");
        given(mailPreviewService.preview(any(PreviewMailRequest.class))).willReturn(response);

        // when & then
        mockMvc.perform(post("/admin/mails/scenarios/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scenarioId").value(1))
                .andExpect(jsonPath("$.data.applyId").value(20))
                .andExpect(jsonPath("$.data.receiverEmail").value("applicant@ject.kr"))
                .andExpect(jsonPath("$.data.subject").value("홍길동님 안내"))
                .andExpect(jsonPath("$.data.body").value("안내 내용"));

        verify(mailPreviewService).preview(request);
    }

    @Test
    @DisplayName("허용되지 않은 템플릿 변수 사용 시 400 Bad Request를 반환한다")
    void createScenario_unsupportedTemplateVariable() throws Exception {
        MailScenarioRequest request = new MailScenarioRequest(
                "새 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.ETC,
                "[JECT] {UNKNOWN}", "{name}", true);
        given(mailScenarioService.createScenario(any(MailScenarioRequest.class)))
                .willThrow(new MailException(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE)); // MAIL-3, BAD_REQUEST

        mockMvc.perform(post("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("MAIL-3"));
    }

    @Test
    @DisplayName("잘못된 템플릿 문법 사용 시 400 Bad Request를 반환한다")
    void createScenario_invalidTemplateSyntax() throws Exception {
        MailScenarioRequest request = new MailScenarioRequest(
                "새 시나리오", MailScenarioCategory.CLUB_MEMBER, MailScenarioType.ETC,
                "[JECT] {UNCLOSED", "{name}", true);
        given(mailScenarioService.createScenario(any(MailScenarioRequest.class)))
                .willThrow(new MailException(MailErrorCode.INVALID_TEMPLATE_SYNTAX)); // MAIL-2, BAD_REQUEST

        mockMvc.perform(post("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("MAIL-2"));
    }
    @Test
    @DisplayName("메일 템플릿 다건 삭제 후 삭제 개수를 반환한다")
    void 메일_템플릿_다건_삭제_후_삭제_개수를_반환한다() throws Exception {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L, 2L));
        given(mailScenarioService.deleteScenarios(request)).willReturn(2);

        // when & then
        mockMvc.perform(delete("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(2));
        verify(mailScenarioService).deleteScenarios(request);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"scenarioIds\":null}", "{\"scenarioIds\":[]}", "{\"scenarioIds\":[null]}"})
    @DisplayName("삭제 대상 목록이나 ID가 비어 있으면 요청을 거부한다")
    void 삭제_대상_목록이나_ID가_비어_있으면_요청을_거부한다(String request) throws Exception {
        // when & then
        mockMvc.perform(delete("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("GLOBAL-15"));
    }

    @Test
    @DisplayName("중복된 메일 템플릿 ID는 요청을 거부한다")
    void 중복된_메일_템플릿_ID는_요청을_거부한다() throws Exception {
        // given
        var request = new DeleteMailScenariosRequest(List.of(1L, 1L));
        given(mailScenarioService.deleteScenarios(request))
                .willThrow(new MailException(MailErrorCode.DUPLICATE_SCENARIO_ID));

        // when & then
        mockMvc.perform(delete("/admin/mails/scenarios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("MAIL-24"));
    }

    @ParameterizedTest
    @MethodSource("invalidTemplateLengths")
    @DisplayName("글자 수 제한을 벗어나면 템플릿 생성과 수정을 거부한다")
    void 글자_수_제한을_벗어나면_템플릿_생성과_수정을_거부한다(String name, String subject, String body) throws Exception {
        // given
        var request = new MailScenarioRequest(name, MailScenarioCategory.GENERAL, MailScenarioType.ETC,
                subject, body, true);
        String content = objectMapper.writeValueAsString(request);

        // when & then
        mockMvc.perform(post("/admin/mails/scenarios").contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/admin/mails/scenarios/{scenarioId}", 1L).contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @MethodSource("invalidContentOverrides")
    @DisplayName("수정한 제목이나 본문이 올바르지 않으면 미리보기를 거부한다")
    void 수정한_제목이나_본문이_올바르지_않으면_미리보기를_거부한다(String subject, String body) throws Exception {
        // given
        var request = new PreviewMailRequest(1L, 20L, subject, body);

        // when & then
        mockMvc.perform(post("/admin/mails/scenarios/preview").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    private static Stream<Arguments> invalidContentOverrides() {
        return Stream.of(
                Arguments.of("가", "본문"),
                Arguments.of("가".repeat(51), "본문"),
                Arguments.of("  ", "본문"),
                Arguments.of("제목", ""),
                Arguments.of("제목", " \n\t"));
    }

    private static Stream<Arguments> invalidTemplateLengths() {
        return Stream.of(
                Arguments.of("가", "제목", "본문"),
                Arguments.of("가" + " ".repeat(30), "제목", "본문"),
                Arguments.of("안내", "가", "본문"),
                Arguments.of("안내", "가" + " ".repeat(50), "본문"),
                Arguments.of("안내", "제목", "<p>" + "가".repeat(501) + "</p>"),
                Arguments.of("안내", "제목", "<p>" + "가".repeat(500) + " </p>"),
                Arguments.of("안내", "제목", "<p>" + "가".repeat(500) + "&nbsp;</p>"),
                Arguments.of("안내", "제목", "<p>" + "가".repeat(500) + "<br></p>")
        );
    }

    @ParameterizedTest
    @MethodSource("validTemplateLengths")
    @DisplayName("서식을 제외한 공백 포함 경계값은 템플릿 생성과 수정을 허용한다")
    void 서식을_제외한_공백_포함_경계값은_템플릿_생성과_수정을_허용한다(String name, String subject, String body) throws Exception {
        // given
        var request = new MailScenarioRequest(name, MailScenarioCategory.GENERAL, MailScenarioType.ETC,
                subject, body, true);
        String content = objectMapper.writeValueAsString(request);

        // when & then
        mockMvc.perform(post("/admin/mails/scenarios").contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isCreated());
        mockMvc.perform(put("/admin/mails/scenarios/{scenarioId}", 1L).contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isOk());
        verify(mailScenarioService).createScenario(request);
        verify(mailScenarioService).updateScenario(1L, request);
    }

    private static Stream<Arguments> validTemplateLengths() {
        String body = "<p><strong>" + "가".repeat(494) + "</strong>  &nbsp;&amp;<br>나</p>";
        return Stream.of(
                Arguments.of("가 ", "가 ", body),
                Arguments.of("가" + " ".repeat(29), "가" + " ".repeat(49), body),
                Arguments.of("안내", "{recruitment_name}", "<p>{name}님 안내</p>")
        );
    }

}
