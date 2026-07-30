package org.jeecg.modules.wms.wave.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.apache.shiro.SecurityUtils;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.system.vo.LoginUser;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.goods.entity.WmsProducts;
import org.jeecg.modules.wms.goods.service.IWmsProductsService;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryService;
//import org.jeecg.modules.wms.inventory.service.impl.WmsInventoryTransByPick;
import org.jeecg.modules.wms.inventory.service.impl.WmsInventoryTransByPick;
import org.jeecg.modules.wms.inventory.vo.WmsInventoryTransParam;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.mapper.WmsOutOrdersAllocationMapper;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersAllocationService;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersItemsService;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersService;
import org.jeecg.modules.wms.pickroute.MultiProductPickingRouteOptimized;
import org.jeecg.modules.wms.pickroute.dto.Location;
import org.jeecg.modules.wms.pickroute.dto.Node;
import org.jeecg.modules.wms.pickroute.dto.Product;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.jeecg.modules.wms.wave.entity.WmsShortageRegistration;
import org.jeecg.modules.wms.wave.entity.WmsWaveMaster;
import org.jeecg.modules.wms.wave.entity.WmsWaveSkuSummary;
import org.jeecg.modules.wms.wave.mapper.WmsWaveMasterMapper;
import org.jeecg.modules.wms.wave.service.IPickingTasksService;
import org.jeecg.modules.wms.wave.service.IWmsShortageRegistrationService;
import org.jeecg.modules.wms.wave.service.IWmsWaveMasterService;
import org.jeecg.modules.wms.wave.service.IWmsWaveSkuSummaryService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksService;
import org.jeecg.modules.wms.wmstask.service.impl.WmsTasksRecordsServiceImpl;
import org.jeecg.modules.wms.wmstask.service.impl.WmsTasksServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author Mr.M
 * @version 1.0
 * @description 拣货服务类
 * @date 2025/6/6 8:31
 */
@Service
public class PickingTasksServiceImpl implements IPickingTasksService {
    @Autowired
    private IWmsTasksService wmsTasksService;
    @Autowired
    private IWmsWaveMasterService wmsWaveMasterService;
    @Autowired
    private IWmsOutOrdersService wmsOutOrdersService;

    @Autowired
    private IWmsProductsService wmsProductsService;

    @Autowired
    private IWmsOutOrdersItemsService wmsOutOrdersItemsService;

    @Autowired
    private WmsOutOrdersAllocationMapper wmsOutOrdersAllocationMapper;

    @Autowired
    private IWmsOutOrdersAllocationService wmsOutOrdersAllocationService;

    @Autowired
    private IWmsWaveSkuSummaryService wmsWaveSkuSummaryService;
    @Autowired
    private WmsInventoryTransByPick inventoryTransByPick;


//    @Autowired
//    private WmsInventoryTransByPick inventoryTransByPick;

    @Autowired
    private IWmsTasksRecordsService wmsTasksRecordsService;

    @Autowired
    private IWmsShortageRegistrationService wmsShortageRegistrationService;

    @Autowired
    private IWmsStorageLocationsService wmsStorageLocationsService;

    //储区service
    @Autowired
    private IWmsStorageZonesService wmsStorageZonesService;

