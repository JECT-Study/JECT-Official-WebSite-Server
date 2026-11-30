package org.ject.support.common.audit.actor;

import static org.assertj.core.api.Assertions.assertThat;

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
}
