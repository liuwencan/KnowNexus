package cn.lwccxy.knownexus.system.auth.service;

import cn.dev33.satoken.stp.StpInterface;
import cn.lwccxy.knownexus.system.user.mapper.UserRoleMapper;
import org.springframework.stereotype.Component;

import java.util.List;

/** 从数据库动态提供 Sa-Token 所需的用户角色。 */
@Component
public class RbacStpInterface implements StpInterface {
    private final UserRoleMapper userRoleMapper;

    /**
     * 构造角色加载器。
     *
     * @param userRoleMapper 用户角色 Mapper
     */
    public RbacStpInterface(UserRoleMapper userRoleMapper) {
        this.userRoleMapper = userRoleMapper;
    }

    /**
     * 当前模型没有权限点表，因此不声明普通权限点。
     *
     * @param loginId 登录主体标识
     * @param loginType Sa-Token 登录类型
     * @return 空权限点列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return List.of();
    }

    /**
     * 加载用户当前有效的角色编码，确保权限变更可即时生效。
     *
     * @param loginId 登录主体标识
     * @param loginType Sa-Token 登录类型
     * @return 角色编码列表
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return userRoleMapper.selectRoleScopes(Long.valueOf(String.valueOf(loginId))).stream()
                .map(UserRoleMapper.RoleScopeRecord::getRoleCode)
                .distinct()
                .toList();
    }
}
