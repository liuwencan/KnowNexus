package cn.lwccxy.knownexus.system.common.domain.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/** 管理列表分页参数，限制单页扫描规模。 */
@Data
public class PageQuery {
    @Min(1)
    private long pageNo = 1;
    @Min(1) @Max(100)
    private long pageSize = 20;
}
