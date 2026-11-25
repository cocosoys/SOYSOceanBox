package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 背包物品视图对象（替代 {@code ItemSerializer.toMap} 的 Map 输出，含 slot）。
 *
 * <p>material/amount/durability/slot 恒输出；name/lore/enchants/customModelData/nbt
 * 条件设置，null 经 NON_NULL 裁掉，与历史 Map 一致。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InventoryItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private int slot;
    private String material;
    private int amount;
    private int durability;
    private String name;
    private List<String> lore;
    private Map<String, Integer> enchants;
    private Integer customModelData;
    private String nbt;

    public InventoryItemVO() {
    }

    public int getSlot() {
        return slot;
    }

    public void setSlot(int slot) {
        this.slot = slot;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    public int getDurability() {
        return durability;
    }

    public void setDurability(int durability) {
        this.durability = durability;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getLore() {
        return lore;
    }

    public void setLore(List<String> lore) {
        this.lore = lore;
    }

    public Map<String, Integer> getEnchants() {
        return enchants;
    }

    public void setEnchants(Map<String, Integer> enchants) {
        this.enchants = enchants;
    }

    public Integer getCustomModelData() {
        return customModelData;
    }

    public void setCustomModelData(Integer customModelData) {
        this.customModelData = customModelData;
    }

    public String getNbt() {
        return nbt;
    }

    public void setNbt(String nbt) {
        this.nbt = nbt;
    }
}
