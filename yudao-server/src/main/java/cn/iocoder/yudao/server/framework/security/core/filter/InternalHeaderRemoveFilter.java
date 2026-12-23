package cn.iocoder.yudao.server.framework.security.core.filter;

import cn.iocoder.yudao.framework.common.enums.WebFilterOrderEnum;
import cn.iocoder.yudao.framework.security.core.util.SecurityFrameworkUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/**
 * 移除外部请求携带的内部 Header 的过滤器，避免伪造模拟
 *
 * 单体启动时，请求不经过 yudao-gateway 网关，模块之间也不使用 Feign 调用，所以 login-user、data-permission-enable 只可能来自外部。
 * 移除后，登录用户统一基于访问令牌获得。
 *
 * 注意：只用于 yudao-server 单体。微服务部署时，由网关移除，服务之间仍然需要透传
 *
 * @author 芋道源码
 */
@Component
@Order(WebFilterOrderEnum.REQUEST_BODY_CACHE_FILTER - 1) // 需要保证在读取内部 Header 的过滤器前面
public class InternalHeaderRemoveFilter extends OncePerRequestFilter {

    /**
     * 数据权限是否开启的 Header
     *
     * copy from yudao-spring-boot-starter-biz-data-permission 的 DataPermissionRequestInterceptor 类，避免依赖 Feign
     */
    private static final String DATA_PERMISSION_ENABLE_HEADER = "data-permission-enable";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // 如果不包含，直接继续
        if (request.getHeader(SecurityFrameworkUtils.LOGIN_USER_HEADER) == null
                && request.getHeader(DATA_PERMISSION_ENABLE_HEADER) == null) {
            chain.doFilter(request, response);
            return;
        }
        // 如果包含，则移除
        chain.doFilter(new InternalHeaderRemoveRequestWrapper(request), response);
    }

    private static boolean isInternalHeader(String name) {
        return SecurityFrameworkUtils.LOGIN_USER_HEADER.equalsIgnoreCase(name)
                || DATA_PERMISSION_ENABLE_HEADER.equalsIgnoreCase(name);
    }

    private static class InternalHeaderRemoveRequestWrapper extends HttpServletRequestWrapper {

        InternalHeaderRemoveRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getHeader(String name) {
            return isInternalHeader(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return isInternalHeader(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            List<String> names = new ArrayList<>();
            Enumeration<String> headerNames = super.getHeaderNames();
            while (headerNames != null && headerNames.hasMoreElements()) {
                String name = headerNames.nextElement();
                if (!isInternalHeader(name)) {
                    names.add(name);
                }
            }
            return Collections.enumeration(names);
        }

    }

}
