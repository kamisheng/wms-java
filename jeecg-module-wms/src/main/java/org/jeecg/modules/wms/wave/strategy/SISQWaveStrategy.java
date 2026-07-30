package org.jeecg.modules.wms.wave.strategy;

import lombok.RequiredArgsConstructor;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersItems;
import org.jeecg.modules.wms.outorder.service.IWmsOutOrdersItemsService;
import org.jeecg.modules.wms.wave.service.IWaveStrategyService;
import org.jeecg.modules.wms.wave.service.IWmsWaveMasterService;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class SISQWaveStrategy extends IWaveStrategy{
    private final IWmsWaveMasterService wmsWaveMasterService;

    private final IWaveStrategyService waveStrategyService;

    private final IWmsOutOrdersItemsService wmsOutOrdersItemsService;
    /**
     * 单品单件策略
     */
    @Override
    public void process(List<WmsOutOrders> orders, Map<String, List<WmsOutOrdersAllocation>> allocationMap) {
        //包裹策略为STANDARD_STRATEGY
        String shipmentStrategy = "STANDARD_STRATEGY";
        // 获取波次策略的最小订单数
        int min = waveStrategyService.getStrategyByCode(getStrategyType()).getMinOrderCount();
        // 定义装有已经创建波次的出库单
        List<WmsOutOrders> waveOrders = new ArrayList<>();
        // 过滤出单品单件的出库单
        List<WmsOutOrders> list = orders.stream().filter(order -> order.getTotalQuantity() == 1 && order.getTotalSku() == 1).toList();

        // 查询并塞入sku id
        List<String> list1 = list.stream().map(WmsOutOrders::getId).toList();
        List<WmsOutOrdersItems> items = wmsOutOrdersItemsService.selectByOrderIds(list1);
        for (WmsOutOrders item : list) {
            WmsOutOrdersItems wmsOutOrdersItems = items.stream().filter(item1 -> item1.getOrderId().equals(item.getId())).findFirst().orElse(new WmsOutOrdersItems());
            item.setSkuId(wmsOutOrdersItems.getSkuId());
        }
        // 依据sku id分组
        Map<String, List<WmsOutOrders>> collect = list.stream().collect(Collectors.groupingBy(WmsOutOrders::getSkuId));
        for (Map.Entry<String, List<WmsOutOrders>> entry : collect.entrySet()) {
            String key = entry.getKey();
            List<WmsOutOrders> value = entry.getValue();
            if (value.size() < min) {
                continue;
            }
            // 创建波次
            wmsWaveMasterService.addWave(value, getStrategyType(), shipmentStrategy);
            // 放入waveOrders
            waveOrders.addAll(value);
        }
        // 获取orders中除了waveOrders的
        List<WmsOutOrders> orders1 = orders.stream().filter(order -> !waveOrders.contains(order)).toList();
        getNextStrategy(orders1, allocationMap);
    }

    @Override
    String getStrategyType() {
        return "SISQ";
    }

    @Override
    int getPriority() {
        return 1;
    }
}
