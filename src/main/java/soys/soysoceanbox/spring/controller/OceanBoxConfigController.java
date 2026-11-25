package soys.soysoceanbox.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestParam;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import soys.soysoceanbox.spring.service.IOceanBoxConfigService;

import java.util.Map;

/**
 * 配置文件控制器（ERP 后台：在线编辑 config.yml）。
 *
 * <p>数据驱动三端点，类级前缀 {@code /erp/config} 由框架 ApiRegistry 参与路径拼接：</p>
 * <ul>
 *   <li>{@code GET  /erp/config/files}              可编辑配置文件清单</li>
 *   <li>{@code GET  /erp/config/load?file=...}      读取指定配置</li>
 *   <li>{@code POST /erp/config/save?file=...}      全量保存指定配置（body 为配置 Map）</li>
 * </ul>
 *
 * <p>所有注解来自 {@code com.github.cocosoys.mc.soyshttpovermc.annotations}，
 * 是平台自定义注解，不是 Spring 的。控制器只做接口声明与纯委托，
 * 业务逻辑集中在 {@code OceanBoxConfigServiceImpl}。</p>
 */
@RequestMapping("/erp/config")
public class OceanBoxConfigController {

    private final IOceanBoxConfigService service;

    public OceanBoxConfigController(IOceanBoxConfigService service) {
        this.service = service;
    }

    @ApiName("配置文件清单")
    @ApiPermission("soysoceanbox:erp:config:list")
    @GetMapping("/files")
    public AjaxResult files() {
        return service.list();
    }

    @ApiName("配置文件读取")
    @ApiPermission("soysoceanbox:erp:config:query")
    @GetMapping("/load")
    public AjaxResult load(@RequestParam(name = "file", required = true) String file) {
        return service.load(file);
    }

    @ApiName("配置文件保存")
    @ApiPermission("soysoceanbox:erp:config:edit")
    @PostMapping("/save")
    public AjaxResult save(@RequestParam(name = "file", required = true) String file,
                           @RequestBody Map<String, Object> data) {
        return service.save(file, data);
    }
}
