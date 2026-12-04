package org.ject.support.admin.mail.repository;

import static org.ject.support.admin.mail.domain.QMailDispatchJob.mailDispatchJob;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.domain.MailDispatchJob;
import org.ject.support.admin.mail.domain.MailDispatchJobStatus;
import org.ject.support.admin.mail.domain.QMailDispatchJob;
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
