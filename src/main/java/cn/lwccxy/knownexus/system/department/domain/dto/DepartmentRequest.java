package cn.lwccxy.knownexus.system.department.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员创建或更新部门请求。 */
@Data
public class DepartmentRequest {
    private Long parentId;
    @NotBlank @Size(max = 128)
    private String name;
    private Integer sortOrder;
    @Min(0) @Max(1)
    private Integer status;
}
