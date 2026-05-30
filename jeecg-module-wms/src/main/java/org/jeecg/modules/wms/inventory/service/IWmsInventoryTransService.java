package org.jeecg.modules.wms.inventory.service;

import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import org.jeecg.modules.wms.inventory.entity.WmsInventoryTrans;
import org.jeecg.modules.wms.inventory.vo.WmsInventoryTransParam;

import java.lang.reflect.InvocationTargetException;

/**
 * @Description: 库存记录表
 * @Author: jeecg-boot
 * @Date:   2026-05-26
 * @Version: V1.0
 */
public interface IWmsInventoryTransService extends IService<WmsInventoryTrans> {

    /**
     * 库存变更
     * @param inventoryTransParam
     */
    void transfer(WmsInventoryTransParam inventoryTransParam) throws InvocationTargetException, IllegalAccessException;
}