package org.ject.support.common.schedule;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.ject.support.admin.mail.config.MailDispatchWorkerConfig;
import org.ject.support.common.audit.actor.AuditActor;
import org.ject.support.common.audit.actor.AuditActorContextHolder;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SchedulingConfigTest {

    private ThreadPoolTaskScheduler scheduler;

    @AfterEach
    void tearDown() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
    }

    @Test
    void 모집_스케줄러가_모집_시스템_변경_주체로_작업을_실행한다() throws Exception {
        scheduler = (ThreadPoolTaskScheduler) new SchedulingConfig().taskScheduler();
        assertScheduledActor(AuditActor.system("RECRUIT_SCHEDULER"));
    }

    @Test
    void 포트폴리오_스케줄러가_포트폴리오_시스템_변경_주체로_작업을_실행한다() throws Exception {
        scheduler = (ThreadPoolTaskScheduler) new SchedulingConfig().portfolioScheduler();
        assertScheduledActor(AuditActor.system("PORTFOLIO_SCHEDULER"));
    }

    @Test
    void 메일_스케줄러가_메일_시스템_변경_주체로_작업을_실행한다() throws Exception {
        scheduler = new MailDispatchWorkerConfig().mailDispatchScheduler();
        scheduler.initialize();
        assertScheduledActor(AuditActor.system("MAIL_DISPATCH_WORKER"));
    }

    private void assertScheduledActor(AuditActor expectedActor) throws Exception {
        CompletableFuture<AuditActor> actualActor = new CompletableFuture<>();
        scheduler.schedule(
            () -> actualActor.complete(AuditActorContextHolder.get()),
            Instant.now().plusMillis(20));

        assertThat(actualActor.get(2, TimeUnit.SECONDS)).isEqualTo(expectedActor);
    }
}
