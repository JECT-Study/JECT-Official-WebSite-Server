package org.ject.support.admin.account.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.ject.support.admin.account.dto.AdminAccountActiveUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountBulkDeactivateRequest;
import org.ject.support.admin.account.dto.AdminAccountCreateRequest;
import org.ject.support.admin.account.dto.AdminAccountRoleUpdateRequest;
import org.ject.support.admin.account.dto.AdminAccountUpdateRequest;
import org.ject.support.admin.component.AdminMemberComponent;
import org.ject.support.base.TestSupport;
import org.ject.support.common.audit.AuditAspect;
import org.ject.support.common.audit.AuditTransactionConfig;
import org.ject.support.common.audit.ChangeHistoryRecorder;
import org.ject.support.common.audit.actor.AuditActorResolver;
import org.ject.support.common.security.CustomUserDetails;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.applicant.repository.ApplicantRepository;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.ject.support.domain.changehistory.repository.ChangeHistoryRepository;
import org.ject.support.domain.member.MemberStatus;
import org.ject.support.domain.member.Role;
import org.ject.support.testconfig.QueryDslTestConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Import({AdminAccountService.class, AdminMemberComponent.class,
    AuditAspect.class, ChangeHistoryRecorder.class,
    AuditActorResolver.class, AuditTransactionConfig.class, QueryDslTestConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AdminAccountChangeHistoryIntegrationTest extends TestSupport {

    @TestConfiguration
    @EnableAspectJAutoProxy
    static class AopConfig {
    }

    @Autowired
    private AdminAccountService adminAccountService;

    @Autowired
    private ApplicantRepository applicantRepository;

    @Autowired
    private ChangeHistoryRepository changeHistoryRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void authenticate() {
        CustomUserDetails user = new CustomUserDetails("actor@ject.kr", 900L, Role.ADMIN);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user, "", user.getAuthorities()));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 계정_생성_이력은_계정_ID로_기록하고_비밀번호_해시를_제외한다() {
        given(passwordEncoder.encode("password123")).willReturn("secret-hash");

        adminAccountService.createAccount(new AdminAccountCreateRequest(
            "create@ject.kr", "password123", "관리자", Role.ADMIN, true));

        Applicant account = applicantRepository.findByEmail("create@ject.kr").orElseThrow();
        ChangeHistory history = histories(account.getId()).get(0);
        assertThat(history.getActionType()).isEqualTo(ChangeActionType.CREATE);
        assertThat(history.getChangeDetails()).hasSize(1);
        assertThat(history.getChangeDetails().get(0).getAfterData())
            .contains("create@ject.kr", "관리자")
            .doesNotContain("pin", "secret-hash", "password123");
    }

    @Test
    void 이름_권한_활성화_변경을_계정별로_기록하고_동일_값은_기록하지_않는다() {
        Applicant account = saveAccount("edit@ject.kr", MemberStatus.ACTIVE);

        adminAccountService.updateAccount(900L, account.getId(),
            new AdminAccountUpdateRequest("새 이름", Role.OPERATIONS, false));
        adminAccountService.updateRole(account.getId(), new AdminAccountRoleUpdateRequest(Role.SUPPORTER));
        adminAccountService.updateActive(900L, account.getId(), new AdminAccountActiveUpdateRequest(true));
        adminAccountService.updateActive(900L, account.getId(), new AdminAccountActiveUpdateRequest(true));

        List<ChangeHistory> histories = histories(account.getId());
        assertThat(histories).hasSize(3);
        assertThat(histories).extracting(ChangeHistory::getActionType)
            .containsOnly(ChangeActionType.UPDATE);
        assertThat(histories.get(2).getChangeDetails().get(0).getAfterData())
            .contains("새 이름", "OPERATIONS", "LOCKED").doesNotContain("pin");
        assertThat(histories.get(2).getChangeDetails().get(0).getBeforeData())
            .contains("기존 이름", "ADMIN", "ACTIVE").doesNotContain("pin", "secret-hash");
        assertThat(histories.get(1).getChangeDetails().get(0).getAfterData())
            .contains("SUPPORTER").doesNotContain("pin");
        assertThat(histories.get(0).getChangeDetails().get(0).getAfterData())
            .contains("ACTIVE").doesNotContain("pin");
    }

    @Test
    void 단건_활성화_변경은_Applicant를_한_번만_UPDATE하고_이력을_한_건_남긴다() {
        Applicant account = saveAccount("active@ject.kr", MemberStatus.ACTIVE);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        boolean wasEnabled = statistics.isStatisticsEnabled();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        try {
            adminAccountService.updateActive(900L, account.getId(), new AdminAccountActiveUpdateRequest(false));

            assertThat(statistics.getEntityStatistics(Applicant.class.getName()).getUpdateCount()).isEqualTo(1);
            List<ChangeHistory> histories = histories(account.getId());
            assertThat(histories).hasSize(1);
            assertThat(histories.get(0).getChangeDetails().get(0).getAfterData()).contains("LOCKED");
        } finally {
            statistics.setStatisticsEnabled(wasEnabled);
        }
    }

    @Test
    void 일괄_비활성화는_상태가_바뀐_계정마다_이력을_남긴다() {
        Applicant first = saveAccount("first@ject.kr", MemberStatus.ACTIVE);
        Applicant second = saveAccount("second@ject.kr", MemberStatus.ACTIVE);
        Applicant alreadyLocked = saveAccount("locked@ject.kr", MemberStatus.LOCKED);

        adminAccountService.deactivateAccounts(900L, List.of(
            new AdminAccountBulkDeactivateRequest(first.getId()),
            new AdminAccountBulkDeactivateRequest(second.getId()),
            new AdminAccountBulkDeactivateRequest(alreadyLocked.getId())));

        assertThat(histories(first.getId())).hasSize(1);
        assertThat(histories(second.getId())).hasSize(1);
        assertThat(histories(alreadyLocked.getId())).isEmpty();
        assertThat(histories(first.getId()).get(0).getChangeDetails().get(0).getAfterData())
            .contains("LOCKED").doesNotContain("pin");
    }

    private Applicant saveAccount(String email, MemberStatus status) {
        return applicantRepository.save(Applicant.builder()
            .email(email)
            .name("기존 이름")
            .pin("secret-hash")
            .role(Role.ADMIN)
            .status(status)
            .semesterId(1L)
            .build());
    }

    private List<ChangeHistory> histories(Long accountId) {
        return changeHistoryRepository.findAllByDomainAndTargetIdOrderByIdDesc(
            ChangeHistoryDomain.ADMIN_ACCOUNT, String.valueOf(accountId));
    }
}
