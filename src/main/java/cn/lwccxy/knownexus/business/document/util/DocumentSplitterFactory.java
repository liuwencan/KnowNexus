package cn.lwccxy.knownexus.business.document.util;

import cn.lwccxy.knownexus.business.document.constant.SplitType;
import cn.lwccxy.knownexus.business.document.entity.DocumentSplitParam;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentByCharacterSplitter;
import dev.langchain4j.data.document.splitter.DocumentByLineSplitter;
import dev.langchain4j.data.document.splitter.DocumentByParagraphSplitter;
import dev.langchain4j.data.document.splitter.DocumentByRegexSplitter;

/**
 * 根据文档分段参数创建 LangChain4j 分段器。
 */
public final class DocumentSplitterFactory {

    private DocumentSplitterFactory() {
    }

    /**
     * 创建与请求参数匹配的分段器；缺失参数使用安全默认值。
     *
     * @param param 分段参数
     * @return 文档分段器
     */
    public static DocumentSplitter getInstance(DocumentSplitParam param) {
        int size = param.chunkSize() == null || param.chunkSize() < 1 ? 1000 : param.chunkSize();
        int overlap = param.overlap() == null || param.overlap() < 0 ? 0 : Math.min(param.overlap(), size - 1);
        SplitType type;
        try {
            type = SplitType.valueOf(param.splitType());
        } catch (RuntimeException exception) {
            type = SplitType.LENGTH;
        }
        return switch (type) {
            case TITLE, SEPARATOR -> new DocumentByLineSplitter(size, overlap);
            case REGEX -> new DocumentByRegexSplitter(param.regex() == null ? "\\n+" : param.regex(), "\n", size, overlap);
            case SMART -> new DocumentByParagraphSplitter(size, overlap);
            case LENGTH -> new DocumentByCharacterSplitter(size, overlap);
        };
    }
}
