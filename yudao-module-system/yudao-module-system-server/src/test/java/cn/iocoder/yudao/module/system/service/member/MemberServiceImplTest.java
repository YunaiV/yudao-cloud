package cn.iocoder.yudao.module.system.service.member;

import cn.hutool.core.util.ClassUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.framework.test.core.ut.BaseMockitoUnitTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static cn.iocoder.yudao.framework.common.exception.enums.GlobalErrorCodeConstants.INTERNAL_SERVER_ERROR;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.error;
import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;
import static cn.iocoder.yudao.framework.test.core.util.AssertUtils.assertServiceException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link MemberServiceImpl} 的单元测试类
 *
 * system 模块不依赖 member 模块，用 {@link FakeMemberUserApi}、{@link FakeMemberUserRespDTO} 代替会员模块的 API 与 DTO
 *
 * @author 芋道源码
 */
public class MemberServiceImplTest extends BaseMockitoUnitTest {

    /**
     * 项目基础包名，用于拼出 MemberUserApi 的类名
     */
    private static final String BASE_PACKAGE = "cn.iocoder.yudao";
    /**
     * MemberUserApi 的类名
     */
    private static final String MEMBER_USER_API_CLASS_NAME = "cn.iocoder.yudao.module.member.api.user.MemberUserApi";

    @InjectMocks
    private MemberServiceImpl memberService;

    private final FakeMemberUserApi memberUserApi = mock(FakeMemberUserApi.class);

    @BeforeEach
    public void setUp() {
        ReflectionTestUtils.setField(memberService, "basePackage", BASE_PACKAGE);
        // @InjectMocks 会把字段里的 mock 注入 Object 类型的缓存，这里清空，由各用例按需写入
        ReflectionTestUtils.setField(memberService, "memberUserApi", null);
    }

    @Test
    public void testGetMemberUserMobile_success() {
        // 准备参数
        Long id = 1024L;
        // mock 方法（已加载的 MemberUserApi）
        ReflectionTestUtils.setField(memberService, "memberUserApi", memberUserApi);
        when(memberUserApi.getUser(eq(id))).thenReturn(success(new FakeMemberUserRespDTO("15601691300", "member@iocoder.cn")));

        // 调用
        String mobile = memberService.getMemberUserMobile(id);
        // 断言
        assertEquals("15601691300", mobile);
    }

    @Test
    public void testGetMemberUserMobile_idNull() {
        // 调用
        String mobile = memberService.getMemberUserMobile(null);
        // 断言：不加载 MemberUserApi
        assertNull(mobile);
        assertNull(ReflectionTestUtils.getField(memberService, "memberUserApi"));
    }

    @Test
    public void testGetMemberUserMobile_userNotExists() {
        // 准备参数
        Long id = 1024L;
        // mock 方法（会员用户不存在）
        ReflectionTestUtils.setField(memberService, "memberUserApi", memberUserApi);
        when(memberUserApi.getUser(eq(id))).thenReturn(success(null));

        // 调用
        String mobile = memberService.getMemberUserMobile(id);
        // 断言
        assertNull(mobile);
        verify(memberUserApi).getUser(eq(id));
    }

    @Test
    public void testGetMemberUserEmail_success() {
        // 准备参数
        Long id = 2048L;
        // mock 方法（已加载的 MemberUserApi）
        ReflectionTestUtils.setField(memberService, "memberUserApi", memberUserApi);
        when(memberUserApi.getUser(eq(id))).thenReturn(success(new FakeMemberUserRespDTO("15601691300", "member@iocoder.cn")));

        // 调用
        String email = memberService.getMemberUserEmail(id);
        // 断言
        assertEquals("member@iocoder.cn", email);
    }

    @Test
    public void testGetMemberUserEmail_idNull() {
        // 调用
        String email = memberService.getMemberUserEmail(null);
        // 断言：不加载 MemberUserApi
        assertNull(email);
        assertNull(ReflectionTestUtils.getField(memberService, "memberUserApi"));
    }

    @Test
    public void testGetMemberUserEmail_userNotExists() {
        // 准备参数
        Long id = 2048L;
        // mock 方法（会员用户不存在）
        ReflectionTestUtils.setField(memberService, "memberUserApi", memberUserApi);
        when(memberUserApi.getUser(eq(id))).thenReturn(success(null));

        // 调用
        String email = memberService.getMemberUserEmail(id);
        // 断言
        assertNull(email);
        verify(memberUserApi).getUser(eq(id));
    }

