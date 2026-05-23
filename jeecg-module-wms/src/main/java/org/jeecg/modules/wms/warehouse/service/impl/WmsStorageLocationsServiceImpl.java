package org.jeecg.modules.wms.warehouse.service.impl;

import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.mapper.WmsStorageLocationsMapper;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 储位表
 * @Author: jeecg-boot
 * @Date:   2026-05-20
 * @Version: V1.0
 */
@Service
public class WmsStorageLocationsServiceImpl extends ServiceImpl<WmsStorageLocationsMapper, WmsStorageLocations> implements IWmsStorageLocationsService {

    @Override
    public void enable(String id) {
        WmsStorageLocations byId = this.getById(id);
        if(byId==null) {
            throw new RuntimeException("储位不存在！");
        }
        if((WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(byId.getStatus()))) {
            throw new RuntimeException("储位已启用！");
        }
        byId.setStatus(WarehouseDictEnum.STATUS_ACTIVE.getCode());
        updateById(byId);
    }

    @Override
    public void disable(String id) {
        WmsStorageLocations byId = this.getById(id);
        if(byId==null) {
            throw new RuntimeException("储位不存在！");
        }
        if(!(WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(byId.getStatus()))) {
            throw new RuntimeException("储位状态为'启用'时方可禁用");
        }
        byId.setStatus(WarehouseDictEnum.STATUS_INACTIVE.getCode());
        updateById(byId);
    }
}
