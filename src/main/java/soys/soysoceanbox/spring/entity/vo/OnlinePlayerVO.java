package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;

/**
 * 在线玩家视图对象（{@code GET /admin/players} 列表元素）。
 *
 * <p>字段与历史 Map 一致：name/uuid/op。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OnlinePlayerVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String uuid;
    private boolean op;

    public OnlinePlayerVO() {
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

    public boolean isOp() {
        return op;
    }

    public void setOp(boolean op) {
        this.op = op;
    }
}
