package org.jeecg.modules.wms.goods.service;

import org.jeecg.modules.wms.goods.entity.WmsProducts;
import com.baomidou.mybatisplus.extension.service.IService;
import org.jeecg.modules.wms.goods.excel.WmsProductsImport;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

/**
 * @Description: 商品信息表
 * @Author: jeecg-boot
 * @Date:   2025-04-14
 * @Version: V1.0
 */
public interface IWmsProductsService extends IService<WmsProducts> {

    /**
     * 添加商品
     */
    void add(WmsProducts wmsProducts);

    /**
     * 修改商品
     */
    void edit(WmsProducts wmsProducts);

    /**
     * excel存储数据库
     * @param cachedDataList
     */
    void importProduct(List<WmsProductsImport> cachedDataList) throws InvocationTargetException, IllegalAccessException;
}
