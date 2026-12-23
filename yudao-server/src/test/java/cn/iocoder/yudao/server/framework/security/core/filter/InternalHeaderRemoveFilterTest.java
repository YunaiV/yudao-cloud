package cn.iocoder.yudao.server.framework.security.core.filter;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link InternalHeaderRemoveFilter} 的单元测试
 *
 * @author 芋道源码
 */
public class InternalHeaderRemoveFilterTest {

    private final InternalHeaderRemoveFilter filter = new InternalHeaderRemoveFilter();

    @Test
    public void testDoFilter_removeInternalHeaders() throws Exception {
        // 准备参数：大小写变体的内部 Header，以及正常的 Header
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin-api/system/user/page");
        request.addHeader("Login-User", "forged");
        request.addHeader("DATA-PERMISSION-ENABLE", "false");
        request.addHeader("Authorization", "Bearer test");
        request.addHeader("tenant-id", "1");

        // 调用
        HttpServletRequest result = doFilter(request);
        // 断言：移除内部 Header
        assertNull(result.getHeader("login-user"));
        assertNull(result.getHeader("Login-User"));
        assertFalse(result.getHeaders("login-user").hasMoreElements());
        assertNull(result.getHeader("data-permission-enable"));
        assertFalse(result.getHeaders("data-permission-enable").hasMoreElements());
        // 断言：保留正常的 Header
        List<String> headerNames = Collections.list(result.getHeaderNames());
        assertEquals(2, headerNames.size());
        assertTrue(headerNames.contains("Authorization"));
        assertTrue(headerNames.contains("tenant-id"));
        assertEquals("Bearer test", result.getHeader("Authorization"));
        assertEquals("1", result.getHeader("tenant-id"));
    }

    @Test
    public void testDoFilter_onlyDataPermissionHeader() throws Exception {
        // 准备参数
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/rpc-api/system/user/get");
        request.addHeader("data-permission-enable", "false");

        // 调用
        HttpServletRequest result = doFilter(request);
        // 断言
        assertNull(result.getHeader("data-permission-enable"));
        assertFalse(result.getHeaderNames().hasMoreElements());
    }

    @Test
    public void testDoFilter_noInternalHeader() throws Exception {
        // 准备参数
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/admin-api/system/user/page");
        request.addHeader("Authorization", "Bearer test");

        // 调用
        HttpServletRequest result = doFilter(request);
        // 断言：不包装请求
        assertSame(request, result);
    }

    private HttpServletRequest doFilter(MockHttpServletRequest request) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest());
        return (HttpServletRequest) chain.getRequest();
    }

}
