package org.ject.support.admin.mail.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.util.ReflectionTestUtils.setField;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.util.Optional;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.dto.MailPreviewResponse;
import org.ject.support.admin.mail.dto.PreviewMailRequest;
import org.ject.support.admin.mail.exception.MailErrorCode;
import org.ject.support.admin.mail.exception.MailException;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.apply.domain.ApplicationForm;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.apply.domain.ApplyStatus;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.apply.exception.ApplyErrorCode;
import org.ject.support.domain.apply.exception.ApplyException;
import org.ject.support.domain.apply.repository.ApplyRepository;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.domain.Semester;
import org.ject.support.base.UnitTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;

class MailPreviewServiceTest extends UnitTestSupport {

    private MailPreviewService mailPreviewService;

    @Mock
    private MailScenarioRepository mailScenarioRepository;

    @Mock
    private ApplyRepository applyRepository;

    private final MailTemplateRenderService mailTemplateRenderService = new MailTemplateRenderService(
            new MailTemplateEngine(), new MailTemplateValidator());

    @BeforeEach
    void setUp() {
        mailPreviewService = new MailPreviewService(
                mailScenarioRepository, applyRepository, mailTemplateRenderService);
    }

    @Test
    @DisplayName("지원자 정보로 제목과 본문의 시스템 변수를 치환한다")
    void 지원자_정보로_제목과_본문의_시스템_변수를_치환한다() {
        MailScenario scenario = scenario(
                "  {name} {recruitment_name}  ",
                "{recruitment_name} 지원자 {name}님, 면접 일시: 2026-02-28 10:00",
                true);
        Apply apply = submittedApply(SelectionResult.WAITLISTED, 3);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED))
                .willReturn(Optional.of(apply));

        MailPreviewResponse response = mailPreviewService.preview(new PreviewMailRequest(
                1L,
                20L, null, null));

        assertThat(response.scenarioId()).isEqualTo(1L);
        assertThat(response.applyId()).isEqualTo(20L);
        assertThat(response.receiverEmail()).isEqualTo("applicant@ject.kr");
        assertThat(response.subject()).isEqualTo("홍길동 젝트 모집");
        assertThat(response.body()).isEqualTo("젝트 모집 지원자 홍길동님, 면접 일시: 2026-02-28 10:00");
    }

    @Test
    @DisplayName("치환 전 제목이 공백을 포함해 50자를 초과하면 미리보기를 생성하지 않는다")
    void 치환_전_제목이_공백을_포함해_50자를_초과하면_미리보기를_생성하지_않는다() {
        MailScenario scenario = scenario("가".repeat(51), "본문", true);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED))
                .willReturn(Optional.of(submittedApply(SelectionResult.PASSED, null)));

        assertThatThrownBy(() -> mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null)))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INVALID_SUBJECT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"semester", "waitlistNumber"})
    @DisplayName("기수와 예비번호 변수는 메일 미리보기에서 사용할 수 없다")
    void 기수와_예비번호_변수는_메일_미리보기에서_사용할_수_없다(String variable) {
        MailScenario scenario = scenario("제목", "안내: {" + variable + "}", true);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED))
                .willReturn(Optional.of(submittedApply(SelectionResult.WAITLISTED, 3)));

        assertThatThrownBy(() -> mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null)))
                .isInstanceOf(MailException.class)
                .hasMessageContaining(variable)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE);
    }

    @Test
    @DisplayName("비활성 템플릿은 미리보기할 수 없다")
    void 비활성_템플릿은_미리보기할_수_없다() {
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(
                scenario("제목", "본문", false)));

        assertThatThrownBy(() -> mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null)))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INACTIVE_SCENARIO);
    }

    @Test
    @DisplayName("제출되지 않은 지원은 미리보기할 수 없다")
    void 제출되지_않은_지원은_미리보기할_수_없다() {
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(
                scenario("제목", "본문", true)));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null)))
                .isInstanceOf(ApplyException.class)
                .extracting("errorCode")
                .isEqualTo(ApplyErrorCode.NOT_FOUND_APPLY);
    }

    @Test
    @DisplayName("사용자 변수가 포함된 템플릿은 미리보기할 수 없다")
    void 사용자_변수가_포함된_템플릿은_미리보기할_수_없다() {
        MailScenario scenario = scenario("제목", "{MESSAGE}", true);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED))
                .willReturn(Optional.of(submittedApply(SelectionResult.PASSED, null)));

        assertThatThrownBy(() -> mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null)))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.UNSUPPORTED_TEMPLATE_VARIABLE);
    }

    @Test
    @DisplayName("변수 치환으로 제목과 본문 길이가 늘어나도 미리보기를 생성한다")
    void 변수_치환으로_제목과_본문_길이가_늘어나도_미리보기를_생성한다() {
        // given
        MailScenario scenario = scenario("공고: {recruitment_name}", "{recruitment_name}".repeat(10), true);
        Apply apply = submittedApply(SelectionResult.PASSED, null);
        String title = "가".repeat(100);
        setField(apply.getRecruit(), "title", title);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED)).willReturn(Optional.of(apply));

        // when
        MailPreviewResponse response = mailPreviewService.preview(new PreviewMailRequest(1L, 20L, null, null));

        // then
        assertThat(response.subject()).isEqualTo("공고: " + title);
        assertThat(response.body()).isEqualTo(title.repeat(10));
    }

    private MailScenario scenario(String subject,
                                  String body,
                                  boolean active) {
        return MailScenario.builder()
                .name("미리보기 템플릿")
                .subjectTemplate(subject)
                .bodyTemplate(body)
                .active(active)
                .build();
    }

    private Apply submittedApply(SelectionResult selectionResult, Integer waitlistNumber) {
        return Apply.builder()
                .id(20L)
                .applicant(Applicant.builder()
                        .name("홍길동")
                        .email("applicant@ject.kr")
                        .build())
                .recruit(Recruit.builder()
                        .title("젝트 모집")
                        .semester(Semester.builder().name("10기").build())
                        .build())
                .applicationForm(ApplicationForm.builder().build())
                .status(ApplyStatus.SUBMITTED)
                .selectionResult(selectionResult)
                .waitlistNumber(waitlistNumber)
                .build();
    }
}
