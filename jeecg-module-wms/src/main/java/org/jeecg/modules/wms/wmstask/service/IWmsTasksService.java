package org.jeecg.modules.wms.wmstask.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;

import java.lang.reflect.InvocationTargetException;

/**
 * @Description: 任务表
 * @Author: jeecg-boot
 * @Date:   2026-05-24
 * @Version: V1.0
 */
public interface IWmsTasksService extends IService<WmsTasks> {

    void createReceiveTask(String split, String operator);

    /**
     * 查询待处理任务
     * @param wmsTasks
     * @param pageNo
     * @param pageSize
     * @return
     */
    IPage<WmsTasks> list(WmsTasks wmsTasks, Integer pageNo, Integer pageSize);

    void receive(WmsTasksRecords wmsTasksRecords) throws InvocationTargetException, IllegalAccessException;

    WmsTasks execute(WmsTasksRecords wmsTasksRecords);

    void putaway(WmsTasksRecords wmsTasksRecords);
}
