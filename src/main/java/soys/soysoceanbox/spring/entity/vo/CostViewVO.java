package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 抽奖消耗展示视图对象（{@code GET /view/pools} 的 cost 元素）。
 *
 * <p>字段与历史 Map 一致：type + amount。注意 amount 来自 {@code LotteryConfig.getCostAmount()}
 * （double），输出形如 {@code 100.0}；与设置页的 {@link CostVO}（读取原始配置 int）来源不同，
 * 此处按历史行为保留 double。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CostViewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String type;
    private double amount;

    public CostViewVO() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }
}
