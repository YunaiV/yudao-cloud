package cn.iocoder.yudao.module.ai.dal.mysql.automation;

import cn.iocoder.yudao.framework.mybatis.core.mapper.BaseMapperX;
import cn.iocoder.yudao.module.ai.dal.dataobject.automation.AiAutomationDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * AI 定时任务 Mapper
 *
 * @author 芋道源码
 */
@Mapper
public interface AiAutomationMapper extends BaseMapperX<AiAutomationDO> {

    default AiAutomationDO selectFirstByTargetTypeAndTargetId(Integer targetType, Long targetId) {
        return selectFirstOne(AiAutomationDO::getTargetType, targetType, AiAutomationDO::getTargetId, targetId);
    }

}
