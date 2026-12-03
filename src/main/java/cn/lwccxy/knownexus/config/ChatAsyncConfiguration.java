package cn.lwccxy.knownexus.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/** 使用独立有界线程池执行聊天 RAG 前置流程，避免阻塞 SSE 建流及文档向量化任务。 */
@Configuration
public class ChatAsyncConfiguration {

    /**
     * 注册聊天专用线程池；容量耗尽时拒绝任务，禁止退回请求线程执行耗时流程。
     *
     * @return 由 Spring 管理初始化与关闭的聊天线程池
     */
    @Bean("chatStreamExecutor")
    public ThreadPoolTaskExecutor chatStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(32);
        executor.setThreadNamePrefix("chat-stream-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
