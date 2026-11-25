package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 领取结果视图对象（替代旧内部类 {@code ClaimResultData.toMap}）。
 *
 * <p>字段与历史 Map 完全一致：claimed/failed/expired/partial/failures 恒输出。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ClaimResultVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int claimed;
    private int failed;
    private int expired;
    private int partial;
    private List<String> failures;

    public ClaimResultVO() {
    }

    /** 由领域层 {@code LotteryManager.ClaimResult} 构建。 */
    public static ClaimResultVO from(soys.soysoceanbox.lottery.LotteryManager.ClaimResult cr) {
        ClaimResultVO vo = new ClaimResultVO();
        vo.claimed = cr.claimed;
        vo.failed = cr.failed;
        vo.expired = cr.expired;
        vo.partial = cr.partial;
        vo.failures = cr.failures;
        return vo;
    }

    public int getClaimed() {
        return claimed;
    }

    public void setClaimed(int claimed) {
        this.claimed = claimed;
    }

    public int getFailed() {
        return failed;
    }

    public void setFailed(int failed) {
        this.failed = failed;
    }

    public int getExpired() {
        return expired;
    }

    public void setExpired(int expired) {
        this.expired = expired;
    }

    public int getPartial() {
        return partial;
    }

    public void setPartial(int partial) {
        this.partial = partial;
    }

    public List<String> getFailures() {
        return failures;
    }

    public void setFailures(List<String> failures) {
        this.failures = failures;
    }
}
