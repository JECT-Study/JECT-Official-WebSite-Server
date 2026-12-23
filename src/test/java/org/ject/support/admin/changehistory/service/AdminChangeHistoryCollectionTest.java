package org.ject.support.admin.changehistory.service;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.ject.support.admin.apply.audit.ApplyAuditTargetResolver;
import org.ject.support.admin.apply.service.AdminApplyService;
import org.ject.support.admin.mail.domain.MailScenarioCategory;
import org.ject.support.admin.mail.domain.MailScenarioType;
import org.ject.support.admin.mail.dto.DeleteMailScenariosRequest;
import org.ject.support.admin.mail.dto.MailScenarioRequest;
import org.ject.support.admin.mail.service.MailScenarioService;
import org.ject.support.admin.mail.service.MailTemplateValidator;
import org.ject.support.admin.member.service.AdminMemberActivityService;
import org.ject.support.admin.member.service.AdminMemberService;
import org.ject.support.base.TestSupport;
import org.ject.support.common.audit.AuditAspect;
import org.ject.support.common.audit.AuditTransactionConfig;
import org.ject.support.common.audit.ChangeHistoryRecorder;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.common.audit.actor.AuditActorResolver;
import org.ject.support.common.audit.actor.AuditActorScope;
import org.ject.support.common.response.ObjectMapperConfig;
import org.ject.support.common.util.Map2JsonSerializer;
import org.ject.support.common.util.String2MapSerializer;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.service.ApplicantCommandService;
import org.ject.support.domain.apply.domain.ApplicationForm;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.apply.service.PortfolioDeletionOutboxService;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeDetail;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.member.Role;
import org.ject.support.domain.member.repository.MemberRepository;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.domain.Semester;
import org.ject.support.domain.recruit.service.RecruitCompleteUseCase;
import org.ject.support.domain.recruit.service.RecruitRegisterService;
import org.ject.support.domain.recruit.service.RecruitService;
import org.ject.support.testconfig.QueryDslTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

@DataJpaTest
@Import({QueryDslTestConfig.class, AuditAspect.class, AuditActorResolver.class, AuditTransactionConfig.class,
    ChangeHistoryRecorder.class, ApplyAuditTargetResolver.class, MailScenarioService.class, MailTemplateValidator.class,
    RecruitCompleteUseCase.class, RecruitService.class, AdminApplyService.class, AdminMemberService.class,
    AdminMemberActivityService.class, LocalValidatorFactoryBean.class, ObjectMapperConfig.class, Map2JsonSerializer.class})
class AdminChangeHistoryCollectionTest extends TestSupport {

    @TestConfiguration
    @EnableAspectJAutoProxy(proxyTargetClass = true)
    static class AopConfig {
    }

    @Autowired private EntityManager entityManager;
    @Autowired private RecruitCompleteUseCase recruitCompleteUseCase;
    @Autowired private MemberRepository members;
    @Autowired private MailScenarioService scenarios;
    @Autowired private ChangeHistoryRepository histories;
    @MockitoBean private RecruitRegisterService registerService;
    @MockitoBean private ApplicantCommandService applicantService;
    @MockitoBean private PortfolioDeletionOutboxService outboxService;
    @MockitoBean private String2MapSerializer stringSerializer;

