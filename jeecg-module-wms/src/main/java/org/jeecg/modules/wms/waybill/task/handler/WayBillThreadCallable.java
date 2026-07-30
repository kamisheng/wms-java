package org.jeecg.modules.wms.waybill.task.handler;

import lombok.extern.slf4j.Slf4j;
import org.jeecg.modules.wms.waybill.service.IWmsWaybillService;

import java.util.concurrent.Callable;

@Slf4j
public class WayBillThreadCallable implements Callable {
    private String orderId;
    private IWmsWaybillService outOrdersService;
    public WayBillThreadCallable(String orderId, IWmsWaybillService outOrdersService) {
        this.orderId = orderId;
        this.outOrdersService = outOrdersService;
    }
    public Object call() throws Exception {
        try {
            // 执行任务处理
            outOrdersService.generateWaybillForOrder(orderId);
            return true;
        } catch (Exception e) {
            log.error("WaveThreadCallable:{},e:",orderId, e);
            return false;
        }
    }
}
