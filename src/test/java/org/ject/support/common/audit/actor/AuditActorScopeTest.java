package org.ject.support.common.audit.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AuditActorScopeTest {

    @AfterEach
    void tearDown() {
        AuditActorContextHolder.restore(null);
    }

    @Test
    void 시스템_변경_주체_범위가_끝나면_이전_상태로_복원한다() {
        AuditActorScope.runAsSystem("RECRUIT_SCHEDULER", () ->
            assertThat(AuditActorContextHolder.get()).isEqualTo(AuditActor.system("RECRUIT_SCHEDULER")));

        assertThat(AuditActorContextHolder.get()).isNull();
    }

    @Test
    void 중첩_순서와_다르게_범위를_닫으려_하면_현재_변경_주체를_유지한다() {
        try (AuditActorScope outer = AuditActorScope.openSystem("OUTER");
             AuditActorScope inner = AuditActorScope.openSystem("INNER")) {
            assertThatThrownBy(outer::close)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("변경 주체 범위는 중첩한 순서대로 닫아야 합니다.");
            assertThat(AuditActorContextHolder.get()).isEqualTo(AuditActor.system("INNER"));
        }

        assertThat(AuditActorContextHolder.get()).isNull();
    }
}
