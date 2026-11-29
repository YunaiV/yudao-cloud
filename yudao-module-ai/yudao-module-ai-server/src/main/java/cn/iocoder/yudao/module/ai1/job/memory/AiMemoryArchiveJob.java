package cn.iocoder.yudao.module.ai1.job.memory;

import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.module.ai1.service.memory.AiAgentMemoryService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * AI 长期记忆归档 Job
 *
 * @author 芋道源码
 */
@Component
public class AiMemoryArchiveJob {

    @Resource
    private AiAgentMemoryService memoryService;

    @XxlJob("aiMemoryArchiveJob")
    @TenantJob
    public void execute(String param) {
        int count = memoryService.archiveMemory();
        XxlJobHelper.log(String.format("AI 长期记忆归档：归档 %s 个用户", count));
    }

}
