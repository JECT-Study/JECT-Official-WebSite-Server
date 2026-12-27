package org.ject.support.admin.apply.service;
import org.ject.support.domain.recruit.exception.RecruitErrorCode;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.ject.support.admin.apply.dto.AdminApplyDetailResponse;
import org.ject.support.admin.apply.dto.SubmittedApplyBulkDeleteRequest;
import org.ject.support.admin.apply.dto.SubmittedApplyProjection;
import org.ject.support.admin.apply.dto.SubmittedApplyResponse;
import org.ject.support.admin.apply.dto.SubmittedApplySearchCondition;
import org.ject.support.admin.apply.dto.TempSavedApplyProjection;
import org.ject.support.admin.apply.dto.TempSavedApplyResponse;
import org.ject.support.admin.apply.dto.TempSavedApplySearchCondition;
import org.ject.support.admin.apply.repository.AdminApplyRepository;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.admin.apply.dto.ApplyListResponse;
import org.ject.support.common.util.Map2JsonSerializer;
import org.ject.support.common.util.String2MapSerializer;
import org.ject.support.domain.applicant.dto.DeleteApplicantsRequest;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.service.ApplicantCommandService;
import org.ject.support.domain.apply.domain.ApplicationForm;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.apply.domain.ApplyStatus;
import org.ject.support.domain.apply.domain.Portfolio;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.apply.dto.PortfolioDeletedEvent;
import org.ject.support.admin.apply.dto.AdminApplyPortfolioResponse;
import org.ject.support.admin.apply.dto.ApplyAnswerResponse;
import org.ject.support.domain.member.Region;
import org.ject.support.domain.member.ExperiencePeriod;
import org.ject.support.domain.apply.exception.ApplyErrorCode;
import org.ject.support.domain.apply.exception.ApplyException;
import org.ject.support.domain.apply.service.PortfolioDeletionOutboxService;
import org.ject.support.domain.member.CareerDetails;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.recruit.domain.Question;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.service.RecruitUsecase;
import org.ject.support.domain.recruit.exception.RecruitException;
import org.ject.support.domain.recruit.domain.RecruitType;
import org.ject.support.domain.recruit.domain.Semester;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.context.ApplicationEventPublisher;

class AdminApplyServiceTest extends UnitTestSupport {

    @InjectMocks
    private AdminApplyService adminApplyService;

    @Mock
    private AdminApplyRepository adminApplyRepository;

    @Mock
    private RecruitUsecase recruitUsecase;

    @Mock
    private ApplicantCommandService applicantCommandService;

    @Mock
    private PortfolioDeletionOutboxService portfolioDeletionOutboxService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private Map2JsonSerializer map2JsonSerializer;

    @Mock
    private String2MapSerializer string2MapSerializer;

    private static Apply submittedApply;

    @BeforeEach
    void setUp() {
        var applyId = 1L;
        var member = Applicant.builder()
                .id(1L)
                .name("김젝트")
                .phoneNumber("010-1234-5678")
                .email("test@mail.com")
                .jobFamily(JobFamily.BE)
                .careerDetails(org.ject.support.domain.member.CareerDetails.STUDENT)
                .region(org.ject.support.domain.member.Region.SEOUL)
                .experiencePeriod(org.ject.support.domain.member.ExperiencePeriod.NONE)
                .interestedDomains(new java.util.ArrayList<>(List.of("AI", "Backend")))
                .build();
        var semester = Semester.builder()
                .name("1")
                .build();

        var question1 = Question.builder()
                .sequence(1).title("첫 번째 질문")
                .id(1L)
                .build();
        var question2 = Question.builder()
                .sequence(2).title("두 번째 질문")
                .id(2L)
                .build();

        var recruit = Recruit.builder()
                .id(1L)
                .semester(semester)
                .questions(List.of(question2, question1))
                .recruitType(org.ject.support.domain.recruit.domain.RecruitType.SEMESTER)
                .build();

        submittedApply = Apply.builder()
                .id(applyId)
                .applicant(member)
                .recruit(recruit)
                .status(ApplyStatus.SUBMITTED)
                .note("Test note")
                .applicationForm(ApplicationForm.builder().build())
                .build();
    }

