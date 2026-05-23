package org.jeecg.modules.wms.warehouse.service.impl;

import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.mapper.WmsStorageZonesMapper;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 储区表
 * @Author: jeecg-boot
 * @Date:   2026-05-20
 * @Version: V1.0
 */
@Service
public class WmsStorageZonesServiceImpl extends ServiceImpl<WmsStorageZonesMapper, WmsStorageZones> implements IWmsStorageZonesService {

    @Override
    public void enable(String id) {
        WmsStorageZones byId = this.getById(id);
        if(byId==null) {
            throw new RuntimeException("储区不存在！");
        }
        if((WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(byId.getStatus()))) {
            throw new RuntimeException("储区已启用！");
        }
        byId.setStatus(WarehouseDictEnum.STATUS_ACTIVE.getCode());
        updateById(byId);
    }

    @Override
    public void disable(String id) {
        WmsStorageZones byId = this.getById(id);
        if(byId==null) {
            throw new RuntimeException("储区不存在！");
        }
        if(!(WarehouseDictEnum.STATUS_ACTIVE.getCode().equals(byId.getStatus()))) {
            throw new RuntimeException("储区状态为'启用'时方可禁用");
        }
        byId.setStatus(WarehouseDictEnum.STATUS_INACTIVE.getCode());
        updateById(byId);
    }
}
