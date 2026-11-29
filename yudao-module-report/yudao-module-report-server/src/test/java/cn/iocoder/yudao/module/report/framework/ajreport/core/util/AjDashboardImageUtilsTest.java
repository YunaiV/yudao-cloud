package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

/**
 * {@link AjDashboardImageUtils} 的单元测试类
 *
 * @author 芋道源码
 */
public class AjDashboardImageUtilsTest extends BaseMockitoUnitTest {

    @Mock
    private FileApi fileApi;

    @Test
    public void testRead_queryStringAndAnchorStripped() {
        // mock 方法
        String url = "http://files.test/a.png";
        byte[] content = {1, 2, 3};
        when(fileApi.getRegisteredFileContent(url, 1024)).thenReturn(success(content));
        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            springUtil.when(() -> SpringUtil.getBean(FileApi.class)).thenReturn(fileApi);

            // 调用并断言
            assertArrayEquals(content, AjDashboardImageUtils.read(" " + url + "?sign=test#preview ", 1024));
        }
    }

    @Test
    public void testRead_fileServiceUnavailable() {
        // mock 方法
        String url = "http://files.test/a.png";
        when(fileApi.getRegisteredFileContent(url, 1024)).thenThrow(new IllegalStateException("存储不可用"));
        try (MockedStatic<SpringUtil> springUtil = mockStatic(SpringUtil.class)) {
            springUtil.when(() -> SpringUtil.getBean(FileApi.class)).thenReturn(fileApi);

            // 调用并断言
            assertNull(AjDashboardImageUtils.read(url, 1024));
        }
    }

}
