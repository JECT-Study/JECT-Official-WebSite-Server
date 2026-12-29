package org.ject.support.admin.mail.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.recruit.domain.RecruitType;
import org.ject.support.admin.mail.domain.MailDispatchTargetStatus;
import org.ject.support.admin.mail.dto.MailDispatchJobResponse;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;
import org.ject.support.admin.mail.dto.MailDispatchResponse;
import org.ject.support.admin.mail.dto.MailDispatchTargetResponse;
import org.ject.support.admin.mail.dto.ScheduleMailDispatchRequest;
import org.ject.support.admin.mail.dto.SendMailDispatchRequest;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.admin.mail.service.MailDispatchCancellationService;
import org.ject.support.admin.mail.service.MailDispatchQueryService;
import org.ject.support.admin.mail.service.MailDispatchUseCase;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.data.PageResponse;
import org.ject.support.common.response.CursorPageResponse;
import org.ject.support.common.exception.GlobalExceptionHandler;
import org.ject.support.common.response.ObjectMapperConfig;
import org.ject.support.common.response.ResponseWrapper;
import org.ject.support.common.security.AuthenticatedApplicantIdResolver;
import org.ject.support.common.security.CustomUserDetails;
import org.ject.support.domain.member.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminMailDispatchControllerTest extends UnitTestSupport {

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapperConfig().objectMapper();

    @Mock
    private MailDispatchUseCase mailDispatchUseCase;

    @Mock
    private MailDispatchQueryService mailDispatchQueryService;

    @Mock
    private MailDispatchCancellationService mailDispatchCancellationService;

    @InjectMocks
    private AdminMailDispatchController adminMailDispatchController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminMailDispatchController)
                .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
                .setCustomArgumentResolvers(
                        new AuthenticatedApplicantIdResolver(),
                        new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new GlobalExceptionHandler(), new ResponseWrapper())
                .build();
        setAuthentication();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("메일 발송 요청을 받아 결과를 반환한다")
    void 메일_발송_요청을_받아_결과를_반환한다() throws Exception {
        // given
        SendMailDispatchRequest request = new SendMailDispatchRequest(
                2L, 1L, List.of(10L), "수정 제목", "<p>" + "가".repeat(501) + "</p>");
        MailDispatchResponse response = new MailDispatchResponse(
                100L, MailDispatchJobStatus.COMPLETED, 1, 0, 1, 0, 0);
        given(mailDispatchUseCase.sendMail(
                any(SendMailDispatchRequest.class), eq(50L), eq("dispatch-key"))).willReturn(response);

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.dispatchJobId").value(100))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.successCount").value(1));

        verify(mailDispatchUseCase).sendMail(request, 50L, "dispatch-key");
    }

    @Test
    @DisplayName("예약 요청을 받아 SCHEDULED 작업을 생성한다")
    void 예약_요청을_받아_SCHEDULED_작업을_생성한다() throws Exception {
        // given
        ScheduleMailDispatchRequest request = new ScheduleMailDispatchRequest(
                2L, 1L, List.of(10L), "안내 메일", "<p>" + "가".repeat(501) + "</p>",
                OffsetDateTime.parse("2026-10-07T10:00:00+09:00"));
        MailDispatchResponse response = new MailDispatchResponse(
                100L, MailDispatchJobStatus.SCHEDULED, 1, 0, 0, 0, 0);
        given(mailDispatchUseCase.scheduleMail(
                any(ScheduleMailDispatchRequest.class), eq(50L), eq("scheduled-key")))
                .willReturn(response);

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.dispatchJobId").value(100))
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.targetCount").value(1))
                .andExpect(jsonPath("$.data.scheduledAt").doesNotExist());

        ArgumentCaptor<ScheduleMailDispatchRequest> requestCaptor =
                ArgumentCaptor.forClass(ScheduleMailDispatchRequest.class);
        verify(mailDispatchUseCase).scheduleMail(requestCaptor.capture(), eq(50L), eq("scheduled-key"));
        assertThat(requestCaptor.getValue())
                .usingRecursiveComparison()
                .ignoringFields("scheduledAt")
                .isEqualTo(request);
        assertThat(requestCaptor.getValue().scheduledAt().toInstant())
                .isEqualTo(request.scheduledAt().toInstant());
    }

    @Test
    @DisplayName("관리자 본인의 예약 발송 작업을 취소한다")
    void 관리자_본인의_예약_발송_작업을_취소한다() throws Exception {
        // given
        given(mailDispatchCancellationService.cancelMail(50L, 100L))
                .willReturn(new MailDispatchResponse(100L, MailDispatchJobStatus.CANCELLED, 1, 0, 0, 0, 0));

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches/{dispatchJobId}/cancel", 100L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dispatchJobId").value(100))
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        verify(mailDispatchCancellationService).cancelMail(50L, 100L);
    }

    @Test
    @DisplayName("취소할 수 없는 발송 작업은 MAIL-23으로 응답한다")
    void 취소할_수_없는_발송_작업은_MAIL_23으로_응답한다() throws Exception {
        // given
        given(mailDispatchCancellationService.cancelMail(50L, 100L))
                .willThrow(new MailException(MailErrorCode.DISPATCH_CANCELLATION_NOT_ALLOWED));

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches/{dispatchJobId}/cancel", 100L))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value("MAIL-23"));
    }

    @Test
    @DisplayName("예약 시각이 없으면 요청을 거부한다")
    void 예약_시각이_없으면_요청을_거부한다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content("""
                                {"recruitId":2,"scenarioId":1,"applyIds":[10]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("과거 예약 시각을 서비스 오류 MAIL-22로 거부한다")
    void 과거_예약_시각을_서비스_오류_MAIL_22로_거부한다() throws Exception {
        // given
        ScheduleMailDispatchRequest request = new ScheduleMailDispatchRequest(
                2L, 1L, List.of(10L), null, null, OffsetDateTime.parse("2026-10-05T10:00:00+09:00"));
        given(mailDispatchUseCase.scheduleMail(
                any(ScheduleMailDispatchRequest.class), eq(50L), eq("scheduled-key")))
                .willThrow(new MailException(MailErrorCode.INVALID_SCHEDULED_AT));

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value("MAIL-22"));

        ArgumentCaptor<ScheduleMailDispatchRequest> requestCaptor =
                ArgumentCaptor.forClass(ScheduleMailDispatchRequest.class);
        verify(mailDispatchUseCase).scheduleMail(requestCaptor.capture(), eq(50L), eq("scheduled-key"));
        assertThat(requestCaptor.getValue())
                .usingRecursiveComparison()
                .ignoringFields("scheduledAt")
                .isEqualTo(request);
        assertThat(requestCaptor.getValue().scheduledAt().toInstant())
                .isEqualTo(request.scheduledAt().toInstant());
    }

    @Test
    @DisplayName("전체 관리자의 발송 작업 목록을 기본 페이지로 최신순 조회한다")
    void 전체_관리자의_발송_작업_목록을_기본_페이지로_최신순_조회한다() throws Exception {
        // given
        LocalDateTime requestedAt = LocalDateTime.of(2026, 9, 22, 12, 0);
        MailDispatchJobResponse response = new MailDispatchJobResponse(
                100L, 1L, 2L, 51L, MailDispatchJobStatus.COMPLETED,
                2, 0, 2, 0, 0, requestedAt, requestedAt, requestedAt, null, 0,
                "홍길동님 안내", "홍길동", RecruitType.SEMESTER, SelectionResult.PASSED, "등록관리자");
        given(mailDispatchQueryService.searchJobs(eq(new MailDispatchJobSearchCondition(null, null, null, null))))
                .willReturn(CursorPageResponse.of(List.of(response), 30, false, null, 1));

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].dispatchJobId").value(100))
                .andExpect(jsonPath("$.data.content[0].requestedByAdminId").value(51))
                .andExpect(jsonPath("$.data.content[0].subject").value("홍길동님 안내"))
                .andExpect(jsonPath("$.data.content[0].representativeRecipientName").value("홍길동"))
                .andExpect(jsonPath("$.data.content[0].recruitType").value("SEMESTER"))
                .andExpect(jsonPath("$.data.content[0].selectionResult").value("PASSED"))
                .andExpect(jsonPath("$.data.content[0].requestedByAdminName").value("등록관리자"))
                .andExpect(jsonPath("$.data.content[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.size").value(30))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    @DisplayName("모집 공고와 작업 상태 및 명시적 커서 조건으로 발송 작업을 조회한다")
    void 모집_공고와_작업_상태_및_명시적_커서_조건으로_발송_작업을_조회한다() throws Exception {
        // given
        LocalDateTime requestedAt = LocalDateTime.of(2026, 9, 22, 12, 0);
        MailDispatchJobResponse response = new MailDispatchJobResponse(
                101L, 1L, 2L, 50L, MailDispatchJobStatus.COMPLETED,
                2, 0, 2, 0, 0, requestedAt, requestedAt, requestedAt, null);
        given(mailDispatchQueryService.searchJobs(eq(new MailDispatchJobSearchCondition(2L, MailDispatchJobStatus.COMPLETED, 102L, 2))))
                .willReturn(CursorPageResponse.of(List.of(response), 2, true, 101L, 3));

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches")
                        .queryParam("recruitId", "2")
                        .queryParam("status", "COMPLETED")
                        .queryParam("cursor", "102")
                        .queryParam("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].dispatchJobId").value(101))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalCount").value(3))
                .andExpect(jsonPath("$.data.nextCursor").value(101));
    }

    @Test
    @DisplayName("유효하지 않은 커서와 조회 개수는 거부한다")
    void 유효하지_않은_커서와_조회_개수는_거부한다() throws Exception {
        // when & then
        mockMvc.perform(get("/admin/mails/dispatches").param("cursor", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/mails/dispatches").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/admin/mails/dispatches").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("전체 관리자의 발송 작업 상세를 조회한다")
    void 전체_관리자의_발송_작업_상세를_조회한다() throws Exception {
        // given
        LocalDateTime requestedAt = LocalDateTime.of(2026, 9, 22, 12, 0);
        MailDispatchJobResponse response = new MailDispatchJobResponse(
                100L, 1L, 2L, 50L, MailDispatchJobStatus.COMPLETED,
                2, 0, 2, 0, 0, requestedAt, requestedAt, requestedAt, null);
        given(mailDispatchQueryService.getJob(eq(100L))).willReturn(response);

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 100L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dispatchJobId").value(100))
                .andExpect(jsonPath("$.data.recruitId").value(2))
                .andExpect(jsonPath("$.data.requestedByAdminId").value(50))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.successCount").value(2));
    }

    @Test
    @DisplayName("예약 시각을 발송 작업 상세에서 조회한다")
    void 예약_시각을_발송_작업_상세에서_조회한다() throws Exception {
        // given
        LocalDateTime requestedAt = LocalDateTime.of(2026, 10, 6, 12, 0);
        Instant scheduledAt = Instant.parse("2026-10-07T01:00:00Z");
        MailDispatchJobResponse response = new MailDispatchJobResponse(
                100L, 1L, 2L, 50L, MailDispatchJobStatus.SCHEDULED,
                1, 0, 0, 0, 0, requestedAt, null, null, scheduledAt);
        given(mailDispatchQueryService.getJob(eq(100L))).willReturn(response);

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 100L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.data.scheduledAt").value("2026-10-07T01:00:00Z"));
    }

    @Test
    @DisplayName("발송 작업의 수신자별 결과를 상태와 페이지 조건으로 조회한다")
    void 발송_작업의_수신자별_결과를_상태와_페이지_조건으로_조회한다() throws Exception {
        // given
        LocalDateTime sentAt = LocalDateTime.of(2026, 9, 22, 12, 1);
        MailDispatchTargetResponse response = new MailDispatchTargetResponse(
                1L, 10L, "applicant@ject.kr", MailDispatchTargetStatus.SENT, sentAt, null, 2, null, null);
        given(mailDispatchQueryService.searchTargets(eq(100L), eq(MailDispatchTargetStatus.SENT), any()))
                .willReturn(PageResponse.from(List.of(response), PageRequest.of(0, 1), 1));

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}/targets", 100L)
                        .queryParam("status", "SENT")
                        .queryParam("page", "0")
                        .queryParam("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].targetId").value(1))
                .andExpect(jsonPath("$.data.content[0].applyId").value(10))
                .andExpect(jsonPath("$.data.content[0].email").value("applicant@ject.kr"))
                .andExpect(jsonPath("$.data.content[0].status").value("SENT"))
                .andExpect(jsonPath("$.data.content[0].attemptCount").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void 재시도_대기_정보를_기존_수신자_결과_응답으로_제공한다() throws Exception {
        // given
        LocalDateTime nextAttemptAt = LocalDateTime.of(2026, 10, 4, 12, 0, 30);
        MailDispatchTargetResponse response = new MailDispatchTargetResponse(
                1L, 10L, "applicant@ject.kr", MailDispatchTargetStatus.PENDING, null, null,
                1, nextAttemptAt, "TOO_MANY_EMAIL_REQUESTS");
        given(mailDispatchQueryService.searchTargets(eq(100L), eq(MailDispatchTargetStatus.PENDING), any()))
                .willReturn(PageResponse.from(List.of(response), PageRequest.of(0, 10), 1));

        // when, then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}/targets", 100L)
                        .queryParam("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].attemptCount").value(1))
                .andExpect(jsonPath("$.data.content[0].nextAttemptAt").value("2026-10-04T12:00:30"))
                .andExpect(jsonPath("$.data.content[0].lastAttemptFailureReason").value("EMAIL-4"))
                .andExpect(jsonPath("$.data.content[0].failureReason").isEmpty())
                .andExpect(jsonPath("$.data.content[0].body").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].claimToken").doesNotExist());
    }

    @Test
    @DisplayName("존재하지 않는 발송 작업 상세 조회를 not found로 응답한다")
    void 존재하지_않는_발송_작업_상세_조회를_not_found로_응답한다() throws Exception {
        // given
        given(mailDispatchQueryService.getJob(999L))
                .willThrow(new MailException(MailErrorCode.DISPATCH_JOB_NOT_FOUND));

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 999L))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Idempotency-Key가 없으면 메일 발송 요청을 거부한다")
    void Idempotency_Key가_없으면_메일_발송_요청을_거부한다() throws Exception {
        // given
        SendMailDispatchRequest request = new SendMailDispatchRequest(
                2L, 1L, List.of(10L), null, null);

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("발송 대상이 501개면 요청을 거부한다")
    void 발송_대상이_501개면_요청을_거부한다() throws Exception {
        // given
        SendMailDispatchRequest request = new SendMailDispatchRequest(
                2L, 1L, java.util.stream.LongStream.rangeClosed(1, 501).boxed().toList(), null, null);

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key")
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 격리된_발송_작업의_상태와_불확실_건수를_응답한다() throws Exception {
        // given
        LocalDateTime requestedAt = LocalDateTime.of(2026, 10, 2, 12, 0);
        MailDispatchJobResponse response = new MailDispatchJobResponse(
                100L, 1L, 2L, 50L, MailDispatchJobStatus.UNKNOWN,
                2, 0, 1, 0, 1, requestedAt, requestedAt, requestedAt, null);
        given(mailDispatchQueryService.getJob(eq(100L))).willReturn(response);

        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 100L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNKNOWN"))
                .andExpect(jsonPath("$.data.unknownCount").value(1))
                .andExpect(jsonPath("$.data.successCount").value(1))
                .andExpect(jsonPath("$.data.processingCount").value(0));
    }

    @ParameterizedTest
    @MethodSource("invalidContentOverrides")
    @DisplayName("수정한 제목이나 본문이 올바르지 않으면 즉시 및 예약 발송을 거부한다")
    void 수정한_제목이나_본문이_올바르지_않으면_즉시_및_예약_발송을_거부한다(String subject, String body) throws Exception {
        // given
        var immediate = new SendMailDispatchRequest(2L, 1L, List.of(10L), subject, body);
        var scheduled = new ScheduleMailDispatchRequest(2L, 1L, List.of(10L), subject, body,
                OffsetDateTime.parse("2099-10-07T10:00:00+09:00"));

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches").contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key").content(objectMapper.writeValueAsString(immediate)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/admin/mails/dispatches/scheduled").contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key").content(objectMapper.writeValueAsString(scheduled)))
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

    private void setAuthentication() {
        CustomUserDetails userDetails = new CustomUserDetails("admin@ject.kr", 50L, Role.ADMIN);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                userDetails, "", userDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
