package org.jeecg.modules.wms.analysis.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class OwnerOutRank {
    /** 货主名称 */
    private String name;
    /** 出库数量 */
    private Integer total;
}
