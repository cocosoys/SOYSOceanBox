package soys.soysoceanbox.config;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.util.Text;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息文件（language/zh_cn.yml 等）管理器。
 * <p>负责消息读取、占位符替换与发送。缺失的键会回退到 jar 内的默认值。</p>
 */
public class MessageManager {

    private static final String PREFIX_KEY = "prefix";
    private static final String LANG_DIR = "language";
    private static final String DEFAULT_LANG = "zh_cn";

    private final SOYSOceanBox plugin;
    private FileConfiguration messages;
    private FileConfiguration defaults;
    private String prefix = "";

    public MessageManager(SOYSOceanBox plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        // 消息文件统一存放于 <数据目录>/language/<lang>.yml（如 zh_cn.yml / en_us.yml），
        // 与 SOYSHTTPOverMC 等多语言插件的目录约定保持一致，便于自动识别。
        File langDir = new File(plugin.getDataFolder(), LANG_DIR);
        File defaultFile = new File(langDir, DEFAULT_LANG + ".yml");
        if (!defaultFile.exists()) {
            if (!langDir.exists()) {
                langDir.mkdirs();
            }
            plugin.saveResource(LANG_DIR + "/" + DEFAULT_LANG + ".yml", false);
        }
        this.messages = YamlConfiguration.loadConfiguration(defaultFile);
        this.defaults = loadInternalDefaults(DEFAULT_LANG);
        if (defaults != null) {
            messages.setDefaults(defaults);
        }

        // 多语言叠加：若 general.language 指定了非默认语言，叠加 language/<lang>.yml
        overlayLanguageFile();

        this.prefix = messages.getString(PREFIX_KEY, "");
    }

    /**
     * 根据 config.yml 的 general.language 叠加对应语言文件。
     * 语言文件中的键会覆盖默认 messages.yml 的同名键；缺失键继续沿用默认。
     * <p>叠加范围同时覆盖字符串与列表（如 help 文本）。语言文件优先读取数据目录下
     * 的管理员可改副本，若不存在则回退到 jar 内内置副本（便于开箱即用）。</p>
     */
    private void overlayLanguageFile() {
        String lang = normalize(plugin.getConfigManager().getLanguage());
        if (lang == null || lang.isEmpty() || DEFAULT_LANG.equals(lang)) {
            return;
        }
        String resourcePath = LANG_DIR + "/" + lang + ".yml";
        FileConfiguration overlay = null;
        File langFile = new File(plugin.getDataFolder(), resourcePath);
        if (langFile.exists()) {
            overlay = YamlConfiguration.loadConfiguration(langFile);
        } else {
            try (InputStream in = plugin.getResource(resourcePath)) {
                if (in != null) {
                    overlay = YamlConfiguration.loadConfiguration(
                            new InputStreamReader(in, StandardCharsets.UTF_8));
                    plugin.getLogger().info("[i18n] 使用内置语言文件: " + resourcePath);
                }
            } catch (IOException ignored) {
                // 读取内置资源失败，忽略
            }
        }
        if (overlay == null) {
            plugin.getLogger().info("[i18n] 未找到语言文件 " + resourcePath + "，使用默认 zh_cn 消息。");
            return;
        }
        try {
            for (String key : overlay.getKeys(true)) {
                if (overlay.isConfigurationSection(key)) {
                    continue;
                }
                if (overlay.isList(key)) {
                    messages.set(key, overlay.getList(key));
                } else if (overlay.isString(key)) {
                    messages.set(key, overlay.getString(key));
                }
            }
            plugin.getLogger().info("[i18n] 已叠加语言: " + lang);
        } catch (Exception e) {
            plugin.getLogger().warning("[i18n] 加载语言文件失败: " + e.getMessage());
        }
    }

    /** 将配置中的语言代码归一化为文件名形式：zh_CN / en-US / en_us -> zh_cn / en_us。 */
    private String normalize(String lang) {
        if (lang == null) {
            return null;
        }
        return lang.trim().toLowerCase().replace('-', '_');
    }

    private FileConfiguration loadInternalDefaults(String langCode) {
        try (InputStream stream = plugin.getResource(LANG_DIR + "/" + langCode + ".yml")) {
            if (stream == null) {
                return null;
            }
            return YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            return null;
        }
    }

    // ================================================================
    //  读取
    // ================================================================

    /**
     * 读取一条消息（已完成前缀与占位符替换，未翻译颜色）。
     */
    public String get(String key, Map<String, String> placeholders) {
        String raw = messages.getString(key);
        if (raw == null) {
            return "&c[缺失消息: " + key + "]";
        }
        return apply(raw, placeholders);
    }

    public String get(String key) {
        return get(key, null);
    }

    /**
     * 读取一条消息；语言文件缺失该键时返回调用方提供的回退文案。
     *
     * <p>用于网页 / API 返回值这类「不能显示 [缺失消息: xxx]」的场景：
     * 老版本语言包、或用户自行删掉某个键时，仍能输出可读文案。</p>
     *
     * @param key      消息键
     * @param fallback 缺失时的回退文案（可含占位符与颜色码）
     * @param placeholders 占位符；可为 null
     */
    public String getOrDefault(String key, String fallback, Map<String, String> placeholders) {
        String raw = messages == null ? null : messages.getString(key);
        if (raw == null || raw.isEmpty()) {
            raw = fallback == null ? "" : fallback;
        }
        return apply(raw, placeholders);
    }

    public String getOrDefault(String key, String fallback) {
        return getOrDefault(key, fallback, null);
    }

    /**
     * 读取一个消息列表。若该键实际是单条字符串，则包装为单元素列表。
     */
    public List<String> getList(String key, Map<String, String> placeholders) {
        List<String> raw = messages.getStringList(key);
        if (raw.isEmpty()) {
            String single = messages.getString(key);
            if (single == null) {
                List<String> missing = new ArrayList<>();
                missing.add("&c[缺失消息: " + key + "]");
                return missing;
            }
            raw = new ArrayList<>();
            raw.add(single);
        }
        List<String> result = new ArrayList<>(raw.size());
        for (String line : raw) {
            result.add(apply(line, placeholders));
        }
        return result;
    }

    public List<String> getList(String key) {
        return getList(key, null);
    }

    private String apply(String raw, Map<String, String> placeholders) {
        Map<String, String> merged = new HashMap<>();
        merged.put("prefix", prefix);
        if (placeholders != null) {
            merged.putAll(placeholders);
        }
        return Text.replace(raw, merged);
    }

    // ================================================================
    //  发送
    // ================================================================

    public void send(CommandSender sender, String key) {
        send(sender, key, null);
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        if (sender == null) {
            return;
        }
        Text.send(sender, get(key, placeholders));
    }

    public void sendList(CommandSender sender, String key) {
        sendList(sender, key, null);
    }

    public void sendList(CommandSender sender, String key, Map<String, String> placeholders) {
        if (sender == null) {
            return;
        }
        Text.send(sender, getList(key, placeholders));
    }

    public String getPrefix() {
        return prefix;
    }
}
