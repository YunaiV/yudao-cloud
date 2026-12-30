package cn.iocoder.yudao.module.ai.service.automation;

/**
 * AI 定时任务 Service 接口
 *
 * @author 芋道源码
 */
public interface AiAutomationService {

    // ========== 引用校验：删除工作流时使用 ==========

    /**
     * 校验工作流没有被定时任务使用
     *
     * @param workflowId 工作流编号
     */
    void validateWorkflowNotUsed(Long workflowId);

}
