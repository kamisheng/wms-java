package org.jeecg.modules.wms.warehouse.controller;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.system.query.QueryGenerator;
import org.jeecg.common.system.query.QueryRuleEnum;
import org.jeecg.common.util.oConvertUtils;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageLocations;
import org.jeecg.modules.wms.warehouse.entity.WmsStorageZones;
import org.jeecg.modules.wms.warehouse.entity.WmsWarehouses;
import org.jeecg.modules.wms.warehouse.service.IWmsStorageLocationsService;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;

import org.jeecg.modules.wms.warehouse.service.IWmsStorageZonesService;
import org.jeecg.modules.wms.warehouse.service.IWmsWarehousesService;
import org.jeecgframework.poi.excel.ExcelImportUtil;
import org.jeecgframework.poi.excel.def.NormalExcelConstants;
import org.jeecgframework.poi.excel.entity.ExportParams;
import org.jeecgframework.poi.excel.entity.ImportParams;
import org.jeecgframework.poi.excel.view.JeecgEntityExcelView;
import org.jeecg.common.system.base.controller.JeecgController;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.servlet.ModelAndView;
import com.alibaba.fastjson.JSON;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.apache.shiro.authz.annotation.RequiresPermissions;

 /**
 * @Description: 储位表
 * @Author: jeecg-boot
 * @Date:   2026-05-20
 * @Version: V1.0
 */
@Tag(name="储位表")
@RestController
@RequestMapping("/warehouse/wmsStorageLocations")
@Slf4j
public class WmsStorageLocationsController extends JeecgController<WmsStorageLocations, IWmsStorageLocationsService> {
	@Autowired
	private IWmsStorageLocationsService wmsStorageLocationsService;
     @Autowired
     private IWmsWarehousesService wmsWarehousesService;
	 @Autowired
	 private IWmsStorageZonesService wmsStorageZonesService;

	 /**
	 * 分页列表查询
	 *
	 * @param wmsStorageLocations
	 * @param pageNo
	 * @param pageSize
	 * @param req
	 * @return
	 */
	//@AutoLog(value = "储位表-分页列表查询")
	@Operation(summary="储位表-分页列表查询")
	@GetMapping(value = "/list")
	public Result<IPage<WmsStorageLocations>> queryPageList(WmsStorageLocations wmsStorageLocations,
								   @RequestParam(name="pageNo", defaultValue="1") Integer pageNo,
								   @RequestParam(name="pageSize", defaultValue="10") Integer pageSize,
								   HttpServletRequest req) {
        QueryWrapper<WmsStorageLocations> queryWrapper = QueryGenerator.initQueryWrapper(wmsStorageLocations, req.getParameterMap());
		Page<WmsStorageLocations> page = new Page<WmsStorageLocations>(pageNo, pageSize);
		IPage<WmsStorageLocations> pageList = wmsStorageLocationsService.page(page, queryWrapper);
		if(pageList.getRecords().isEmpty()) {
			return Result.ok(pageList);
		}
		// 把IPage映射成储区id和仓库id
		List<String> wareHouse = pageList.getRecords().stream().map(WmsStorageLocations::getWarehouseId).toList();
		List<String> storageZone = pageList.getRecords().stream().map(WmsStorageLocations::getZoneId).toList();
		// 根据id查询对象
		List<WmsWarehouses> wmsWarehouses = wmsWarehousesService.listByIds(wareHouse);
		List<WmsStorageZones> wmsStorageZones = wmsStorageZonesService.listByIds(storageZone);

		//把对象中的名字放入IPage
		pageList.getRecords().forEach(item -> {
			String warehouseId = item.getWarehouseId();
			String zoneId = item.getZoneId();
			WmsWarehouses wmsWarehouses1 = wmsWarehouses.stream().filter(warehouse -> warehouseId.equals(warehouse.getId())).findFirst().orElse(new WmsWarehouses());
			WmsStorageZones wmsStorageZones1 = wmsStorageZones.stream().filter(zone -> zoneId.equals(zone.getId())).findFirst().orElse(new WmsStorageZones());
			item.setWarehouseName(wmsWarehouses1.getWarehouseName());
			item.setZoneName(wmsStorageZones1.getZoneName());
		});
		return Result.OK(pageList);
	}

