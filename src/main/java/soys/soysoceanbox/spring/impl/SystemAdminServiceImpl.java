package soys.soysoceanbox.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.web.ApiRequestContext;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import soys.soysoceanbox.SOYSOceanBox;
import soys.soysoceanbox.lottery.LotteryPlayer;
import soys.soysoceanbox.spring.entity.vo.CostVO;
import soys.soysoceanbox.spring.entity.vo.HistoryVO;
import soys.soysoceanbox.spring.entity.vo.InventoryItemVO;
import soys.soysoceanbox.spring.entity.vo.InventoryVO;
import soys.soysoceanbox.spring.entity.vo.LimitsVO;
import soys.soysoceanbox.spring.entity.vo.LogsDataVO;
import soys.soysoceanbox.spring.entity.vo.OnlinePlayerVO;
import soys.soysoceanbox.spring.entity.vo.OverviewVO;
import soys.soysoceanbox.spring.entity.vo.PendingVO;
import soys.soysoceanbox.spring.entity.vo.RequireVO;
import soys.soysoceanbox.spring.entity.vo.SettingsVO;
import soys.soysoceanbox.spring.entity.vo.WinLogRowVO;
import soys.soysoceanbox.spring.service.ISystemAdminService;
import soys.soysoceanbox.spring.util.ItemSerializer;
import soys.soysoceanbox.spring.util.Sync;
import soys.soysoceanbox.spring.util.WebTypeUtils;
import soys.soysoceanbox.util.Messages;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 系统 / 设置 Service 实现：概览、全局设置读写、日志、背包、在线玩家的业务逻辑集中于此。
 *
 * <p>读取设置用子 VO 实体化（limits/require 等保留历史扁平点分键）；保存设置仍按原始 body
 * 做<b>部分更新</b>（仅写入出现的键），以「写文件 + reload」为原子边界，行为与历史一致。</p>
 */
public class SystemAdminServiceImpl implements ISystemAdminService {

    private final SOYSOceanBox plugin;

    public SystemAdminServiceImpl(SOYSOceanBox plugin) {
        this.plugin = plugin;
    }

    @Override
    public AjaxResult overview(ApiRequestContext ctx) {

        int totalDraws = 0;
        int totalPending = 0;
        for (LotteryPlayer lp : plugin.getStorageManager().getAllPlayersSafe()) {
            totalDraws += lp.getTotalDraws();
            totalPending += lp.getPending().size();
        }
        OverviewVO vo = new OverviewVO();
        vo.setOnlinePlayers(Bukkit.getOnlinePlayers().size());
        vo.setRecordedPlayers(plugin.getStorageManager().countPlayers());
        vo.setPoolsCount(plugin.getLotteryConfig().getPoolNames().size());
        vo.setActivePools(plugin.getLotteryConfig().getActivePoolNames().size());
        vo.setTotalDraws(totalDraws);
        vo.setTotalPending(totalPending);
        vo.setDefaultPool(plugin.getLotteryConfig().getDefaultPoolName());
        vo.setPrimaryStorage(plugin.getStorageManager().getPrimary().getType().getDisplayName());
        return AjaxResult.success(vo);
    }

    @Override
    public AjaxResult getLogs(ApiRequestContext ctx) {

        // 业务日志：全服最近中奖汇总
        List<WinLogRowVO> wins = new ArrayList<>();
        for (LotteryPlayer lp : plugin.getStorageManager().getAllPlayersSafe()) {
            for (LotteryPlayer.WinRecord w : lp.getHistory()) {
                WinLogRowVO row = new WinLogRowVO();
                row.setTime(w.time);
                row.setName(lp.getName());
                row.setPool(w.pool);
                row.setReward(w.display);
                wins.add(row);
            }
        }
        wins.sort(Comparator.comparingLong(WinLogRowVO::getTime).reversed());
        if (wins.size() > 300) {
            wins = new ArrayList<>(wins.subList(0, 300));
        }

        // 服务器日志：latest.log 中与本插件相关的最近行
        List<String> serverLines = new ArrayList<>();
        try {
            File latest = new File(plugin.getDataFolder().getParentFile().getParentFile(),
                    "logs/latest.log");
            if (latest.exists()) {
                List<String> all = Files.readAllLines(latest.toPath(), StandardCharsets.UTF_8);
                for (String line : all) {
                    String lower = line.toLowerCase();
                    if (lower.contains("soceanbox") || lower.contains("soysoceanbox")) {
                        serverLines.add(line);
                    }
                }
                if (serverLines.size() > 200) {
                    serverLines = new ArrayList<>(
                            serverLines.subList(serverLines.size() - 200, serverLines.size()));
                }
            }
        } catch (Exception ignored) {
            // 服务器日志读取为尽力而为，不阻断
        }

        LogsDataVO data = new LogsDataVO();
        data.setWins(wins);
        data.setServerLines(serverLines);
        return AjaxResult.success(data);
    }

    @Override
    public AjaxResult getInventory(ApiRequestContext ctx) {

        Player operator = ctx.getSyncPlayer();
        if (operator == null) {
            return AjaxResult.error(Messages.t("web.admin.operator-offline", "管理员不在线，无法读取背包"));
        }
        List<InventoryItemVO> items = Sync.run(plugin,
                () -> ItemSerializer.serializeInventory(
                        operator.getInventory().getStorageContents()));
        InventoryVO data = new InventoryVO();
        data.setOperator(operator.getName());
        data.setItems(items);
        return AjaxResult.success(data);
    }

    @Override
    public AjaxResult onlinePlayers(ApiRequestContext ctx) {

        List<OnlinePlayerVO> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            OnlinePlayerVO m = new OnlinePlayerVO();
            m.setName(p.getName());
            m.setUuid(p.getUniqueId().toString());
            m.setOp(p.isOp());
            out.add(m);
        }
        return AjaxResult.success(out);
    }

    // ================================================================
    //  持久化（自旧控制器私有方法迁入）
    // ================================================================

    private YamlConfiguration lotteryYaml() {
        FileConfiguration c = plugin.getLotteryConfig().raw();
        return c instanceof YamlConfiguration
                ? (YamlConfiguration) c : new YamlConfiguration();
    }

    /** 保存 lottery.yml（抽奖规则）并重新加载；不触碰 pools.yml（原子边界）。 */
    private void saveLottery(YamlConfiguration y) throws Exception {
        y.save(new File(plugin.getDataFolder(), "lottery.yml"));
        plugin.getLotteryConfig().reload();
    }
}
