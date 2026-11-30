package cn.lwccxy.knownexus.system.role.domain.vo;

import lombok.Data;

/** 角色接口视图。 */
@Data
public class RoleVO {
    private Long id;
    private String code;
    private String name;
    private String description;
}
