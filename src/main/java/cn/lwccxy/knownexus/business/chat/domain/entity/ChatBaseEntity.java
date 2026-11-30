package cn.lwccxy.knownexus.business.chat.domain.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 会话领域表共用的审计、乐观锁和逻辑删除字段。 */
@Getter
@Setter
public class ChatBaseEntity {
    @TableField(fill = FieldFill.INSERT)
    protected LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    protected LocalDateTime updatedAt;

    @Version
    protected Integer lockVersion;

    @TableLogic
    protected Integer deleted;
}
