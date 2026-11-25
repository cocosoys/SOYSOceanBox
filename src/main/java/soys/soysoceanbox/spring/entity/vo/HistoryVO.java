package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;

/**
 * 中奖记录保留设置子 VO（{@code SettingsVO.history}，读取 lottery.yml history 段）。
 *
 * <p>历史以 {@code keep} 键输出，用 {@link JsonProperty} 精确保留。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HistoryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @JsonProperty("keep")
    private int keep;

    public HistoryVO() {
    }

    @JsonProperty("keep")
    public int getKeep() {
        return keep;
    }

    public void setKeep(int keep) {
        this.keep = keep;
    }
}
