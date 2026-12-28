package cn.iocoder.yudao.framework.env.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.SpringFactoriesLoader;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link EnvEnvironmentPostProcessor} 的单元测试类
 *
 * @author 芋道源码
 */
public class EnvEnvironmentPostProcessorTest {

    private static final String NACOS_TAG_KEY = "spring.cloud.nacos.discovery.metadata.tag";
    private static final String HOST_NAME_KEY = "HOSTNAME";

    private final EnvEnvironmentPostProcessor processor = new EnvEnvironmentPostProcessor();

    private String originalHostName;

    @BeforeEach
    public void setUp() {
        originalHostName = System.getProperty(HOST_NAME_KEY);
        System.clearProperty(NACOS_TAG_KEY);
    }

    @AfterEach
    public void tearDown() {
        // 处理器写入的是 JVM 系统属性，需要还原，避免影响其它用例
        System.clearProperty(NACOS_TAG_KEY);
        if (originalHostName == null) {
            System.clearProperty(HOST_NAME_KEY);
        } else {
            System.setProperty(HOST_NAME_KEY, originalHostName);
        }
    }

    @Test
    public void testSpringFactories() {
        // 调用：忽略 Spring Boot 自带的、需要构造参数的处理器
        List<EnvironmentPostProcessor> processors = SpringFactoriesLoader.forDefaultResourceLocation()
                .load(EnvironmentPostProcessor.class, (factoryType, factoryName, failure) -> {});
        // 断言：注册键与 Spring Boot 当前的接口名一致，否则会被静默忽略
        assertTrue(processors.stream().anyMatch(item -> item instanceof EnvEnvironmentPostProcessor));
    }

    @Test
    public void testPostProcessEnvironment_tag() {
        // 准备参数
        StandardEnvironment environment = buildEnvironment("yunai", null);

        // 调用
        processor.postProcessEnvironment(environment, null);
        // 断言
        assertEquals("yunai", environment.getProperty(NACOS_TAG_KEY));
    }

    @Test
    public void testPostProcessEnvironment_nacosTagExists() {
        // 准备参数
        StandardEnvironment environment = buildEnvironment("yunai", "exists");

        // 调用
        processor.postProcessEnvironment(environment, null);
        // 断言：不覆盖已有的配置
        assertEquals("exists", environment.getProperty(NACOS_TAG_KEY));
        assertNull(System.getProperty(NACOS_TAG_KEY));
    }

    @Test
    public void testPostProcessEnvironment_noTag() {
        // 准备参数
        StandardEnvironment environment = buildEnvironment(null, null);

        // 调用
        processor.postProcessEnvironment(environment, null);
        // 断言
        assertNull(environment.getProperty(NACOS_TAG_KEY));
    }

    private static StandardEnvironment buildEnvironment(String tag, String nacosTag) {
        Map<String, Object> properties = new HashMap<>();
        if (tag != null) {
            properties.put(EnvProperties.TAG_KEY, tag);
        }
        if (nacosTag != null) {
            properties.put(NACOS_TAG_KEY, nacosTag);
        }
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addLast(new MapPropertySource("test", properties));
        return environment;
    }

}
