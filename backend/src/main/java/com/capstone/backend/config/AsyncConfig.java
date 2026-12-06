package com.capstone.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Runs detonations off the HTTP request thread. The pool is single-threaded because there is one
 * detonation VM — runs serialise rather than racing for the guest — with a small queue so bursts are
 * accepted (202) and processed in order instead of blocking callers.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    private static final Logger logger = LoggerFactory.getLogger(AsyncConfig.class);

    @Bean("detonationExecutor")
    public Executor detonationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("detonation-");
        executor.initialize();
        return executor;
    }

    /**
     * AI 보안 점검 전용 풀. 기폭 풀과 분리해 수십 초 걸리는 API 호출이 VM 큐를 막지 않게 한다.
     * 큐가 가득 차면 예외를 던지지 않고 버린다: 리스너는 텔레메트리 커밋 직후 요청 스레드에서 제출되므로,
     * 예외가 나면 이미 저장된 수집 요청이 500으로 보이기 때문이다.
     */
    @Bean("analysisExecutor")
    public Executor analysisExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("analysis-");
        executor.setRejectedExecutionHandler((task, pool) ->
                logger.warn("AI assessment queue is full; dropping an assessment request."));
        executor.initialize();
        return executor;
    }
}
