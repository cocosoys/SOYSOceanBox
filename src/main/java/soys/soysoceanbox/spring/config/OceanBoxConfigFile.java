package soys.soysoceanbox.spring.config;

import java.util.Arrays;

/**
 * 可经 ERP 后台在线编辑的配置文件枚举（单一事实来源）。
 *
 * <p>当前仅纳入 {@code config.yml}：{@code lottery.yml} 由「抽奖规则」页按子段结构化托管，
 * {@code pools.yml} 由「礼包列表」页可视化托管，均不与本通用配置编辑器重叠
 * （避免全量覆盖写与局部写冲突）。新增可编辑文件只需在此追加枚举项，并在
 * {@code OceanBoxConfigServiceImpl} 按 {@code getFile()} 解析磁盘路径即可。</p>
 */
public enum OceanBoxConfigFile {

    CONFIG("config", "核心配置", "config.yml", "通用 / 存储 / 指令 / 占位符"),
    ;

    private final String id;
    private final String name;
    private final String file;
    private final String desc;

    OceanBoxConfigFile(String id, String name, String file, String desc) {
        this.id = id;
        this.name = name;
        this.file = file;
        this.desc = desc;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getFile() {
        return file;
    }

    public String getDesc() {
        return desc;
    }

    public static OceanBoxConfigFile byId(String id) {
        if (id == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(e -> e.id.equalsIgnoreCase(id))
                .findFirst()
                .orElse(null);
    }
}
