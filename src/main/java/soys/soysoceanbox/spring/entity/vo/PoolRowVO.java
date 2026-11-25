package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 奖池列表行视图对象（{@code GET /admin/pools} 列表元素）。
 *
 * <p>字段与历史 Map 完全一致，全部恒输出。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolRowVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private boolean enabled;
    private String status;
    private String start;
    private String end;
    private int rewardsCount;

    public PoolRowVO() {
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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public int getRewardsCount() {
        return rewardsCount;
    }

    public void setRewardsCount(int rewardsCount) {
        this.rewardsCount = rewardsCount;
    }
}
