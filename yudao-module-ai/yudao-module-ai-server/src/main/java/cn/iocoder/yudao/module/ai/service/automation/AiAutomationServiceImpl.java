package cn.iocoder.yudao.module.ai.service.automation;

import cn.iocoder.yudao.module.ai.dal.dataobject.automation.AiAutomationDO;
import cn.iocoder.yudao.module.ai.dal.mysql.automation.AiAutomationMapper;
import cn.iocoder.yudao.module.ai.enums.automation.AiAutomationTargetTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;

import static cn.iocoder.yudao.framework.common.exception.util.ServiceExceptionUtil.exception;
import static cn.iocoder.yudao.module.ai.enums.ErrorCodeConstants.AUTOMATION_WORKFLOW_USED;

/**
 * AI 定时任务 Service 实现类
 *
 * 被定时任务使用的工作流禁止删除，与「工作流已被 Agent 挂载」一致
 *
 * @author 芋道源码
 */
@Service
@Validated
public class AiAutomationServiceImpl implements AiAutomationService {

    @Resource
    private AiAutomationMapper automationMapper;

    // ========== 引用校验：删除工作流时使用 ==========

    @Override
    public void validateWorkflowNotUsed(Long workflowId) {
        AiAutomationDO automation = automationMapper.selectFirstByTargetTypeAndTargetId(
                AiAutomationTargetTypeEnum.WORKFLOW.getType(), workflowId);
        if (automation != null) {
            throw exception(AUTOMATION_WORKFLOW_USED);
        }
    }

}
