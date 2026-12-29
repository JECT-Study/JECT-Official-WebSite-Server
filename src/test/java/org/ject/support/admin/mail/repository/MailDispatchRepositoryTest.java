package org.ject.support.admin.mail.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.domain.MailDispatchOutbox;
import org.ject.support.domain.applicant.entity.Applicant;
import org.ject.support.domain.apply.domain.Apply;
import org.ject.support.domain.apply.domain.ApplicationForm;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.member.JobFamily;
import org.ject.support.domain.member.Role;
import org.ject.support.domain.recruit.domain.Recruit;
import org.ject.support.domain.recruit.domain.Semester;
import org.ject.support.domain.recruit.domain.RecruitType;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.admin.mail.domain.MailDispatchTarget;
import org.ject.support.admin.mail.domain.MailDispatchTargetStatus;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;
import org.ject.support.admin.mail.dto.MailDispatchTargetResponse;
import org.ject.support.base.TestSupport;
import org.ject.support.testconfig.QueryDslTestConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

@Import(QueryDslTestConfig.class)
@DataJpaTest
class MailDispatchRepositoryTest extends TestSupport {

    @Autowired
    private MailDispatchJobRepository mailDispatchJobRepository;

    @Autowired
    private MailDispatchTargetRepository mailDispatchTargetRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @DisplayName("발송 작업과 대상 이력을 함께 저장하고 조회한다")
    void 발송_작업과_대상_이력을_함께_저장하고_조회한다() {
        // given
        MailDispatchJob job = mailDispatchJobRepository.saveAndFlush(
                MailDispatchJob.create(1L, 2L, 3L, "dispatch-key", "제목", "본문", 1));
        MailDispatchTarget target = mailDispatchTargetRepository.saveAndFlush(
                MailDispatchTarget.pending(job, 10L, "applicant@ject.kr"));

        // when
        List<MailDispatchTarget> targets = mailDispatchTargetRepository
                .findAllByDispatchJobIdOrderByIdAsc(job.getId());

        // then
        assertThat(targets).containsExactly(target);
        assertThat(targets.get(0).getStatus()).isEqualTo(MailDispatchTargetStatus.PENDING);
        assertThat(targets.get(0).getEmail()).isEqualTo("applicant@ject.kr");
        assertThat(mailDispatchTargetRepository
                .findByDispatchJobIdAndApplyId(job.getId(), 10L))
                .containsSame(target);
        assertThat(mailDispatchJobRepository
                .findByRequestedByAdminIdAndIdempotencyKey(3L, "dispatch-key"))
                .containsSame(job);
    }

    @Test
    @DisplayName("같은 키를 다른 관리자에게 분리하고 fingerprint를 저장한다")
    void 같은_키를_다른_관리자에게_분리하고_fingerprint를_저장한다() {
        // given
        MailDispatchJob firstAdminJob = mailDispatchJobRepository.saveAndFlush(
                MailDispatchJob.create(1L, 2L, 3L, "shared-key", "제목", "본문", "first", 1));
        MailDispatchJob secondAdminJob = mailDispatchJobRepository.saveAndFlush(
                MailDispatchJob.create(1L, 2L, 4L, "shared-key", "제목", "본문", "second", 1));
        MailDispatchJob legacyJob = mailDispatchJobRepository.saveAndFlush(
                MailDispatchJob.create(1L, 2L, 3L, "legacy-key", "제목", "본문", 1));

        // when & then
        assertThat(mailDispatchJobRepository
                .findByRequestedByAdminIdAndIdempotencyKey(3L, "shared-key"))
                .containsSame(firstAdminJob);
        assertThat(mailDispatchJobRepository
                .findByRequestedByAdminIdAndIdempotencyKey(4L, "shared-key"))
                .containsSame(secondAdminJob);
        assertThat(firstAdminJob.getRequestFingerprint()).isEqualTo("first");
        assertThat(secondAdminJob.getRequestFingerprint()).isEqualTo("second");
        assertThat(legacyJob.getRequestFingerprint()).isNull();
    }

