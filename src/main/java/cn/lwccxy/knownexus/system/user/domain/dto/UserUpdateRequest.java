package cn.lwccxy.knownexus.system.user.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员更新用户资料或状态请求，不接受直接修改密码。 */
@Data
public class UserUpdateRequest {
    @NotBlank @Size(max = 128)
    private String realName;
    @Size(max = 512)
    private String avatarUrl;
    private Long departmentId;
    @Min(0) @Max(2)
    private Integer status;
}
