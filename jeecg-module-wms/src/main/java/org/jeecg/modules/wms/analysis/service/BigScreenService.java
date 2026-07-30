package org.jeecg.modules.wms.analysis.service;

import org.jeecg.modules.wms.analysis.vo.InOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OutOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OwnerOutRank;
import org.jeecg.modules.wms.analysis.vo.TodoTask;

import java.util.List;

public interface BigScreenService {
    /**
     * 查询待办任务
     */
    public List<TodoTask> findTodoTaskList(String warehouseId);

    /**
     * 查询入库趋势（按月份统计当年入库单数量）
     */
    List<InOrderTrend> findInOrderTrend(String warehouseId);

    /**
     * 查询出库趋势（按月份统计当年出库单数量）
     */
    List<OutOrderTrend> findOutOrderTrend(String warehouseId);

    /**
     * 查询货主出库排行榜
     */
    List<OwnerOutRank> findOwnerOutRank(String warehouseId);
}
