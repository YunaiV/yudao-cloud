package cn.iocoder.yudao.module.report.framework.ajreport.core.util;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import cn.iocoder.yudao.module.infra.api.file.FileApi;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

import java.util.Collections;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

/**
 * {@link AjDashboardImageUtils} 的单元测试类
 *
 * 按地址查找登记记录、同名取最后一条、大小上限和读取存储失败的处理由 FileServiceImplTest 覆盖
 *
 * @author 芋道源码
 */
public class AjDashboardImageUtilsTest extends BaseMockitoUnitTest {

    /**
     * 文件服务中的图片地址
     */
    private static final String URL = "http://files.test/a.png";
    /**
     * 图片内容
     */
    private static final byte[] CONTENT = {1, 2, 3};

    @Mock
    private FileApi fileApi;

    @Test
    public void testRead_hostFile() {
        // mock 方法：文件服务按已登记的地址读取到内容
        when(fileApi.getFileContentByUrl(URL, 1024)).thenReturn(CONTENT);
        when(fileApi.getFileContentByUrl(URL, CONTENT.length)).thenReturn(CONTENT);

        // 调用
        byte[] result = AjDashboardImageUtils.read(fileApi, URL, 1024);
        byte[] result2 = AjDashboardImageUtils.read(fileApi, URL, CONTENT.length);
        // 断言：大小上限原样交给文件服务
        assertArrayEquals(CONTENT, result);
        assertArrayEquals(CONTENT, result2);
    }

    @Test
    public void testRead_queryStringAndAnchorStripped() {
        // mock 方法：文件服务按已登记的地址读取到内容
        when(fileApi.getFileContentByUrl(URL, 1024)).thenReturn(CONTENT);

        // 调用：首尾空格、查询串、锚点被去掉后仍能命中
        byte[] result = AjDashboardImageUtils.read(fileApi, " " + URL + "?X-Amz-Signature=abc#frag ", 1024);
        // 锚点在查询串之前：从锚点处截断
        byte[] result2 = AjDashboardImageUtils.read(fileApi, URL + "#frag?X-Amz-Signature=abc", 1024);
        // 断言
        assertArrayEquals(CONTENT, result);
        assertArrayEquals(CONTENT, result2);
    }

    @Test
    public void testRead_notHostFile_neverReads() {
        // 调用，并断言：非宿主文件地址（含内网地址、其他域名、空串、null）均返回 null
        for (String url : new String[]{"http://169.254.169.254/latest/meta-data", "http://evil.example/x.png",
                "file:///etc/passwd", "image/abc", "", "  ", null}) {
            assertNull(AjDashboardImageUtils.read(fileApi, url, 1024), String.valueOf(url));
        }
        // 断言：空串、空白、null 不查询文件服务，其余 4 个地址都只按登记记录查找
        verify(fileApi, times(4)).getFileContentByUrl(any(), eq(1024L));
    }

    @Test
    public void testRead_tooLongUrl_noQuery() {
        // 准备参数：地址长度超过上限
        String url = "http://files.test/" + String.join("", Collections.nCopies(1024, "a"));

        // 调用
        byte[] result = AjDashboardImageUtils.read(fileApi, url, 1024);
        // 断言：返回 null，且不查询文件服务
        assertNull(result);
        verifyNoInteractions(fileApi);
    }

    @Test
    public void testRead_queryFailure_throws() {
        // mock 方法：文件服务查询文件记录失败
        IllegalStateException exception = new IllegalStateException("查询文件记录失败");
        when(fileApi.getFileContentByUrl(URL, 1024)).thenThrow(exception);

        // 调用，并断言异常：查库异常继续上抛，不被吞成 null
        assertSame(exception, assertThrows(IllegalStateException.class, () -> AjDashboardImageUtils.read(fileApi, URL, 1024)));
    }

    @Test
    public void testRead_remoteFile() {
        // mock 方法：远程调用时执行 FileApi 的默认方法，由 RPC 接口返回内容
        when(fileApi.getFileContentByUrl(URL, 1024)).thenCallRealMethod();
        when(fileApi.getRegisteredFileContent(URL, 1024)).thenReturn(success(CONTENT));

        // 调用
        byte[] result = AjDashboardImageUtils.read(fileApi, URL, 1024);
        // 断言
        assertArrayEquals(CONTENT, result);
    }

    @Test
    public void testRead_remoteFileServiceUnavailable() {
        // mock 方法：远程调用时，存储异常被包装成失败的 CommonResult
        when(fileApi.getFileContentByUrl(URL, 1024)).thenCallRealMethod();
        when(fileApi.getRegisteredFileContent(URL, 1024)).thenReturn(CommonResult.error(500, "存储不可用"));

        // 调用
        byte[] result = AjDashboardImageUtils.read(fileApi, URL, 1024);
        // 断言：返回 null，由调用方保留原地址
        assertNull(result);
    }

}
