package cn.lwccxy.knownexus.business.chat.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** SSE 推送事件类型，统一维护事件名称和中文说明。 */
@Getter
@RequiredArgsConstructor
public enum SseEventType {
    /** 查询改写开始。 */
    QUERY_REWRITE_START("query_rewrite_start", "查询改写开始"),

    /** 查询改写完成。 */
    QUERY_REWRITE_COMPLETE("query_rewrite_complete", "查询改写完成"),

    /** 查询路由开始。 */
    QUERY_ROUTE_START("query_route_start", "查询路由开始"),

    /** 查询路由完成。 */
    QUERY_ROUTE_COMPLETE("query_route_complete", "查询路由完成"),

    /** 意图识别开始。 */
    INTENT_RECOGNITION_START("intent_recognition_start", "意图识别开始"),

    /** 意图识别完成。 */
    INTENT_RECOGNITION_COMPLETE("intent_recognition_complete", "意图识别完成"),

    /** RAG 引用列表。 */
    REFERENCES("references", "RAG 引用");

    /** SSE 的事件名称，可用于事件的 name 和数据中的 type 字段。 */
    private final String eventName;

    /** 事件的中文说明。 */
    private final String description;
}
