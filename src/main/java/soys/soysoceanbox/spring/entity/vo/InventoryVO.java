package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 管理员背包视图对象（{@code GET /admin/inventory} 返回体）。
 *
 * <p>字段与历史 Map 一致：operator + items。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InventoryVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String operator;
    private List<InventoryItemVO> items;

    public InventoryVO() {
    }

    public String getOperator() {
        return operator;
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    public List<InventoryItemVO> getItems() {
        return items;
    }

    public void setItems(List<InventoryItemVO> items) {
        this.items = items;
    }
}
