package soys.soysoceanbox.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.platform.PlatformYaml;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.ConfigUtil;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.spring.config.OceanBoxConfigFile;
import soys.soysoceanbox.spring.entity.vo.OceanBoxConfigFileVo;
import soys.soysoceanbox.spring.entity.vo.OceanBoxConfigSaveVo;
import soys.soysoceanbox.spring.service.IOceanBoxConfigService;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 配置文件 Service 实现（数据驱动，枚举为唯一事实源）。
 *
 * <p>读写统一走平台层 {@link PlatformYaml} / {@link ConfigUtil}：
 * load 用 {@code ConfigUtil.toMap(PlatformYaml.load(file))} 递归转 Map，
 * save 用 {@code PlatformYaml.save(ConfigUtil.toYaml(data), file)} 全量写回
 * （注释不保留）。所有方法全程 try/catch(Throwable)，把异常转成
 * {@code AjaxResult.error(msg)}，不让堆栈穿透到 HTTP。</p>
 *
 * <p>文件按 owner 自己的 {@code getDataFolder()} 解析，不写死任何插件名、
 * 不依赖 PluginManager 查找。保存后额外触发 {@code ConfigManager.reload()}，
 * 其 saveDefaultConfig + upgradeConfig 会补齐缺失键并升级 config-version，
 * 作为服务端侧「配置缺节导致白屏」的第二层兜底。</p>
 */
public class OceanBoxConfigServiceImpl implements IOceanBoxConfigService {

    private final SOYSOceanBox plugin;

    public OceanBoxConfigServiceImpl(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    @Override
    public AjaxResult list() {
        try {
            List<OceanBoxConfigFileVo> list = new ArrayList<>();
            for (OceanBoxConfigFile def : OceanBoxConfigFile.values()) {
                list.add(new OceanBoxConfigFileVo(def));
            }
            return AjaxResult.success(list);
        } catch (Throwable t) {
            return AjaxResult.error("读取配置清单失败: " + t.getMessage());
        }
    }

    @Override
    public AjaxResult load(String fileId) {
        try {
            OceanBoxConfigFile def = requireFile(fileId);
            File file = resolve(def);
            if (!file.isFile()) {
                return AjaxResult.error("配置文件不存在，请先启动一次插件生成默认配置: " + file.getPath());
            }
            return AjaxResult.success(ConfigUtil.toMap(PlatformYaml.load(file)));
        } catch (Throwable t) {
            return AjaxResult.error("读取配置失败: " + t.getMessage());
        }
    }

    @Override
    public AjaxResult save(String fileId, Map<String, Object> data) {
        try {
            OceanBoxConfigFile def = requireFile(fileId);
            File file = resolve(def);
            if (data == null) {
                return AjaxResult.error("配置内容为空");
            }
            PlatformYaml.save(ConfigUtil.toYaml(data), file);
            // 服务端兜底：补齐缺失键 / 升级 config-version，使改动真正生效并避免缺节
            plugin.getConfigManager().reload();
            return AjaxResult.success(OceanBoxConfigSaveVo.of(def.getFile(),
                    "已保存。执行 /soceanboxadmin reload 热重载生效（存储后端切换等需重启服务器）。"));
        } catch (Throwable t) {
            return AjaxResult.error("保存配置失败: " + t.getMessage());
        }
    }

    /** 枚举解析；未知 id 抛异常，由各方法的 catch 统一转成友好错误。 */
    private OceanBoxConfigFile requireFile(String fileId) {
        OceanBoxConfigFile def = OceanBoxConfigFile.byId(fileId);
        if (def == null) {
            throw new IllegalArgumentException("未知配置文件: " + fileId);
        }
        return def;
    }

    /** owner 自己的数据目录，不写死插件名。 */
    private File resolve(OceanBoxConfigFile def) {
        return new File(plugin.getDataFolder(), def.getFile());
    }
}
