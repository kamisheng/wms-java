package org.jeecg.modules.wms.wave.strategy;

import org.jeecg.modules.wms.outorder.entity.WmsOutOrders;
import org.jeecg.modules.wms.outorder.entity.WmsOutOrdersAllocation;

import java.util.List;
import java.util.Map;
/**
 * 策略抽象类
 */
public abstract class IWaveStrategy {
    /**
     * 下一个策略
     */
    IWaveStrategy nextStrategy;

    /**
     * 设置下一个策略
     * @param nextStrategy
     */
    protected void setNextStrategy(IWaveStrategy nextStrategy) {
        this.nextStrategy = nextStrategy;
    }
    /**
     * 处理策略
     * @param orders
     * @param allocationMap
     */
    public abstract void process(List<WmsOutOrders> orders,
                                 Map<String, List<WmsOutOrdersAllocation>> allocationMap);

    /**
     * 执行下一个策略
     */
    public void getNextStrategy(List<WmsOutOrders> orders,
                                         Map<String, List<WmsOutOrdersAllocation>> allocationMap) {
        if(orders != null && !orders.isEmpty() && nextStrategy != null) {
            nextStrategy.process(orders, allocationMap);
        }
    }
    /**
     * 获取策略类型
     */
    abstract String getStrategyType();

    /**
     * 获取策略优先级(数值越小优先级越高)
     */
    abstract int getPriority();

    /**
     * 下一个策略
     */
    public IWaveStrategy  next(){
        return nextStrategy;
    }
}
