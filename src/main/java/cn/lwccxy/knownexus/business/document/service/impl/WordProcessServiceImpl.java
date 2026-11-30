package cn.lwccxy.knownexus.business.document.service.impl;

import cn.lwccxy.knownexus.business.document.constant.FileType;
import cn.lwccxy.knownexus.business.document.constant.BaseType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * word文档处理服务实现类
 */
@Slf4j
@Service
public class WordProcessServiceImpl extends MinerUProcessBaseServiceImpl {

    @Override
    public boolean supports(FileType fileType, BaseType knowledgeBaseType) {
        return fileType == FileType.DOC;
    }
}

