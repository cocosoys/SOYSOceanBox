package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 玩家抽奖响应数据视图对象（{@code POST /player/draw/{pool}} 的 data）。
 *
 * <p>字段与历史 Map 一致：results。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PlayerDrawVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<DrawResultVO> results;

    public PlayerDrawVO() {
    }

    public List<DrawResultVO> getResults() {
        return results;
    }

    public void setResults(List<DrawResultVO> results) {
        this.results = results;
    }
}
