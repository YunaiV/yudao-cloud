package cn.iocoder.yudao.module.system.service.member;

import cn.hutool.core.util.ClassUtil;
import cn.hutool.core.util.ReflectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.spring.SpringUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

/**
 * Member Service 实现类
 *
 * @author 芋道源码
 */
@Service
@Validated
public class MemberServiceImpl implements MemberService {

    @Value("${yudao.info.base-package}")
    private String basePackage;

    private volatile Object memberUserApi;

    @Override
    public String getMemberUserMobile(Long id) {
        Object user = getMemberUser(id);
        if (user == null) {
            return null;
        }
        return ReflectUtil.invoke(user, "getMobile");
    }

    @Override
    public String getMemberUserEmail(Long id) {
        Object user = getMemberUser(id);
        if (user == null) {
            return null;
        }
        return ReflectUtil.invoke(user, "getEmail");
    }

    /**
     * 获得会员用户，返回会员模块的用户 DTO；编号为空时返回 null
     *
     * 返回 Object 并反射取字段，原因见 {@link #getMemberUserApi()}
     */
    private Object getMemberUser(Long id) {
        if (id == null) {
            return null;
        }
        CommonResult<?> result = ReflectUtil.invoke(getMemberUserApi(), "getUser", id);
        return result.getCheckedData();
    }

    /**
     * 首次使用时按 basePackage 拼出类名，从 Spring 容器获取会员模块的 MemberUserApi
     *
     * system 模块不依赖可选的 member 模块，因此不能直接注入该接口；未启用 member 模块时会在此处抛出异常
     */
    private Object getMemberUserApi() {
        if (memberUserApi == null) {
            // system-server 独立部署时，basePackage 以 .module.system 结尾，需要先还原成根包；yudao-server 聚合部署时，本身就是根包
            String rootPackage = StrUtil.removeSuffix(basePackage, ".module.system");
            memberUserApi = SpringUtil.getBean(ClassUtil.loadClass(String.format("%s.module.member.api.user.MemberUserApi", rootPackage)));
        }
        return memberUserApi;
    }

}
