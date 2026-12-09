package org.ject.support.domain.changehistory.repository;

import static org.ject.support.domain.changehistory.domain.QChangeHistory.changeHistory;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPQLQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChangeHistoryQueryRepositoryImpl implements ChangeHistoryQueryRepository {

    private final JPQLQueryFactory queryFactory;

    // 도메인과 대상 ID에 맞는 변경이력을 커서 기준으로 조회
    @Override
    public List<ChangeHistory> findHistories(ChangeHistorySearchCondition condition, int limit) {
        return queryFactory
            .selectFrom(changeHistory)
            .where(
                changeHistory.domain.eq(condition.domain().name()),
                eqTargetId(condition.targetId()),
                beforeCursor(condition.cursor())
            )
            .orderBy(changeHistory.id.desc())
            .limit(limit)
            .fetch();
    }

    // 커서와 관계없이 도메인과 대상 ID에 맞는 전체 변경이력 개수 조회
    @Override
    public long countHistories(ChangeHistorySearchCondition condition) {
        Long total = queryFactory
            .select(changeHistory.count())
            .from(changeHistory)
            .where(
                changeHistory.domain.eq(condition.domain().name()),
                eqTargetId(condition.targetId())
            )
            .fetchOne();

        return total != null ? total : 0L;
    }

    // 대상 ID가 없으면 도메인 전체를 조회
    private BooleanExpression eqTargetId(String targetId) {
        return targetId == null || targetId.isBlank() ? null : changeHistory.targetId.eq(targetId);
    }

    // ID 내림차순으로 커서 이후의 변경이력 조회
    private BooleanExpression beforeCursor(Long cursor) {
        return cursor == null ? null : changeHistory.id.lt(cursor);
    }
}
