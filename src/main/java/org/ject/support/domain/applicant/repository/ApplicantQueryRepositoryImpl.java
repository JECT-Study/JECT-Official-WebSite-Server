package org.ject.support.domain.applicant.repository;

import static org.ject.support.domain.applicant.entity.QApplicant.applicant;
import static org.ject.support.domain.apply.domain.ApplyStatus.SUBMITTED;
import static org.ject.support.domain.apply.domain.QApply.apply;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPQLQueryFactory;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.ject.support.admin.account.dto.AdminAccountSearchCondition;
import org.ject.support.domain.applicant.dto.ApplicantAccountProjection;
import org.ject.support.domain.member.MemberStatus;
import org.ject.support.domain.member.Role;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ApplicantQueryRepositoryImpl implements ApplicantQueryRepository {

    private final JPQLQueryFactory queryFactory;

    @Override
    public List<String> findEmailsByIdsAndNotSubmitted(List<Long> applicantIds) {
        return queryFactory.select(applicant.email)
                .from(applicant)
                .join(apply)
                .on(applicant.id.eq(apply.applicant.id))
                .where(applicant.id.in(applicantIds),
                        applicant.isDeleted.eq(false),
                        apply.status.eq(SUBMITTED).not())
                .fetch();
    }

    // 필터에 맞는 백오피스 계정을 커서 기준으로 조회
    @Override
    public List<ApplicantAccountProjection> findAccounts(final AdminAccountSearchCondition condition,
                                                        final int limit) {
        return queryFactory
                .select(Projections.constructor(
                        ApplicantAccountProjection.class,
                        applicant.id,
                        applicant.email,
                        applicant.name,
                        applicant.role,
                        applicant.status))
                .from(applicant)
                .where(
                        applicant.isDeleted.eq(false),
                        applicant.role.in(Role.backofficeRoles()),
                        inRoles(condition.roles()),
                        inStatuses(condition.statuses()),
                        beforeCursor(condition.cursor())
                )
                .orderBy(applicant.id.desc())
                .limit(limit)
                .fetch();
    }

    // 커서와 관계없이 필터에 맞는 전체 관리자 계정 개수 조회
    @Override
    public long countAccounts(AdminAccountSearchCondition condition) {
        Long total = queryFactory
                .select(applicant.count())
                .from(applicant)
                .where(
                        applicant.isDeleted.eq(false),
                        applicant.role.in(Role.backofficeRoles()),
                        inRoles(condition.roles()),
                        inStatuses(condition.statuses())
                )
                .fetchOne();

        return total != null ? total : 0L;
    }

    // ID 내림차순으로 커서 이후의 계정 조회
    private BooleanExpression beforeCursor(Long cursor) {
        return cursor == null ? null : applicant.id.lt(cursor);
    }

    private BooleanExpression inRoles(final List<Role> roles) {
        return Optional.ofNullable(roles)
                .filter(values -> !values.isEmpty())
                .map(applicant.role::in)
                .orElse(null);
    }

    private BooleanExpression inStatuses(final List<MemberStatus> statuses) {
        return Optional.ofNullable(statuses)
                .filter(values -> !values.isEmpty())
                .map(applicant.status::in)
                .orElse(null);
    }
}
