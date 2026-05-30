package org.jeecg.modules.wms.inorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrderItemsMapper;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrderItemsService;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.springframework.stereotype.Service;
import java.util.List;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * @Description: 入库单明细
 * @Author: jeecg-boot
 * @Date:   2026-05-23
 * @Version: V1.0
 */
@Service
public class WmsStockInOrderItemsServiceImpl extends ServiceImpl<WmsStockInOrderItemsMapper, WmsStockInOrderItems> implements IWmsStockInOrderItemsService {
	
	@Autowired
	private WmsStockInOrderItemsMapper wmsStockInOrderItemsMapper;
	@Resource
	private IWmsTasksRecordsService wmsTasksRecordsService;
	
	@Override
	public List<WmsStockInOrderItems> selectByMainId(String mainId) {
		return wmsStockInOrderItemsMapper.selectByMainId(mainId);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateReceivedStatus(String stockInOrderItemId) {
		// 查找对应入库明细
		WmsStockInOrderItems wmsStockInOrderItems = this.getById(stockInOrderItemId);
		if (wmsStockInOrderItems == null) {
			throw new RuntimeException("入库单明细不存在");
		}
		// 查找任务记录表
		LambdaQueryWrapper<WmsTasksRecords> eq = new LambdaQueryWrapper<WmsTasksRecords>().eq(WmsTasksRecords::getStockInOrderItemId, stockInOrderItemId);
		List<WmsTasksRecords> wmsTasksRecords = wmsTasksRecordsService.list(eq);
		if (wmsTasksRecords == null || wmsTasksRecords.isEmpty()) {
			throw new RuntimeException("入库单明细没有对应的任务记录");
		}
		// 统计良品数量
		int goods = wmsTasksRecords.stream()
				.filter(item -> item.getInventoryAttribute().equals(WarehouseDictEnum.INVENTORY_ATTRIBUTE_GOOD.getCode()))
				.mapToInt(WmsTasksRecords::getExecQuantity)
				.sum();
		// 统计不良品数量
		int bad = wmsTasksRecords.stream()
				.filter(item -> item.getInventoryAttribute().equals(WarehouseDictEnum.INVENTORY_ATTRIBUTE_DEFECTIVE.getCode()))
				.mapToInt(WmsTasksRecords::getExecQuantity)
				.sum();
		// 更新入库单明细
		WmsStockInOrderItems update = new WmsStockInOrderItems();
		update.setReceivedQuantity(goods);
		update.setDefectiveQuantity(bad);
		update.setId(stockInOrderItemId);

		if(goods + bad == wmsStockInOrderItems.getExpectedQuantity()) {
			update.setStatus(WarehouseDictEnum.INBOUND_DETAIL_RECEIVED.getCode());
		}

		boolean b = this.updateById(update);
		if (!b) {
			throw new RuntimeException("更新入库单明细失败");
		}
	}
}
