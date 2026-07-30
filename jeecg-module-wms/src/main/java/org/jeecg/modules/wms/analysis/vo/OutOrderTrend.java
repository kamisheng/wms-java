package org.jeecg.modules.wms.analysis.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OutOrderTrend {
    /** 月份，如 "1月" */
    private String name;
    /** 出库单数量 */
    private Integer value;
}
