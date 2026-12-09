package org.ject.support.domain.changehistory.repository;

import static org.ject.support.domain.changehistory.domain.QChangeHistory.changeHistory;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPQLQueryFactory;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.changehistory.dto.ChangeHistorySearchCondition;
import org.ject.support.common.data.PageResponse;
import org.ject.support.domain.changehistory.domain.ChangeHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChangeHistoryQueryRepositoryImpl implements ChangeHistoryQueryRepository {

    private final JPQLQueryFactory queryFactory;

    // 도메인과 대상 ID에 맞는 변경이력을 최신순으로 페이지네이션 조회
    @Override
    public Page<ChangeHistory> findHistories(ChangeHistorySearchCondition condition, Pageable pageable) {
        List<ChangeHistory> content = queryFactory
            .selectFrom(changeHistory)
            .where(
                changeHistory.domain.eq(condition.domain().name()),
                eqTargetId(condition.targetId())
            )
            .orderBy(changeHistory.id.desc())
            .offset(pageable.getOffset())
            .limit(pageable.getPageSize())
            .fetch();

        Long total = queryFactory
            .select(changeHistory.count())
            .from(changeHistory)
            .where(
                changeHistory.domain.eq(condition.domain().name()),
                eqTargetId(condition.targetId())
            )
            .fetchOne();

        return PageResponse.from(content, pageable, total != null ? total : 0L);
    }

    // 대상 ID가 없으면 도메인 전체를 조회
    private BooleanExpression eqTargetId(String targetId) {
        return targetId == null || targetId.isBlank() ? null : changeHistory.targetId.eq(targetId);
    }
}
