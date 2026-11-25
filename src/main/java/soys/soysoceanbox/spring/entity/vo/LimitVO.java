package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 限额视图对象（日/周抽奖上限、概率保底共用）。
 *
 * <p>替代旧控制器中的 {@code Map<String,Object>} 临时组装；null 字段经类级
 * {@link JsonInclude.Include#NON_NULL} 裁掉，输出与历史 Map 逐字段一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LimitVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 是否启用该限额（保底场景下为 pity.enabled）。 */
    private boolean enabled;

    /** 剩余可用次数（保底场景为距达标还需多少次）。 */
    private int remaining;

    public LimitVO() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getRemaining() {
        return remaining;
    }

    public void setRemaining(int remaining) {
        this.remaining = remaining;
    }
}
