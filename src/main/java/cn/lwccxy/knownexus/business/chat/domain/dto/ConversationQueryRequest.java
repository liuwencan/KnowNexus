package cn.lwccxy.knownexus.business.chat.domain.dto;

import cn.lwccxy.knownexus.system.common.domain.dto.PageQuery;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 会话列表筛选和分页参数。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConversationQueryRequest extends PageQuery {
    @Size(max = 64)
    private String kbId;

    @Size(max = 512)
    private String title;

    @Size(max = 32)
    private String status;
}
