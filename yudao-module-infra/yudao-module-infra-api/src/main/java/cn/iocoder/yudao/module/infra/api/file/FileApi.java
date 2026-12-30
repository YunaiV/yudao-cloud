package cn.iocoder.yudao.module.infra.api.file;

import cn.iocoder.yudao.framework.common.pojo.CommonResult;
import cn.iocoder.yudao.module.infra.api.file.dto.FileCreateReqDTO;
import cn.iocoder.yudao.module.infra.enums.ApiConstants;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = ApiConstants.NAME) // TODO 芋艿：fallbackFactory =
@Tag(name = "RPC 服务 - 文件")
public interface FileApi {

    String PREFIX = ApiConstants.PREFIX + "/file";

    /**
     * 保存文件，并返回文件的访问路径
     *
     * @param content 文件内容
     * @return 文件路径
     */
    default String createFile(byte[] content) {
        return createFile(content, null, null, null);
    }

    /**
     * 保存文件，并返回文件的访问路径
     *
     * @param content 文件内容
     * @param name 文件名称，允许空
     * @return 文件路径
     */
    default String createFile(byte[] content, String name) {
        return createFile(content, name, null, null);
    }

    /**
     * 保存文件，并返回文件的访问路径
     *
     * @param content 文件内容
     * @param name 文件名称，允许空
     * @param directory 目录，允许空
     * @param type 文件的 MIME 类型，允许空
     * @return 文件路径
     */
    default String createFile(@NotEmpty(message = "文件内容不能为空") byte[] content,
                              String name, String directory, String type) {
        return createFile(new FileCreateReqDTO().setName(name).setDirectory(directory).setType(type).setContent(content)).getCheckedData();
    }

    @PostMapping(PREFIX + "/create")
    @Operation(summary = "保存文件，并返回文件的访问路径")
    CommonResult<String> createFile(@Valid @RequestBody FileCreateReqDTO createReqDTO);

    /**
     * 生成文件预签名地址，用于读取
     *
     * @param url 完整的文件访问地址
     * @param expirationSeconds 访问有效期，单位秒
     * @return 文件预签名地址
     */
    @GetMapping(PREFIX + "/presigned-url")
    @Operation(summary = "生成文件预签名地址，用于读取")
    CommonResult<String> presignGetUrl(@NotEmpty(message = "URL 不能为空") @RequestParam("url") String url,
                                       @RequestParam(value = "expirationSeconds", required = false) Integer expirationSeconds);

    /**
     * 批量生成文件预签名地址，用于读取
     *
     * @param urls 完整的文件访问地址列表
     * @param expirationSeconds 访问有效期，单位秒
     * @return 按输入顺序返回的文件预签名地址列表
     */
    @PostMapping(PREFIX + "/presigned-url-list")
    @Operation(summary = "批量生成文件预签名地址，用于读取")
    CommonResult<List<String>> presignGetUrlList(
            @NotNull(message = "URL 列表不能为空") @RequestBody List<@NotEmpty(message = "URL 不能为空") String> urls,
            @RequestParam(value = "expirationSeconds", required = false) Integer expirationSeconds);

    /**
     * 生成文件预签名地址，用于读取
     *
     * 不支持预签名的存储（例如本地、数据库），直接返回原地址
     * 注意：远程调用时，infra 服务的异常会被包装成失败的 CommonResult，无法区分异常类型，所以失败时统一返回原地址
     *
     * @param url 完整的文件访问地址
     * @return 文件预签名地址
     */
    default String presignGetUrlQuietly(String url) {
        return presignGetUrlQuietly(url, null);
    }

    /**
     * 生成文件预签名地址，用于读取
     *
     * 本地存储不支持预签名，或远程调用返回失败结果时，直接返回原地址
     *
     * @param url 完整的文件访问地址
     * @param expirationSeconds 访问有效期，单位秒
     * @return 文件预签名地址
     */
    default String presignGetUrlQuietly(@NotEmpty(message = "URL 不能为空") String url,
                                        Integer expirationSeconds) {
        try {
            CommonResult<String> result = presignGetUrl(url, expirationSeconds);
            return result != null && result.isSuccess() ? result.getData() : url;
        } catch (UnsupportedOperationException e) {
            return url;
        }
    }

    @GetMapping(PREFIX + "/registered-file-content")
    @Operation(summary = "按登记地址读取文件内容")
    CommonResult<byte[]> getRegisteredFileContent(@RequestParam("url") String url,
                                                 @RequestParam("maxBytes") long maxBytes);

    /**
     * 按访问地址读取已登记文件的内容
     *
     * 只读取文件记录里访问地址完全一致的文件，同一地址有多条记录时取查询结果的最后一条；内容经文件存储器读取，不按地址发起下载
     * 注意：远程调用时，infra 服务的异常会被包装成失败的 CommonResult，无法区分查询文件记录失败、读取存储失败，所以失败时统一返回 null
     *
     * @param url 完整的文件访问地址，调用方需先去掉查询串和锚点
     * @param maxBytes 文件大小上限，单位：字节；记录的大小、读取到的内容超过上限时都不返回
     * @return 文件内容；地址没有登记、超过大小上限、内容为空或读取失败时返回 null
     */
    default byte[] getFileContentByUrl(String url, long maxBytes) {
        CommonResult<byte[]> result = getRegisteredFileContent(url, maxBytes);
        return result != null && result.isSuccess() ? result.getData() : null;
    }

}
