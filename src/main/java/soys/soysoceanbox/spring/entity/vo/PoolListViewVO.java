package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 展示奖池列表视图对象（{@code GET /view/pools} 返回体）。
 *
 * <p>字段与历史 Map 一致：defaultPool/costEnabled/cost/pools。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolListViewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String defaultPool;
    private boolean costEnabled;
    private CostViewVO cost;
    private List<PoolViewVO> pools;

    public PoolListViewVO() {
    }

    public String getDefaultPool() {
        return defaultPool;
    }

    public void setDefaultPool(String defaultPool) {
        this.defaultPool = defaultPool;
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

    public List<PoolViewVO> getPools() {
        return pools;
    }

    public void setPools(List<PoolViewVO> pools) {
        this.pools = pools;
    }
}
