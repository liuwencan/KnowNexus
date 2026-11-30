package cn.lwccxy.knownexus.business.document.constant;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 文档处理分布式锁声明。具体锁拦截器可在基础设施模块中按此元数据接入。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DistributeLock {

    String scene();

    String keyExpression();

    long waitTime() default 0;
}
