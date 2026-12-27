package org.ject.support.admin.mail.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import java.util.List;
import java.util.Optional;
import org.ject.support.admin.mail.domain.MailScenario;
import org.ject.support.admin.mail.domain.MailScenarioRepository;
import org.ject.support.admin.mail.domain.MailScenarioType;
import org.ject.support.admin.mail.dto.SendMailDispatchRequest;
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
import org.ject.support.domain.recruit.exception.RecruitErrorCode;
import org.ject.support.domain.recruit.exception.RecruitException;
import org.ject.support.domain.recruit.repository.RecruitRepository;
import org.ject.support.base.UnitTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;

class MailDispatchPreparationServiceTest extends UnitTestSupport {

    @Mock
    private MailScenarioRepository mailScenarioRepository;

    @Mock
    private RecruitRepository recruitRepository;

    @Mock
    private ApplyRepository applyRepository;

    private MailDispatchPreparationService mailDispatchPreparationService;

    @BeforeEach
    void setUp() {
        MailTemplateRenderService renderService = new MailTemplateRenderService(
                new MailTemplateEngine(), new MailTemplateValidator());
        mailDispatchPreparationService = new MailDispatchPreparationService(
                mailScenarioRepository, recruitRepository, applyRepository, renderService);
    }

    @Test
    @DisplayName("수신자의 시스템 변수를 치환한 발송 계획을 생성한다")
    void 수신자의_시스템_변수를_치환한_발송_계획을_생성한다() {
        // given
        MailScenario scenario = scenario("{name}", "{recruitment_name} 지원자 {name}님 안녕하세요");
        Apply apply = apply(20L, 2L, "applicant@ject.kr", "홍길동");
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L), ApplyStatus.SUBMITTED)).willReturn(List.of(apply));

        // when
        MailDispatchPlan plan = mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), "  {name}  ", null),
                3L,
                "dispatch-key");

        // then
        assertThat(plan.scenarioId()).isEqualTo(1L);
        assertThat(plan.recruitId()).isEqualTo(2L);
        assertThat(plan.requestedByAdminId()).isEqualTo(3L);
        assertThat(plan.idempotencyKey()).isEqualTo("dispatch-key");
        assertThat(plan.subjectTemplate()).isEqualTo("  {name}  ");
        assertThat(plan.scenarioTypeSnapshot()).isEqualTo(MailScenarioType.ETC);
        assertThat(plan.targets()).singleElement().satisfies(target -> {
            assertThat(target.applyId()).isEqualTo(20L);
            assertThat(target.email()).isEqualTo("applicant@ject.kr");
            assertThat(target.subject()).isEqualTo("홍길동");
            assertThat(target.body()).isEqualTo("젝트 모집 지원자 홍길동님 안녕하세요");
        });
    }

    @Test
    @DisplayName("중복된 지원 ID가 있으면 발송 계획을 생성하지 않는다")
    void 중복된_지원_ID가_있으면_발송_계획을_생성하지_않는다() {
        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L, 20L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(ApplyException.class)
                .extracting("errorCode")
                .isEqualTo(ApplyErrorCode.DUPLICATE_APPLY_ID);
    }

    @Test
    @DisplayName("존재하지 않는 모집 공고면 발송 계획을 생성하지 않는다")
    void 존재하지_않는_모집_공고면_발송_계획을_생성하지_않는다() {
        // given
        given(recruitRepository.existsById(2L)).willReturn(false);

        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(RecruitException.class)
                .extracting("errorCode")
                .isEqualTo(RecruitErrorCode.NOT_FOUND_RECRUIT);
    }

    @Test
    @DisplayName("다른 모집 공고의 지원이 포함되면 발송 계획을 생성하지 않는다")
    void 다른_모집_공고의_지원이_포함되면_발송_계획을_생성하지_않는다() {
        // given
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L), ApplyStatus.SUBMITTED)).willReturn(List.of(apply(20L, 99L,
                "applicant@ject.kr", "홍길동")));

        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INVALID_DISPATCH_TARGETS);
    }

    @Test
    @DisplayName("비활성 시나리오면 발송 계획을 생성하지 않는다")
    void 비활성_시나리오면_발송_계획을_생성하지_않는다() {
        // given
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(
                MailScenario.builder()
                        .name("비활성")
                        .subjectTemplate("제목")
                        .bodyTemplate("본문")
                        .active(false)
                        .build()));

        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INACTIVE_SCENARIO);
    }

    @Test
    @DisplayName("치환 전 제목이 공백을 포함해 2자 미만이면 발송 계획을 생성하지 않는다")
    void 치환_전_제목이_공백을_포함해_2자_미만이면_발송_계획을_생성하지_않는다() {
        // given
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);


        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), "?", null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INVALID_SUBJECT);
    }

    @Test
    @DisplayName("치환 전 제목이 공백을 포함해 50자를 초과하면 발송 계획을 생성하지 않는다")
    void 치환_전_제목이_공백을_포함해_50자를_초과하면_발송_계획을_생성하지_않는다() {
        // given
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);


        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), "가".repeat(51), null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INVALID_SUBJECT);
    }

    @Test
    @DisplayName("제목은 공백을 포함해 50자까지 허용한다")
    void 제목은_공백을_포함해_50자까지_허용한다() {
        // given
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L), ApplyStatus.SUBMITTED)).willReturn(List.of(apply(20L, 2L,
                "applicant@ject.kr", "홍길동")));

        // when
        MailDispatchPlan plan = mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), "가 ".repeat(25), null),
                3L,
                "dispatch-key");

        // then
        assertThat(plan.targets()).singleElement()
                .extracting(MailDispatchPlan.Target::subject)
                .isEqualTo("가 ".repeat(25).trim());
    }

    @Test
    @DisplayName("요청한 지원 일부가 조회되지 않으면 전체 발송 계획을 거부한다")
    void 요청한_지원_일부가_조회되지_않으면_전체_발송_계획을_거부한다() {
        // given
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L, 21L), ApplyStatus.SUBMITTED))
                .willReturn(List.of(apply(20L, 2L, "first@ject.kr", "홍길동")));

        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L, 21L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.INVALID_DISPATCH_TARGETS);
    }

    @Test
    @DisplayName("마지막 대상의 시스템 변수가 미해결이면 전체 발송 계획을 거부한다")
    void 마지막_대상의_시스템_변수가_미해결이면_전체_발송_계획을_거부한다() {
        // given
        given(mailScenarioRepository.findById(1L))
                .willReturn(Optional.of(scenario("안내 제목", "안녕하세요 {name}")));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L, 21L), ApplyStatus.SUBMITTED))
                .willReturn(List.of(
                        apply(20L, 2L, "first@ject.kr", "홍길동"),
                        apply(21L, 2L, "second@ject.kr", null)));

        // when & then
        assertThatThrownBy(() -> mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L, 21L), null, null),
                3L,
                "dispatch-key"))
                .isInstanceOf(MailException.class)
                .extracting("errorCode")
                .isEqualTo(MailErrorCode.UNRESOLVED_TEMPLATE_VARIABLE);
    }

    @ParameterizedTest
    @CsvSource({"false, false", "true, false", "false, true", "true, true"})
    @DisplayName("수정한 제목과 본문을 미리보기와 발송에 동일하게 적용하고 원본은 유지한다")
    void 수정한_제목과_본문을_미리보기와_발송에_동일하게_적용하고_원본은_유지한다(
            boolean editSubject, boolean editBody) {
        // given
        MailScenario scenario = scenario("원본 {name}", "<p>원본 {recruitment_name}</p>");
        Apply apply = apply(20L, 2L, "applicant@ject.kr", "홍길동");
        String subject = editSubject ? "수정 {name}" : null;
        String body = editBody
                ? "<header>머리글</header><p>{name}님 " + "가".repeat(501) + " {recruitment_name}</p><footer>바닥글</footer>"
                : null;
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                List.of(20L), ApplyStatus.SUBMITTED)).willReturn(List.of(apply));
        given(applyRepository.findByIdAndStatusWithApplicant(20L, ApplyStatus.SUBMITTED)).willReturn(Optional.of(apply));
        MailPreviewService previewService = new MailPreviewService(mailScenarioRepository, applyRepository,
                new MailTemplateRenderService(new MailTemplateEngine(), new MailTemplateValidator()));

        // when
        var preview = previewService.preview(new PreviewMailRequest(1L, 20L, subject, body));
        MailDispatchPlan plan = mailDispatchPreparationService.prepare(
                new SendMailDispatchRequest(2L, 1L, List.of(20L), subject, body), 3L, "dispatch-key");

        // then
        String expectedSubject = editSubject ? subject : scenario.getSubjectTemplate();
        String expectedBody = editBody ? body : scenario.getBodyTemplate();
        assertThat(plan.subjectTemplate()).isEqualTo(expectedSubject);
        assertThat(plan.bodyTemplate()).isEqualTo(expectedBody);
        assertThat(plan.targets()).singleElement().satisfies(target -> {
            assertThat(target.subject()).isEqualTo(preview.subject()).isEqualTo(expectedSubject.replace("{name}", "홍길동"));
            assertThat(target.body()).isEqualTo(preview.body())
                    .isEqualTo(expectedBody.replace("{name}", "홍길동").replace("{recruitment_name}", "젝트 모집"));
        });
        assertThat(scenario.getSubjectTemplate()).isEqualTo("원본 {name}");
        assertThat(scenario.getBodyTemplate()).isEqualTo("<p>원본 {recruitment_name}</p>");
    }

    @ParameterizedTest
    @CsvSource({"PASSED, PASSED", "FAILED, FAILED", "PASSED, FAILED", "FIRST_PASSED, FIRST_PASSED", "FIRST_PASSED, PASSED"})
    @DisplayName("선정 결과가 같은 수신자들만 발송 계획을 생성한다")
    void 선정_결과가_같은_수신자들만_발송_계획을_생성한다(SelectionResult firstResult, SelectionResult secondResult) {
        // given
        Apply first = apply(20L, 2L, "first@ject.kr", "첫 수신자");
        Apply second = apply(21L, 2L, "second@ject.kr", "둘째 수신자");
        first.decideSelectionResult(firstResult, null);
        second.decideSelectionResult(secondResult, null);
        var request = new SendMailDispatchRequest(2L, 1L, List.of(20L, 21L), null, null);
        given(mailScenarioRepository.findById(1L)).willReturn(Optional.of(scenario("제목", "본문")));
        given(recruitRepository.existsById(2L)).willReturn(true);
        given(applyRepository.findAllByIdAndStatusWithApplicantRecruitAndForm(
                request.applyIds(), ApplyStatus.SUBMITTED)).willReturn(List.of(first, second));

        // when & then
        if (firstResult == secondResult) {
            assertThat(mailDispatchPreparationService.prepare(request, 3L, "dispatch-key").targets())
                    .hasSize(2).allSatisfy(target -> assertThat(target.selectionResultSnapshot()).isEqualTo(firstResult.name()));
        } else {
            assertThatThrownBy(() -> mailDispatchPreparationService.prepare(request, 3L, "dispatch-key"))
                    .isInstanceOf(MailException.class)
                    .extracting("errorCode").isEqualTo(MailErrorCode.INVALID_DISPATCH_SELECTION_RESULTS);
        }
    }

    private MailScenario scenario(String subject, String body) {
        return MailScenario.builder()
                .name("발송 시나리오")
                .type(MailScenarioType.ETC)
                .subjectTemplate(subject)
                .bodyTemplate(body)
                .active(true)
                .build();
    }

    private Apply apply(Long id, Long recruitId, String email, String name) {
        return Apply.builder()
                .id(id)
                .applicant(Applicant.builder().email(email).name(name).build())
                .recruit(Recruit.builder()
                        .id(recruitId)
                        .title("젝트 모집")
                        .semester(Semester.builder().name("10기").build())
                        .build())
                .applicationForm(ApplicationForm.builder().build())
                .status(ApplyStatus.SUBMITTED)
                .selectionResult(SelectionResult.PASSED)
                .build();
    }
}