	 /**
	  * 启用储位
	  */
	 @AutoLog(value = "储位表-启用储位")
	 @Operation(summary="储位表-启用储位")
	 // 认证授权
//	 @RequiresPermissions("warehouse:wms_warehouses:delete")
	 @RequestMapping(value = "/enable")
	 public Result<String> enable(@RequestParam(name="id",required=true) String id) {
		 wmsStorageLocationsService.enable(id);
		 return Result.OK("启用成功!");
	 }


	 /**
	  * 禁用储位
	  */
	 @AutoLog(value = "储位表-禁用储位")
	 @Operation(summary="储位表-禁用储位")
	 // 认证授权
//	 @RequiresPermissions("warehouse:wms_warehouses:delete")
	 @RequestMapping(value = "/disable")
	 public Result<String> disable(@RequestParam(name="id",required=true) String id) {
		 wmsStorageLocationsService.disable(id);
		 return Result.OK("禁用成功!");
	 }

	/**
	 *   添加
	 *
	 * @param wmsStorageLocations
	 * @return
	 */
	@AutoLog(value = "储位表-添加")
	@Operation(summary="储位表-添加")
	@RequiresPermissions("warehouse:wms_storage_locations:add")
	@PostMapping(value = "/add")
	public Result<String> add(@RequestBody WmsStorageLocations wmsStorageLocations) {
		wmsStorageLocationsService.save(wmsStorageLocations);
		return Result.OK("添加成功！");
	}
	
	/**
	 *  编辑
	 *
	 * @param wmsStorageLocations
	 * @return
	 */
	@AutoLog(value = "储位表-编辑")
	@Operation(summary="储位表-编辑")
	@RequiresPermissions("warehouse:wms_storage_locations:edit")
	@RequestMapping(value = "/edit", method = {RequestMethod.PUT,RequestMethod.POST})
	public Result<String> edit(@RequestBody WmsStorageLocations wmsStorageLocations) {
		wmsStorageLocationsService.updateById(wmsStorageLocations);
		return Result.OK("编辑成功!");
	}
	
	/**
	 *   通过id删除
	 *
	 * @param id
	 * @return
	 */
	@AutoLog(value = "储位表-通过id删除")
	@Operation(summary="储位表-通过id删除")
	@RequiresPermissions("warehouse:wms_storage_locations:delete")
	@DeleteMapping(value = "/delete")
	public Result<String> delete(@RequestParam(name="id",required=true) String id) {
		wmsStorageLocationsService.removeById(id);
		return Result.OK("删除成功!");
	}
	
	/**
	 *  批量删除
	 *
	 * @param ids
	 * @return
	 */
	@AutoLog(value = "储位表-批量删除")
	@Operation(summary="储位表-批量删除")
	@RequiresPermissions("warehouse:wms_storage_locations:deleteBatch")
	@DeleteMapping(value = "/deleteBatch")
	public Result<String> deleteBatch(@RequestParam(name="ids",required=true) String ids) {
		this.wmsStorageLocationsService.removeByIds(Arrays.asList(ids.split(",")));
		return Result.OK("批量删除成功!");
	}
	
	/**
	 * 通过id查询
	 *
	 * @param id
	 * @return
	 */
	//@AutoLog(value = "储位表-通过id查询")
	@Operation(summary="储位表-通过id查询")
	@GetMapping(value = "/queryById")
	public Result<WmsStorageLocations> queryById(@RequestParam(name="id",required=true) String id) {
		WmsStorageLocations wmsStorageLocations = wmsStorageLocationsService.getById(id);
		if(wmsStorageLocations==null) {
			return Result.error("未找到对应数据");
		}
		return Result.OK(wmsStorageLocations);
	}

    /**
    * 导出excel
    *
    * @param request
    * @param wmsStorageLocations
    */
    @RequiresPermissions("warehouse:wms_storage_locations:exportXls")
    @RequestMapping(value = "/exportXls")
    public ModelAndView exportXls(HttpServletRequest request, WmsStorageLocations wmsStorageLocations) {
        return super.exportXls(request, wmsStorageLocations, WmsStorageLocations.class, "储位表");
    }

    /**
      * 通过excel导入数据
    *
    * @param request
    * @param response
    * @return
    */
    @RequiresPermissions("warehouse:wms_storage_locations:importExcel")
    @RequestMapping(value = "/importExcel", method = RequestMethod.POST)
    public Result<?> importExcel(HttpServletRequest request, HttpServletResponse response) {
        return super.importExcel(request, response, WmsStorageLocations.class);
    }

}
