package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 抽奖消耗设置子 VO（{@code SettingsVO.cost}，读取 lottery.yml cost 段）。
 *
 * <p>cost 为单层配置，键 enabled/type/amount 直接对应；amount 读取原始配置（int）。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CostVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean enabled;
    private String type;
    private int amount;

    public CostVO() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }
}
