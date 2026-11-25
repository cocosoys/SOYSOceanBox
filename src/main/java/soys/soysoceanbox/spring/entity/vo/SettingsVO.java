package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 全局抽奖规则设置视图对象（{@code GET /admin/settings} 返回体）。
 *
 * <p>字段名与历史 Map 一致；嵌套配置块拆为子 VO，其中 limits/require 等历史以
 * <b>扁平点分键</b>（{@code daily.enabled} / {@code item.material}）输出，子 VO 用
 * {@code @JsonProperty} 精确保留这些键，确保 JSON 契约不变。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SettingsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int cooldownSeconds;
    private CostVO cost;
    private boolean broadcastBigWin;
    private int broadcastBelowWeight;
    private PendingVO pending;
    private HistoryVO history;
    private LimitsVO limits;
    private boolean pityEnabled;
    private int pityAfter;
    private RequireVO require;

    public SettingsVO() {
    }

    public int getCooldownSeconds() {
        return cooldownSeconds;
    }

    public void setCooldownSeconds(int cooldownSeconds) {
        this.cooldownSeconds = cooldownSeconds;
    }

    public CostVO getCost() {
        return cost;
    }

    public void setCost(CostVO cost) {
        this.cost = cost;
    }

    public boolean isBroadcastBigWin() {
        return broadcastBigWin;
    }

    public void setBroadcastBigWin(boolean broadcastBigWin) {
        this.broadcastBigWin = broadcastBigWin;
    }

    public int getBroadcastBelowWeight() {
        return broadcastBelowWeight;
    }

    public void setBroadcastBelowWeight(int broadcastBelowWeight) {
        this.broadcastBelowWeight = broadcastBelowWeight;
    }

    public PendingVO getPending() {
        return pending;
    }

    public void setPending(PendingVO pending) {
        this.pending = pending;
    }

    public HistoryVO getHistory() {
        return history;
    }

    public void setHistory(HistoryVO history) {
        this.history = history;
    }

    public LimitsVO getLimits() {
        return limits;
    }

    public void setLimits(LimitsVO limits) {
        this.limits = limits;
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

    public RequireVO getRequire() {
        return require;
    }

    public void setRequire(RequireVO require) {
        this.require = require;
    }
}
