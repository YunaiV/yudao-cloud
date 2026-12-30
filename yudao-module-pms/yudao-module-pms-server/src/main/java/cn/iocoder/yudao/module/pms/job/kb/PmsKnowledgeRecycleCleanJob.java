package cn.iocoder.yudao.module.pms.job.kb;

import cn.iocoder.yudao.framework.tenant.core.job.TenantJob;
import cn.iocoder.yudao.module.pms.service.kb.recycle.PmsKnowledgeRecycleService;
import com.xxl.job.core.handler.annotation.XxlJob;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * PMS 知识库回收站到期清理 Job
 *
 * @author 芋道源码
 */
@Component
@Slf4j
public class PmsKnowledgeRecycleCleanJob {

    /**
     * 回收站文档的保留天数
     */
    private static final int RETAIN_DAYS = 30;

    @Resource
    private PmsKnowledgeRecycleService recycleService;

    @XxlJob("pmsKnowledgeRecycleCleanJob")
    @TenantJob
    public String execute() {
        LocalDateTime deleteTime = LocalDateTime.now().minusDays(RETAIN_DAYS);
        int cleanCount = recycleService.deleteExpiredRecycleRecordList(deleteTime);
        log.info("[execute][cleanCount({}) 清理知识库到期回收站记录完成]", cleanCount);
        return String.format("清理知识库到期回收站记录 %s 条", cleanCount);
    }

}
