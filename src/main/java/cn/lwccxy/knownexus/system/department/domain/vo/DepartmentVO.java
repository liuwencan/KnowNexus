package cn.lwccxy.knownexus.system.department.domain.vo;

import lombok.Data;

/** 部门接口视图。 */
@Data
public class DepartmentVO {
    private Long id;
    private Long parentId;
    private String name;
    private String path;
    private Integer sortOrder;
    private Integer status;
}
