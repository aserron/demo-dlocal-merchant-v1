package com.dlocal.pm.infrastructure.config;

import com.dlocal.pm.application.port.in.ProcessPendingTransactionsUseCase;
import com.dlocal.pm.infrastructure.adapter.in.scheduler.PendingTransactionScheduler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class SchedulerConfig {

    @Bean
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("pm-batch-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        return scheduler;
    }

    @Bean
    public PendingTransactionScheduler pendingTransactionScheduler(ProcessPendingTransactionsUseCase useCase) {
        return new PendingTransactionScheduler(useCase);
    }
}
