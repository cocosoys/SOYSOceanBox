package soys.soysoceanbox.spring.entity.vo;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.io.Serializable;
import java.util.List;

/**
 * 奖池中奖记录数据视图对象（{@code GET /admin/pools/{pool}/records} 返回体）。
 *
 * <p>字段与历史 Map 一致：pool/total/records。</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecordsDataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String pool;
    private int total;
    private List<RecordRowVO> records;

    public RecordsDataVO() {
    }

    public String getPool() {
        return pool;
    }

    public void setPool(String pool) {
        this.pool = pool;
    }

    public int getTotal() {
        return total;
    }

    public void setTotal(int total) {
        this.total = total;
    }

    public List<RecordRowVO> getRecords() {
        return records;
    }

    public void setRecords(List<RecordRowVO> records) {
        this.records = records;
    }
}
