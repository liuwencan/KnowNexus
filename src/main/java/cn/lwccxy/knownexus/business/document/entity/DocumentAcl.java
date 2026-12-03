package cn.lwccxy.knownexus.business.document.entity;

import cn.lwccxy.knownexus.business.document.constant.DepartmentScope;
import cn.lwccxy.knownexus.business.document.constant.DocumentPrincipalType;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 映射文档访问授权规则。 */
@Getter
@Setter
@TableName("document_acl")
public class DocumentAcl {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long docId;
    private DocumentPrincipalType principalType;
    private String principalId;
    private DepartmentScope departmentScope;
    private String createdBy;
    private LocalDateTime createdAt;
}
