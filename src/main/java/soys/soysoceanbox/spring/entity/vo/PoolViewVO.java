package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 用户侧奖池展示视图对象（{@code GET /view/pools} 的 pools 元素）。
 *
 * <p>字段与历史 {@code poolView} Map 一致：name + rewards。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolViewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private List<RewardVO> rewards;
    /** 该池是否消耗货币/点券（v7 起按池独立）。 */
    private boolean costEnabled;
    /** 该池的消耗类型与数量（v7 起按池独立）。 */
    private CostViewVO cost;

    public PoolViewVO() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<RewardVO> getRewards() {
        return rewards;
    }

    public void setRewards(List<RewardVO> rewards) {
        this.rewards = rewards;
    }

    public boolean isCostEnabled() {
        return costEnabled;
    }

    public void setCostEnabled(boolean costEnabled) {
        this.costEnabled = costEnabled;
    }

    public CostViewVO getCost() {
        return cost;
    }

    public void setCost(CostViewVO cost) {
        this.cost = cost;
    }
}
