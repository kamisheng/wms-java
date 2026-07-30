package org.jeecg.modules.wms.analysis.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class InOrderTrend {
    /** 月份，如 "1月" */
    private String name;
    /** 入库单数量 */
    private Integer value;
}
