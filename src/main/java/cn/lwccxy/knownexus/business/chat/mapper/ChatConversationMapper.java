package cn.lwccxy.knownexus.business.chat.mapper;

import cn.lwccxy.knownexus.business.chat.domain.entity.ChatConversation;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 会话表数据访问接口，基础 CRUD 由 MyBatis-Plus 提供。 */
@Mapper
public interface ChatConversationMapper extends BaseMapper<ChatConversation> {
}
