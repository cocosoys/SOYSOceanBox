package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 保底奖项条目：奖项 id + 独立权重。
 * <p>id 必须引用本奖池 rewards 内的奖项 id（v7 起保底不再跨池）。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PityEntryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private int weight = 1;

    public PityEntryVO() {
    }

    public PityEntryVO(String id, int weight) {
        this.id = id;
        this.weight = weight;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public int getWeight() {
        return weight;
    }

    public void setWeight(int weight) {
        this.weight = weight;
    }
}
