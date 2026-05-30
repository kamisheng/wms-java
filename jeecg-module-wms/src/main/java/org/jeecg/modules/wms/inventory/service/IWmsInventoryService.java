package org.jeecg.modules.wms.inventory.service;

import org.jeecg.modules.wms.inventory.entity.WmsInventory;
import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.core.metadata.IPage;

/**
 * @Description: 库存表
 * @Author: jeecg-boot
 * @Date:   2026-05-26
 * @Version: V1.0
 */
public interface IWmsInventoryService extends IService<WmsInventory> {

    /**
     * 根据商品id，储位编码，批号查询库存
     * @param productId
     * @param locationCode
     * @param batchNumber
     * @return
     */
    IPage<WmsInventory> queryInventoryPage(WmsInventory wmsInventory, Integer pageNo, Integer pageSize);

    WmsInventory getInventoryByUniqueKey(String productId, String locationCode, String batchNumber);
}
