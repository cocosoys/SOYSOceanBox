package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;

/**
 * 待领取奖励过期设置子 VO（{@code SettingsVO.pending}，读取 lottery.yml pending 段）。
 *
 * <p>历史以 {@code expire-after} 键输出，用 {@link JsonProperty} 精确保留。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PendingVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("expire-after")
    private int expireAfter;

    public PendingVO() {
    }

    @JsonProperty("expire-after")
    public int getExpireAfter() {
        return expireAfter;
    }

    public void setExpireAfter(int expireAfter) {
        this.expireAfter = expireAfter;
    }
}
