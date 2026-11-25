package soys.soysoceanbox.config;

/**
 * 一个「原子」特效：要么是音效，要么是粒子，要么是标题。
 *
 * <p>effects.yml 里的一个具名条目、或 pools.yml 里的一条内联配置，都可能同时
 * 声明 sound / particle / title 三个字段；解析时按字段拆成多个 EffectSpec，
 * 于是「引用一次条目 = 同时播音效和粒子」成为天然的叠加能力。</p>
 *
 * <p>单个场景的多个 EffectSpec 组成一个列表，由调用方按顺序执行：音效与粒子
 * 全部生效，标题因 {@code sendTitle} 会互相覆盖而只取列表中最靠后的一条。</p>
 */
public final class EffectSpec {

    /** 原子特效类型。 */
    public enum Kind {
        SOUND,
        PARTICLE,
        TITLE
    }

    public final Kind kind;

    // ---- 音效 ----
    public final String sound;
    public final float volume;
    public final float pitch;

    // ---- 粒子 ----
    public final String particle;
    public final int count;
    public final double offsetX;
    public final double offsetY;
    public final double offsetZ;
    public final double extra;

    // ---- 标题 ----
    public final String title;
    public final String subtitle;
    public final int fadeIn;
    public final int stay;
    public final int fadeOut;

    private EffectSpec(Kind kind, String sound, float volume, float pitch,
                       String particle, int count, double offsetX, double offsetY,
                       double offsetZ, double extra, String title, String subtitle,
                       int fadeIn, int stay, int fadeOut) {
        this.kind = kind;
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
        this.particle = particle;
        this.count = count;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
        this.extra = extra;
        this.title = title;
        this.subtitle = subtitle;
        this.fadeIn = fadeIn;
        this.stay = stay;
        this.fadeOut = fadeOut;
    }

    public static EffectSpec sound(String name, float volume, float pitch) {
        return new EffectSpec(Kind.SOUND, name, volume, pitch,
                null, 0, 0, 0, 0, 0, null, null, 0, 0, 0);
    }

    public static EffectSpec particle(String name, int count, double offsetX,
                                      double offsetY, double offsetZ, double extra) {
        return new EffectSpec(Kind.PARTICLE, null, 0, 0,
                name, count, offsetX, offsetY, offsetZ, extra, null, null, 0, 0, 0);
    }

    public static EffectSpec title(String title, String subtitle,
                                   int fadeIn, int stay, int fadeOut) {
        return new EffectSpec(Kind.TITLE, null, 0, 0,
                null, 0, 0, 0, 0, 0, title, subtitle, fadeIn, stay, fadeOut);
    }
}
