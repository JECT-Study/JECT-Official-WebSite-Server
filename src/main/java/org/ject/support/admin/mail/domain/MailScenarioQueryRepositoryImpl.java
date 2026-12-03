package org.ject.support.admin.mail.domain;

import static org.ject.support.admin.mail.domain.QMailScenario.mailScenario;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.mail.dto.SearchMailScenarioRequest;
import org.ject.support.common.data.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class MailScenarioQueryRepositoryImpl implements MailScenarioQueryRepository {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<MailScenario> findScenarios(SearchMailScenarioRequest request,
                                            Pageable pageable) {
        List<MailScenario> content = queryFactory
                .selectFrom(mailScenario)
                .where(categoryIn(request.category()), typeIn(request.type()))
                .orderBy(mailScenario.createdAt.desc(), mailScenario.id.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        Long total = queryFactory
                .select(mailScenario.count())
                .from(mailScenario)
                .where(categoryIn(request.category()), typeIn(request.type()))
                .fetchOne();

        return PageResponse.from(content, pageable, total != null ? total : 0L);
    }

    private BooleanExpression categoryIn(Set<MailScenarioCategory> categories) {
        return categories == null || categories.isEmpty() ? null : mailScenario.category.in(categories);
    }

    private BooleanExpression typeIn(Set<MailScenarioType> types) {
        return types == null || types.isEmpty() ? null : mailScenario.type.in(types);
    }
}
