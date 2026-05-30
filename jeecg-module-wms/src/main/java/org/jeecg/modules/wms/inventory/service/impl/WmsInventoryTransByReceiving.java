package org.jeecg.modules.wms.inventory.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mchange.lang.IntegerUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import org.jeecg.common.exception.JeecgBoot401Exception;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.goods.entity.WmsProducts;
import org.jeecg.modules.wms.goods.service.IWmsProductsService;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;
import org.jeecg.modules.wms.inventory.mapper.WmsInventoryTransMapper;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryService;
import org.jeecg.modules.wms.inventory.service.IWmsInventoryTransService;
import org.jeecg.modules.wms.inventory.vo.WmsInventoryTransParam;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.InvocationTargetException;
import java.util.Date;

@Service
@Slf4j
public class WmsInventoryTransByReceiving extends ServiceImpl<WmsInventoryTransMapper, WmsInventoryTrans> implements IWmsInventoryTransService {

    @Autowired
    private IWmsInventoryService wmsInventoryService;

    //注入储位表service
    @Autowired
    private IWmsStorageLocationsService wmsStorageLocationsService;

    //注入储区service
    @Autowired
    private IWmsStorageZonesService wmsStorageZonesService;

    //注入商品service
    @Autowired
    private IWmsProductsService wmsProductsService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(WmsInventoryTransParam inventoryTransParam) throws InvocationTargetException, IllegalAccessException {
        //非空判断，目标储位、商品id、执行数量,是否可售
        if(StringUtils.isEmpty(inventoryTransParam.getTargetLocationCode()) || StringUtils.isEmpty(inventoryTransParam.getProductId()) || inventoryTransParam.getExecQuantity() == null || StringUtils.isEmpty(inventoryTransParam.getIsSellable())) {
            throw new JeecgBootException("目标储位、商品id、执行数量,是否可售不能为空");
        }
        // 获取库存
        WmsInventory inventoryByUniqueKey = wmsInventoryService.getInventoryByUniqueKey(inventoryTransParam.getProductId(), inventoryTransParam.getTargetLocationCode(), inventoryTransParam.getBatchNumber());
        // 是否可售
        String isSellable = inventoryTransParam.getIsSellable();

        if(inventoryByUniqueKey == null) {
            // 获取商品信息
            WmsProducts products = wmsProductsService.getById(inventoryTransParam.getProductId());
            // 创建新库存
            WmsInventory inventory = new WmsInventory();
            BeanUtils.copyProperties(inventoryTransParam, inventory);
            inventory.setProductId(inventoryTransParam.getProductId());
            inventory.setWarehouseId(inventoryTransParam.getWarehouseId());
            inventory.setLocationCode(inventoryTransParam.getTargetLocationCode());
            inventory.setStockQuantity(inventoryTransParam.getExecQuantity());
            inventory.setAllocatedQuantity(0);
                // 是否可售
            if(isSellable.equals("1")) {
                inventory.setAvailableQuantity(inventoryTransParam.getExecQuantity());
            } else {
                inventory.setAvailableQuantity(0);
            }
            inventory.setOwnerId(products.getOwnerId());
            inventory.setStockInTime(new Date());
            log.info("准备保存库存: productId={}, warehouseId={}, locationCode={}, ownerId={}", inventory.getProductId(), inventory.getWarehouseId(), inventory.getLocationCode(), inventory.getOwnerId());
            // 保存库存
            boolean save = wmsInventoryService.save(inventory);
            if(!save) {
                throw new JeecgBootException("创建库存失败");
            }

        } else {
            // 在原有基础上修改
            // 如果isSellable.equals("1"),在库数量加可用数量
            LambdaUpdateWrapper<WmsInventory> wmsInventoryLambdaUpdateWrapper = new LambdaUpdateWrapper<WmsInventory>()
                    .eq(WmsInventory::getId, inventoryByUniqueKey.getId())
                    .setSql("stock_quantity=stock_quantity+" + inventoryTransParam.getExecQuantity())
                    .setSql(isSellable.equals("1"), "available_quantity=available_quantity+" + inventoryTransParam.getExecQuantity());
            boolean update = wmsInventoryService.update(wmsInventoryLambdaUpdateWrapper);
            if(!update) {
                throw new JeecgBootException("更新库存失败");
            }

        }
    }
}