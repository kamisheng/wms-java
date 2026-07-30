package org.jeecg.modules.wms.analysis.controllor;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.authz.annotation.RequiresPermissions;
import org.jeecg.common.api.vo.Result;
import org.jeecg.common.aspect.annotation.AutoLog;
import org.jeecg.modules.wms.analysis.service.BigScreenService;
import org.jeecg.modules.wms.analysis.vo.InOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OutOrderTrend;
import org.jeecg.modules.wms.analysis.vo.OwnerOutRank;
import org.jeecg.modules.wms.analysis.vo.TodoTask;
import org.jeecg.modules.wms.wmstask.entity.WmsTasks;
import org.jeecg.modules.wms.wmstask.entity.WmsTasksRecords;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksRecordsService;
import org.jeecg.modules.wms.wmstask.service.IWmsTasksService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
* @Description: 首页大屏接口
* @Author: jeecg-boot
* @Date:   2025-04-23
* @Version: V1.0
*/
@Tag(name="首页大屏接口")
@RestController
@RequestMapping("/bigscreen")
@Slf4j
public class BigScreenController {

    @Resource
    private BigScreenService bigScreenService;

   @Operation(summary="待办任务列表")
   @GetMapping(value = "/todo-tasks")
   public Result<List<TodoTask>> todoTaskList(HttpServletRequest request) {
       //制造一组数据存入List<TodoTask>
//        List<TodoTask> todoTaskList = Arrays.asList(
//                new TodoTask("待收货任务","visit-count|svg",10,5,"当天"),
//                new TodoTask("待上架任务","total-sales|svg",10,5,"当天"),
//                new TodoTask("待拣货任务","download-count|svg",10,5,"当天"),
//                new TodoTask("待发货任务","download-count|svg",10,5,"当天")
//        );

       List<TodoTask> todoTaskList = bigScreenService.findTodoTaskList(request.getHeader("X-Warehouse-Id"));
       return Result.OK(todoTaskList);
   }

   @Operation(summary="入库趋势")
   @GetMapping(value = "/in-order-trend")
   public Result<List<InOrderTrend>> inOrderTrend(HttpServletRequest request) {
       List<InOrderTrend> trendList = bigScreenService.findInOrderTrend(request.getHeader("X-Warehouse-Id"));
       return Result.OK(trendList);
   }

   @Operation(summary="出库趋势")
   @GetMapping(value = "/out-order-trend")
   public Result<List<OutOrderTrend>> outOrderTrend(HttpServletRequest request) {
       List<OutOrderTrend> trendList = bigScreenService.findOutOrderTrend(request.getHeader("X-Warehouse-Id"));
       return Result.OK(trendList);
   }

   @Operation(summary="货主出库排行榜")
   @GetMapping(value = "/owner-out-rank")
   public Result<List<OwnerOutRank>> ownerOutRank(HttpServletRequest request) {
       List<OwnerOutRank> rankList = bigScreenService.findOwnerOutRank(request.getHeader("X-Warehouse-Id"));
       return Result.OK(rankList);
   }

}