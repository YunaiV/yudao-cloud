package cn.iocoder.yudao.gateway.filter.security;

import cn.iocoder.yudao.framework.common.biz.system.oauth2.dto.OAuth2AccessTokenCheckRespDTO;
import cn.iocoder.yudao.framework.common.core.KeyValue;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.common.util.json.JsonUtils;
import com.google.common.cache.Cache;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.loadbalancer.reactive.ReactorLoadBalancerExchangeFilterFunction;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/**
 * {@link TokenAuthenticationFilter} 的单元测试
 *
 * @author 芋道源码
 */
public class TokenAuthenticationFilterTest {

    private static final String LOGIN_USER_HEADER = "login-user";
    private static final String DATA_PERMISSION_ENABLE_HEADER = "data-permission-enable";

    private final TokenAuthenticationFilter filter = new TokenAuthenticationFilter(
            mock(ReactorLoadBalancerExchangeFilterFunction.class));

    /**
     * 远程校验 Token 的请求记录
     */
    private final List<ClientRequest> checkTokenRequests = new CopyOnWriteArrayList<>();

    @Test
    public void testFilter_noToken() {
        // 准备参数：无 Bearer Token，伪造内部 Header
        MockServerHttpRequest request = MockServerHttpRequest.get("/admin-api/crm/customer/page")
                .header("tenant-id", "1")
                .header(HttpHeaders.AUTHORIZATION, "Basic dGVzdDp0ZXN0")
                .header("X-Custom", "custom")
                .header(LOGIN_USER_HEADER, "forged")
                .header(DATA_PERMISSION_ENABLE_HEADER, "false")
                .build();

        // 调用
        HttpHeaders headers = doFilterAndGetHeaders(MockServerWebExchange.from(request));
        // 断言：移除内部 Header
        assertFalse(headers.containsHeader(LOGIN_USER_HEADER));
        assertFalse(headers.containsHeader(DATA_PERMISSION_ENABLE_HEADER));
        // 断言：保留无关 Header
        assertEquals("1", headers.getFirst("tenant-id"));
        assertEquals("Basic dGVzdDp0ZXN0", headers.getFirst(HttpHeaders.AUTHORIZATION));
        assertEquals("custom", headers.getFirst("X-Custom"));
    }

    @Test
    public void testFilter_noTokenWithDuplicateAndCaseVariantHeaders() {
        // 准备参数：重复、大小写变体的 Header
        MockServerHttpRequest request = MockServerHttpRequest.get("/app-api/trade/order/page")
                .header("tenant-id", "1")
                .header(DATA_PERMISSION_ENABLE_HEADER, "false")
                .header("Data-Permission-Enable", "false")
                .header("DATA-PERMISSION-ENABLE", "FALSE")
                .header("Login-User", "forged")
                .header("LOGIN-USER", "forged")
                .build();

        // 调用
        HttpHeaders headers = doFilterAndGetHeaders(MockServerWebExchange.from(request));
        // 断言
        assertNull(headers.get(DATA_PERMISSION_ENABLE_HEADER));
        assertFalse(headers.containsHeader("Data-Permission-Enable"));
        assertFalse(headers.containsHeader("DATA-PERMISSION-ENABLE"));
        assertNull(headers.get(LOGIN_USER_HEADER));
        assertFalse(headers.containsHeader("Login-User"));
        assertEquals("1", headers.getFirst("tenant-id"));
    }

