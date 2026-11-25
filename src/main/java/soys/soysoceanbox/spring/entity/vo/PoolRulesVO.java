package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 单个奖池的行为规则视图对象（v7：每个奖池完全自洽）。
 *
 * <p>字段刻意扁平化（costEnabled/requirePermission...），前端表单可直接绑定，
 * 不必为每种子规则再建一层 VO。对应的持久化位置是 pools.yml 的
 * {@code pools.<名称>.cooldown-seconds / cost / require / limits / pity / broadcast}。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PoolRulesVO implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---- 冷却 ----
    private int cooldownSeconds = 3;

    // ---- 消耗 ----
    private boolean costEnabled;
    private String costType = "points";
    private double costAmount;

    // ---- 前置条件 ----
    private String requirePermission = "";
    private int requireLevel;
    private String requireMaterial = "";
    private int requireAmount = 1;

    // ---- 每日 / 每周上限 ----
    private boolean dailyLimitEnabled;
    private int dailyLimitAmount;
    private boolean weeklyLimitEnabled;
    private int weeklyLimitAmount;

    // ---- 保底 ----
    private boolean pityEnabled;
    private int pityAfter = 50;
    private List<PityEntryVO> pityPool;

    // ---- 广播 ----
    private boolean broadcastEnabled;
    private int broadcastBelowWeight;

    public PoolRulesVO() {
    }

    public int getCooldownSeconds() {
        return cooldownSeconds;
    }

    public void setCooldownSeconds(int cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }

    public boolean isCostEnabled() {
        return costEnabled;
    }

    public void setCostEnabled(boolean costEnabled) {
        this.costEnabled = costEnabled;
    }

    public String getCostType() {
        return costType;
    }

    public void setCostType(String costType) {
        this.costType = costType;
    }

    public double getCostAmount() {
        return costAmount;
    }

    public void setCostAmount(double costAmount) {
        this.costAmount = costAmount;
    }

    public String getRequirePermission() {
        return requirePermission;
    }

    public void setRequirePermission(String requirePermission) {
        this.requirePermission = requirePermission;
    }

    public int getRequireLevel() {
        return requireLevel;
    }

    public void setRequireLevel(int requireLevel) {
        this.requireLevel = requireLevel;
    }

    public String getRequireMaterial() {
        return requireMaterial;
    }

    public void setRequireMaterial(String requireMaterial) {
        this.requireMaterial = requireMaterial;
    }

    public int getRequireAmount() {
        return requireAmount;
    }

    public void setRequireAmount(int requireAmount) {
        this.requireAmount = requireAmount;
    }

    public boolean isDailyLimitEnabled() {
        return dailyLimitEnabled;
    }

    public void setDailyLimitEnabled(boolean dailyLimitEnabled) {
        this.dailyLimitEnabled = dailyLimitEnabled;
    }

    public int getDailyLimitAmount() {
        return dailyLimitAmount;
    }

    public void setDailyLimitAmount(int dailyLimitAmount) {
        this.dailyLimitAmount = dailyLimitAmount;
    }

    public boolean isWeeklyLimitEnabled() {
        return weeklyLimitEnabled;
    }

    public void setWeeklyLimitEnabled(boolean weeklyLimitEnabled) {
        this.weeklyLimitEnabled = weeklyLimitEnabled;
    }

    public int getWeeklyLimitAmount() {
        return weeklyLimitAmount;
    }

    public void setWeeklyLimitAmount(int weeklyLimitAmount) {
        this.weeklyLimitAmount = weeklyLimitAmount;
    }

    public boolean isPityEnabled() {
        return pityEnabled;
    }

    public void setPityEnabled(boolean pityEnabled) {
        this.pityEnabled = pityEnabled;
    }

    public int getPityAfter() {
        return pityAfter;
    }

    public void setPityAfter(int pityAfter) {
        this.pityAfter = pityAfter;
    }

    public List<PityEntryVO> getPityPool() {
        return pityPool;
    }

    public void setPityPool(List<PityEntryVO> pityPool) {
        this.pityPool = pityPool;
    }

    public boolean isBroadcastEnabled() {
        return broadcastEnabled;
    }

    public void setBroadcastEnabled(boolean broadcastEnabled) {
        this.broadcastEnabled = broadcastEnabled;
    }

    public int getBroadcastBelowWeight() {
        return broadcastBelowWeight;
    }

    public void setBroadcastBelowWeight(int broadcastBelowWeight) {
        this.broadcastBelowWeight = broadcastBelowWeight;
    }
}
