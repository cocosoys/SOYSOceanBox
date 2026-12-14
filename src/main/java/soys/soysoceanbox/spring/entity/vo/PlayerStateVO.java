package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 玩家抽奖状态视图对象（{@code GET /player/state} 返回体）。
 *
 * <p>离线玩家仅设置 {@code name}，其余字段留空 → 经 NON_NULL 裁掉，输出与历史 Map
 * （离线仅含 name）一致；在线时填全 activePool/totalDraws/pending/cooldown/daily/weekly/pity。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PlayerStateVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String activePool;
    private Integer totalDraws;
    private List<PendingRewardVO> pending;
    private Long cooldownRemaining;
    private LimitVO daily;
    private LimitVO weekly;
    private LimitVO pity;

    /**
     * 玩家金币余额（Vault Economy）。服务器未安装/未接入经济插件或查询失败时为 null，
     * 经 NON_NULL 不输出；前端显示为「--」而不是伪造数值。
     */
    private Double money;

    /**
     * 玩家点券余额（PlayerPoints）。未安装 PlayerPoints 或查询失败时为 null。
     */
    private Integer points;

    public PlayerStateVO() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getActivePool() {
        return activePool;
    }

    public void setActivePool(String activePool) {
        this.activePool = activePool;
    }

    public Integer getTotalDraws() {
        return totalDraws;
    }

    public void setTotalDraws(Integer totalDraws) {
        this.totalDraws = totalDraws;
    }

    public List<PendingRewardVO> getPending() {
        return pending;
    }

    public void setPending(List<PendingRewardVO> pending) {
        this.pending = pending;
    }

    public Long getCooldownRemaining() {
        return cooldownRemaining;
    }

    public void setCooldownRemaining(Long cooldownRemaining) {
        this.cooldownRemaining = cooldownRemaining;
    }

    public LimitVO getDaily() {
        return daily;
    }

    public void setDaily(LimitVO daily) {
        this.daily = daily;
    }

    public LimitVO getWeekly() {
        return weekly;
    }

    public void setWeekly(LimitVO weekly) {
        this.weekly = weekly;
    }

    public LimitVO getPity() {
        return pity;
    }

    public void setPity(LimitVO pity) {
        this.pity = pity;
    }

    public Double getMoney() {
        return money;
    }

    public void setMoney(Double money) {
        this.money = money;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }
}
