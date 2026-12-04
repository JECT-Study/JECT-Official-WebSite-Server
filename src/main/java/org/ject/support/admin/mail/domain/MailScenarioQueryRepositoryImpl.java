package org.ject.support.admin.mail.domain;

import static org.ject.support.admin.mail.domain.QMailScenario.mailScenario;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MailScenarioQueryRepositoryImpl implements MailScenarioQueryRepository {

    private final JPAQueryFactory queryFactory;

    // 구분과 타입에 맞는 메일 템플릿을 커서 기준으로 조회
    @Override
    public List<MailScenario> findScenarios(SearchMailScenarioRequest request, int limit) {
        return queryFactory
                .selectFrom(mailScenario)
                .where(categoryIn(request.category()), typeIn(request.type()), beforeCursor(request.cursor()))
                .orderBy(mailScenario.createdAt.desc(), mailScenario.id.desc())
                .limit(limit)
                .fetch();
    }

    // 커서와 관계없이 필터에 맞는 전체 메일 템플릿 개수 조회
    @Override
    public long countScenarios(SearchMailScenarioRequest request) {
        Long total = queryFactory
                .select(mailScenario.count())
                .from(mailScenario)
                .where(categoryIn(request.category()), typeIn(request.type()))
                .fetchOne();

        return total != null ? total : 0L;
    }

    // 등록 시각과 ID 내림차순을 유지하며 커서 이후의 템플릿 조회
    private BooleanExpression beforeCursor(Long cursor) {
        if (cursor == null) {
            return null;
        }
        QMailScenario cursorScenario = new QMailScenario("cursorScenario");
        var createdAt = JPAExpressions.select(cursorScenario.createdAt).from(cursorScenario)
                .where(cursorScenario.id.eq(cursor));
        return mailScenario.createdAt.lt(createdAt)
                .or(mailScenario.createdAt.eq(createdAt).and(mailScenario.id.lt(cursor)));
    }

    private BooleanExpression categoryIn(Set<MailScenarioCategory> categories) {
        return categories == null || categories.isEmpty() ? null : mailScenario.category.in(categories);
    }

    private BooleanExpression typeIn(Set<MailScenarioType> types) {
        return types == null || types.isEmpty() ? null : mailScenario.type.in(types);
    }
}
