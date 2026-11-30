package cn.lwccxy.knownexus.system.user.domain.vo;

import cn.lwccxy.knownexus.system.role.domain.vo.RoleVO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 用户公开视图，不包含密码和软删除内部字段。 */
@Data
public class UserVO {
    private Long id;
    private String employeeNo;
    private String username;
    private String realName;
    private Long departmentId;
    private String avatarUrl;
    private Integer status;
    private LocalDateTime createdAt;
    private List<RoleVO> roles;
}
