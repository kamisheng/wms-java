package org.jeecg.modules.wms.wmstask.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.DateUtils;
import org.jeecg.common.util.RedisUtil;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrderItemsService;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrdersService;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.inventory.service.impl.WmsInventoryServiceImpl;
import org.jeecg.modules.wms.inventory.service.impl.WmsInventoryTransByPutway;
import org.jeecg.modules.wms.inventory.service.impl.WmsInventoryTransByReceiving;
import org.jeecg.modules.wms.inventory.vo.WmsInventoryTransParam;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksMapper;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.InvocationTargetException;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * @Description: 任务表
 * @Author: jeecg-boot
 * @Date:   2026-05-24
 * @Version: V1.0
 */
@Service
@Slf4j
public class WmsTasksServiceImpl extends ServiceImpl<WmsTasksMapper, WmsTasks> implements IWmsTasksService {

    @Resource
    private RedisUtil redisUtil;

    @Resource
    private IWmsStockInOrdersService wmsStockInOrdersService;
    @Resource
    private IWmsStockInOrderItemsService wmsStockInOrderItemsService;

    @Resource
    private IWmsTasksRecordsService wmsTasksRecordsService;
    @Resource
    private WmsInventoryTransByReceiving wmsInventoryTransByReceiving;
    @Resource
    private WmsTasksServiceImpl wmsTasksService;
    @Resource
    private WmsInventoryServiceImpl wmsInventoryService;
    @Resource
    private WmsInventoryTransByPutway wmsInventoryTransByPutway;



    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createReceiveTask(String split, String operator) {
        // 获取入库单信息
        WmsStockInOrders stockInOrders = wmsStockInOrdersService.getById(split);
        // 获取入库单明细
        List<WmsStockInOrderItems> stockInOrderItems = wmsStockInOrderItemsService.list(new LambdaQueryWrapper<WmsStockInOrderItems>().eq(WmsStockInOrderItems::getOrderId, split));

        for (WmsStockInOrderItems item : stockInOrderItems) {
            WmsTasks tasks = new WmsTasks();
            String code = generateOrderNumber();
            tasks.setTaskNumber(code);
            tasks.setTaskType(WarehouseDictEnum.TASK_TYPE_RECEIVING.getCode());
            tasks.setTaskStatus(WarehouseDictEnum.TASK_STATUS_CREATED.getCode());
            tasks.setProductId(item.getProductId());
            tasks.setQuantity(item.getExpectedQuantity());
            tasks.setOperator(operator);
            tasks.setStockInOrderId(item.getOrderId());
            tasks.setTargetWarehouseId(stockInOrders.getWarehouseId());
            tasks.setStockInOrderItemId(item.getId());
            tasks.setCompletedQuantity(0);
            item.setStatus(WarehouseDictEnum.INBOUND_DETAIL_RECEIVING.getCode());
            wmsStockInOrderItemsService.updateById(item);
            boolean save = save(tasks);
            if(!save) {
                throw new JeecgBootException("errorFlag");
            }
        }
        WmsStockInOrders stockInOrder = new WmsStockInOrders();
        stockInOrder.setId(stockInOrders.getId());
        stockInOrder.setStatus(WarehouseDictEnum.INBOUND_RECEIVING.getCode());
        wmsStockInOrdersService.updateById(stockInOrder);
    }

