package org.jeecg.modules.wms.inorder.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import jakarta.annotation.Resource;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.DateUtils;
import org.jeecg.common.util.RedisUtil;
import org.jeecg.modules.wms.config.WarehouseDictEnum;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrders;
import org.jeecg.modules.wms.inorder.entity.WmsStockInOrderItems;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrderItemsMapper;
import org.jeecg.modules.wms.inorder.mapper.WmsStockInOrdersMapper;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrderItemsService;
import org.jeecg.modules.wms.inorder.service.IWmsStockInOrdersService;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @Description: 入库单主表
 * @Author: jeecg-boot
 * @Date:   2026-05-23
 * @Version: V1.0
 */
@Service
public class WmsStockInOrdersServiceImpl extends ServiceImpl<WmsStockInOrdersMapper, WmsStockInOrders> implements IWmsStockInOrdersService {

	@Autowired
	private WmsStockInOrdersMapper wmsStockInOrdersMapper;
	@Autowired
	private WmsStockInOrderItemsMapper wmsStockInOrderItemsMapper;
	@Resource
	private RedisUtil redisUtil;
	@Resource
	private IWmsStockInOrderItemsService wmsStockInOrderItemsService;

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void saveMain(WmsStockInOrders wmsStockInOrders, List<WmsStockInOrderItems> wmsStockInOrderItemsList) {
		wmsStockInOrdersMapper.insert(wmsStockInOrders);
		if(wmsStockInOrderItemsList!=null && wmsStockInOrderItemsList.size()>0) {
			for(WmsStockInOrderItems entity:wmsStockInOrderItemsList) {
				//外键设置
				entity.setOrderId(wmsStockInOrders.getId());
				wmsStockInOrderItemsMapper.insert(entity);
			}
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void updateMain(WmsStockInOrders wmsStockInOrders,List<WmsStockInOrderItems> wmsStockInOrderItemsList) {
		// 判断明细是否为空
		if( wmsStockInOrderItemsList == null || wmsStockInOrderItemsList.isEmpty()) {
			throw new JeecgBootException("商品明细不可为空");
		}
		// 判断入库单是否为空
		if(this.getById(wmsStockInOrders.getId()) == null) {
			throw new JeecgBootException("入库单不可为空");
		}
		// 判断入库单状态
		if(!(WarehouseDictEnum.INBOUND_INITIAL.getCode().equals(wmsStockInOrders.getStatus()) || WarehouseDictEnum.INBOUND_REJECTED.getCode().equals(wmsStockInOrders.getStatus()))) {
			throw new JeecgBootException("只有在状态为“初始”和“审核失败”时才能改");
		}
		// 更新入库单
		wmsStockInOrdersMapper.updateById(wmsStockInOrders);
		// 删除子表数据
		wmsStockInOrderItemsMapper.deleteByMainId(wmsStockInOrders.getId());
		// 把相同商品合并
		Map<String, List<WmsStockInOrderItems>> collect = wmsStockInOrderItemsList.stream().collect(Collectors.groupingBy(WmsStockInOrderItems::getProductId));
		List<WmsStockInOrderItems> res = new LinkedList<>();
		for(Map.Entry<String, List<WmsStockInOrderItems>> item : collect.entrySet()) {
			List<WmsStockInOrderItems> value = item.getValue();
			WmsStockInOrderItems wmsStockInOrderItems = value.get(0);
			if(value.size() > 1) {
				// 求同一商品数量的和
				int sum = value.stream().mapToInt(WmsStockInOrderItems::getExpectedQuantity).sum();
				wmsStockInOrderItems.setExpectedQuantity(sum);
			}
			wmsStockInOrderItems.setOrderId(wmsStockInOrders.getId());
			res.add(wmsStockInOrderItems);
		}
		boolean b = wmsStockInOrderItemsService.saveBatch(res);
		if(!b) {
			throw new JeecgBootException("保存失败");
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void delMain(String id) {
		wmsStockInOrderItemsMapper.deleteByMainId(id);
		wmsStockInOrdersMapper.deleteById(id);
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void delBatchMain(Collection<? extends Serializable> idList) {
		for(Serializable id:idList) {
			wmsStockInOrderItemsMapper.deleteByMainId(id.toString());
			wmsStockInOrdersMapper.deleteById(id);
		}
	}

	@Override
	@Transactional(rollbackFor = Exception.class)
	public void add(WmsStockInOrders wmsStockInOrders) {
		// 自动生成订单号
		String code = generateOrderNumber();
		wmsStockInOrders.setOrderNumber(code);
		wmsStockInOrders.setStatus(WarehouseDictEnum.INBOUND_INITIAL.getCode());
		int insert = wmsStockInOrdersMapper.insert(wmsStockInOrders);
		if(insert < 1) {
			throw new JeecgBootException("生成失败");
		}
	}

	@Override
	public void submitAudit(WmsStockInOrders wmsStockInOrders) {
		// 初始状态、审核失败状态可以提交审核
		if(!(WarehouseDictEnum.INBOUND_INITIAL.getCode().equals(wmsStockInOrders.getStatus()) || WarehouseDictEnum.INBOUND_REJECTED.getCode().equals(wmsStockInOrders.getStatus()))) {
			throw new JeecgBootException("当前状态无法提交审核");
		}
		// 入库单状态由初始状态、审核失败状态更新为“提交审核”
		wmsStockInOrders.setStatus(WarehouseDictEnum.INBOUND_SUBMIT_AUDIT.getCode());
		updateById(wmsStockInOrders);
	}

	@Override
	public void audit(WmsStockInOrders wmsStockInOrders) {
		WmsStockInOrders byId = this.getById(wmsStockInOrders.getId());
//		// 入库单下必须有入库明细
//		if(wmsStockInOrderItemsService.selectByMainId(wmsStockInOrders.getId()).isEmpty()) {
//			throw new JeecgBootException("入库单下必须有入库明细");
//		}
		// “提交审核”状态的入库单方可审核
		if(!WarehouseDictEnum.INBOUND_SUBMIT_AUDIT.getCode().equals(byId.getStatus())) {
			throw new JeecgBootException("入库单状态不是“提交审核”");
		}
		byId.setStatus(wmsStockInOrders.getStatus());
		updateById(byId);
	}

	@Override
	public String updateReceivedStatus(String stockInOrderId) {
		WmsStockInOrders wmsStockInOrders = this.getById(stockInOrderId);
		if(wmsStockInOrders == null) {
			throw new JeecgBootException("入库单不存在");
		}
		WmsStockInOrders update = new WmsStockInOrders();
		update.setId(stockInOrderId);
		// 查询入库单明细
		List<WmsStockInOrderItems> items = wmsStockInOrderItemsService.list(new LambdaQueryWrapper<WmsStockInOrderItems>().eq(WmsStockInOrderItems::getOrderId, stockInOrderId));
		// 计算总数
		int good = items.stream().mapToInt(WmsStockInOrderItems::getExpectedQuantity).sum();
		int bad = items.stream().mapToInt(WmsStockInOrderItems::getReceivedQuantity).sum();
		update.setTotalExpectedQuantity(good);
		update.setTotalReceivedQuantity(bad);
		// 判断明细状态是否为全收货, anyMatch()只要一个匹配就返回true
		boolean b = items.stream().anyMatch(item -> !item.getStatus().equals(WarehouseDictEnum.INBOUND_DETAIL_RECEIVED.getCode()));
		if(!b) {
			update.setStatus(WarehouseDictEnum.INBOUND_RECEIVED.getCode());
		} else {
			update.setStatus(WarehouseDictEnum.INBOUND_RECEIVING.getCode());
		}
		updateById(update);
		return update.getStatus();
	}

	/**
	 * 自动生成订单号
	 *
	 */
	public String generateOrderNumber() {
		String time = DateUtils.now().substring(0, 10).replace("-", "");
		String key = "wms:asn_number" + time;
		long incr = redisUtil.incr(key, 1);
		// 加了个10秒的过期时间
		if(incr == 1)
		redisUtil.expire(key, 86410);
		return "ASN" + time + String.format("%04d", incr);
	}
}
