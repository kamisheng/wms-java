package org.jeecg.modules.wms.warehouse.service.impl;

import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.warehouse.mapper.WmsWarehousesMapper;
import org.jeecg.modules.wms.warehouse.service.IWmsWarehousesService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 仓库表
 * @Author: jeecg-boot
 * @Date:   2026-05-20
 * @Version: V1.0
 */
@Service
public class WmsWarehousesServiceImpl extends ServiceImpl<WmsWarehousesMapper, WmsWarehouses> implements IWmsWarehousesService {

    @Override
    public void add(WmsWarehouses wmsWarehouses) {
        String warehouseCode = wmsWarehouses.getWarehouseCode();

        Long count = this.query().eq("warehouse_code", warehouseCode).count();

        if (count > 0) {
            throw new JeecgBootException("仓库代码已存在");
        }

        wmsWarehouses.setStatus(WarehouseDictEnum.STATUS_CREATED.getCode());
        save(wmsWarehouses);
    }

    @Override
    public void edit(WmsWarehouses wmsWarehouses) {
        String warehouseCode = wmsWarehouses.getWarehouseCode();

        Long count = this.query().eq("warehouse_code", warehouseCode).ne("id", wmsWarehouses.getId()).count();

        if (count > 0) {
            throw new JeecgBootException("仓库代码已存在");
        }
        if(wmsWarehouses.getStatus().equals(WarehouseDictEnum.STATUS_ACTIVE.getCode())){
            throw new JeecgBootException("仓库已启用，不可更改!");
        }
        wmsWarehouses.setStatus(WarehouseDictEnum.STATUS_CREATED.getCode());
        updateById(wmsWarehouses);
    }

    @Override
    public void enable(String id) {
        WmsWarehouses wmsWarehouses = getById(id);
        if (wmsWarehouses == null) {
            throw new JeecgBootException("仓库不存在！");
        }
        if (!(wmsWarehouses.getStatus().equals(WarehouseDictEnum.STATUS_INACTIVE.getCode()) || wmsWarehouses.getStatus().equals(WarehouseDictEnum.STATUS_CREATED.getCode()))) {
            throw new JeecgBootException("仓库状态为'创建'或'禁用'时方可启用");
        }
        wmsWarehouses.setStatus(WarehouseDictEnum.STATUS_ACTIVE.getCode());
        updateById(wmsWarehouses);
    }

    @Override
    public void disable(String id) {
        WmsWarehouses wmsWarehouses = getById(id);
        if (wmsWarehouses == null) {
            throw new JeecgBootException("仓库不存在！");
        }
        if (!wmsWarehouses.getStatus().equals(WarehouseDictEnum.STATUS_ACTIVE.getCode())) {
            throw new JeecgBootException("仓库状态为'启用'时方可禁用");
        }
        wmsWarehouses.setStatus(WarehouseDictEnum.STATUS_INACTIVE.getCode());
        updateById(wmsWarehouses);
    }
}