    @Test
    void 모집_확정_시_구성원_생성과_예비_합격자_불합격을_각각_기록한다() {
        Recruit recruit = createRecruit();
        Apply passed = submit(recruit, "pass@test.kr", SelectionResult.PASSED, null);
        Apply waiting = submit(recruit, "wait@test.kr", SelectionResult.WAITLISTED, 1);
        entityManager.flush();
        entityManager.clear();

        AuditActorScope.runWith(AuditActor.user(42L), () -> recruitCompleteUseCase.completeRecruit(recruit.getId()));
        entityManager.clear();

        Long memberId = members.findByEmail("pass@test.kr").orElseThrow().getId();
        assertThat(find(ChangeHistoryDomain.MEMBER, memberId)).singleElement().satisfies(history -> {
            assertThat(history.getActionType()).isEqualTo(ChangeActionType.CREATE);
            assertThat(history.getChangeDetails()).extracting(ChangeDetail::getEntityName)
                .containsExactlyInAnyOrder("Member", "MemberActivity", "MemberSemester");
        });
        assertThat(find(ChangeHistoryDomain.APPLY, passed.getId())).isEmpty();
        assertThat(find(ChangeHistoryDomain.APPLY, waiting.getId())).singleElement().satisfies(history -> {
            assertThat(history.getActionType()).isEqualTo(ChangeActionType.UPDATE);
            assertThat(history.getActorId()).isEqualTo(42L);
            assertThat(history.getChangeDetails()).singleElement().satisfies(detail -> {
                assertThat(detail.getBeforeData()).contains("WAITLISTED", "\"waitlistNumber\":1");
                assertThat(detail.getAfterData()).contains("FAILED", "\"waitlistNumber\":null");
            });
        });
    }

    @Test
    void 메일_템플릿_생성_수정_삭제_이력을_템플릿_ID로_조회한다() {
        String html = "<span title='" + "\"".repeat(34000) + "'>안내</span>";
        Long id;
        try (var ignored = AuditActorScope.open(AuditActor.user(42L))) {
            id = scenarios.createScenario(template(html)).id();
            scenarios.updateScenario(id, template("수정 본문"));
            scenarios.deleteScenario(id);
        }
        entityManager.clear();

        List<ChangeHistory> result = find(ChangeHistoryDomain.MAIL_TEMPLATE, id);
        assertThat(result).extracting(ChangeHistory::getActionType)
            .containsExactly(ChangeActionType.DELETE, ChangeActionType.UPDATE, ChangeActionType.CREATE);
        ChangeDetail update = result.get(1).getChangeDetails().get(0);
        assertThat(update.getBeforeData().length()).isGreaterThan(65535);
        assertThat(update.getAfterData()).contains("수정 본문");
    }

    @Test
    void 메일_템플릿_일괄_삭제는_실제로_삭제된_템플릿별로_기록한다() {
        List<Long> ids;
        try (var ignored = AuditActorScope.open(AuditActor.user(42L))) {
            ids = List.of(scenarios.createScenario(template("첫 번째")).id(),
                scenarios.createScenario(template("두 번째")).id());
            scenarios.deleteScenarios(new DeleteMailScenariosRequest(ids));
        }
        entityManager.clear();

        for (Long id : ids) {
            assertThat(find(ChangeHistoryDomain.MAIL_TEMPLATE, id)).extracting(ChangeHistory::getActionType)
                .containsExactly(ChangeActionType.DELETE, ChangeActionType.CREATE);
        }
    }

    private Recruit createRecruit() {
        Semester semester = Semester.builder().name("모집확정").build();
        entityManager.persist(semester);
        Recruit recruit = Recruit.builder().semester(semester).title("모집").jobFamily(JobFamily.BE)
            .startDate(LocalDateTime.now().minusDays(2)).endDate(LocalDateTime.now().minusDays(1)).build();
        entityManager.persist(recruit);
        return recruit;
    }

    private List<ChangeHistory> find(ChangeHistoryDomain domain, Long id) {
        return histories.findAllByDomainAndTargetIdOrderByIdDesc(domain, id.toString());
    }

    private MailScenarioRequest template(String body) {
        return new MailScenarioRequest("안내", MailScenarioCategory.GENERAL, MailScenarioType.ETC, "결과 안내", body, true);
    }

    private Apply submit(Recruit recruit, String email, SelectionResult result, Integer number) {
        Applicant applicant = Applicant.builder().name("지원자").email(email).role(Role.APPLY)
            .phoneNumber("01012345678").semesterId(recruit.getSemester().getId()).build();
        entityManager.persist(applicant);
        Apply apply = Apply.createApply(applicant, recruit);
        apply.submit(ApplicationForm.builder().apply(apply).content("{}").build());
        apply.decideSelectionResult(result, number);
        entityManager.persist(apply);
        return apply;
    }
}
