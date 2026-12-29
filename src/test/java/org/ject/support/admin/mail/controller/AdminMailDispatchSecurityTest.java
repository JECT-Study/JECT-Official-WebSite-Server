package org.ject.support.admin.mail.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.admin.mail.dto.MailDispatchResponse;
import org.ject.support.admin.mail.service.MailDispatchCancellationService;
import org.ject.support.admin.mail.service.MailDispatchQueryService;
import org.ject.support.admin.mail.service.MailDispatchUseCase;
import org.ject.support.testconfig.ApplicationPeriodTest;
import org.ject.support.testconfig.AuthenticatedUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"spring.data.redis.repositories.enabled=false"})
class AdminMailDispatchSecurityTest extends ApplicationPeriodTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MailDispatchUseCase mailDispatchUseCase;

    @MockitoBean
    private MailDispatchQueryService mailDispatchQueryService;

    @MockitoBean
    private MailDispatchCancellationService mailDispatchCancellationService;

    @Test
    @DisplayName("인증되지 않은 사용자는 단체 메일을 발송할 수 없다")
    void 인증되지_않은_사용자는_단체_메일을_발송할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key")
                        .content(validRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증되지 않은 사용자는 단체 메일을 예약할 수 없다")
    void 인증되지_않은_사용자는_단체_메일을_예약할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content(validScheduledRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증되지 않은 사용자는 발송 작업 목록을 조회할 수 없다")
    void 인증되지_않은_사용자는_발송_작업_목록을_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/admin/mails/dispatches"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증되지 않은 사용자는 예약 발송 작업을 취소할 수 없다")
    void 인증되지_않은_사용자는_예약_발송_작업을_취소할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches/{dispatchJobId}/cancel", 100L))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(mailDispatchCancellationService);
    }

    @Test
    @AuthenticatedUser(isAdmin = false)
    @DisplayName("일반 사용자는 단체 메일을 발송할 수 없다")
    void 일반_사용자는_단체_메일을_발송할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key")
                        .content(validRequest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @AuthenticatedUser(isAdmin = false)
    @DisplayName("관리자가 아닌 사용자는 단체 메일을 예약할 수 없다")
    void 관리자가_아닌_사용자는_단체_메일을_예약할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content(validScheduledRequest()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(mailDispatchUseCase);
    }

    @Test
    @AuthenticatedUser(isAdmin = false)
    @DisplayName("관리자가 아닌 사용자는 예약 발송 작업을 취소할 수 없다")
    void 관리자가_아닌_사용자는_예약_발송_작업을_취소할_수_없다() throws Exception {
        mockMvc.perform(post("/admin/mails/dispatches/{dispatchJobId}/cancel", 100L))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(mailDispatchCancellationService);
    }

    @Test
    @AuthenticatedUser(isAdmin = false)
    @DisplayName("일반 사용자는 발송 작업 목록을 조회할 수 없다")
    void 일반_사용자는_발송_작업_목록을_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/admin/mails/dispatches"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증되지 않은 사용자는 발송 작업 상세를 조회할 수 없다")
    void 인증되지_않은_사용자는_발송_작업_상세를_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 100L))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("인증되지 않은 사용자는 수신자별 발송 결과를 조회할 수 없다")
    void 인증되지_않은_사용자는_수신자별_발송_결과를_조회할_수_없다() throws Exception {
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}/targets", 100L))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @AuthenticatedUser(isAdmin = true)
    @DisplayName("관리자는 단체 메일을 발송할 수 있다")
    void 관리자는_단체_메일을_발송할_수_있다() throws Exception {
        given(mailDispatchUseCase.sendMail(any(), any(), any())).willReturn(
                new MailDispatchResponse(100L, MailDispatchJobStatus.COMPLETED, 1, 0, 1, 0, 0));

        mockMvc.perform(post("/admin/mails/dispatches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "dispatch-key")
                        .content(validRequest()))
                .andExpect(status().isCreated());
    }

    @Test
    @AuthenticatedUser(isAdmin = true)
    @DisplayName("관리자는 단체 메일을 예약할 수 있다")
    void 관리자는_단체_메일을_예약할_수_있다() throws Exception {
        given(mailDispatchUseCase.scheduleMail(any(), any(), any())).willReturn(
                new MailDispatchResponse(100L, MailDispatchJobStatus.SCHEDULED, 1, 0, 0, 0, 0));

        mockMvc.perform(post("/admin/mails/dispatches/scheduled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", "scheduled-key")
                        .content(validScheduledRequest()))
                .andExpect(status().isCreated());
    }

    @Test
    @AuthenticatedUser(isAdmin = true, memberId = 51L)
    @DisplayName("다른 관리자는 발송 작업 상세도 조회할 수 있다")
    void 다른_관리자는_발송_작업_상세도_조회할_수_있다() throws Exception {
        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}", 100L))
                .andExpect(status().isOk());
        verify(mailDispatchQueryService).getJob(100L);
    }

    @Test
    @AuthenticatedUser(isAdmin = true, memberId = 51L)
    @DisplayName("다른 관리자는 발송 작업의 수신자 결과도 조회할 수 있다")
    void 다른_관리자는_발송_작업의_수신자_결과도_조회할_수_있다() throws Exception {
        // when & then
        mockMvc.perform(get("/admin/mails/dispatches/{dispatchJobId}/targets", 100L))
                .andExpect(status().isOk());
        verify(mailDispatchQueryService).searchTargets(eq(100L), eq(null), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "OPERATIONS", "SUPPORTER"})
    @DisplayName("백오피스 관리자는 다른 관리자의 예약 발송도 취소할 수 있다")
    void 백오피스_관리자는_다른_관리자의_예약_발송도_취소할_수_있다(String role) throws Exception {
        // given
        given(mailDispatchCancellationService.cancelMail(100L))
                .willReturn(new MailDispatchResponse(100L, MailDispatchJobStatus.CANCELLED, 1, 0, 0, 0, 0));

        // when & then
        mockMvc.perform(post("/admin/mails/dispatches/{dispatchJobId}/cancel", 100L)
                        .with(user("other-admin").roles(role)))
                .andExpect(status().isOk());
        verify(mailDispatchCancellationService).cancelMail(100L);
    }

    private String validRequest() {
        return "{\"recruitId\":2,\"scenarioId\":1,\"applyIds\":[10]}";
    }

    private String validScheduledRequest() {
        return "{\"recruitId\":2,\"scenarioId\":1,\"applyIds\":[10],"
                + "\"scheduledAt\":\"2026-10-07T10:00:00+09:00\"}";
    }
}
