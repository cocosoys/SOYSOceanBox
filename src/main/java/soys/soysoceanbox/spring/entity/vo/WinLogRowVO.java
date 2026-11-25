package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 全服中奖日志行视图对象（{@code GET /admin/logs} 的 wins 元素）。
 *
 * <p>注意：与 {@link RecordRowVO} 不同，此处不含 uuid（对齐历史 getLogs 的 Map 输出）。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WinLogRowVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private long time;
    private String name;
    private String pool;
    private String reward;

    public WinLogRowVO() {
    }

    public long getTime() {
        return time;
    }

    public void setTime(long time) {
        this.time = time;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPool() {
        return pool;
    }

    public void setPool(String pool) {
        this.pool = pool;
    }

    public String getReward() {
        return reward;
    }

    public void setReward(String reward) {
        this.reward = reward;
    }
}
