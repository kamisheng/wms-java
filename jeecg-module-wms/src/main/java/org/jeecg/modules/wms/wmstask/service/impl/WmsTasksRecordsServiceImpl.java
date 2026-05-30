package org.jeecg.modules.wms.wmstask.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import jakarta.annotation.Resource;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.mapper.WmsTasksRecordsMapper;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import java.util.List;

/**
 * @Description: 任务执行记录表
 * @Author: jeecg-boot
 * @Date:   2026-05-24
 * @Version: V1.0
 */
@Service
public class WmsTasksRecordsServiceImpl extends ServiceImpl<WmsTasksRecordsMapper, WmsTasksRecords> implements IWmsTasksRecordsService {


    @Override
    public IPage<WmsTasksRecords> pageList(WmsTasksRecords wmsTasksRecords, Integer pageNo, Integer pageSize) {
        //设置任务类型为上架任务
        Page<WmsTasksRecords> page = PageHelper.startPage(pageNo, pageSize);
        PageDTO<WmsTasksRecords> pageDTO = new PageDTO<>();
        List<WmsTasksRecords> wmsTasksRecords1 =baseMapper.queryTaskRecordsList(wmsTasksRecords);
        wmsTasksRecords1.forEach(item -> {
            item.setTaskType(WarehouseDictEnum.TASK_TYPE_PUTAWAY.getCode());
        });
        pageDTO.setRecords(wmsTasksRecords1);
        pageDTO.setTotal(page.getTotal());
        pageDTO.setPages(page.getPages());
        pageDTO.setCurrent(page.getPageNum());
        pageDTO.setSize(page.getPageSize());



        return pageDTO;
    }
}
