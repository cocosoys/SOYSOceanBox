package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 管理后台概览统计视图对象（{@code GET /admin/overview} 返回体）。
 *
 * <p>字段与历史 Map 完全一致，全部恒输出。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OverviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int onlinePlayers;
    private int recordedPlayers;
    private int poolsCount;
    private int activePools;
    private int totalDraws;
    private int totalPending;
    private String defaultPool;
    private String primaryStorage;

    public OverviewVO() {
    }

    public int getOnlinePlayers() {
        return onlinePlayers;
    }

    public void setOnlinePlayers(int onlinePlayers) {
        this.onlinePlayers = onlinePlayers;
    }

    public int getRecordedPlayers() {
        return recordedPlayers;
    }

    public void setRecordedPlayers(int recordedPlayers) {
        this.recordedPlayers = recordedPlayers;
    }

    public int getPoolsCount() {
        return poolsCount;
    }

    public void setPoolsCount(int poolsCount) {
        this.poolsCount = poolsCount;
    }

    public int getActivePools() {
        return activePools;
    }

    public void setActivePools(int activePools) {
        this.activePools = activePools;
    }

    public int getTotalDraws() {
        return totalDraws;
    }

    public void setTotalDraws(int totalDraws) {
        this.totalDraws = totalDraws;
    }

    public int getTotalPending() {
        return totalPending;
    }

    public void setTotalPending(int totalPending) {
        this.totalPending = totalPending;
    }

    public String getDefaultPool() {
        return defaultPool;
    }

    public void setDefaultPool(String defaultPool) {
        this.defaultPool = defaultPool;
    }

    public String getPrimaryStorage() {
        return primaryStorage;
    }

    public void setPrimaryStorage(String primaryStorage) {
        this.primaryStorage = primaryStorage;
    }
}
