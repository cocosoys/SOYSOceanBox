package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 管理侧奖池完整详情视图对象（{@code GET /admin/pools/{pool}} 返回体）。
 *
 * <p>字段与历史 {@code poolDetail} Map 一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private boolean enabled;
    private String start;
    private String end;
    private String status;
    private List<RewardVO> rewards;
    /** v7：该池自身的行为规则（冷却/消耗/条件/限额/保底/广播）。 */
    private PoolRulesVO rules;

    public PoolDetailVO() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<RewardVO> getRewards() {
        return rewards;
    }

    public void setRewards(List<RewardVO> rewards) {
        this.rewards = rewards;
    }

    public PoolRulesVO getRules() {
        return rules;
    }

    public void setRules(PoolRulesVO rules) {
        this.rules = rules;
    }
}
