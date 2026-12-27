package org.ject.support.admin.mail.repository;

import static org.ject.support.admin.mail.domain.QMailDispatchJob.mailDispatchJob;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.admin.mail.domain.QMailDispatchJob;
import org.ject.support.admin.mail.domain.QMailDispatchTarget;
import org.ject.support.admin.mail.domain.QMailDispatchOutbox;
import org.ject.support.admin.mail.dto.MailDispatchJobResponse;
import org.ject.support.domain.applicant.entity.QApplicant;
import org.ject.support.domain.apply.domain.QApply;
import org.ject.support.domain.apply.domain.SelectionResult;
import org.ject.support.domain.recruit.domain.QRecruit;
import org.ject.support.admin.mail.dto.MailDispatchJobSearchCondition;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MailDispatchJobQueryRepositoryImpl implements MailDispatchJobQueryRepository {

    private final JPAQueryFactory queryFactory;

    // 관리자와 검색 조건에 맞는 발송 이력을 커서 기준으로 조회
    @Override
    public List<MailDispatchJob> findJobs(Long requestedByAdminId,
                                           MailDispatchJobSearchCondition condition, int limit) {
        return queryFactory
                .selectFrom(mailDispatchJob)
                .where(
                        mailDispatchJob.requestedByAdminId.eq(requestedByAdminId),
                        eqRecruitId(condition.recruitId()),
                        eqStatus(condition.status()),
                        beforeCursor(requestedByAdminId, condition.cursor())
                )
                .orderBy(mailDispatchJob.requestedAt.desc(), mailDispatchJob.id.desc())
                .limit(limit)
                .fetch();
    }

    // 커서와 관계없이 검색 조건에 맞는 전체 발송 이력 개수 조회
    @Override
    public long countJobs(Long requestedByAdminId, MailDispatchJobSearchCondition condition) {
        Long total = queryFactory
                .select(mailDispatchJob.count())
                .from(mailDispatchJob)
                .where(
                        mailDispatchJob.requestedByAdminId.eq(requestedByAdminId),
                        eqRecruitId(condition.recruitId()),
                        eqStatus(condition.status())
                )
                .fetchOne();

        return total != null ? total : 0L;
    }

    // 조회할 작업을 먼저 확정한 뒤 대표 수신자와 등록자 정보를 일괄 조회
    @Override
    public List<MailDispatchJobResponse> getJobResponses(List<Long> dispatchJobIds) {
        if (dispatchJobIds.isEmpty()) {
            return List.of();
        }
        QMailDispatchTarget representative = new QMailDispatchTarget("representative");
        QMailDispatchTarget targets = new QMailDispatchTarget("targets");
        QMailDispatchOutbox outbox = new QMailDispatchOutbox("outbox");
        QApply apply = new QApply("recipientApply");
        QApplicant recipient = new QApplicant("recipient");
        QApplicant requester = new QApplicant("requester");
        QRecruit recruit = new QRecruit("recruit");
        var firstTargetId = JPAExpressions.select(targets.id.min()).from(targets)
                .where(targets.dispatchJob.id.eq(mailDispatchJob.id));
        var minResult = JPAExpressions.select(targets.selectionResultSnapshot.min()).from(targets)
                .where(targets.dispatchJob.id.eq(mailDispatchJob.id));
        var maxResult = JPAExpressions.select(targets.selectionResultSnapshot.max()).from(targets)
                .where(targets.dispatchJob.id.eq(mailDispatchJob.id));
        var resultCount = JPAExpressions.select(targets.selectionResultSnapshot.count()).from(targets)
                .where(targets.dispatchJob.id.eq(mailDispatchJob.id));
        return queryFactory
                .select(mailDispatchJob, outbox.subject, recipient.name, recruit.recruitType, requester.name,
                        minResult, maxResult, resultCount)
                .from(mailDispatchJob)
                .leftJoin(representative).on(representative.id.eq(firstTargetId))
                .leftJoin(outbox).on(outbox.dispatchJob.id.eq(mailDispatchJob.id), outbox.applyId.eq(representative.applyId))
                .leftJoin(apply).on(apply.id.eq(representative.applyId), apply.isDeleted.isFalse())
                .leftJoin(recipient).on(recipient.id.eq(apply.applicant.id), recipient.isDeleted.isFalse())
                .leftJoin(requester).on(requester.id.eq(mailDispatchJob.requestedByAdminId), requester.isDeleted.isFalse())
                .leftJoin(recruit).on(recruit.id.eq(mailDispatchJob.recruitId))
                .where(mailDispatchJob.id.in(dispatchJobIds))
                .orderBy(mailDispatchJob.requestedAt.desc(), mailDispatchJob.id.desc())
                .fetch().stream().map(row -> {
                    MailDispatchJob job = row.get(mailDispatchJob);
                    String min = row.get(minResult);
                    // 선정 결과가 모두 보존되어 있고 동일한 경우에만 단일 결과 응답
                    SelectionResult result = min != null && min.equals(row.get(maxResult))
                            && Long.valueOf(job.getTargetCount()).equals(row.get(resultCount))
                            ? Arrays.stream(SelectionResult.values()).filter(value -> value.name().equals(min))
                                    .findFirst().orElse(null)
                            : null;
                    String subject = row.get(outbox.subject) == null ? job.getSubjectTemplate() : row.get(outbox.subject);
                    return MailDispatchJobResponse.of(job, subject, row.get(recipient.name), row.get(recruit.recruitType),
                            result, row.get(requester.name));
                }).toList();
    }

    // 요청 시각과 ID 내림차순을 유지하며 커서 이후의 발송 이력 조회
    private BooleanExpression beforeCursor(Long requestedByAdminId, Long cursor) {
        if (cursor == null) {
            return null;
        }
        QMailDispatchJob cursorJob = new QMailDispatchJob("cursorJob");
        var requestedAt = JPAExpressions.select(cursorJob.requestedAt).from(cursorJob)
                .where(cursorJob.id.eq(cursor), cursorJob.requestedByAdminId.eq(requestedByAdminId));
        return mailDispatchJob.requestedAt.lt(requestedAt)
                .or(mailDispatchJob.requestedAt.eq(requestedAt).and(mailDispatchJob.id.lt(cursor)));
    }

    private BooleanExpression eqRecruitId(Long recruitId) {
        return Optional.ofNullable(recruitId)
                .map(mailDispatchJob.recruitId::eq)
                .orElse(null);
    }

    private BooleanExpression eqStatus(MailDispatchJobStatus status) {
        return Optional.ofNullable(status)
                .map(mailDispatchJob.status::eq)
                .orElse(null);
    }
}
