package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;

/**
 * 抽奖前置条件设置子 VO（{@code SettingsVO.require}，读取 lottery.yml require 段）。
 *
 * <p>历史以扁平点分键 {@code permission}/{@code level}/{@code item.material}/{@code item.amount}
 * 输出，用 {@link JsonProperty} 精确保留 {@code item.*} 点分键，避免嵌套结构破坏前端契约。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RequireVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String permission;
    private int level;
    @JsonProperty("item.material")
    private String itemMaterial;
    @JsonProperty("item.amount")
    private int itemAmount;

    public RequireVO() {
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = permission;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    @JsonProperty("item.material")
    public String getItemMaterial() {
        return itemMaterial;
    }

    public void setItemMaterial(String itemMaterial) {
        this.itemMaterial = itemMaterial;
    }

    @JsonProperty("item.amount")
    public int getItemAmount() {
        return itemAmount;
    }

    public void setItemAmount(int itemAmount) {
        this.itemAmount = itemAmount;
    }
}
