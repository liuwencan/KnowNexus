package cn.lwccxy.knownexus.business.document.service.impl;

import cn.lwccxy.knownexus.business.document.constant.FileType;
import cn.lwccxy.knownexus.business.document.constant.BaseType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 文件处理服务 - 负责文档转换处理
 */
@Slf4j
@Service
public class PdfProcessServiceImpl extends MinerUProcessBaseServiceImpl {

    @Override
    public boolean supports(FileType fileType, BaseType knowledgeBaseType) {
        return fileType == FileType.PDF;
    }
}