    @Test
    public void testGetMemberUser_lazyLoadApiOnce() {
        try (MockedStatic<ClassUtil> ignored = mockStatic(ClassUtil.class, MemberServiceImplTest::answerLoadMemberUserApi);
             MockedStatic<SpringUtil> springUtilMockedStatic = mockStatic(SpringUtil.class)) {
            // mock 方法（ClassUtil 只拦截按 basePackage 拼出的 MemberUserApi 类名，容器返回替身）
            springUtilMockedStatic.when(() -> SpringUtil.getBean(eq(FakeMemberUserApi.class))).thenReturn(memberUserApi);
            when(memberUserApi.getUser(eq(1L))).thenReturn(success(new FakeMemberUserRespDTO("15601691301", null)));
            when(memberUserApi.getUser(eq(2L))).thenReturn(success(new FakeMemberUserRespDTO(null, "second@iocoder.cn")));

            // 调用
            String mobile = memberService.getMemberUserMobile(1L);
            String email = memberService.getMemberUserEmail(2L);
            // 断言：两次查询都取到值，MemberUserApi 只从容器获取一次并缓存
            assertEquals("15601691301", mobile);
            assertEquals("second@iocoder.cn", email);
            springUtilMockedStatic.verify(() -> SpringUtil.getBean(eq(FakeMemberUserApi.class)), times(1));
            assertSame(memberUserApi, ReflectionTestUtils.getField(memberService, "memberUserApi"));
        }
    }

    @Test
    public void testGetMemberUserMobile_applicationYamlBasePackage() {
        // 准备参数（使用 system-server 实际的 application.yaml 配置）
        Long id = 1024L;
        YamlPropertiesFactoryBean yamlFactory = new YamlPropertiesFactoryBean();
        yamlFactory.setResources(new ClassPathResource("application.yaml"));
        Properties properties = yamlFactory.getObject();
        String basePackage = properties.getProperty("yudao.info.base-package");
        ReflectionTestUtils.setField(memberService, "basePackage", basePackage);
        try (MockedStatic<ClassUtil> ignored = mockStatic(ClassUtil.class, MemberServiceImplTest::answerLoadMemberUserApi);
             MockedStatic<SpringUtil> springUtilMockedStatic = mockStatic(SpringUtil.class)) {
            // mock 方法（ClassUtil 只拦截还原成根包后的 MemberUserApi 类名，容器返回替身）
            springUtilMockedStatic.when(() -> SpringUtil.getBean(eq(FakeMemberUserApi.class))).thenReturn(memberUserApi);
            when(memberUserApi.getUser(eq(id))).thenReturn(success(new FakeMemberUserRespDTO("15601691300", null)));

            // 调用
            String mobile = memberService.getMemberUserMobile(id);
            // 断言：实际配置带 .module.system 后缀，仍能加载到 MemberUserApi
            assertEquals("cn.iocoder.yudao.module.system", basePackage);
            assertEquals("15601691300", mobile);
        }
    }

    @Test
    public void testGetMemberUserMobile_rpcError() {
        // 准备参数
        Long id = 1024L;
        // mock 方法（RPC 返回失败）
        ReflectionTestUtils.setField(memberService, "memberUserApi", memberUserApi);
        when(memberUserApi.getUser(eq(id))).thenReturn(error(INTERNAL_SERVER_ERROR));

        // 调用，并断言异常
        assertServiceException(() -> memberService.getMemberUserMobile(id), INTERNAL_SERVER_ERROR);
    }

    /**
     * ClassUtil 的静态 Mock 应答：加载会员 MemberUserApi 类名时返回 {@link FakeMemberUserApi}，其余调用走真实实现
     *
     * ReflectUtil 反射调用时也会用到 ClassUtil，因此不能整体返回默认值
     */
    private static Object answerLoadMemberUserApi(InvocationOnMock invocation) throws Throwable {
        if ("loadClass".equals(invocation.getMethod().getName())
                && invocation.getArguments().length > 0
                && MEMBER_USER_API_CLASS_NAME.equals(invocation.getArgument(0))) {
            return FakeMemberUserApi.class;
        }
        return invocation.callRealMethod();
    }

    /**
     * 会员模块 MemberUserApi 的替身，方法签名与反射调用的 getUser 一致
     */
    public interface FakeMemberUserApi {

        CommonResult<FakeMemberUserRespDTO> getUser(Long id);

    }

    /**
     * 会员模块用户 DTO 的替身，只保留反射读取的手机号、邮箱
     */
    public static class FakeMemberUserRespDTO {

        /**
         * 手机号
         */
        private final String mobile;
        /**
         * 邮箱
         */
        private final String email;

        public FakeMemberUserRespDTO(String mobile, String email) {
            this.mobile = mobile;
            this.email = email;
        }

        public String getMobile() {
            return mobile;
        }

        public String getEmail() {
            return email;
        }

    }

}
