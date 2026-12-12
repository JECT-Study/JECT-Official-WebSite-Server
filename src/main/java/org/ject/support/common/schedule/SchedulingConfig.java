package org.ject.support.common.schedule;

import org.ject.support.common.audit.actor.AuditActorTaskDecorator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class SchedulingConfig {

    private static final String PREFIX = "RECRUIT-SCHEDULER-";

    @Bean("recruitScheduler")
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix(PREFIX);
        scheduler.setTaskDecorator(new AuditActorTaskDecorator("RECRUIT_SCHEDULER"));
        scheduler.initialize();
        return scheduler;
    }

    // 포트폴리오 파일 삭제 이벤트와 삭제 재시도 작업이 함께 사용하는 스케줄러
    @Bean("portfolioScheduler")
    public TaskScheduler portfolioScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("PORTFOLIO-SCHEDULER-");
        scheduler.setTaskDecorator(new AuditActorTaskDecorator("PORTFOLIO_SCHEDULER"));
        scheduler.initialize();
        return scheduler;
    }
}
