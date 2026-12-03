package cn.lwccxy.knownexus.rag.model;

import cn.lwccxy.knownexus.business.chat.enums.ChatIntent;

/**
 * 应用层校验后的意图识别结果，不作为聊天正文写入会话记忆。
 *
 * @param intent 二分类意图
 * @param reasoning 分类依据或安全的回退说明
 * @param confidence 置信度，范围为零到一，识别失败回退时为零
 */
public record IntentRecognitionResult(ChatIntent intent, String reasoning, double confidence) {
}
