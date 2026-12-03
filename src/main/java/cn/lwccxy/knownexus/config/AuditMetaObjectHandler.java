package cn.lwccxy.knownexus.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/** 填充实体中已声明自动填充的审计时间，避免向数据库非空字段写入空值。 */
@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    /**
     * 插入时补齐创建时间和修改时间，保留调用方已提供的时间。
     *
     * @param metaObject 当前待插入实体，仅处理已声明插入填充的字段
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
    }

    /**
     * 更新时刷新修改时间，保持创建时间不变。
     *
     * @param metaObject 当前待更新实体，由 MyBatis-Plus 的更新填充流程调用
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        // 从数据库加载的实体通常已带旧修改时间，必须覆盖才能反映本次更新。
        setFieldValByName("updatedAt", LocalDateTime.now(), metaObject);
    }
}
