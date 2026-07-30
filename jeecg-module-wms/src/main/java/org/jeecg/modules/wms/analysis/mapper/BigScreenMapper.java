package org.jeecg.modules.wms.analysis.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.analysis.vo.InOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OutOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OwnerOutRank;

import java.util.List;
/**
 * @Description: 大屏mapper
 * @Author: jeecg-boot
 * @Date:   2025-04-16
 * @Version: V1.0
 */
@Mapper
public interface BigScreenMapper extends BaseMapper<WmsTasks> {
    /**
     * @Description: 查询以任务状态分组的数量
     * @Author: jeecg-boot
     * @Date:   2025-04-16
     * @Version: V1.0
     */
    List<WmsTasks> countTaskList(WmsTasks wmsTasks);
    /**
     * @Description: 查询以包裹状态分组的数量
     * @Author: jeecg-boot
     * @Date:   2025-04-16
     * @Version: V1.0
     */
    List<WmsShipment> countShipmentList(WmsShipment wmsShipment);

    /**
     * @Description: 按月份统计当年入库单数量
     * @param warehouseId 仓库ID
     * @return 入库趋势数据
     */
    List<InOrderTrend> countInOrderByMonth(@Param("warehouseId") String warehouseId);

    /**
     * 按月份统计当年出库单数量
     */
    List<OutOrderTrend> countOutOrderByMonth(@Param("warehouseId") String warehouseId);

    /**
     * 货主出库排行榜（按出库单数量降序）
     */
    List<OwnerOutRank> countOutOrderByOwner(@Param("warehouseId") String warehouseId);
}
