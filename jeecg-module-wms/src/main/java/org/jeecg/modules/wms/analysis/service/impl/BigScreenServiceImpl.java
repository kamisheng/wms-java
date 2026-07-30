package org.jeecg.modules.wms.analysis.service.impl;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.util.DateUtils;
import org.jeecg.modules.wms.analysis.mapper.BigScreenMapper;
import org.jeecg.modules.wms.analysis.service.BigScreenService;
import org.jeecg.modules.wms.analysis.vo.InOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OutOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OwnerOutRank;
import org.jeecg.modules.wms.analysis.vo.TodoTask;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.shipment.entity.WmsShipment;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Service
@Slf4j
public class BigScreenServiceImpl implements BigScreenService {

    @Resource
    private BigScreenMapper bigScreenMapper;
    @Override
//    @Cacheable(value = "sys:cache:bigscreen:todotasklist", key = "#warehouseId")
    public List<TodoTask> findTodoTaskList(String warehouseId) {
        //所有待收货任务数量
        int totalReceivingTaskCount = 0;
        //所以待上架任务数量
        int totalPutawayTaskCount = 0;
        //所有待拣货任务数量
        int totalPickingTaskCount = 0;
        //所有待发货任务数量
        int totalDeliveryTaskCount = 0;
        //已完成收货任务数量
        int completedReceivingTaskCount = 0;
        //已完成上架任务数量
        int completedPutawayTaskCount = 0;
        //已完成拣货任务数量
        int completedPickingTaskCount = 0;
        //已完成收货任务数量
        int completedDeliveryTaskCount = 0;
        WmsTasks tasks = new WmsTasks();
        tasks.setSourceWarehouseId(warehouseId);
        String s = DateUtils.formatDate(new Date(), "yyyy-MM-dd");
        tasks.setCreateTimeString(s);
        List<WmsTasks> todoTaskList = bigScreenMapper.countTaskList(tasks);
        for (WmsTasks wmsTasks : todoTaskList) {
            switch (wmsTasks.getTaskType()) {
                case "RECEIVING_TASK":
                    totalReceivingTaskCount = wmsTasks.getTaskCount();
                    break;
                case "PUTAWAY_TASK":
                    totalPutawayTaskCount = wmsTasks.getTaskCount();
                    break;
                case "PICKING_TASK":
                    totalPickingTaskCount = wmsTasks.getTaskCount();
                    break;
            }
        }
        tasks.setTaskStatus(WarehouseDictEnum.TASK_STATUS_COMPLETED.getCode());
        List<WmsTasks> completedTaskList = bigScreenMapper.countTaskList(tasks);
        for (WmsTasks wmsTasks : completedTaskList) {
            switch (wmsTasks.getTaskType()) {
                case "RECEIVING_TASK":
                    completedReceivingTaskCount = wmsTasks.getTaskCount();
                    break;
                case "PUTAWAY_TASK":
                    completedPutawayTaskCount = wmsTasks.getTaskCount();
                    break;
                case "PICKING_TASK":
                    completedPickingTaskCount = wmsTasks.getTaskCount();
                    break;
            }
        }
        WmsShipment wmsShipment = new WmsShipment();
        wmsShipment.setWarehouseId(warehouseId);
        wmsShipment.setCreateTimeString(s);
        List<WmsShipment> shipmentList = bigScreenMapper.countShipmentList(wmsShipment);
        for(WmsShipment wmsShipment1 : shipmentList) {
            switch (wmsShipment1.getStatus()) {
                case "PACKAGE_STATUS_CREATED":
                    totalDeliveryTaskCount += wmsShipment1.getShipmentCount();
                    break;
                case "PACKAGE_STATUS_PACKED":
                    totalDeliveryTaskCount += wmsShipment1.getShipmentCount();
                    break;
                case "PACKAGE_STATUS_SHIPPED":
                    completedDeliveryTaskCount = wmsShipment1.getShipmentCount();
                    break;
            }

        }
        return List.of(
                new TodoTask("待收货任务", "visit-count|svg", totalReceivingTaskCount, completedReceivingTaskCount, "当天"),
                new TodoTask("待上架任务", "total-sales|svg", totalPutawayTaskCount, completedPutawayTaskCount, "当天"),
                new TodoTask("待拣货任务", "download-count|svg", totalPickingTaskCount, completedPickingTaskCount, "当天"),
                new TodoTask("待发货任务", "download-count|svg", totalDeliveryTaskCount, completedDeliveryTaskCount, "当天")
        );
    }

    @Override
    public List<InOrderTrend> findInOrderTrend(String warehouseId) {
        return bigScreenMapper.countInOrderByMonth(warehouseId);
    }

    @Override
    public List<OutOrderTrend> findOutOrderTrend(String warehouseId) {
        return bigScreenMapper.countOutOrderByMonth(warehouseId);
    }

    @Override
    public List<OwnerOutRank> findOwnerOutRank(String warehouseId) {
        return bigScreenMapper.countOutOrderByOwner(warehouseId);
    }
}