    @Test
    @DisplayName("관리자와 조건 없이 발송 작업을 최신순 커서 조회한다")
    void 관리자와_조건_없이_발송_작업을_최신순_커서_조회한다() {
        // given
        MailDispatchJob oldest = saveJob(3L, 2L, "dispatch-key-oldest", LocalDateTime.of(2026, 9, 20, 10, 0));
        MailDispatchJob firstTie = saveJob(3L, 2L, "dispatch-key-first-tie", LocalDateTime.of(2026, 9, 21, 10, 0));
        MailDispatchJob secondTie = saveJob(3L, 2L, "dispatch-key-second-tie", LocalDateTime.of(2026, 9, 21, 10, 0));
        MailDispatchJob otherAdmin = saveJob(2L, 2L, "dispatch-key-other-admin", LocalDateTime.of(2026, 9, 22, 10, 0));
        MailDispatchJob otherRecruit = saveJob(
                3L, 1L, "dispatch-key-other-recruit", LocalDateTime.of(2026, 9, 19, 10, 0));

        // when
        List<Long> result = mailDispatchJobRepository.findJobs(new MailDispatchJobSearchCondition(null, null, null, 2), 2);
        List<Long> nextPage = mailDispatchJobRepository.findJobs(new MailDispatchJobSearchCondition(null, null, secondTie.getId(), 2), 2);

        // then
        assertThat(result).containsExactly(otherAdmin.getId(), secondTie.getId());
        assertThat(nextPage).containsExactly(firstTie.getId(), oldest.getId());
        assertThat(mailDispatchJobRepository.countJobs(new MailDispatchJobSearchCondition(null, null, firstTie.getId(), 2))).isEqualTo(5);
        assertThat(oldest.getRequestedAt()).isBefore(firstTie.getRequestedAt());
    }

    @Test
    @DisplayName("모집 공고 조건만으로 발송 작업을 조회하면 해당 공고 결과만 반환한다")
    void 모집_공고_조건만으로_발송_작업을_조회하면_해당_공고_결과만_반환한다() {
        // given
        MailDispatchJob matching = saveJob(3L, 2L, "dispatch-key-recruit-matching", LocalDateTime.of(2026, 9, 22, 10, 0));
        saveJob(3L, 1L, "dispatch-key-recruit-other", LocalDateTime.of(2026, 9, 23, 10, 0));

        // when
        List<Long> result = mailDispatchJobRepository.findJobs(new MailDispatchJobSearchCondition(2L, null, null, 10), 10);

        // then
        assertThat(result).containsExactly(matching.getId());
        assertThat(mailDispatchJobRepository.countJobs(
                new MailDispatchJobSearchCondition(2L, null, null, 10))).isEqualTo(1);
    }

    @Test
    @DisplayName("작업 상태 조건만으로 발송 작업을 조회하면 해당 상태 결과만 반환한다")
    void 작업_상태_조건만으로_발송_작업을_조회하면_해당_상태_결과만_반환한다() {
        // given
        MailDispatchJob matching = saveCompletedJob(
                3L, 2L, "dispatch-key-status-matching", LocalDateTime.of(2026, 9, 22, 10, 0));
        saveJob(3L, 2L, "dispatch-key-status-other", LocalDateTime.of(2026, 9, 23, 10, 0));
        MailDispatchJob otherAdmin = saveCompletedJob(2L, 2L, "dispatch-key-status-other-admin", LocalDateTime.of(2026, 9, 24, 10, 0));

        // when
        List<Long> result = mailDispatchJobRepository.findJobs(new MailDispatchJobSearchCondition(null, MailDispatchJobStatus.COMPLETED, null, 10), 10);

        // then
        assertThat(result).containsExactly(otherAdmin.getId(), matching.getId());
        assertThat(mailDispatchJobRepository.countJobs(
                new MailDispatchJobSearchCondition(null, MailDispatchJobStatus.COMPLETED, null, 10))).isEqualTo(2);
    }

    @Test
    @DisplayName("모집 공고와 작업 상태 조건으로 발송 작업을 조회하면 두 조건을 모두 만족한 결과만 반환한다")
    void 모집_공고와_작업_상태_조건으로_발송_작업을_조회하면_두_조건을_모두_만족한_결과만_반환한다() {
        // given
        MailDispatchJob matching = saveCompletedJob(
                3L, 2L, "dispatch-key-both-matching", LocalDateTime.of(2026, 9, 22, 10, 0));
        saveJob(3L, 2L, "dispatch-key-both-status-other", LocalDateTime.of(2026, 9, 23, 10, 0));
        saveCompletedJob(3L, 1L, "dispatch-key-both-recruit-other", LocalDateTime.of(2026, 9, 24, 10, 0));

        // when
        List<Long> result = mailDispatchJobRepository.findJobs(new MailDispatchJobSearchCondition(2L, MailDispatchJobStatus.COMPLETED, null, 10), 10);

        // then
        assertThat(result).containsExactly(matching.getId());
        assertThat(mailDispatchJobRepository.countJobs(
                new MailDispatchJobSearchCondition(2L, MailDispatchJobStatus.COMPLETED, null, 10))).isEqualTo(1);
    }

