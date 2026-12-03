package cn.lwccxy.knownexus.business.chat.enums;

/** 对话入口意图，仅决定是否进入后续知识检索流程。 */
public enum ChatIntent {
    /** 无需检索，由应用返回固定的知识库能力说明。 */
    CHAT,

    /** 需要查询企业内部知识，继续执行查询改写、路由和检索。 */
    KNOWLEDGE_RETRIEVAL
}