    @Override
    public IPage<WmsTasks> list(WmsTasks wmsTasks, Integer pageNo, Integer pageSize) {
        Page<WmsTasks> list = PageHelper.startPage(pageNo, pageSize);
        PageDTO<WmsTasks> wmsTasksPageDTO = new PageDTO<>();
        List<WmsTasks> wmsTasks1 = baseMapper.queryTaskList(wmsTasks);
        wmsTasksPageDTO.setRecords(wmsTasks1);
        wmsTasksPageDTO.setTotal(list.getTotal());
        wmsTasksPageDTO.setPages(list.getPages());
        wmsTasksPageDTO.setCurrent(pageNo);
        wmsTasksPageDTO.setSize(pageSize);

        return wmsTasksPageDTO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void receive(WmsTasksRecords wmsTasksRecords) throws InvocationTargetException, IllegalAccessException {
        // 添加任务记录 写入数量，状态
        WmsTasks task = execute(wmsTasksRecords);
        // 更新入库单明细，收货数量，不良品数量，状态
        wmsStockInOrderItemsService.updateReceivedStatus(wmsTasksRecords.getStockInOrderItemId());
        // 更新入库单，收货数量，不良品数量，状态
        String status = wmsStockInOrdersService.updateReceivedStatus(wmsTasksRecords.getStockInOrderId());
        // 更新库存
        WmsInventoryTransParam inventoryTransParam = new WmsInventoryTransParam();
        inventoryTransParam.setProductId(task.getProductId());
        inventoryTransParam.setExecQuantity(wmsTasksRecords.getExecQuantity());
        inventoryTransParam.setWarehouseId(task.getTargetWarehouseId());
        inventoryTransParam.setSourceLocationCode(task.getSourceLocationCode());
        inventoryTransParam.setTargetLocationCode(wmsTasksRecords.getTargetLocationCode());
        inventoryTransParam.setBatchNumber(StringUtils.isNotEmpty(wmsTasksRecords.getBatchNumber()) ? wmsTasksRecords.getBatchNumber() : "");
        inventoryTransParam.setExpiryDate(task.getExpiryDate());
        inventoryTransParam.setIsSellable("1");
        inventoryTransParam.setTransactionType(WarehouseDictEnum.INVENTORY_RECEIVING.getCode());
        inventoryTransParam.setOperator(wmsTasksRecords.getOperator());
        inventoryTransParam.setOperationTime(new Date());
        wmsInventoryTransByReceiving.transfer(inventoryTransParam);
        // 入库单收货完成自动创建上架任务
        if(status.equals(WarehouseDictEnum.INBOUND_RECEIVED.getCode())) {
            String stockInOrderId = wmsTasksRecords.getStockInOrderId();
            String warehouseId = wmsStockInOrdersService.getById(stockInOrderId).getWarehouseId();
            List<WmsTasksRecords> list = wmsTasksRecordsService.list(new LambdaQueryWrapper<WmsTasksRecords>().eq(WmsTasksRecords::getStockInOrderId, stockInOrderId));
            // 为每一个良品的收货任务记录创建上架任务
            list.stream().filter(item -> item.getInventoryAttribute().equals(WarehouseDictEnum.INVENTORY_ATTRIBUTE_GOOD.getCode())).forEach(item -> {
                WmsTasks wmsTasks = new WmsTasks();
                wmsTasks.setTaskNumber(generateOrderNumber());
                wmsTasks.setTaskType(WarehouseDictEnum.TASK_TYPE_PUTAWAY.getCode());
                wmsTasks.setTaskStatus(WarehouseDictEnum.TASK_STATUS_CREATED.getCode());
                wmsTasks.setProductId(item.getProductId());
                wmsTasks.setQuantity(item.getExecQuantity());
                wmsTasks.setOperator(item.getOperator());
                wmsTasks.setStockInOrderId(item.getStockInOrderId());
                wmsTasks.setStockInOrderItemId(item.getStockInOrderItemId());
                wmsTasks.setCompletedQuantity(0);
                wmsTasks.setSourceContainerCode(item.getSourceContainerCode());
                wmsTasks.setTargetContainerCode(item.getTargetContainerCode());
                wmsTasks.setOperationTime(new Date());
                wmsTasks.setExpiryDate(item.getExpiryDate());
                wmsTasks.setBatchNumber(item.getBatchNumber());
                wmsTasks.setSourceWarehouseId(warehouseId);
                wmsTasks.setTargetWarehouseId(warehouseId);
                wmsTasks.setSourceLocationCode(item.getTargetLocationCode());
                boolean save = save(wmsTasks);
                if (!save) {
                    throw new JeecgBootException("创建上架任务失败");
                }
            });
        }
    }

    /**
     * 添加任务记录 写入数量，状态
     * @param wmsTasksRecords
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public WmsTasks execute(WmsTasksRecords wmsTasksRecords) {
        WmsTasks wmsTasks = this.getById(wmsTasksRecords.getTaskId());
        if(wmsTasks == null) {
            throw new JeecgBootException("任务不存在");
        }
        // 获取总任务数量
        Integer quantity = wmsTasks.getQuantity();
        // 获取已完成数量
        Integer completedQuantity = wmsTasks.getCompletedQuantity();
        // 获取可执行数量
        Integer execQuantity = wmsTasksRecords.getExecQuantity();

        if(execQuantity > quantity - completedQuantity) {
            throw new JeecgBootException("可执行数量不能大于总数量");
        }
        // 填写任务记录
        wmsTasksRecords.setTargetWarehouseId(wmsTasks.getTargetWarehouseId());
        //入库单id
        wmsTasksRecords.setStockInOrderId(wmsTasks.getStockInOrderId());
        //入库单明细id
        wmsTasksRecords.setStockInOrderItemId(wmsTasks.getStockInOrderItemId());
        //波次id 用于波次管理
        wmsTasksRecords.setWaveOrderId(wmsTasks.getWaveOrderId());
        //波次拣货明细id 用于波次管理
        wmsTasksRecords.setWaveSkuSummaryId(wmsTasks.getWaveSkuSummaryId());
        //任务id
        wmsTasksRecords.setTaskId(wmsTasks.getId());
        //商品 id
        wmsTasksRecords.setProductId(wmsTasks.getProductId());
        //任务编码
        wmsTasksRecords.setTaskNumber(wmsTasks.getTaskNumber());
        //任务类型
        wmsTasksRecords.setTaskType(wmsTasks.getTaskType());
        //执行时间
        wmsTasksRecords.setOperationTime(new Date());
        //执行人
        wmsTasksRecords.setOperator(wmsTasks.getOperator());
        boolean save = wmsTasksRecordsService.save(wmsTasksRecords);
        if(!save) {
            throw new JeecgBootException("保存错误");
        }
        // 更新任务数据
        LambdaUpdateChainWrapper<WmsTasks> s = lambdaUpdate().eq(WmsTasks::getId, wmsTasksRecords.getTaskId())
                .setSql("completed_quantity=completed_quantity+" + execQuantity)
                .le(WmsTasks::getCompletedQuantity, quantity - execQuantity);

        boolean update = s.update();
        if(!update) {
            throw new JeecgBootException("更新错误");
        }
        WmsTasks byId = getById(wmsTasks.getId());
        if(byId.getCompletedQuantity() >= quantity) {
            byId.setTaskStatus(WarehouseDictEnum.TASK_STATUS_COMPLETED.getCode());
        }
        updateById(byId);
        return byId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void putaway(WmsTasksRecords wmsTasksRecords) {
        // 添加任务记录 写入数量
        WmsTasks task = execute(wmsTasksRecords);
//        3. 更新入库单明细中的上架数量及状态
        WmsStockInOrderItems wmsStockInOrderItems = wmsStockInOrderItemsService.getById(task.getStockInOrderItemId());
        LambdaUpdateWrapper<WmsStockInOrderItems> up = new LambdaUpdateWrapper<WmsStockInOrderItems>()
                .eq(WmsStockInOrderItems::getId, wmsStockInOrderItems.getId())
                .setSql("shelved_quantity=shelved_quantity+" + wmsTasksRecords.getExecQuantity());
        // 判断明细是否上架完成（oldQuantity + 本次上架量 >= 已收货量）
        int newShelved = (wmsStockInOrderItems.getShelvedQuantity() == null ? 0 : wmsStockInOrderItems.getShelvedQuantity()) + wmsTasksRecords.getExecQuantity();
        if(newShelved >= (wmsStockInOrderItems.getReceivedQuantity() == null ? 0 : wmsStockInOrderItems.getReceivedQuantity())) {
            up.set(WmsStockInOrderItems::getStatus, WarehouseDictEnum.INBOUND_DETAIL_PUTAWAYED.getCode());
        }
        boolean update1 = wmsStockInOrderItemsService.update(up);
        if(!update1) {
            throw new JeecgBootException("更新入库单明细失败");
        }
//        4. 更新入库单中的上架总量及状态
        WmsStockInOrders wmsStockInOrders = wmsStockInOrdersService.getById(task.getStockInOrderId());
        List<WmsStockInOrderItems> wmsStockInOrderItems1 = wmsStockInOrderItemsService.selectByMainId(wmsStockInOrders.getId());
        int sum = wmsStockInOrderItems1.stream().mapToInt(WmsStockInOrderItems::getShelvedQuantity).sum();
        LambdaUpdateWrapper<WmsStockInOrders> up1 = new LambdaUpdateWrapper<WmsStockInOrders>()
                .eq(WmsStockInOrders::getId, wmsStockInOrders.getId())
                .setSql("total_shelved_quantity=" + sum);
        // 判断是否所有明细都已上架完成
        boolean allPutawayed = wmsStockInOrderItems1.stream().allMatch(item -> WarehouseDictEnum.INBOUND_DETAIL_PUTAWAYED.getCode().equals(item.getStatus()));
        if(allPutawayed) {
            up1.set(WmsStockInOrders::getStatus, WarehouseDictEnum.INBOUND_PUTAWAYED.getCode());
        }
        boolean update2 = wmsStockInOrdersService.update(up1);
        if(!update2) {
            throw new JeecgBootException("更新入库单失败");
        }
        // 更新库存
        WmsInventoryTransParam inventoryTransParam = new WmsInventoryTransParam();
        inventoryTransParam.setProductId(task.getProductId());
        inventoryTransParam.setExecQuantity(wmsTasksRecords.getExecQuantity());
        inventoryTransParam.setWarehouseId(task.getTargetWarehouseId());
        inventoryTransParam.setSourceLocationCode(task.getSourceLocationCode());
        inventoryTransParam.setTargetLocationCode(wmsTasksRecords.getTargetLocationCode());
        inventoryTransParam.setBatchNumber(StringUtils.isNotEmpty(wmsTasksRecords.getBatchNumber()) ? wmsTasksRecords.getBatchNumber() : "");
        inventoryTransParam.setExpiryDate(task.getExpiryDate());
        inventoryTransParam.setIsSellable("1");
        inventoryTransParam.setTransactionType(WarehouseDictEnum.INVENTORY_PUTAWAY.getCode());
        inventoryTransParam.setOperator(wmsTasksRecords.getOperator());
        inventoryTransParam.setOperationTime(new Date());
        wmsInventoryTransByPutway.transfer(inventoryTransParam);
    }

    /**
     * 自动生成订单号
     *
     */
    public String generateOrderNumber() {
        String time = DateUtils.now().substring(0, 10).replace("-", "");
        String key = "wms:tsk_number" + time;
        long incr = redisUtil.incr(key, 1);
        // 加了个10秒的过期时间
        if(incr == 1)
            redisUtil.expire(key, 86410);
        return "TSK" + time + String.format("%04d", incr);
    }
}
