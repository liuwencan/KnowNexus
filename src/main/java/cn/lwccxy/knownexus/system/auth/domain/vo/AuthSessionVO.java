package cn.lwccxy.knownexus.system.auth.domain.vo;

import cn.lwccxy.knownexus.system.user.domain.vo.UserVO;
import lombok.Data;

/** 登录成功响应视图。 */
@Data
public class AuthSessionVO {
    private String tokenName;
    private String tokenValue;
    private UserVO user;
}
