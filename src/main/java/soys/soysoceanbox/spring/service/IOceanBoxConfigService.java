package soys.soysoceanbox.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;

import java.util.Map;

/**
 * 配置文件（ERP 后台在线编辑）Service 接口。
 *
 * <p>数据驱动：可编辑文件清单来自枚举 {@code OceanBoxConfigFile}（唯一事实源），
 * 控制器只做薄转发，文件解析、读盘、写盘与 reload 集中在本接口的实现。</p>
 *
 * <p>签名与平台经验文档一致：list / load(String) / save(String, Map)，
 * 不携带 {@code ApiRequestContext}，便于纯逻辑复用。</p>
 */
public interface IOceanBoxConfigService {

    /** 可编辑配置文件清单（来自枚举）。 */
    AjaxResult list();

    /** 读取指定配置文件的完整内容（深嵌套 Map）。 */
    AjaxResult load(String fileId);

    /** 全量保存指定配置文件的内容（深嵌套 Map）。 */
    AjaxResult save(String fileId, Map<String, Object> data);
}