    /**
     * 生成拣货任务
     * @param waveIds 波次id集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createPickTask(List<String> waveIds) {
        //遍历波次id集合，调用创建拣货任务方法
        for (String waveId : waveIds) {
            createPickTask(waveId);
        }
    }

    /**
     * 根据波次统计出库单的商品分配数量,添加到波次拣货明细表
     * @param waveId 波次id
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public void createPickTask(String waveId) {
        // 获取波次信息
        WmsWaveMaster wmsWaveMaster = wmsWaveMasterService.getById(waveId);
        // 更新波次状态
        LambdaUpdateWrapper<WmsWaveMaster> set = new LambdaUpdateWrapper<WmsWaveMaster>()
                .eq(WmsWaveMaster::getId, waveId)
                .eq(WmsWaveMaster::getStatus, WarehouseDictEnum.WAVE_CREATED.getCode())
                .set(WmsWaveMaster::getStatus, WarehouseDictEnum.WAVE_PICKING.getCode());
        boolean update = wmsWaveMasterService.update(set);
        if (!update) {
            throw new JeecgBootException("波次未生成拣货任务");
        }
        int pageNo = 1;
        IPage<WmsOutOrdersAllocation> wmsOutOrdersAllocationIPage = wmsOutOrdersAllocationService.selectAllocatedQuantityByWaveId(waveId, pageNo, 100);

        // 循环查询
        while(true) {
            // 获取数据
            List<WmsOutOrdersAllocation> records = wmsOutOrdersAllocationIPage.getRecords();
            // 批量创建拣货任务
            List<WmsWaveSkuSummary> wmsWaveSkuSummaries = records.stream().map(record -> {
                WmsWaveSkuSummary wmsWaveSkuSummary = new WmsWaveSkuSummary();
                wmsWaveSkuSummary.setWaveId(waveId);
                wmsWaveSkuSummary.setSkuId(record.getSkuId());
                wmsWaveSkuSummary.setOwnerId(record.getOwnerId());
                wmsWaveSkuSummary.setProductBarcode(record.getProductBarcode());
                wmsWaveSkuSummary.setLocationCode(record.getLocationCode());
                wmsWaveSkuSummary.setBatchNumber(record.getBatchNumber());
                wmsWaveSkuSummary.setAllocatedQuantity(record.getAllocatedQuantity());
                wmsWaveSkuSummary.setPickedQuantity(0);
                return wmsWaveSkuSummary;
            }).toList();

            // 批量插入
            boolean b = wmsWaveSkuSummaryService.saveBatch(wmsWaveSkuSummaries);
            if (!b) {
                throw new JeecgBootException("波次拣货明细表插入失败");
            }

            // 根据拣货任务创建任务表
            List<WmsTasks> wmsTask = wmsWaveSkuSummaries.stream().map(wmsWaveSkuSummary -> {
                //创建收货任务
                WmsTasks wmsTasks = new WmsTasks();
                //任务类型,拣货任务
                wmsTasks.setTaskType(WarehouseDictEnum.TASK_TYPE_PICKING.getCode());
                //任务状态，已创建
                wmsTasks.setTaskStatus(WarehouseDictEnum.TASK_STATUS_CREATED.getCode());
                //任务创建时间
                wmsTasks.setCreateTime(new Date());
                //任务号
                wmsTasks.setTaskNumber(wmsTasksService.generateTaskCode());
                //波次id
                wmsTasks.setWaveOrderId(waveId);
                //商品id
                wmsTasks.setProductId(wmsWaveSkuSummary.getSkuId());
                //商品待拣货数量
                wmsTasks.setQuantity(wmsWaveSkuSummary.getAllocatedQuantity());
                //来源储位编码
                wmsTasks.setSourceLocationCode(wmsWaveSkuSummary.getLocationCode());
                //来源仓库
                wmsTasks.setSourceWarehouseId(wmsWaveMaster.getWarehouseId());
                //目的仓库
                wmsTasks.setTargetWarehouseId(wmsWaveMaster.getWarehouseId());
                //商品批次号
                wmsTasks.setBatchNumber(wmsWaveSkuSummary.getBatchNumber());
                //目的储位编码
                wmsTasks.setTargetLocationCode("");
                //波次拣货明细id
                wmsTasks.setWaveSkuSummaryId(wmsWaveSkuSummary.getId());
                //完成数量为0
                wmsTasks.setCompletedQuantity(0);
                return wmsTasks;
            }).toList();

            // 批量插入任务表
            boolean saveBatch = wmsTasksService.saveBatch(wmsTask);
            if (!saveBatch) {
                throw new JeecgBootException("波次拣货明细表插入失败");
            }

            //循环查询,每次查询100条数据,直到记录数数为0
            wmsOutOrdersAllocationIPage = wmsOutOrdersAllocationService.selectAllocatedQuantityByWaveId(waveId, ++pageNo, 100);
            if (wmsOutOrdersAllocationIPage.getRecords().isEmpty()) {
                break;
            }
        }
        // 更改出库单状态
        LambdaUpdateWrapper<WmsOutOrders> set1 = new LambdaUpdateWrapper<WmsOutOrders>()
                .eq(WmsOutOrders::getWaveId, waveId)
                .eq(WmsOutOrders::getStatus, WarehouseDictEnum.OUTBOUND_ALLOCATED.getCode())
                .set(WmsOutOrders::getStatus, WarehouseDictEnum.OUTBOUND_PICKING.getCode());
        boolean update1 = wmsOutOrdersService.update(set1);
        if (!update1) {
            throw new JeecgBootException("波次未生成拣货任务");
        }
        // 获取出库单id
        List<WmsOutOrders> wmsOutOrders = wmsOutOrdersService.selectByWaveId(waveId);
        List<String> ids = wmsOutOrders.stream().map(WmsOutOrders::getId).toList();
        // 更改出库单明细状态
        LambdaUpdateWrapper<WmsOutOrdersItems> set2 = new LambdaUpdateWrapper<WmsOutOrdersItems>()
                .in(WmsOutOrdersItems::getOrderId, ids)
                .eq(WmsOutOrdersItems::getStatus, WarehouseDictEnum.OUTBOUND_DETAIL_ALLOCATED.getCode())
                .set(WmsOutOrdersItems::getStatus, WarehouseDictEnum.OUTBOUND_DETAIL_PICKING.getCode());
        boolean update2 = wmsOutOrdersItemsService.update(set2);
        if (!update2) {
            throw new JeecgBootException("波次未生成拣货任务");
        }
    }
    /**
     * 完成拣货
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePickTask(List<String> waveIds){
        for (String waveId : waveIds) {
            completePickTask(waveId);
        }
    }
    /**
     * 完成拣货
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePickTask(String waveId){
        //查询该波次下的拣货任务列表
        LambdaQueryWrapper<WmsTasks> eq = new LambdaQueryWrapper<WmsTasks>()
                .eq(WmsTasks::getWaveOrderId, waveId);
        List<WmsTasks> wmsTasks = wmsTasksService.list(eq);

        //找没有完成的拣货任务
        List<WmsTasks> wmsTasks1 = wmsTasks.stream().filter(wmsTask -> !WarehouseDictEnum.TASK_STATUS_COMPLETED.getCode().equals(wmsTask.getTaskStatus())).collect(Collectors.toList());
        //遍历未完成任务列表，判断是否进行缺货登记
        for (WmsTasks wmsTask : wmsTasks1) {
            if (wmsTask.getCompletedQuantity() < wmsTask.getQuantity()) {
                //剩余拣货数量
                int remainingQuantity = wmsTask.getQuantity() - wmsTask.getCompletedQuantity();
                //查询缺货登记
                WmsShortageRegistration shortageRegistration = wmsShortageRegistrationService.getById(wmsTask.getId());
                if (shortageRegistration == null || shortageRegistration.getShortageQuantity()==null) {
                    throw new JeecgBootException("任务"+wmsTask.getTaskNumber()+"未进行缺货登记");
                }
                //如果缺货登记数量不等于剩余拣货数量
                if (shortageRegistration.getShortageQuantity() != remainingQuantity) {
                    throw new JeecgBootException("任务"+wmsTask.getTaskNumber()+"的缺货登记数量与剩余拣货数量不一致");
                }
                //将任务状态更新为已拣货
                wmsTask.setTaskStatus(WarehouseDictEnum.TASK_STATUS_COMPLETED.getCode());
                boolean update = wmsTasksService.updateById(wmsTask);
                if(! update){
                    throw new JeecgBootException("更新任务状态失败");
                }
            }
        }
        //只要存在一个未拣货完成则抛出异常
        boolean b = wmsTasks.stream().anyMatch(wmsTask -> !WarehouseDictEnum.TASK_STATUS_COMPLETED.getCode().equals(wmsTask.getTaskStatus()));
        if (b) {
            throw new RuntimeException("波次下存在未完成拣货任务");
        }
        //更新波次下拣货明细表的状态为已拣货
        wmsWaveSkuSummaryService.updatePickedStatus(waveId);
        //更新波次主表的拣货状态，如果波次下拣货明细的状态为已拣货，则更新波次主表的拣货状态为拣货完成
        wmsWaveMasterService.updatePickStatus(waveId);
    }

    /**
     * 拣货校验：已拣货数量+缺货数量不能大于计划数量
     * @param pickTaskId 拣货任务id
     */
    @Override
    public void checkPickedQuantity(String pickTaskId) {
        //根据任务id查询任务
        WmsTasks wmsTasks = wmsTasksService.getById(pickTaskId);
        //根据任务id查询任务记录表
        List<WmsTasksRecords> wmsTasksRecords1 = wmsTasksRecordsService.getBaseMapper().selectList(new LambdaQueryWrapper<WmsTasksRecords>().eq(WmsTasksRecords::getTaskId, pickTaskId));
        //获取已拣货总数量
        Integer pickedQuantity = wmsTasksRecords1.stream().mapToInt(WmsTasksRecords::getExecQuantity).sum();
        //根据任务id查询缺货记录
        List<WmsShortageRegistration> wmsShortageRegistrations = wmsShortageRegistrationService.getBaseMapper().selectList(new LambdaQueryWrapper<WmsShortageRegistration>().eq(WmsShortageRegistration::getTaskId, pickTaskId));
        //获取缺货总数量
        Integer shortageQuantity = wmsShortageRegistrations.stream().mapToInt(WmsShortageRegistration::getShortageQuantity).sum();
        if (pickedQuantity + shortageQuantity > wmsTasks.getQuantity()) {
            throw new JeecgBootException("已拣货数量+缺货数量不能大于计划拣货数量");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void pick(WmsTasksRecords wmsTasksRecords) {
        //执行任务
        WmsTasks wmsTasks = wmsTasksService.execute(wmsTasksRecords);
        //校验缺货数量+拣货数量不能大于计划数量
        checkPickedQuantity(wmsTasksRecords.getTaskId());
        //执行数量
        Integer execQuantity = wmsTasksRecords.getExecQuantity();

        //计划数量
        Integer quantity = wmsTasks.getQuantity();

        //波次拣货明细id
        String waveSkuSummaryId = wmsTasks.getWaveSkuSummaryId();
        //根据波次拣货明细id更新波次拣货数量
        updatePickedQuantityByWaveSkuSummaryId(waveSkuSummaryId, quantity,execQuantity);
        //更新波次主表的拣货状态，如果波次下拣货明细的状态为已拣货，则更新波次主表的拣货状态为拣货完成
        wmsWaveMasterService.updatePickStatus(wmsTasks.getWaveOrderId());
        //向库存表中添加库存记录
        WmsInventoryTransParam inventoryTransParam = new WmsInventoryTransParam();
        inventoryTransParam.setProductId(wmsTasksRecords.getProductId());
        inventoryTransParam.setExecQuantity(wmsTasksRecords.getExecQuantity());
        inventoryTransParam.setSourceLocationCode(wmsTasksRecords.getSourceLocationCode());
        inventoryTransParam.setTargetLocationCode(wmsTasksRecords.getTargetLocationCode());
        inventoryTransParam.setWarehouseId(wmsTasksRecords.getTargetWarehouseId());
        inventoryTransParam.setBatchNumber(wmsTasksRecords.getBatchNumber());
        inventoryTransParam.setExpiryDate(wmsTasksRecords.getExpiryDate());
        inventoryTransParam.setTransactionType(WarehouseDictEnum.INVENTORY_PICKING.getCode());
        //上架时间
        inventoryTransParam.setOperationTime(wmsTasksRecords.getOperationTime());
        inventoryTransByPick.transfer(inventoryTransParam);
    }
    /**
     * 根据波次拣货明细id更新拣货数量
     * @param waveSkuSummaryId 波次拣货明细id
     * @param quantity 计划拣货数量
     * @param pickedQuantity 拣货数量
     */
    public void updatePickedQuantityByWaveSkuSummaryId(String waveSkuSummaryId, Integer quantity,Integer pickedQuantity) {
        //更新波次拣货明细的拣货数量
        //sql="update wms_wave_sku_summary set picked_quantity = picked_quantity+"+pickedQuantity+" where id = '"+waveSkuSummaryId+"' and picked_quantity <="+quantity-pickedQuantity;
        LambdaUpdateWrapper<WmsWaveSkuSummary> waveSkuSummaryLambdaUpdateWrapper = new LambdaUpdateWrapper<>();
        waveSkuSummaryLambdaUpdateWrapper.setSql("picked_quantity = picked_quantity+"+pickedQuantity)
                .eq(WmsWaveSkuSummary::getId,waveSkuSummaryId)
                .le(WmsWaveSkuSummary::getPickedQuantity,quantity-pickedQuantity);
        int update2 = wmsWaveSkuSummaryService.getBaseMapper().update(null, waveSkuSummaryLambdaUpdateWrapper);
        if(update2 <= 0){
            throw new JeecgBootException("波次拣货明细的拣货数量不能大于分配数量!");
        }
        //查询波次拣货明细
        WmsWaveSkuSummary wmsWaveSkuSummary = wmsWaveSkuSummaryService.getBaseMapper().selectById(waveSkuSummaryId);
        //如果拣货数量等于计划拣货数量，则更新波次拣货明细的拣货状态为已拣货
        if (wmsWaveSkuSummary.getPickedQuantity().equals(quantity)) {
            wmsWaveSkuSummary.setStatus(WarehouseDictEnum.WAVESKU_PICKED.getCode());
            wmsWaveSkuSummaryService.updateById(wmsWaveSkuSummary);
        }
    }

    /**
     * 完成分拣
     * @param wmsOutOrdersItemsList 出库单明细
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void completeSorting(List<WmsOutOrdersItems> wmsOutOrdersItemsList) {
        //转成数组
//        String[] outOrderItemIdArray = outOrderItemIds.split(",");
        //出库单idList
        List<String> outOrderIds = new ArrayList<>();
        //波次id List
        List<String> waveIds = new ArrayList<>();
        //遍历出库单明细id
        for (WmsOutOrdersItems items : wmsOutOrdersItemsList) {
            //根据出库单明细id查询出库单明细
            WmsOutOrdersItems wmsOutOrdersItems = wmsOutOrdersItemsService.getById(items.getId());
            if (wmsOutOrdersItems == null) {
                throw new RuntimeException("未找到对应的出库单明细,id:"+items.getId());
            }
            //商品id
            String skuId = wmsOutOrdersItems.getSkuId();
            //拣货数量,页面传入
            Integer pickedQuantity = items.getPickedQuantity();
            //商品信息
            WmsProducts wmsProducts = wmsProductsService.getById(skuId);
            //如果状态为分拣完成状态，则不允许分拣
            if (WarehouseDictEnum.OUTBOUND_DETAIL_PICKED.getCode().equals(wmsOutOrdersItems.getStatus())) {
                throw new RuntimeException("出库单商品"+wmsProducts.getProductName()+"为拣货完成状态,不允许分拣");
            }
            //根据出库单id查询出库单
            WmsOutOrders wmsOutOrders = wmsOutOrdersService.getById(wmsOutOrdersItems.getOrderId());
            if (wmsOutOrders == null) {
                throw new RuntimeException("未找到对应的出库单,id:"+wmsOutOrdersItems.getOrderId());
            }
            outOrderIds.add(wmsOutOrders.getId());
            //波次id
            String waveId = wmsOutOrders.getWaveId();
            waveIds.add(waveId);
            //向波次表增加分拣数量
            wmsWaveMasterService.addSortingQuantity(waveId, pickedQuantity);
            //更新出库单明细的拣货数量及状态更新为分拣完成
            wmsOutOrdersItemsService.updatePickedQuantityAndStatus(items.getId(), pickedQuantity);
        }
        //更新出库单状态为分拣完成
        wmsOutOrdersService.updatePickStatus(outOrderIds);
        //更新该波次完成分拣订单的数量
        wmsWaveMasterService.updateCompleteSortingOrderQuantity(waveIds);

    }

    @Override
    public String viewPickPath(String waveId) {
        // 校验
        WmsWaveMaster wmsWaveMaster = wmsWaveMasterService.getById(waveId);
        if (waveId == null || waveId.isEmpty()) {
            throw new RuntimeException("波次不存在");
        }
        //如果状态是已创建则不允许查询拣货路径
        if (WarehouseDictEnum.WAVE_CREATED.getCode().equals(wmsWaveMaster.getStatus())) {
            throw new RuntimeException("波次"+wmsWaveMaster.getWaveNo()+"未完成拣货,不允许查询拣货路径");
        }
        //如果存在拣货路径图片，则直接返回
        if (StringUtils.isNotBlank(wmsWaveMaster.getPickPathImg())) {
            return wmsWaveMaster.getPickPathImg();
        }
        List<WmsWaveSkuSummary> wmsWaveSkuSummaries = wmsWaveSkuSummaryService.selectByWaveId(waveId);
        List<Product> products = wmsWaveSkuSummaries.stream().map(waveSkuSummary -> {
            String skuId = waveSkuSummary.getSkuId();
            WmsProducts wmsProducts = wmsProductsService.getById(skuId);
            //储位编码
            String locationCode = waveSkuSummary.getLocationCode();
            //查询储位
            WmsStorageLocations wmsStorageLocations = wmsStorageLocationsService.getBaseMapper().selectOne(new LambdaQueryWrapper<WmsStorageLocations>().eq(WmsStorageLocations::getLocationCode, locationCode));
            //查询储区
            WmsStorageZones wmsStorageZones = wmsStorageZonesService.getById(wmsStorageLocations.getZoneId());
            return new Product(wmsProducts.getProductCode(),
                    wmsProducts.getProductName(),
                    new Location(wmsStorageZones.getZoneName(),
                            Integer.parseInt(wmsStorageLocations.getLocationLine()),
                            Integer.parseInt(wmsStorageLocations.getLocationRank()),
                            wmsStorageLocations.getLocationCode()));
        }).toList();
        // A*算法
        // 起始位置
        Node startNode = new Node(13, 12);


        // 计算带商品信息的最优路径
        MultiProductPickingRouteOptimized.RouteWithProducts routeWithProducts = MultiProductPickingRouteOptimized.calculateOptimalPickingRouteWithProducts(startNode, products);
        // 生成图
        String svgData = MultiProductPickingRouteOptimized.generateSVGData(routeWithProducts, startNode, products);

        WmsWaveMaster wmsWaveMaster1 = new WmsWaveMaster();
        wmsWaveMaster1.setId(waveId);
        wmsWaveMaster1.setPickPathImg(svgData);
        wmsWaveMasterService.updateById(wmsWaveMaster1);
        return svgData;

    }


}