    @Test
    public void testFilter_expiredToken() {
        // 准备参数：Token 已过期
        String token = "expired_token";
        putLoginUserCache(1L, token, new LoginUser().setId(100L).setUserType(2)
                .setExpiresTime(LocalDateTime.now().minusMinutes(1)));
        MockServerHttpRequest request = MockServerHttpRequest.get("/admin-api/system/user/page")
                .header("tenant-id", "1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(LOGIN_USER_HEADER, "forged")
                .header(DATA_PERMISSION_ENABLE_HEADER, "false")
                .build();

        // 调用
        HttpHeaders headers = doFilterAndGetHeaders(MockServerWebExchange.from(request));
        // 断言
        assertFalse(headers.containsHeader(LOGIN_USER_HEADER));
        assertFalse(headers.containsHeader(DATA_PERMISSION_ENABLE_HEADER));
        assertEquals("1", headers.getFirst("tenant-id"));
        assertEquals("Bearer " + token, headers.getFirst(HttpHeaders.AUTHORIZATION));
    }

    @Test
    public void testFilter_validToken() {
        // 准备参数：Token 有效
        String token = "valid_token";
        LoginUser user = new LoginUser().setId(100L).setUserType(2).setTenantId(1L)
                .setExpiresTime(LocalDateTime.now().plusMinutes(30));
        putLoginUserCache(1L, token, user);
        MockServerHttpRequest request = MockServerHttpRequest.get("/admin-api/system/user/page")
                .header("tenant-id", "1")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(LOGIN_USER_HEADER, "forged")
                .header(DATA_PERMISSION_ENABLE_HEADER, "false")
                .build();

        // 调用
        HttpHeaders headers = doFilterAndGetHeaders(MockServerWebExchange.from(request));
        // 断言：login-user 被网关重新设置，data-permission-enable 被移除
        assertEquals(1, headers.get(LOGIN_USER_HEADER).size());
        assertEquals(URLEncoder.encode(JsonUtils.toJsonString(user), StandardCharsets.UTF_8),
                headers.getFirst(LOGIN_USER_HEADER));
        assertFalse(headers.containsHeader(DATA_PERMISSION_ENABLE_HEADER));
        assertEquals("1", headers.getFirst("tenant-id"));
    }

    @Test
    public void testFilter_concurrentSameToken() {
        // 准备参数
        String token = "concurrent_token";
        AtomicReference<ServerWebExchange> forwarded1 = new AtomicReference<>();
        AtomicReference<ServerWebExchange> forwarded2 = new AtomicReference<>();
        AtomicReference<ServerWebExchange> forwarded3 = new AtomicReference<>();
        // mock 方法（远程校验在触发前保持等待）
        Sinks.Empty<Void> trigger = Sinks.empty();
        mockCheckToken(request -> trigger.asMono().then(buildCheckTokenResponse(buildCheckTokenSuccess(1L))));

        // 调用：同租户同 token 的三个请求，在远程校验返回前到达
        subscribeFilter(buildExchange(1L, token), forwarded1);
        subscribeFilter(buildExchange(1L, token), forwarded2);
        subscribeFilter(buildExchange(1L, token), forwarded3);
        // 断言：只发起一次远程请求，请求均在等待
        assertEquals(1, checkTokenRequests.size());
        assertNull(forwarded1.get());

        // 调用：远程校验返回
        trigger.tryEmitEmpty();
        // 断言：三个请求都带上登录用户
        assertEquals(1, checkTokenRequests.size());
        assertEquals(100L, getForwardedLoginUser(forwarded1.get()).getId());
        assertEquals(100L, getForwardedLoginUser(forwarded2.get()).getId());
        assertEquals(100L, getForwardedLoginUser(forwarded3.get()).getId());

        // 调用：再次请求，命中缓存
        HttpHeaders headers = doFilterAndGetHeaders(buildExchange(1L, token));
        // 断言
        assertEquals(1, checkTokenRequests.size());
        assertNotNull(headers.getFirst(LOGIN_USER_HEADER));
    }

    @Test
    public void testFilter_sameTokenDifferentTenant() {
        // 准备参数
        String token = "tenant_token";
        // mock 方法（按请求的租户返回）
        mockCheckToken(request -> buildCheckTokenResponse(buildCheckTokenSuccess(
                Long.valueOf(request.headers().getFirst("tenant-id")))));

        // 调用
        HttpHeaders headers1 = doFilterAndGetHeaders(buildExchange(1L, token));
        HttpHeaders headers2 = doFilterAndGetHeaders(buildExchange(2L, token));
        // 断言：不同租户分别请求远程服务，各自携带租户 Header
        assertEquals(2, checkTokenRequests.size());
        assertEquals("1", checkTokenRequests.get(0).headers().getFirst("tenant-id"));
        assertEquals("2", checkTokenRequests.get(1).headers().getFirst("tenant-id"));
        // 断言：登录用户不串租户
        assertEquals(1L, parseLoginUser(headers1).getTenantId());
        assertEquals(2L, parseLoginUser(headers2).getTenantId());
    }

    @Test
    public void testFilter_checkTokenErrorResult() {
        // 准备参数
        String token = "error_result_token";
        // mock 方法（第一次返回非 401 的错误，第二次正常）
        mockCheckToken(request -> buildCheckTokenResponse(checkTokenRequests.size() == 1
                ? CommonResult.<OAuth2AccessTokenCheckRespDTO>error(500, "系统异常")
                : buildCheckTokenSuccess(1L)));

        // 调用
        HttpHeaders headers1 = doFilterAndGetHeaders(buildExchange(1L, token));
        HttpHeaders headers2 = doFilterAndGetHeaders(buildExchange(1L, token));
        // 断言：第一次按未登录转发，结果不缓存，第二次重新校验
        assertFalse(headers1.containsHeader(LOGIN_USER_HEADER));
        assertEquals(2, checkTokenRequests.size());
        assertEquals(100L, parseLoginUser(headers2).getId());
    }

    @Test
    public void testFilter_checkTokenHttpError() {
        // 准备参数
        String token = "http_error_token";
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        // mock 方法（第一次远程服务返回 HTTP 500，第二次正常）
        mockCheckToken(request -> checkTokenRequests.size() == 1
                ? Mono.just(ClientResponse.create(HttpStatus.INTERNAL_SERVER_ERROR).build())
                : buildCheckTokenResponse(buildCheckTokenSuccess(1L)));

        // 调用，并断言异常：异常继续抛出，不降级为未登录转发
        assertThrows(RuntimeException.class, () -> filter.filter(buildExchange(1L, token), exchange -> {
            forwarded.set(exchange);
            return Mono.empty();
        }).block());
        // 断言：不转发
        assertNull(forwarded.get());

        // 调用：再次请求，重新校验
        HttpHeaders headers = doFilterAndGetHeaders(buildExchange(1L, token));
        // 断言
        assertEquals(2, checkTokenRequests.size());
        assertEquals(100L, parseLoginUser(headers).getId());
    }

    @Test
    public void testFilter_cancelOneRequest() {
        // 准备参数
        String token = "cancel_token";
        AtomicReference<ServerWebExchange> forwarded1 = new AtomicReference<>();
        AtomicReference<ServerWebExchange> forwarded2 = new AtomicReference<>();
        // mock 方法（远程校验在触发前保持等待）
        Sinks.Empty<Void> trigger = Sinks.empty();
        AtomicBoolean cancelled = new AtomicBoolean();
        mockCheckToken(request -> trigger.asMono().then(buildCheckTokenResponse(buildCheckTokenSuccess(1L)))
                .doOnCancel(() -> cancelled.set(true)));

        // 调用：两个请求在远程校验返回前到达，第一个请求随后取消
        Disposable disposable1 = subscribeFilter(buildExchange(1L, token), forwarded1);
        subscribeFilter(buildExchange(1L, token), forwarded2);
        disposable1.dispose();
        // 断言：远程请求仍在进行，不被取消
        assertFalse(cancelled.get());

        // 调用：远程校验返回
        trigger.tryEmitEmpty();
        // 断言：不影响第二个请求
        assertEquals(1, checkTokenRequests.size());
        assertNull(forwarded1.get());
        assertEquals(100L, getForwardedLoginUser(forwarded2.get()).getId());
    }

    @Test
    public void testFilter_unauthorizedToken() {
        // 准备参数
        String token = "unauthorized_token";
        // mock 方法（令牌无效）
        mockCheckToken(request -> buildCheckTokenResponse(
                CommonResult.error(HttpStatus.UNAUTHORIZED.value(), "访问令牌不存在")));

        // 调用
        HttpHeaders headers1 = doFilterAndGetHeaders(buildExchange(1L, token));
        HttpHeaders headers2 = doFilterAndGetHeaders(buildExchange(1L, token));
        // 断言：按未登录转发，移除伪造的 login-user
        assertFalse(headers1.containsHeader(LOGIN_USER_HEADER));
        assertFalse(headers2.containsHeader(LOGIN_USER_HEADER));
        // 断言：缓存有效期内，不重复请求远程服务
        assertEquals(1, checkTokenRequests.size());
    }

    @Test
    public void testFilter_clientToken() {
        // 准备参数
        String token = "client_token";
        // mock 方法（客户端模式的令牌，校验成功但没有用户）
        mockCheckToken(request -> buildCheckTokenResponse(CommonResult.success(null)));

        // 调用
        HttpHeaders headers1 = doFilterAndGetHeaders(buildExchange(1L, token));
        HttpHeaders headers2 = doFilterAndGetHeaders(buildExchange(1L, token));
        // 断言：按未登录转发，移除伪造的 login-user，保留令牌
        assertFalse(headers1.containsHeader(LOGIN_USER_HEADER));
        assertFalse(headers2.containsHeader(LOGIN_USER_HEADER));
        assertEquals("Bearer " + token, headers1.getFirst(HttpHeaders.AUTHORIZATION));
        // 断言：缓存有效期内，不重复请求远程服务
        assertEquals(1, checkTokenRequests.size());
    }

    private HttpHeaders doFilterAndGetHeaders(ServerWebExchange exchange) {
        AtomicReference<ServerWebExchange> exchangeRef = new AtomicReference<>();
        GatewayFilterChain chain = filteredExchange -> {
            exchangeRef.set(filteredExchange);
            return Mono.empty();
        };
        filter.filter(exchange, chain).block();
        assertNotNull(exchangeRef.get());
        return exchangeRef.get().getRequest().getHeaders();
    }

    private Disposable subscribeFilter(ServerWebExchange exchange, AtomicReference<ServerWebExchange> forwarded) {
        return filter.filter(exchange, filteredExchange -> {
            forwarded.set(filteredExchange);
            return Mono.empty();
        }).subscribe();
    }

    /**
     * 替换远程校验 Token 的 WebClient，并记录请求
     *
     * @param handler 远程服务的响应
     */
    private void mockCheckToken(Function<ClientRequest, Mono<ClientResponse>> handler) {
        WebClient webClient = WebClient.builder().exchangeFunction(request -> {
            checkTokenRequests.add(request);
            return handler.apply(request);
        }).build();
        ReflectionTestUtils.setField(filter, "webClient", webClient);
    }

    private static Mono<ClientResponse> buildCheckTokenResponse(CommonResult<?> result) {
        return Mono.just(ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(JsonUtils.toJsonString(result)).build());
    }

    private static CommonResult<OAuth2AccessTokenCheckRespDTO> buildCheckTokenSuccess(Long tenantId) {
        OAuth2AccessTokenCheckRespDTO tokenInfo = new OAuth2AccessTokenCheckRespDTO();
        tokenInfo.setUserId(100L);
        tokenInfo.setUserType(2);
        tokenInfo.setTenantId(tenantId);
        tokenInfo.setExpiresTime(LocalDateTime.now().plusMinutes(30));
        return CommonResult.success(tokenInfo);
    }

    private static MockServerWebExchange buildExchange(Long tenantId, String token) {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/admin-api/system/user/page")
                .header("tenant-id", String.valueOf(tenantId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(LOGIN_USER_HEADER, "forged")
                .build());
    }

    private static LoginUser getForwardedLoginUser(ServerWebExchange exchange) {
        assertNotNull(exchange);
        return parseLoginUser(exchange.getRequest().getHeaders());
    }

    private static LoginUser parseLoginUser(HttpHeaders headers) {
        String loginUser = headers.getFirst(LOGIN_USER_HEADER);
        assertNotNull(loginUser);
        return JsonUtils.parseObject(URLDecoder.decode(loginUser, StandardCharsets.UTF_8), LoginUser.class);
    }

    @SuppressWarnings("unchecked")
    private void putLoginUserCache(Long tenantId, String token, LoginUser user) {
        Cache<KeyValue<Long, String>, Mono<LoginUser>> loginUserCache =
                (Cache<KeyValue<Long, String>, Mono<LoginUser>>) ReflectionTestUtils.getField(filter, "loginUserCache");
        assertNotNull(loginUserCache);
        loginUserCache.put(new KeyValue<>(tenantId, token), Mono.just(user));
    }

}
