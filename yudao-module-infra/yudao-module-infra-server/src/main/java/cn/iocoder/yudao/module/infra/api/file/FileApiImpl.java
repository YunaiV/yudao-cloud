package cn.iocoder.yudao.module.infra.api.file;

import cn.hutool.core.collection.CollUtil;
import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.infra.api.file.dto.FileCreateReqDTO;
import cn.iocoder.yudao.module.infra.dal.dataobject.file.FileDO;
import cn.iocoder.yudao.module.infra.dal.mysql.file.FileMapper;
import cn.iocoder.yudao.module.infra.service.file.FileService;
import lombok.SneakyThrows;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;

import java.util.List;

import static cn.iocoder.yudao.framework.common.pojo.CommonResult.success;

@RestController // 提供 RESTful API 接口，给 Feign 调用
@Validated
public class FileApiImpl implements FileApi {

    @Resource
    private FileService fileService;
    @Resource
    private FileMapper fileMapper;

    @Override
    public CommonResult<String> createFile(FileCreateReqDTO createReqDTO) {
        return success(fileService.createFile(createReqDTO.getContent(), createReqDTO.getName(),
                createReqDTO.getDirectory(), createReqDTO.getType()));
    }

    @Override
    public CommonResult<String> presignGetUrl(String url, Integer expirationSeconds) {
        return success(fileService.presignGetUrl(url, expirationSeconds));
    }

    @Override
    public CommonResult<List<String>> presignGetUrlList(List<String> urls, Integer expirationSeconds) {
        return success(fileService.presignGetUrlList(urls, expirationSeconds));
    }

    @Override
    @SneakyThrows
    public CommonResult<byte[]> getRegisteredFileContent(String url, long maxBytes) {
        // 只通过已登记的存储配置和路径读取，禁止按 URL 发起下载
        FileDO file = CollUtil.getLast(fileMapper.selectList(FileDO::getUrl, url));
        if (file == null || (file.getSize() != null && file.getSize() > maxBytes)) {
            return success(null);
        }
        byte[] content = fileService.getFileContent(file.getConfigId(), file.getPath());
        return success(content == null || content.length > maxBytes ? null : content);
    }

    @Override
    public byte[] getFileContentByUrl(String url, long maxBytes) {
        return fileService.getFileContentByUrl(url, maxBytes);
    }

}
