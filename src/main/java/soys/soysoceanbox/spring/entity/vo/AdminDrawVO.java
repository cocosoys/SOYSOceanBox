package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 后台代抽响应数据视图对象（{@code POST /admin/pools/{pool}/draw} 的 data）。
 *
 * <p>字段与历史 Map 一致：player + results。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminDrawVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String player;
    private List<DrawResultVO> results;

    public AdminDrawVO() {
    }

    public String getPlayer() {
        return player;
    }

    public void setPlayer(String player) {
        this.player = player;
    }

    public List<DrawResultVO> getResults() {
        return results;
    }

    public void setResults(List<DrawResultVO> results) {
        this.results = results;
    }
}
