package org.jeecg.modules.wms.goods.service.impl;

import jakarta.annotation.Resource;
import org.jeecg.common.exception.JeecgBootAssertException;
import org.jeecg.common.exception.JeecgBootException;
import org.jeecg.common.util.RedisUtil;
import org.jeecg.modules.wms.goods.entity.WmsCargoOwners;
import org.jeecg.modules.wms.goods.mapper.WmsCargoOwnersMapper;
import org.jeecg.modules.wms.goods.service.IWmsCargoOwnersService;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

/**
 * @Description: 货主表
 * @Author: jeecg-boot
 * @Date:   2026-05-18
 * @Version: V1.0
 */
@Service
public class WmsCargoOwnersServiceImpl extends ServiceImpl<WmsCargoOwnersMapper, WmsCargoOwners> implements IWmsCargoOwnersService {

    @Resource
    private RedisUtil redisUtil;

    @Override
    public void add(WmsCargoOwners wmsCargoOwners) {
        String code = generateOwnerCode();
        wmsCargoOwners.setOwnerCode(code);
        this.save(wmsCargoOwners);

    }

    /**
     * 生成货主编码
     */
    public String generateOwnerCode() {
        long incr = 0;
        try {
            String ownerCode = this.query().orderByDesc("owner_code").last("limit 1").one().getOwnerCode();
            redisUtil.set("WMS_CARGO_OWNERS_CODE", ownerCode.substring(1));
            incr = redisUtil.incr("WMS_CARGO_OWNERS_CODE", 1);
            return "C" + String.format("%05d", incr);
        } catch (Exception e) {
            throw new JeecgBootException("生成货主编码错误");
        }



    }
}
