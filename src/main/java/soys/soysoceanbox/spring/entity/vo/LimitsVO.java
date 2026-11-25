package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;

/**
 * 日/周抽奖上限设置子 VO（{@code SettingsVO.limits}，读取 lottery.yml limits 段）。
 *
 * <p>历史以扁平点分键 {@code daily.enabled}/{@code daily.amount}/{@code weekly.enabled}/
 * {@code weekly.amount} 输出（sectionMap 的 getValues(true) 深扁平结果），此处用
 * {@link JsonProperty} 精确保留这些键，避免改成嵌套结构而破坏前端契约。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LimitsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("daily.enabled")
    private boolean dailyEnabled;
    @JsonProperty("daily.amount")
    private int dailyAmount;
    @JsonProperty("weekly.enabled")
    private boolean weeklyEnabled;
    @JsonProperty("weekly.amount")
    private int weeklyAmount;

    public LimitsVO() {
    }

    @JsonProperty("daily.enabled")
    public boolean isDailyEnabled() {
        return dailyEnabled;
    }

    public void setDailyEnabled(boolean dailyEnabled) {
        this.dailyEnabled = dailyEnabled;
    }

    @JsonProperty("daily.amount")
    public int getDailyAmount() {
        return dailyAmount;
    }

    public void setDailyAmount(int dailyAmount) {
        this.dailyAmount = dailyAmount;
    }

    @JsonProperty("weekly.enabled")
    public boolean isWeeklyEnabled() {
        return weeklyEnabled;
    }

    public void setWeeklyEnabled(boolean weeklyEnabled) {
        this.weeklyEnabled = weeklyEnabled;
    }

    @JsonProperty("weekly.amount")
    public int getWeeklyAmount() {
        return weeklyAmount;
    }

    public void setWeeklyAmount(int weeklyAmount) {
        this.weeklyAmount = weeklyAmount;
    }
}
