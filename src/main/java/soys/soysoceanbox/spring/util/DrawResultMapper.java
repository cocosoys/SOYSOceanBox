package soys.soysoceanbox.spring.util;

import soys.soysoceanbox.lottery.LotteryManager;
import soys.soysoceanbox.spring.entity.vo.DrawResultVO;
import soys.soysoceanbox.spring.entity.vo.RewardVO;
import soys.soysoceanbox.util.Messages;
import soys.soysoceanbox.util.Placeholders;

/**
 * 抽奖结果 → {@link DrawResultVO} 映射（玩家抽奖与后台代抽共用）。
 *
 * <p>取代旧 {@code OceanBoxController.LotteryManagerHack}：直接把领域层
 * {@link LotteryManager.DrawResult} 转为 VO，不再把 PendingReward 伪造成 RewardDef。</p>
 *
 * <p>文案统一走 {@link Messages}：语言文件 {@code web.draw.*} 有配置则用配置，
 * 否则回退到此处内置中文，保证老语言包下文案与升级前一致。</p>
 */
public final class DrawResultMapper {

    private DrawResultMapper() {
    }

    /** 完整抽奖结果 → VO（ok/status/message，中奖带 reward）。 */
    public static DrawResultVO toVO(LotteryManager.DrawResult dr) {
        DrawResultVO vo = new DrawResultVO();
        vo.setOk(dr.status == LotteryManager.DrawStatus.OK);
        vo.setStatus(dr.status.name());
        vo.setMessage(message(dr));
        if (dr.reward != null) {
            vo.setReward(RewardVO.fromPendingReward(dr.reward));
        }
        return vo;
    }

    /** 简失败结果：仅 ok=false + message（切换奖池失败 / 玩家不在线等，无 status）。 */
    public static DrawResultVO fail(String message) {
        DrawResultVO vo = new DrawResultVO();
        vo.setOk(false);
        vo.setMessage(message);
        return vo;
    }

    private static String message(LotteryManager.DrawResult dr) {
        switch (dr.status) {
            case OK:
                return Messages.t("web.draw.success", "抽奖成功");
            case COOLDOWN:
                return Messages.t("web.draw.cooldown", "操作太快，请 {time} 后再试",
                        Placeholders.of("time", LotteryManager.formatRemaining(dr.remainMillis)).build());
            case NO_MONEY:
                return Messages.t("web.draw.no-money", "金币不足");
            case NO_POINTS:
                return Messages.t("web.draw.no-points", "点券不足");
            case NO_VAULT:
                return Messages.t("web.draw.no-vault", "经济系统未就绪");
            case NO_PLAYERPOINTS:
                return Messages.t("web.draw.no-playerpoints", "点券系统未就绪");
            case DAILY_LIMIT:
                return Messages.t("web.draw.daily-limit", "今日抽奖次数已达上限");
            case WEEKLY_LIMIT:
                return Messages.t("web.draw.weekly-limit", "本周抽奖次数已达上限");
            case PREREQUISITE:
                return Messages.t("web.draw.prerequisite", "不满足抽奖条件 {require}",
                        Placeholders.of("require",
                                dr.requirement != null ? "：" + dr.requirement.describe() : "").build());
            case NO_POOL:
                return Messages.t("web.draw.no-pool", "奖池暂不可用");
            default:
                return Messages.t("web.draw.failed", "抽奖失败");
        }
    }
}
