package cn.lwccxy.knownexus.business.document.util;

import cn.lwccxy.knownexus.business.document.constant.SplitType;
import cn.lwccxy.knownexus.business.document.entity.DocumentSplitParam;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentByCharacterSplitter;
import dev.langchain4j.data.document.splitter.DocumentByParagraphSplitter;
import dev.langchain4j.data.document.splitter.DocumentByRegexSplitter;
import org.springframework.util.Assert;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 根据文档分段参数创建 LangChain4j 分段器。
 */
public final class DocumentSplitterFactory {

    /** 禁止实例化无状态的分块器工厂。 */
    private DocumentSplitterFactory() {
    }

    /**
     * 创建与请求参数匹配的分段器；缺失参数使用安全默认值。
     *
     * @param param 分段参数
     * @return 文档分段器
     */
    public static DocumentSplitter getInstance(DocumentSplitParam param) {
        DocumentSplitParam normalized = normalize(param);
        int size = normalized.chunkSize();
        int overlap = normalized.overlap();
        DocumentSplitter fallback = new DocumentByCharacterSplitter(size, overlap);
        return switch (SplitType.valueOf(normalized.splitType())) {
            case TITLE -> new DocumentByRegexSplitter("(?m)(?=^#{1," + normalized.titleLevel()
                    + "}[\\t ]+)", "\n", size, overlap, fallback);
            case SEPARATOR -> new DocumentByRegexSplitter(Pattern.quote(normalized.separator()),
                    normalized.separator(), size, overlap, fallback);
            case REGEX -> new DocumentByRegexSplitter(normalized.regex(), "\n", size, overlap, fallback);
            case SMART -> new DocumentByParagraphSplitter(size, overlap);
            case LENGTH -> fallback;
        };
    }

    /**
     * 补齐默认值并校验策略配置，拒绝无效参数而非静默改用其他策略。
     *
     * @param param 请求参数，空值使用按长度分块的默认配置
     * @return 已校验且包含默认值的配置
     * @throws IllegalArgumentException 长度、重叠范围或策略专用参数不合法时抛出
     */
    public static DocumentSplitParam normalize(DocumentSplitParam param) {
        DocumentSplitParam source = param == null
                ? new DocumentSplitParam("LENGTH", 1000, 0, null, null, null) : param;
        int size = source.chunkSize() == null ? 1000 : source.chunkSize();
        int overlap = source.overlap() == null ? 0 : source.overlap();
        Assert.isTrue(size >= 1 && size <= 20000, "分块长度必须在 1 到 20000 之间");
        Assert.isTrue(overlap >= 0 && overlap < size, "重叠长度必须大于等于 0 且小于分块长度");
        SplitType type;
        try {
            type = SplitType.valueOf(source.splitType());
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("不支持的分块策略", exception);
        }
        int titleLevel = source.titleLevel() == null ? 2 : source.titleLevel();
        if (type == SplitType.TITLE) {
            Assert.isTrue(titleLevel >= 1 && titleLevel <= 6, "标题层级必须在 1 到 6 之间");
        }
        if (type == SplitType.SEPARATOR) {
            Assert.isTrue(source.separator() != null && !source.separator().isEmpty()
                    && source.separator().length() <= 128, "分隔符长度必须在 1 到 128 之间");
        }
        if (type == SplitType.REGEX) {
            Assert.hasText(source.regex(), "正则表达式不能为空");
            Assert.isTrue(source.regex().length() <= 1024, "正则表达式不能超过 1024 个字符");
            try {
                Pattern.compile(source.regex());
            } catch (PatternSyntaxException exception) {
                throw new IllegalArgumentException("正则表达式不合法", exception);
            }
        }
        return new DocumentSplitParam(type.name(), size, overlap, titleLevel, source.separator(), source.regex());
    }
}
