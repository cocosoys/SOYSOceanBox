package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import soys.soysoceanbox.lottery.PendingReward;
import soys.soysoceanbox.lottery.RewardDef;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 奖项展示视图对象（替代 {@code ItemSerializer.fromRewardDef} 的 Map 输出）。
 *
 * <p>字段命名与 lottery.yml / 前端驼峰习惯一致。{@code amount} 用 {@code Object}
 * 承载：ITEM 为物品数量（int），MONEY/POINTS 为金额（double）——保留各自运行时类型，
 * 使 JSON 数值格式与历史 Map 完全一致（如物品 {@code 1}、金额 {@code 1000.0}）。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RewardVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String type;
    private int weight;
    private String display;
    private Object amount;
    private String material;
    private Integer durability;
    private String name;
    private List<String> lore;
    private Map<String, Integer> enchants;
    private Integer customModelData;
    private String nbt;
    private String command;

    public RewardVO() {
    }

    /** 从奖项定义构建（奖池配置展示）。 */
    public static RewardVO fromRewardDef(RewardDef def) {
        RewardVO vo = new RewardVO();
        vo.id = def.getId();
        vo.type = def.getType().name();
        vo.weight = def.getWeight();
        vo.display = def.getDisplay();
        switch (def.getType()) {
            case ITEM:
                vo.material = def.getMaterial();
                vo.amount = def.getItemAmount();
                vo.durability = def.getDurability();
                if (def.getItemName() != null) {
                    vo.name = def.getItemName();
                }
                if (def.getLore() != null) {
                    vo.lore = def.getLore();
                }
                if (def.getEnchants() != null) {
                    vo.enchants = def.getEnchants();
                }
                if (def.getCustomModelData() != null) {
                    vo.customModelData = def.getCustomModelData();
                }
                if (def.getNbt() != null) {
                    vo.nbt = def.getNbt();
                }
                break;
            case COMMAND:
                vo.command = def.getCommand();
                break;
            default:
                vo.amount = def.getValue();
                break;
        }
        return vo;
    }

    /**
     * 从抽奖产出的待领取奖励构建（抽奖结果展示）。
     *
     * <p>直接由 {@link PendingReward} 组装，取代旧 {@code LotteryManagerHack} 把
     * PendingReward 伪造成 RewardDef 的绕路做法。</p>
     */
    public static RewardVO fromPendingReward(PendingReward p) {
        RewardVO vo = new RewardVO();
        vo.id = p.getClaimId().toString();
        vo.type = p.getType().name();
        vo.weight = 1;
        vo.display = p.getDisplay();
        switch (p.getType()) {
            case ITEM:
                vo.material = p.getMaterial();
                vo.amount = p.getItemAmount();
                vo.durability = p.getDurability();
                if (p.getItemName() != null) {
                    vo.name = p.getItemName();
                }
                if (p.getLore() != null) {
                    vo.lore = p.getLore();
                }
                if (p.getEnchants() != null) {
                    vo.enchants = p.getEnchants();
                }
                if (p.getCustomModelData() != null) {
                    vo.customModelData = p.getCustomModelData();
                }
                if (p.getNbt() != null) {
                    vo.nbt = p.getNbt();
                }
                break;
            case COMMAND:
                vo.command = p.getCommand();
                break;
            default:
                vo.amount = p.getValue();
                break;
        }
        return vo;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public int getWeight() {
        return weight;
    }

    public void setWeight(int weight) {
        this.weight = weight;
    }

    public String getDisplay() {
        return display;
    }

    public void setDisplay(String display) {
        this.display = display;
    }

    public Object getAmount() {
        return amount;
    }

    public void setAmount(Object amount) {
        this.amount = amount;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public Integer getDurability() {
        return durability;
    }

    public void setDurability(Integer durability) {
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

    public String getCommand() {
        return command;
    }

    public void setCommand(String command) {
        this.command = command;
    }
}
