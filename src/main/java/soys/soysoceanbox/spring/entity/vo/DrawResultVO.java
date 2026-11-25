package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 单次抽奖结果视图对象（玩家抽奖 / 后台代抽循环中的一项）。
 *
 * <p>{@code ok/status/message} 恒输出；{@code reward} 仅中奖时设置，null 经 NON_NULL 裁掉，
 * 与历史 {@code LotteryManagerHack.drawOnce} 的 Map 输出一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DrawResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private boolean ok;
    private String status;
    private String message;
    private RewardVO reward;

    public DrawResultVO() {
    }

    public boolean isOk() {
        return ok;
    }

    public void setOk(boolean ok) {
        this.ok = ok;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public RewardVO getReward() {
        return reward;
    }

    public void setReward(RewardVO reward) {
        this.reward = reward;
    }
}
