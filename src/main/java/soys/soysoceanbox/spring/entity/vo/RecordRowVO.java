package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 奖池中奖记录行视图对象（{@code GET /admin/pools/{pool}/records} 列表元素）。
 *
 * <p>字段与历史 Map 一致：time/name/uuid/pool/reward。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecordRowVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private long time;
    private String name;
    private String uuid;
    private String pool;
    private String reward;

    public RecordRowVO() {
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

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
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
