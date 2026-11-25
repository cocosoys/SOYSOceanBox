package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import soys.soysoceanbox.lottery.PendingReward;

import java.io.Serializable;

/**
 * 待领取奖励视图对象（替代旧 {@code pendingToMap} 的 Map 输出）。
 *
 * <p>{@code expireAt} 为 long，恒输出（0 = 永不过期），与历史 Map 一致；类型相关字段
 * （material/command/amount）按类型条件设置，null 经 NON_NULL 裁掉。{@code amount}
 * 用 {@code Object} 保留 int（物品）/ double（金额点券）的数值格式。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PendingRewardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String claimId;
    private String type;
    private String display;
    private long expireAt;
    private Object amount;
    private String material;
    private String command;

    public PendingRewardVO() {
    }

    public static PendingRewardVO from(PendingReward r) {
        PendingRewardVO vo = new PendingRewardVO();
        vo.claimId = r.getClaimId().toString();
        vo.type = r.getType().name();
        vo.display = r.getDisplay();
        vo.expireAt = r.getExpireAt();
        switch (r.getType()) {
            case ITEM:
                vo.material = r.getMaterial();
                vo.amount = r.getItemAmount();
                break;
            case COMMAND:
                vo.command = r.getCommand();
                break;
            default:
                vo.amount = r.getValue();
                break;
        }
        return vo;
    }

    public String getClaimId() {
        return claimId;
    }

    public void setClaimId(String claimId) {
        this.claimId = claimId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getDisplay() {
        return display;
    }

    public void setDisplay(String display) {
        this.display = display;
    }

    public long getExpireAt() {
        return expireAt;
    }

    public void setExpireAt(long expireAt) {
        this.expireAt = expireAt;
    }

    public Object getAmount() {
        return amount;
    }

    public void setAmount(Object amount) {
        this.amount = amount;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }
}
