package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

import soys.soysoceanbox.spring.config.OceanBoxConfigFile;

/**
 * 可编辑配置文件列表项（{@code GET /admin/config/files} 返回体）。
 *
 * <p>由枚举 {@link OceanBoxConfigFile} 构造，id/name/file/desc 全部由枚举派生，
 * 保证前端列表与后端可编辑范围始终一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OceanBoxConfigFileVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String file;
    private String desc;

    public OceanBoxConfigFileVo() {
    }

    public OceanBoxConfigFileVo(OceanBoxConfigFile def) {
        this.id = def.getId();
        this.name = def.getName();
        this.file = def.getFile();
        this.desc = def.getDesc();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFile() {
        return file;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String getDesc() {
        return desc;
    }

    public void setDesc(String desc) {
        this.desc = desc;
    }
}
