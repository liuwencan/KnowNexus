package cn.lwccxy.knownexus.business.chat.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Locale;

/** 对话消息角色枚举；持久化时使用枚举名称 USER 或 ASSISTANT。 */
public enum ChatMessageRole {
    /** 用户消息。 */
    USER,

    /** 助手消息。 */
    ASSISTANT;

    /**
     * 将请求中的角色文本转换为枚举，兼容大小写差异。
     *
     * @param value 请求角色文本
     * @return 对应消息角色
     * @throws IllegalArgumentException 角色不属于已支持的枚举值时抛出
     */
    @JsonCreator
    public static ChatMessageRole fromValue(String value) {
        if (value == null) {
            return null;
        }
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
