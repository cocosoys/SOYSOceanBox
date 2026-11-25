package soys.soysoceanbox.spring.util;

import com.github.cocosoys.mc.soyshttpovermc.util.JsonReader;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Web 层通用工具（请求体解析 / 类型转换 / 配置段扁平化）。
 *
 * <p>这些静态助手自旧 {@code OceanBoxController} 抽出，集中到 util 层——控制器与 impl
 * 均可复用，避免工具方法散落在控制器中。</p>
 */
public final class WebTypeUtils {

    private WebTypeUtils() {
    }

    /** 解析请求体为 Map（空/空白体返回空 Map）。 */
    public static Map<String, Object> parse(String body) {
        if (body == null || body.trim().isEmpty()) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> m = JsonReader.parseObject(body);
        return m == null ? new LinkedHashMap<>() : m;
    }

    public static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    public static int toInt(Object o, int def) {
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        if (o == null) {
            return def;
        }
        try {
            return Integer.parseInt(o.toString().trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static Long toLong(Object o) {
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        if (o == null) {
            return null;
        }
        try {
            return Long.parseLong(o.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static List<String> toStringList(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List) {
            for (Object e : (List<Object>) o) {
                if (e != null) {
                    out.add(String.valueOf(e));
                }
            }
        }
        return out;
    }

    /**
     * 读取配置段为扁平点分键 Map（getValues(true) 深扁平，跳过 ConfigurationSection 值），
     * 与历史 getSettings 的 sectionMap 行为一致。
     */
    public static Map<String, Object> sectionMap(FileConfiguration c, String path) {
        ConfigurationSection s = c.getConfigurationSection(path);
        if (s == null) {
            return new LinkedHashMap<>();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : s.getValues(true).entrySet()) {
            if (e.getValue() instanceof ConfigurationSection) {
                continue;
            }
            out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** 把嵌套 Map 递归转为普通 LinkedHashMap（供 YamlConfiguration.set 写入 section）。 */
    public static Map<String, Object> flatten(Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : raw.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Map) {
                v = flatten((Map<?, ?>) v);
            }
            out.put(String.valueOf(e.getKey()), v);
        }
        return out;
    }
}
