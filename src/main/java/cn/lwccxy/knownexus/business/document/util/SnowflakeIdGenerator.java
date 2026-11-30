package cn.lwccxy.knownexus.business.document.util;

import java.util.UUID;

/**
 * 生成用于文档分片的唯一字符串标识。
 */
public final class SnowflakeIdGenerator {

    private static final SnowflakeIdGenerator INSTANCE = new SnowflakeIdGenerator();

    private SnowflakeIdGenerator() {
    }

    /**
     * 返回共享生成器实例。
     *
     * @return 生成器实例
     */
    public static SnowflakeIdGenerator getInstance() {
        return INSTANCE;
    }

    /**
     * 生成去除分隔符的唯一标识。
     *
     * @return 唯一标识字符串
     */
    public String nextIdStr() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
