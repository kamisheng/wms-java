package org.jeecg.modules.wms.waybill.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.plugins.IgnoreStrategy;
import com.baomidou.mybatisplus.core.plugins.InterceptorIgnoreHelper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.modules.wms.config.ThreadPoolConfiguration;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersService;
import org.jeecg.modules.wms.waybill.service.IWmsWaybillService;
import org.jeecg.modules.wms.waybill.task.handler.WayBillThreadCallable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class WaybillTaskJob {

    private volatile boolean isRunning = false;
    @Autowired
    private IWmsOutOrdersService wmsOutOrdersService;
    @Autowired
    private IWmsWaybillService wmsWaybillService;
    // 注入线程池
    @Resource(name = "waybillThreadPool")
    private ThreadPoolExecutor waybillThreadPool; ;

    @Scheduled(cron = "0/20 0 0 * * ?")
    public void createWaybillTask(){
        if(isRunning){
            log.info("正在执行任务，请勿重复执行");
            return;
        }
        isRunning = true;
        try {
            log.info("--------------开始执行任务---------------");

            //查询出库单状态为打包完成且未创建运单的出库单
            WmsOutOrders wmsOutOrders = new WmsOutOrders();
            wmsOutOrders.setStatus(WarehouseDictEnum.OUTBOUND_PACKED.getCode());
            wmsOutOrders.setCreatedWaybill("0");
            InterceptorIgnoreHelper.handle(IgnoreStrategy.builder().tenantLine(true).build());
            IPage<WmsOutOrders> wmsOutOrdersIPage = wmsOutOrdersService.queryList(wmsOutOrders, 1, 1000);
            InterceptorIgnoreHelper.clearIgnoreStrategy();
            List<WmsOutOrders> records = wmsOutOrdersIPage.getRecords();
            if (records.size() <= 0) {
                return;
            }
            // 创建任务列表
            List<Future<Boolean>> futures = new ArrayList<>();
            for (WmsOutOrders outOrder : records) {
                WayBillThreadCallable wayBillThreadCallable = new WayBillThreadCallable(outOrder.getId(), wmsWaybillService);
                FutureTask<Boolean> futureTask = new FutureTask<>(wayBillThreadCallable);
                futures.add(futureTask);
                waybillThreadPool.submit(futureTask);
            }
            // 检查任务是否完成
            for (Future<Boolean> future : futures) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                } catch (Exception e) {
                    log.error("任务执行异常：{}", e.getMessage());
                    future.cancel(true);
                }
            }
        } finally {
            isRunning = false;
        }
    }
}
