package cn.lwccxy.knownexus.business.document.domain.vo;

import cn.lwccxy.knownexus.business.document.constant.DepartmentScope;
import cn.lwccxy.knownexus.business.document.constant.DocumentPrincipalType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 返回文档授权规则视图。 */
@Getter
@Setter
public class DocumentAclVO {
    private Long id;
    private Long docId;
    private DocumentPrincipalType principalType;
    private String principalId;
    private DepartmentScope departmentScope;
    private String createdBy;
    private LocalDateTime createdAt;
}
