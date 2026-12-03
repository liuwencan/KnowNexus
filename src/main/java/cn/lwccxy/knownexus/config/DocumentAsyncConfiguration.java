package cn.lwccxy.knownexus.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/** 启用文档分块事务提交后的异步向量化，避免监听器复用已提交的事务线程。 */
@Configuration
@EnableAsync
public class DocumentAsyncConfiguration {

    /**
     * 注册文档事件监听器使用的有界线程池，由 Spring 管理初始化和关闭。
     *
     * @return 提交后执行向量化任务的专用线程池
     */
    @Bean("eventListenerExecutor")
    public ThreadPoolTaskExecutor eventListenerExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("document-event-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        return executor;
    }
}
