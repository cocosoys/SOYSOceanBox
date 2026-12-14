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

    /**
     * 配置上限总量（日/周抽奖上限的 amount；保底场景为 pity.after 阈值）。
     * 未启用或该场景没有「分母」时为 null，经 NON_NULL 不输出。
     * 前端据此计算「今日已用/上限」（used = total - remaining）。
     */
    private Integer total;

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

    public Integer getTotal() {
        return total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }
}
