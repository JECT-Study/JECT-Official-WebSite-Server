package org.ject.support.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import org.ject.support.base.UnitTestSupport;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.common.audit.exception.AuditErrorCode;
import org.ject.support.common.audit.exception.AuditException;
import org.ject.support.domain.changehistory.domain.ChangeActionType;
import org.ject.support.domain.changehistory.domain.ChangeDetail;
import org.ject.support.domain.changehistory.domain.ChangeHistoryDomain;
import org.junit.jupiter.api.Test;

class AuditContextTest extends UnitTestSupport {

    @Test
    void 같은_엔티티에_서로_다른_대상_ID를_등록할_수_없다() {
        AuditContext context = new AuditContext(ChangeHistoryDomain.APPLY, ChangeActionType.DELETE, null,
            AuditActor.user(10L));
        context.registerTargetId(AuditDummyEntity.class, 1L, "101");

        assertThatThrownBy(() -> context.registerTargetId(AuditDummyEntity.class, 1L, "102"))
            .isInstanceOfSatisfying(AuditException.class, e ->
                assertThat(e.getErrorCode()).isEqualTo(AuditErrorCode.CONFLICTING_AUDIT_TARGET));
        assertThat(context.requireTargetId(AuditDummyEntity.class, 1L)).isEqualTo("101");
    }

    @Test
    void 같은_ID라도_다른_엔티티의_대상_ID를_사용하지_않는다() {
        AuditContext context = new AuditContext(ChangeHistoryDomain.APPLY, ChangeActionType.DELETE, null,
            AuditActor.user(10L));
        context.registerTargetId(AuditDummyEntity.class, 1L, "101");

        assertThatThrownBy(() -> context.requireTargetId(AuditDummyChildEntity.class, 1L))
            .isInstanceOfSatisfying(AuditException.class, e ->
                assertThat(e.getErrorCode()).isEqualTo(AuditErrorCode.MISSING_AUDIT_TARGET));
    }

    @Test
    void 대상_ID가_같아도_도메인이나_작업_유형이_다르면_분리한다() {
        AuditTargetResolver resolver = (entity, ctx, action) -> Optional.of(new AuditTarget(
            entity instanceof AuditDummyChildEntity ? ChangeHistoryDomain.APPLY : ctx.getDomain(),
            action, ctx.getTargetId()));

        AuditContext context = new AuditContext(ChangeHistoryDomain.MEMBER, ChangeActionType.CREATE, "7",
            AuditActor.user(10L), List.of(resolver));

        AuditDummyEntity parent = AuditDummyEntity.create("부모");
        context.collectChange(parent, ChangeDetail.create("Parent", "7", ChangeActionType.CREATE, null, "{}"));
        context.collectChange(parent, ChangeDetail.create("Parent", "7", ChangeActionType.UPDATE, "{}", "{}"));
        context.collectChange(AuditDummyChildEntity.create("자식"),
            ChangeDetail.create("Child", "7", ChangeActionType.UPDATE, "{}", "{}"));

        assertThat(context.getDetailsByTarget()).containsOnlyKeys(
            new AuditTarget(ChangeHistoryDomain.MEMBER, ChangeActionType.CREATE, "7"),
            new AuditTarget(ChangeHistoryDomain.MEMBER, ChangeActionType.UPDATE, "7"),
            new AuditTarget(ChangeHistoryDomain.APPLY, ChangeActionType.UPDATE, "7"));
    }

    @Test
    void 엔티티_ID와_다른_원래_작업의_대상_ID로_분류할_수_있다() {
        Auditable entity = new Auditable() {
            @Override
            public String resolveAuditTargetId(String entityId, String contextTargetId) {
                return entityId;
            }
        };

        AuditTargetResolver resolver = (item, ctx, action) ->
            Optional.of(new AuditTarget(ctx.getDomain(), action, ctx.getTargetId()));

        AuditContext context = new AuditContext(ChangeHistoryDomain.APPLY, ChangeActionType.UPDATE, "100",
            AuditActor.user(10L), List.of(resolver));

        context.collectChange(entity, ChangeDetail.create("Child", "560", ChangeActionType.UPDATE, "{}", "{}"));

        assertThat(context.getDetailsByTarget()).containsOnlyKeys(
            new AuditTarget(ChangeHistoryDomain.APPLY, ChangeActionType.UPDATE, "100"));
    }

    @Test
    void 분류_규칙이_중복되면_상세를_추가하지_않고_감사_예외가_발생한다() {
        AuditTargetResolver first = (entity, ctx, action) ->
            Optional.of(new AuditTarget(ChangeHistoryDomain.MEMBER, action, "7"));

        AuditTargetResolver second = (entity, ctx, action) ->
            Optional.of(new AuditTarget(ChangeHistoryDomain.APPLY, action, "7"));

        AuditContext context = new AuditContext(ChangeHistoryDomain.MEMBER, ChangeActionType.UPDATE, "7",
            AuditActor.user(10L), List.of(first, second));

        ChangeDetail detail = ChangeDetail.create("Parent", "7", ChangeActionType.UPDATE, "{}", "{}");

        assertThatThrownBy(() -> context.collectChange(AuditDummyEntity.create("부모"), detail))
            .isInstanceOf(AuditException.class)
            .extracting(e -> ((AuditException) e).getErrorCode())
            .isEqualTo(AuditErrorCode.DUPLICATE_AUDIT_TARGET_RESOLVER);

        assertThat(context.getDetails()).isEmpty();
        assertThat(context.getDetailsByTarget()).isEmpty();
    }

    @Test
    void 컨텍스트에_작업_메타데이터가_보관된다() {
        // given & when
        AuditContext context = new AuditContext(ChangeHistoryDomain.MEMBER, ChangeActionType.UPDATE, "7", AuditActor.user(10L));

        // then
        assertThat(context.getDomain()).isEqualTo(ChangeHistoryDomain.MEMBER);
        assertThat(context.getAction()).isEqualTo(ChangeActionType.UPDATE);
        assertThat(context.getTargetId()).isEqualTo("7");
        assertThat(context.getActor()).isEqualTo(AuditActor.user(10L));
        assertThat(context.getDetails()).isEmpty();
    }

    @Test
    void 수집된_변경_상세가_누적된다() {
        // given
        AuditContext context = new AuditContext(ChangeHistoryDomain.MEMBER, ChangeActionType.UPDATE, "7", null);
        ChangeDetail first = ChangeDetail.create("Member", "1", ChangeActionType.UPDATE, "{}", "{}");
        ChangeDetail second = ChangeDetail.create("Member", "2", ChangeActionType.UPDATE, "{}", "{}");

        // when
        context.addDetail(first);
        context.addDetail(second);

        // then
        assertThat(context.getDetails()).containsExactly(first, second);
    }
}
