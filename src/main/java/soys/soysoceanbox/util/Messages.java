package soys.soysoceanbox.util;

import soys.soysoceanbox.config.MessageManager;

import java.util.Map;

/**
 * 面向「网页 / API 返回值」的文案出口。
 *
 * <p>抽奖结果、后台操作结果等字符串会直接出现在玩家网页与管理后台里，
 * 原先散落在各 Service、Mapper、Manager 中以中文字面量硬编码，导致
 * 切换 {@code general.language} 后网页仍然是中文。此处统一改为
 * <b>先查 language/&lt;lang&gt;.yml，缺失时回退到调用方传入的内置文案</b>：</p>
 *
 * <ul>
 *   <li>语言文件里配了对应键 → 用配置值（支持 {@code {占位符}} 与 &amp; 颜色码）；</li>
 *   <li>没配（老语言包 / 单测环境）→ 用回退文案，行为与升级前完全一致，不会显示“缺失消息”；</li>
 *   <li>尚未绑定 {@link MessageManager}（插件早期初始化 / 单元测试）→ 直接用回退文案。</li>
 * </ul>
 *
 * <p>使用静态绑定的原因：{@code DrawResultMapper}、{@code LotteryManager} 等
 * 是无状态的静态工具或领域对象，玩家一次抽奖会跨越它们与 Service 层，
 * 逐层透传 {@link MessageManager} 只会污染方法签名；插件为单实例，静态持有安全。</p>
 */
public final class Messages {

    private static volatile MessageManager manager;

    private Messages() {
    }

    /** 由插件在 MessageManager 初始化 / 重载后调用。 */
    public static void bind(MessageManager messageManager) {
        manager = messageManager;
    }

    /**
     * 取一条网页文案。
     *
     * @param key      语言文件中的键（如 {@code web.draw.success}）
     * @param fallback 语言文件缺失时的内置文案（保持旧版原文）
     * @param ph       占位符；可为 null
     */
    public static String t(String key, String fallback, Map<String, String> ph) {
        MessageManager m = manager;
        if (m == null) {
            return fallback;
        }
        return m.getOrDefault(key, fallback, ph);
    }

    public static String t(String key, String fallback) {
        return t(key, fallback, null);
    }
}
