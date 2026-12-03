package cn.lwccxy.knownexus.business.document.domain.dto;

import cn.lwccxy.knownexus.business.document.constant.DepartmentScope;
import cn.lwccxy.knownexus.business.document.constant.DocumentPrincipalType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** 接收文档授权主体和部门继承范围。 */
@Getter
@Setter
public class DocumentAclRequest {
    @NotNull
    private DocumentPrincipalType principalType;

    @NotBlank
    @Pattern(regexp = "^[1-9][0-9]*$", message = "principalId must be a positive numeric ID")
    private String principalId;

    private DepartmentScope departmentScope = DepartmentScope.SELF_ONLY;
}