    @Test
    @DisplayName("발송 작업 소유자와 일치할 때만 상세를 조회한다")
    void 발송_작업_소유자와_일치할_때만_상세를_조회한다() {
        // given
        MailDispatchJob job = saveJob(3L, 2L, "dispatch-key-owner", LocalDateTime.of(2026, 9, 22, 10, 0));

        // when & then
        assertThat(mailDispatchJobRepository.findByIdAndRequestedByAdminId(job.getId(), 3L))
                .containsSame(job);
        assertThat(mailDispatchJobRepository.findByIdAndRequestedByAdminId(job.getId(), 2L))
                .isEmpty();
    }

    @Test
    @DisplayName("상태 조건이 없으면 해당 작업의 수신자 결과를 id 오름차순으로 페이지 조회한다")
    void 상태_조건이_없으면_해당_작업의_수신자_결과를_id_오름차순으로_페이지_조회한다() {
        // given
        MailDispatchJob job = saveJob(3L, 2L, "dispatch-key-targets", LocalDateTime.of(2026, 9, 22, 10, 0));
        MailDispatchTarget first = saveTarget(job, 10L, "first@ject.kr");
        MailDispatchTarget second = saveTarget(job, 11L, "second@ject.kr");
        MailDispatchTarget third = saveTarget(job, 12L, "third@ject.kr");
        MailDispatchJob otherJob = saveJob(
                3L, 2L, "dispatch-key-other-targets", LocalDateTime.of(2026, 9, 23, 10, 0));
        saveTarget(otherJob, 20L, "other@ject.kr");

        // when
        Page<MailDispatchTargetResponse> result = mailDispatchTargetRepository.findTargets(
                job.getId(), null, PageRequest.of(0, 2));
        Page<MailDispatchTargetResponse> nextPage = mailDispatchTargetRepository.findTargets(
                job.getId(), null, PageRequest.of(1, 2));

        // then
        assertThat(result.getContent()).extracting(MailDispatchTargetResponse::targetId)
                .containsExactly(first.getId(), second.getId());
        assertThat(result.getContent()).allSatisfy(target -> {
            assertThat(target.attemptCount()).isNull();
            assertThat(target.nextAttemptAt()).isNull();
            assertThat(target.lastAttemptFailureReason()).isNull();
        });
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.hasNext()).isTrue();
        assertThat(nextPage.getContent()).extracting(MailDispatchTargetResponse::targetId)
                .containsExactly(third.getId());
        assertThat(nextPage.getTotalElements()).isEqualTo(3);
        assertThat(nextPage.hasNext()).isFalse();
    }

    @Test
    @DisplayName("상태 조건이 있으면 해당 작업의 상태에 맞는 수신자 결과만 반환한다")
    void 상태_조건이_있으면_해당_작업의_상태에_맞는_수신자_결과만_반환한다() {
        // given
        MailDispatchJob job = saveJob(3L, 2L, "dispatch-key-target-status", LocalDateTime.of(2026, 9, 22, 10, 0));
        saveTarget(job, 10L, "pending@ject.kr");
        MailDispatchTarget sent = MailDispatchTarget.pending(job, 11L, "sent@ject.kr");
        sent.markSent();
        mailDispatchTargetRepository.saveAndFlush(sent);
        MailDispatchTarget failed = MailDispatchTarget.pending(job, 12L, "failed@ject.kr");
        failed.markFailed("MAIL-19");
        mailDispatchTargetRepository.saveAndFlush(failed);

        MailDispatchJob otherJob = saveJob(
                3L, 2L, "dispatch-key-other-target-status", LocalDateTime.of(2026, 9, 23, 10, 0));
        MailDispatchTarget otherSent = MailDispatchTarget.pending(otherJob, 20L, "other-sent@ject.kr");
        otherSent.markSent();
        mailDispatchTargetRepository.saveAndFlush(otherSent);

        // when
        Page<MailDispatchTargetResponse> result = mailDispatchTargetRepository.findTargets(
                job.getId(), MailDispatchTargetStatus.SENT, PageRequest.of(0, 10));

        // then
        assertThat(result.getContent()).extracting(MailDispatchTargetResponse::targetId)
                .containsExactly(sent.getId());
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.hasNext()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PASSED", "FAILED"})
    @DisplayName("예약 발송 표시 정보를 조회하고 혼합된 선정 결과는 비운다")
    void 예약_발송_표시_정보를_조회하고_혼합된_선정_결과는_비운다(String secondResult) {
        // given
        Applicant admin = Applicant.builder().name("등록관리자").email("admin@test.kr").role(Role.ADMIN).build();
        entityManager.persist(admin);
        Semester semester = Semester.builder().name("조회 테스트").build();
        entityManager.persist(semester);
        Recruit recruit = Recruit.builder().title("모집 공고").semester(semester).jobFamily(JobFamily.BE)
                .startDate(LocalDateTime.now().minusDays(1)).endDate(LocalDateTime.now().plusDays(1)).build();
        entityManager.persist(recruit);
        Applicant first = Applicant.builder().name("첫 수신자").email("first@test.kr").role(Role.APPLY)
                .recruitId(recruit.getId()).build();
        Applicant second = Applicant.builder().name("다른 수신자").email("second@test.kr").role(Role.APPLY)
                .recruitId(recruit.getId()).build();
        entityManager.persist(first);
        entityManager.persist(second);
        Apply firstApply = Apply.createApply(first, recruit);
        firstApply.submit(ApplicationForm.builder().apply(firstApply).content("{}").build());
        Apply secondApply = Apply.createApply(second, recruit);
        secondApply.submit(ApplicationForm.builder().apply(secondApply).content("{}").build());
        entityManager.persist(firstApply);
        entityManager.persist(secondApply);
        MailDispatchJob job = mailDispatchJobRepository.save(MailDispatchJob.create(
                1L, recruit.getId(), admin.getId(), "summary-key", "{name}님 안내", "본문", 2));
        entityManager.persist(MailDispatchTarget.pending(job, firstApply.getId(), first.getEmail(), "PASSED"));
        entityManager.persist(MailDispatchTarget.pending(job, secondApply.getId(), second.getEmail(), secondResult));
        // Outbox 저장 순서와 관계없이 첫 번째 수신자의 제목 선택
        entityManager.persist(MailDispatchOutbox.createPending(job, secondApply.getId(), second.getEmail(), "다른 수신자님 안내", "본문"));
        entityManager.persist(MailDispatchOutbox.createPending(job, firstApply.getId(), first.getEmail(), "첫 수신자님 안내", "본문"));
        entityManager.flush();
        entityManager.clear();

        // when
        var responses = mailDispatchJobRepository.getJobResponses(List.of(job.getId()));

        // then
        assertThat(responses).singleElement().satisfies(response -> {
            assertThat(response.subject()).isEqualTo("첫 수신자님 안내");
            assertThat(response.representativeRecipientName()).isEqualTo("첫 수신자");
            assertThat(response.recruitType()).isEqualTo(RecruitType.SEMESTER);
            assertThat(response.requestedByAdminName()).isEqualTo("등록관리자");
            assertThat(response.selectionResult()).isEqualTo(secondResult.equals("PASSED") ? SelectionResult.PASSED : null);
        });

        // 이름을 조회할 수 없어도 발송 이력과 저장된 제목 유지
        entityManager.remove(entityManager.find(Applicant.class, first.getId()));
        entityManager.remove(entityManager.find(Applicant.class, admin.getId()));
        entityManager.flush();
        entityManager.clear();
        assertThat(mailDispatchJobRepository.getJobResponses(List.of(job.getId())))
                .singleElement().satisfies(response -> {
                    assertThat(response.subject()).isEqualTo("첫 수신자님 안내");
                    assertThat(response.representativeRecipientName()).isNull();
                    assertThat(response.requestedByAdminName()).isNull();
                });
    }

    @Test
    @DisplayName("표시 정보가 없는 과거 발송 이력은 저장된 제목으로 조회한다")
    void 표시_정보가_없는_과거_발송_이력은_저장된_제목으로_조회한다() {
        // given
        MailDispatchJob job = saveJob(3L, 2L, "legacy-summary", LocalDateTime.now());

        // when & then
        assertThat(mailDispatchJobRepository.getJobResponses(List.of(job.getId())))
                .singleElement().satisfies(response -> {
                    assertThat(response.dispatchJobId()).isEqualTo(job.getId());
                    assertThat(response.subject()).isEqualTo("제목");
                    assertThat(response.representativeRecipientName()).isNull();
                    assertThat(response.requestedByAdminName()).isNull();
                    assertThat(response.recruitType()).isNull();
                    assertThat(response.selectionResult()).isNull();
                });
    }

    private MailDispatchJob saveJob(Long adminId, Long recruitId, String idempotencyKey,
                                    LocalDateTime requestedAt) {
        MailDispatchJob job = MailDispatchJob.create(
                1L, recruitId, adminId, idempotencyKey, "제목", "본문", 1);
        ReflectionTestUtils.setField(job, "requestedAt", requestedAt);
        return mailDispatchJobRepository.saveAndFlush(job);
    }

    private MailDispatchJob saveCompletedJob(Long adminId, Long recruitId, String idempotencyKey,
                                             LocalDateTime requestedAt) {
        MailDispatchJob job = saveJob(adminId, recruitId, idempotencyKey, requestedAt);
        job.startProcessing();
        job.recordSuccess();
        return mailDispatchJobRepository.saveAndFlush(job);
    }

    private MailDispatchTarget saveTarget(MailDispatchJob job, Long applyId, String email) {
        return mailDispatchTargetRepository.saveAndFlush(MailDispatchTarget.pending(job, applyId, email));
    }
}
