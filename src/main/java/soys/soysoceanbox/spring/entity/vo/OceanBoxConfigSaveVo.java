package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 配置文件保存响应（{@code POST /erp/config/save} 返回体）。
 *
 * <p>{@code tip} 提示前端：部分配置项（如存储后端切换）需重启服务器后才会真正生效，
 * 避免管理员误以为保存即即时生效。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OceanBoxConfigSaveVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private String file;
    private String tip;

    public OceanBoxConfigSaveVo() {
    }

    public static OceanBoxConfigSaveVo of(String file, String tip) {
        OceanBoxConfigSaveVo vo = new OceanBoxConfigSaveVo();
        vo.file = file;
        vo.tip = tip;
        return vo;
    }

    public String getFile() {
        return file;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String getTip() {
        return tip;
    }

    public void setTip(String tip) {
        this.tip = tip;
    }
}
