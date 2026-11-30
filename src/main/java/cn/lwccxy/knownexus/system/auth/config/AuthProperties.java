package cn.lwccxy.knownexus.system.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 认证初始化和管理员凭据配置；密码只允许来自环境变量或本地忽略配置。 */
@Data
@ConfigurationProperties(prefix = "knownexus.auth")
public class AuthProperties {
    private AdminProperties admin = new AdminProperties();

    /** 管理员引导配置。 */
    @Data
    public static class AdminProperties {
        private boolean enabled;
        private String username;
        private String password;
        private String employeeNo = "SYSTEM-ADMIN";
    }
}