    @Test
    @DisplayName("지원서를 삭제하면 연결된 지원자도 삭제한다")
    void 지원서를_삭제하면_연결된_지원자도_삭제한다() {
        // given
        var applyId = submittedApply.getId();
        submittedApply.getApplicationForm().getPortfolios().add(Portfolio.builder().fileUrl("1.pdf").build());
        given(adminApplyRepository.findAppliesWithApplicant(List.of(applyId)))
                .willReturn(List.of(submittedApply));

        // when
        adminApplyService.deleteApply(applyId);

        // then
        verify(adminApplyRepository).findAppliesWithApplicant(List.of(applyId));
        verify(adminApplyRepository).delete(submittedApply);
        verify(applicantCommandService).deleteApplicant(submittedApply.getApplicant().getId());
        verify(portfolioDeletionOutboxService).createOutboxes(submittedApply.getApplicant().getId(), List.of("1.pdf"));
        verify(eventPublisher).publishEvent(new PortfolioDeletedEvent(List.of("1.pdf")));
    }

    @Test
    void 단건_삭제시_존재하지_않으면_예외_발생() {
        // given
        var applyId = 999L;
        given(adminApplyRepository.findAppliesWithApplicant(List.of(applyId)))
                .willReturn(List.of());

        // expected
        assertThatThrownBy(() -> adminApplyService.deleteApply(applyId))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.NOT_FOUND_APPLY);
    }

    @Test
    @DisplayName("여러 지원서를 삭제하면 연결된 지원자들도 삭제한다")
    void 여러_지원서를_삭제하면_연결된_지원자들도_삭제한다() {
        // given
        List<Long> applyIds = List.of(1L, 2L, 3L);
        var request = new SubmittedApplyBulkDeleteRequest(applyIds);
        List<Apply> applies = applyIds.stream()
                .map(id -> Apply.builder()
                        .id(id)
                        .applicant(Applicant.builder().id(id).build())
                        .recruit(submittedApply.getRecruit())
                        .status(ApplyStatus.SUBMITTED)
                        .applicationForm(ApplicationForm.builder()
                                .portfolios(List.of(Portfolio.builder().fileUrl(id + ".pdf").build()))
                                .build())
                        .build())
                .toList();
        given(adminApplyRepository.findAppliesWithApplicant(applyIds)).willReturn(applies);

        // when
        int deletedCount = adminApplyService.deleteApplies(request);

        // then
        assertThat(deletedCount).isEqualTo(applyIds.size());
        verify(adminApplyRepository).deleteAll(applies);
        verify(applicantCommandService).deleteApplicants(new DeleteApplicantsRequest(java.util.Set.copyOf(applyIds)));
        applyIds.forEach(id -> {
            List<String> fileUrls = List.of(id + ".pdf");
            verify(portfolioDeletionOutboxService).createOutboxes(id, fileUrls);
            verify(eventPublisher).publishEvent(new PortfolioDeletedEvent(fileUrls));
        });
    }

    @Test
    @DisplayName("다건 삭제 시 연결된 지원자 ID는 중복 없이 전달한다")
    void 다건_삭제시_연결된_지원자_ID는_중복없이_전달한다() {
        // given
        List<Long> applyIds = List.of(1L, 2L);
        Applicant applicant = Applicant.builder().id(1L).build();
        List<Apply> applies = applyIds.stream()
                .map(id -> Apply.builder().id(id).applicant(applicant).recruit(submittedApply.getRecruit()).build())
                .toList();
        given(adminApplyRepository.findAppliesWithApplicant(applyIds)).willReturn(applies);

        // when
        adminApplyService.deleteApplies(new SubmittedApplyBulkDeleteRequest(applyIds));

        // then
        verify(applicantCommandService).deleteApplicants(new DeleteApplicantsRequest(java.util.Set.of(1L)));
    }

    @Test
    @DisplayName("다건 삭제 대상이 없으면 지원자를 삭제하지 않는다")
    void 다건_삭제_대상이_없으면_지원자를_삭제하지_않는다() {
        // given
        List<Long> applyIds = List.of(999L);
        given(adminApplyRepository.findAppliesWithApplicant(applyIds)).willReturn(List.of());

        // when
        adminApplyService.deleteApplies(new SubmittedApplyBulkDeleteRequest(applyIds));

        // then
        verifyNoInteractions(applicantCommandService);
        verify(adminApplyRepository, never()).deleteAll(any());
    }

    @Test
    @DisplayName("중복된 지원서 ID로 다건 삭제하면 예외가 발생한다")
    void 중복된_지원서_ID로_다건_삭제하면_예외가_발생한다() {
        // given
        var request = new SubmittedApplyBulkDeleteRequest(List.of(1L, 1L));

        // when & then
        assertThatThrownBy(() -> adminApplyService.deleteApplies(request))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.DUPLICATE_APPLY_ID);
        verifyNoInteractions(adminApplyRepository, applicantCommandService);
    }

    @Test
    @DisplayName("다건 삭제 시 존재하는 지원서만 삭제하고 삭제한 개수를 반환한다")
    void 다건_삭제시_존재하는_지원서만_삭제하고_삭제한_개수를_반환한다() {
        // given
        List<Long> applyIds = List.of(1L, 999L);
        List<Apply> applies = List.of(submittedApply);
        given(adminApplyRepository.findAppliesWithApplicant(applyIds)).willReturn(applies);

        // when
        int deletedCount = adminApplyService.deleteApplies(new SubmittedApplyBulkDeleteRequest(applyIds));

        // then
        assertThat(deletedCount).isEqualTo(1);
        verify(adminApplyRepository).deleteAll(applies);
        verify(applicantCommandService).deleteApplicants(new DeleteApplicantsRequest(java.util.Set.of(1L)));
    }

    @Test
    @DisplayName("제출완료 지원서 목록에 지원자 정보와 선정 정보를 반환한다")
    void 제출완료_지원서_목록에_지원자_정보와_선정_정보를_반환한다() {
        // given
        var condition = new SubmittedApplySearchCondition(1L, null, null, null, 20);
        given(recruitUsecase.getRecruitEntity(1L))
                .willReturn(Recruit.builder().id(1L).title("백엔드 모집").build());
        var projection = new SubmittedApplyProjection(
                1L,
                "김젝트",
                "01012345678",
                CareerDetails.STUDENT,
                SelectionResult.WAITLISTED,
                2,
                "활동 의사 확인 필요");
        given(adminApplyRepository.searchSubmittedApplies(condition, 21))
                .willReturn(List.of(projection));
        given(adminApplyRepository.countSubmittedApplies(condition)).willReturn(1L);

        // when
        ApplyListResponse<SubmittedApplyResponse> result =
                adminApplyService.searchSubmittedApplies(condition);

        // then
        assertThat(result.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(result.content()).singleElement().satisfies(apply -> {
            assertThat(apply.applyId()).isEqualTo(1L);
            assertThat(apply.name()).isEqualTo("김젝트");
            assertThat(apply.phoneNumber()).isEqualTo("01012345678");
            assertThat(apply.careerDetails()).isEqualTo(CareerDetails.STUDENT);
            assertThat(apply.selectionResult()).isEqualTo(SelectionResult.WAITLISTED);
            assertThat(apply.waitlistNumber()).isEqualTo(2);
            assertThat(apply.note()).isEqualTo("활동 의사 확인 필요");
        });
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("제출완료 지원서 조회 결과가 요청 크기보다 많으면 다음 지원서 커서를 반환한다")
    void 제출완료_지원서_조회결과가_요청_크기보다_많으면_다음_지원서_커서를_반환한다() {
        // given
        var condition = new SubmittedApplySearchCondition(1L, null, null, null, 2);
        given(recruitUsecase.getRecruitEntity(1L))
                .willReturn(Recruit.builder().id(1L).title("백엔드 모집").build());
        given(adminApplyRepository.searchSubmittedApplies(condition, 3)).willReturn(List.of(
                submittedProjection(3L),
                submittedProjection(2L),
                submittedProjection(1L)));
        given(adminApplyRepository.countSubmittedApplies(condition)).willReturn(3L);

        // when
        ApplyListResponse<SubmittedApplyResponse> result =
                adminApplyService.searchSubmittedApplies(condition);

        // then
        assertThat(result.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(result.content()).hasSize(2);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);
        assertThat(result.totalCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("임시저장 지원서 목록에 지원자 정보만 반환한다")
    void 임시저장_지원서_목록에_지원자_정보만_반환한다() {
        // given
        var condition = new TempSavedApplySearchCondition(1L, null, null, 20);
        given(recruitUsecase.getRecruitEntity(1L))
                .willReturn(Recruit.builder().id(1L).title("백엔드 모집").build());
        var projection = new TempSavedApplyProjection(
                1L,
                "김젝트",
                "01012345678",
                CareerDetails.EMPLOYEE);
        given(adminApplyRepository.searchTempSavedApplies(condition, 21))
                .willReturn(List.of(projection));
        given(adminApplyRepository.countTempSavedApplies(condition)).willReturn(1L);

        // when
        ApplyListResponse<TempSavedApplyResponse> result =
                adminApplyService.searchTempSavedApplies(condition);

        // then
        assertThat(result.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(result.content()).containsExactly(
                new TempSavedApplyResponse(1L, "김젝트", "01012345678", CareerDetails.EMPLOYEE));
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
        assertThat(result.totalCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("임시저장 지원서 조회 결과가 요청 크기보다 많으면 다음 지원서 커서를 반환한다")
    void 임시저장_지원서_조회결과가_요청_크기보다_많으면_다음_지원서_커서를_반환한다() {
        // given
        var condition = new TempSavedApplySearchCondition(1L, null, null, 2);
        given(recruitUsecase.getRecruitEntity(1L))
                .willReturn(Recruit.builder().id(1L).title("백엔드 모집").build());
        given(adminApplyRepository.searchTempSavedApplies(condition, 3)).willReturn(List.of(
                tempSavedProjection(3L),
                tempSavedProjection(2L),
                tempSavedProjection(1L)));
        given(adminApplyRepository.countTempSavedApplies(condition)).willReturn(3L);

        // when
        ApplyListResponse<TempSavedApplyResponse> result =
                adminApplyService.searchTempSavedApplies(condition);

        // then
        assertThat(result.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(result.content()).hasSize(2);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);
        assertThat(result.totalCount()).isEqualTo(3L);
    }

    @Test
    void 지원서가_없어도_공고_제목과_빈_목록을_반환한다() {
        // given
        var submitted = new SubmittedApplySearchCondition(1L, null, null, null, 20);
        var tempSaved = new TempSavedApplySearchCondition(1L, null, null, 20);
        given(recruitUsecase.getRecruitEntity(1L))
                .willReturn(Recruit.builder().id(1L).title("백엔드 모집").build());
        given(adminApplyRepository.searchSubmittedApplies(submitted, 21)).willReturn(List.of());
        given(adminApplyRepository.searchTempSavedApplies(tempSaved, 21)).willReturn(List.of());

        // when
        var submittedResult = adminApplyService.searchSubmittedApplies(submitted);
        var tempSavedResult = adminApplyService.searchTempSavedApplies(tempSaved);

        // then
        assertThat(submittedResult.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(submittedResult.content()).isEmpty();
        assertThat(submittedResult.totalCount()).isZero();
        assertThat(submittedResult.nextCursor()).isNull();
        assertThat(tempSavedResult.recruitTitle()).isEqualTo("백엔드 모집");
        assertThat(tempSavedResult.content()).isEmpty();
        assertThat(tempSavedResult.totalCount()).isZero();
        assertThat(tempSavedResult.nextCursor()).isNull();
    }

    @Test
    void 존재하지_않는_공고의_지원서_목록은_조회할_수_없다() {
        // given
        given(recruitUsecase.getRecruitEntity(1L))
                .willThrow(new RecruitException(RecruitErrorCode.NOT_FOUND_RECRUIT));

        // when, then
        assertThatThrownBy(() -> adminApplyService.searchSubmittedApplies(
                new SubmittedApplySearchCondition(1L, null, null, null, 20)))
                .isInstanceOf(RecruitException.class)
                .hasFieldOrPropertyWithValue("errorCode", RecruitErrorCode.NOT_FOUND_RECRUIT);
        assertThatThrownBy(() -> adminApplyService.searchTempSavedApplies(
                new TempSavedApplySearchCondition(1L, null, null, 20)))
                .isInstanceOf(RecruitException.class)
                .hasFieldOrPropertyWithValue("errorCode", RecruitErrorCode.NOT_FOUND_RECRUIT);
    }

    @Test
    void 존재하지_않는_제출된_지원서를_상세조회할_경우_예외가_발생() {
        // given
        var applyId = submittedApply.getId() + 1L;
        given(adminApplyRepository.findApplyByIdByStatus(applyId, ApplyStatus.SUBMITTED))
                .willReturn(Optional.empty());

        // expected
        assertThatThrownBy(() -> adminApplyService.findApply(applyId, ApplyStatus.SUBMITTED))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.NOT_FOUND_APPLY);
    }

    @Test
    void 미작성_지원서도_전체_질문과_미답변을_반환한다() {
        // given
        var applyId = submittedApply.getId() + 1L;
        var member2 = Applicant.builder()
                .name("김젝트2")
                .build();
        var apply2 = Apply.builder()
                .id(applyId)
                .status(ApplyStatus.JOINED)
                .applicationForm(null)
                .applicant(member2)
                .recruit(submittedApply.getRecruit())
                .build();

        given(adminApplyRepository.findApplyByIdByStatus(applyId, null))
                .willReturn(Optional.of(apply2));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(applyId, null);

        // then
        assertThat(actual.applyId()).isEqualTo(applyId);
        assertThat(actual.answers()).containsExactly(
                new ApplyAnswerResponse(1L, "첫 번째 질문", null),
                new ApplyAnswerResponse(2L, "두 번째 질문", null));
        assertThat(actual.careerDetails()).isNull();
        assertThat(actual.region()).isNull();
        assertThat(actual.experiencePeriod()).isNull();
        assertThat(actual.portfolios()).isEmpty();
    }

    @Test
    void 제출된_지원서를_상세조회() {
        // given
        submittedApply.decideSelectionResult(SelectionResult.WAITLISTED, 2);
        given(adminApplyRepository.findApplyByIdByStatus(
                submittedApply.getId(),
                ApplyStatus.SUBMITTED
        )).willReturn(Optional.of(submittedApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(submittedApply.getId(), ApplyStatus.SUBMITTED);

        // then
        verify(adminApplyRepository).findApplyByIdByStatus(submittedApply.getId(), ApplyStatus.SUBMITTED);
        assertThat(actual.applyId()).isEqualTo(submittedApply.getId());
        assertThat(actual.name()).isEqualTo("김젝트");
        assertThat(actual.phoneNumber()).isEqualTo("010-1234-5678");
        assertThat(actual.email()).isEqualTo("test@mail.com");
        assertThat(actual.jobFamily()).isEqualTo(JobFamily.BE);
        assertThat(actual.careerDetails()).isEqualTo(CareerDetails.STUDENT);
        assertThat(actual.region()).isEqualTo(Region.SEOUL);
        assertThat(actual.experiencePeriod()).isEqualTo(ExperiencePeriod.NONE);
        assertThat(actual.interestedDomains()).containsExactly("AI", "Backend");
        assertThat(actual.recruitType()).isEqualTo("SEMESTER");
        assertThat(actual.selectionResult()).isEqualTo(SelectionResult.WAITLISTED);
        assertThat(actual.waitlistNumber()).isEqualTo(2);
        assertThat(actual.note()).isEqualTo("Test note");
    }

    @Test
    void 포트폴리오가_있는_지원서_상세조회_시_포트폴리오를_반환한다() {
        // given
        submittedApply.getApplicationForm().getPortfolios().addAll(List.of(
                Portfolio.builder()
                        .id(10L)
                        .fileUrl("url1")
                        .fileName("name1")
                        .fileSize(100L)
                        .sequence(1)
                        .build(),
                Portfolio.builder()
                        .id(20L)
                        .fileUrl("url2")
                        .fileName("name2")
                        .fileSize(200L)
                        .sequence(2)
                        .build()
        ));
        given(adminApplyRepository.findApplyByIdByStatus(
                submittedApply.getId(),
                ApplyStatus.SUBMITTED
        )).willReturn(Optional.of(submittedApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(
                submittedApply.getId(), ApplyStatus.SUBMITTED);

        // then
        assertThat(actual.portfolios()).containsExactly(
                new AdminApplyPortfolioResponse(10L, "url1", "name1", "100", "1"),
                new AdminApplyPortfolioResponse(20L, "url2", "name2", "200", "2")
        );
    }

    @Test
    void 전체_질문을_순서대로_반환하고_작성한_답변만_연결한다() {
        // given
        var content = "{\"1\":\"첫 번째 답변\"}";
        var applicationForm = ApplicationForm.builder()
                .content(content)
                .build();
        var apply = Apply.builder()
                .id(submittedApply.getId())
                .applicant(submittedApply.getApplicant())
                .recruit(submittedApply.getRecruit())
                .status(ApplyStatus.SUBMITTED)
                .note(submittedApply.getNote())
                .applicationForm(applicationForm)
                .build();
        var answers = Map.of(
                "1", "첫 번째 답변"
        );
        given(adminApplyRepository.findApplyByIdByStatus(
                apply.getId(),
                ApplyStatus.SUBMITTED
        )).willReturn(Optional.of(apply));
        given(string2MapSerializer.serializeAsMap(content)).willReturn(answers);

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(
                apply.getId(), ApplyStatus.SUBMITTED);

        // then
        assertThat(actual.answers()).containsExactly(
                new ApplyAnswerResponse(1L, "첫 번째 질문", "첫 번째 답변"),
                new ApplyAnswerResponse(2L, "두 번째 질문", null));
    }

    @Test
    void 임시저장_상태의_지원서를_상세조회() {
        // given
        var tempApply = Apply.builder()
                .id(10L)
                .applicant(submittedApply.getApplicant())
                .recruit(submittedApply.getRecruit())
                .status(ApplyStatus.TEMP_SAVED)
                .note("")
                .applicationForm(ApplicationForm.builder().build())
                .build();

        given(adminApplyRepository.findApplyByIdByStatus(10L, ApplyStatus.TEMP_SAVED))
                .willReturn(Optional.of(tempApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(10L, ApplyStatus.TEMP_SAVED);

        // then
        verify(adminApplyRepository).findApplyByIdByStatus(10L, ApplyStatus.TEMP_SAVED);
        assertThat(actual.applyId()).isEqualTo(10L);
        assertThat(actual.name()).isEqualTo("김젝트");
    }

    @Test
    void 거절_상태의_지원서를_상세조회() {
        // given
        var rejectedApply = Apply.builder()
                .id(20L)
                .applicant(submittedApply.getApplicant())
                .recruit(submittedApply.getRecruit())
                .status(ApplyStatus.REJECTED)
                .note("")
                .applicationForm(ApplicationForm.builder().build())
                .build();

        given(adminApplyRepository.findApplyByIdByStatus(20L, ApplyStatus.REJECTED))
                .willReturn(Optional.of(rejectedApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(20L, ApplyStatus.REJECTED);

        // then
        verify(adminApplyRepository).findApplyByIdByStatus(20L, ApplyStatus.REJECTED);
        assertThat(actual.applyId()).isEqualTo(20L);
    }

    @Test
    void 합류_상태의_지원서를_상세조회() {
        // given
        var joinedApply = Apply.builder()
                .id(30L)
                .applicant(submittedApply.getApplicant())
                .recruit(submittedApply.getRecruit())
                .status(ApplyStatus.JOINED)
                .note("")
                .applicationForm(ApplicationForm.builder().build())
                .build();

        given(adminApplyRepository.findApplyByIdByStatus(30L, ApplyStatus.JOINED))
                .willReturn(Optional.of(joinedApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(30L, ApplyStatus.JOINED);

        // then
        verify(adminApplyRepository).findApplyByIdByStatus(30L, ApplyStatus.JOINED);
        assertThat(actual.applyId()).isEqualTo(30L);
    }

    @Test
    void status가_null이면_상태와_무관하게_지원서를_상세조회() {
        // given
        given(adminApplyRepository.findApplyByIdByStatus(submittedApply.getId(), null))
                .willReturn(Optional.of(submittedApply));

        // when
        AdminApplyDetailResponse actual = adminApplyService.findApply(submittedApply.getId(), null);

        // then
        verify(adminApplyRepository).findApplyByIdByStatus(submittedApply.getId(), null);
        assertThat(actual.applyId()).isEqualTo(submittedApply.getId());
        assertThat(actual.name()).isEqualTo("김젝트");
    }

    @Test
    void status가_null이고_존재하지_않는_지원서를_상세조회할_경우_예외가_발생() {
        // given
        var applyId = 999L;
        given(adminApplyRepository.findApplyByIdByStatus(applyId, null))
                .willReturn(Optional.empty());

        // expected
        assertThatThrownBy(() -> adminApplyService.findApply(applyId, null))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.NOT_FOUND_APPLY);
    }

    @Test
    void 임시저장_상태의_존재하지_않는_지원서를_상세조회할_경우_예외가_발생() {
        // given
        var applyId = 999L;
        given(adminApplyRepository.findApplyByIdByStatus(applyId, ApplyStatus.TEMP_SAVED))
                .willReturn(Optional.empty());

        // expected
        assertThatThrownBy(() -> adminApplyService.findApply(applyId, ApplyStatus.TEMP_SAVED))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.NOT_FOUND_APPLY);
    }

    @Test
    void 거절_상태의_존재하지_않는_지원서를_상세조회할_경우_예외가_발생() {
        // given
        var applyId = 999L;
        given(adminApplyRepository.findApplyByIdByStatus(applyId, ApplyStatus.REJECTED))
                .willReturn(Optional.empty());

        // expected
        assertThatThrownBy(() -> adminApplyService.findApply(applyId, ApplyStatus.REJECTED))
                .isInstanceOf(ApplyException.class)
                .hasFieldOrPropertyWithValue("errorCode", ApplyErrorCode.NOT_FOUND_APPLY);
    }

    private SubmittedApplyProjection submittedProjection(Long applyId) {
        return new SubmittedApplyProjection(
                applyId,
                "지원자" + applyId,
                "01012345678",
                CareerDetails.STUDENT,
                SelectionResult.UNDECIDED,
                null,
                "");
    }

    private TempSavedApplyProjection tempSavedProjection(Long applyId) {
        return new TempSavedApplyProjection(
                applyId,
                "지원자" + applyId,
                "01012345678",
                CareerDetails.STUDENT);
    }

    @Test
    void 모집완료_공고가_섞이면_지원서를_모두_유지한다() {
        Recruit open = Recruit.builder().id(1L).build();
        Recruit closed = Recruit.builder().id(2L).build();
        closed.close();
        Apply first = Apply.builder().id(1L).recruit(open).build();
        Apply second = Apply.builder().id(2L).recruit(closed).build();
        given(adminApplyRepository.findAppliesWithApplicant(List.of(1L, 2L))).willReturn(List.of(first, second));
        assertThatThrownBy(() -> adminApplyService.deleteApplies(
                new SubmittedApplyBulkDeleteRequest(List.of(1L, 2L))))
                .hasFieldOrPropertyWithValue("errorCode", RecruitErrorCode.CLOSED_RECRUIT_APPLICATION_CHANGE_NOT_ALLOWED);
        verify(adminApplyRepository, never()).deleteAll(any());
        verifyNoInteractions(applicantCommandService);
    }

    @Test
    void 모집완료_공고의_지원서는_편집과_삭제를_차단한다() {
        Recruit recruit = Recruit.builder().build();
        recruit.close();
        Apply apply = Apply.builder().recruit(recruit).build();
        given(adminApplyRepository.findAppliesWithApplicant(List.of(1L))).willReturn(List.of(apply));
        assertThatThrownBy(() -> adminApplyService.editApply(1L, null))
                .hasFieldOrPropertyWithValue("errorCode", RecruitErrorCode.CLOSED_RECRUIT_APPLICATION_CHANGE_NOT_ALLOWED);
        assertThatThrownBy(() -> adminApplyService.deleteApply(1L))
                .hasFieldOrPropertyWithValue("errorCode", RecruitErrorCode.CLOSED_RECRUIT_APPLICATION_CHANGE_NOT_ALLOWED);
        verify(adminApplyRepository, never()).delete(any());
    }

}
