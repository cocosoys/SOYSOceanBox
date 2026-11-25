package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 奖池启停响应数据视图对象（{@code POST /admin/pools/{pool}/toggle} 的 data）。
 *
 * <p>字段与历史 Map 一致：enabled。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolToggleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean enabled;

    public PoolToggleVO() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
