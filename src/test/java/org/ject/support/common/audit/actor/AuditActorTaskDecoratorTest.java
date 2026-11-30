package org.ject.support.common.audit.actor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AuditActorTaskDecoratorTest {

    @AfterEach
    void tearDown() {
        AuditActorContextHolder.restore(null);
    }

    @Test
    void 고정_시스템_주체를_작업_실행_동안만_설정한다() {
        Runnable decorated = new AuditActorTaskDecorator("RECRUIT_SCHEDULER").decorate(
            () -> assertThat(AuditActorContextHolder.get())
                .isEqualTo(AuditActor.system("RECRUIT_SCHEDULER")));

        decorated.run();

        assertThat(AuditActorContextHolder.get()).isNull();
    }

}
