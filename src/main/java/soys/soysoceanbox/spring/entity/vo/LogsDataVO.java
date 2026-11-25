package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 日志数据视图对象（{@code GET /admin/logs} 返回体）。
 *
 * <p>字段与历史 Map 一致：wins（全服中奖汇总）+ serverLines（latest.log 相关行）。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LogsDataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<WinLogRowVO> wins;
    private List<String> serverLines;

    public LogsDataVO() {
    }

    public List<WinLogRowVO> getWins() {
        return wins;
    }

    public void setWins(List<WinLogRowVO> wins) {
        this.wins = wins;
    }

    public List<String> getServerLines() {
        return serverLines;
    }

    public void setServerLines(List<String> serverLines) {
        this.serverLines = serverLines;
    }
}
