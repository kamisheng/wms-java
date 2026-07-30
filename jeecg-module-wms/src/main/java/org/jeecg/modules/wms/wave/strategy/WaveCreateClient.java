package org.jeecg.modules.wms.wave.strategy;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;
import java.util.List;
import java.util.Map;

public class WaveCreateClient {

    // 头元素
    private IWaveStrategy headStrategy;

    /**
     * 构造函数
     * 组成链
     * @param strategies 策略列表
     * @param strategyTypes 策略类型列表
     */
    public WaveCreateClient(List<IWaveStrategy> strategies, List<String> strategyTypes) {
        // 过滤出不存在的策略, 按照优先级升序排列
        List<IWaveStrategy> list = strategies.stream()
                .filter(strategy -> strategyTypes.contains(strategy.getStrategyType()))
                .sorted((s1, s2) -> Integer.compare(s1.getPriority(), s2.getPriority()))
                .toList();
        headStrategy = list.get(0);
        // 构建链
        for (int i = 1; i < list.size(); i++) {
            list.get(i - 1).setNextStrategy(list.get(i));
        }

    }


    /**
     * 处理订单分配
     *
     */
    public void process(List<WmsOutOrders> orders,
                        Map<String, List<WmsOutOrdersAllocation>> allocationMap) {
        if(headStrategy == null) {
            throw new RuntimeException("请先设置策略");
        }
        headStrategy.process(orders, allocationMap);
    }
}
