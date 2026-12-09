package com.neuedu.system.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import javax.servlet.http.HttpServletResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.constants.RechargeConstants;
import com.neuedu.system.domain.RechargeInfo;
import com.neuedu.system.service.IRechargeInfoService;
import com.neuedu.common.utils.poi.ExcelUtil;
import com.neuedu.common.core.page.TableDataInfo;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;

/**
 * 【请填写功能名称】Controller
 * 
 * @author ruoyi
 * @date 2025-12-13
 */
@RestController
@RequestMapping("/system/rechargeInfo")
@Tag(name = "【【请填写功能名称】】管理")
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class RechargeInfoController extends BaseController
{
    private final IRechargeInfoService rechargeInfoService;

    @Value("${shopping.recharge.simulation-enabled:false}")
    private boolean simulationEnabled;

    @Value("${server.address:}")
    private String serverAddress;

    /**
     * 查询【请填写功能名称】列表
     */
    @Operation(summary = "查询【请填写功能名称】列表")
    @PreAuthorize("@ss.hasPermi('system:info:list')")
    @GetMapping("/list")
    public TableDataInfo list(RechargeInfo rechargeInfo)
    {
        startPage();
        List<RechargeInfo> list = rechargeInfoService.selectRechargeInfoList(rechargeInfo);
        return getDataTable(list);
    }

    /**
     * 导出【请填写功能名称】列表
     */
    @Operation(summary = "导出【请填写功能名称】列表")
    @PreAuthorize("@ss.hasPermi('system:info:export')")
    @Log(title = "【请填写功能名称】", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, RechargeInfo rechargeInfo)
    {
        List<RechargeInfo> list = rechargeInfoService.selectRechargeInfoList(rechargeInfo);
        ExcelUtil<RechargeInfo> util = new ExcelUtil<RechargeInfo>(RechargeInfo.class);
        util.exportExcel(response, list, "【请填写功能名称】数据");
    }

    /**
     * 获取【请填写功能名称】详细信息
     */
    @Operation(summary = "获取【请填写功能名称】详细信息")
    @PreAuthorize("@ss.hasPermi('system:info:query')")
    @GetMapping(value = "/{id}")
    public AjaxResult getInfo(@PathVariable("id") Long id)
    {
        return success(rechargeInfoService.selectRechargeInfoById(id));
    }

    /**
     * 根据用户ID查询充值记录
     */
    @Operation(summary = "根据用户ID查询充值记录")
    @PreAuthorize("@ss.hasPermi('system:rechargeInfo:list')")
    @GetMapping("/user/{userId}")
    public AjaxResult listByUserId(@PathVariable Long userId)
    {
        List<RechargeInfo> list = rechargeInfoService.selectRechargeInfoByUserId(userId);
        return success(list);
    }

    /**
     * 统计用户充值总额
     */
    @Operation(summary = "统计用户充值总额")
    @PreAuthorize("@ss.hasPermi('system:rechargeInfo:query')")
    @GetMapping("/user/{userId}/total")
    public AjaxResult getTotalRecharge(@PathVariable Long userId)
    {
        return success(rechargeInfoService.selectTotalRechargeByUserId(userId));
    }

    /**
     * 创建充值订单（前台接口）
     */
    @Operation(summary = "创建充值订单")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/create")
    public AjaxResult createRechargeOrder(@RequestBody RechargeInfo rechargeInfo)
    {
        if (rechargeInfo.getBalance() == null || rechargeInfo.getBalance().compareTo(new java.math.BigDecimal("1")) < 0
                || rechargeInfo.getBalance().compareTo(new java.math.BigDecimal("30000")) > 0) {
            return error("充值金额必须在1-30000元之间");
        }
        if (Integer.valueOf(RechargeConstants.PaymentType.SIMULATED).equals(rechargeInfo.getPaymentType())) {
            return error("请通过模拟充值入口操作");
        }
        rechargeInfo.setUserId(SecurityUtils.getUserId());
        rechargeInfo.setStatus(RechargeConstants.RechargeStatus.WAIT_PAY);
        Long rechargeId = rechargeInfoService.createRechargeOrder(rechargeInfo);
        if (rechargeId != null) {
            return success(rechargeInfoService.selectRechargeInfoById(rechargeId));
        }
        return error("充值订单创建失败");
    }

    @PreAuthorize("@ss.hasRole('common') and !@ss.hasRole('admin')")
    @GetMapping("/simulation")
    public AjaxResult simulationStatus()
    {
        return success(isSimulationAvailable());
    }

    @PreAuthorize("@ss.hasRole('common') and !@ss.hasRole('admin')")
    @PostMapping("/simulation/{requestId}")
    public AjaxResult simulateRecharge(@PathVariable UUID requestId, @RequestParam BigDecimal amount)
    {
        if (!isSimulationAvailable())
        {
            return error("当前环境未开启模拟充值");
        }
        return success(rechargeInfoService.simulateRecharge(getUserId(), requestId, amount));
    }

    private boolean isSimulationAvailable()
    {
        return simulationEnabled && ("127.0.0.1".equals(serverAddress) || "::1".equals(serverAddress));
    }

    /**
     * 支付成功回调（外部支付系统调用）
     */
    @Operation(summary = "支付成功回调")
    @PostMapping("/payment/success")
    public AjaxResult paymentSuccess(
            @RequestParam String orderNo,
            @RequestParam String paymentNo,
            @RequestParam(defaultValue = "1") Integer paymentType)
    {
        return error("充值支付渠道尚未接入，不能确认充值到账");
    }

    /**
     * 支付失败回调
     */
    @Operation(summary = "支付失败回调")
    @PostMapping("/payment/failed")
    public AjaxResult paymentFailed(
            @RequestParam String orderNo,
            @RequestParam String paymentNo)
    {
        return error("充值支付渠道尚未接入");
    }

    /**
     * 退款处理
     */
    @Operation(summary = "退款处理")
    @PreAuthorize("@ss.hasPermi('system:rechargeInfo:refund')")
    @Log(title = "充值退款", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/refund")
    public AjaxResult refund(@PathVariable Long id)
    {
        boolean result = rechargeInfoService.handleRefund(id);
        if (result) {
            return success("退款处理成功");
        }
        return error("退款处理失败");
    }



    /**
     * 新增【请填写功能名称】
     */
    @Operation(summary = "新增【请填写功能名称】")
    @PreAuthorize("@ss.hasPermi('system:info:add')")
    @Log(title = "【请填写功能名称】", businessType = BusinessType.INSERT)
    @PostMapping
    public AjaxResult add(@RequestBody RechargeInfo rechargeInfo)
    {
        return toAjax(rechargeInfoService.insertRechargeInfo(rechargeInfo));
    }

    /**
     * 更新充值状态
     */
    @Operation(summary = "更新充值状态")
    @PreAuthorize("@ss.hasPermi('system:rechargeInfo:edit')")
    @Log(title = "充值状态更新", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/status")
    public AjaxResult updateStatus(
            @PathVariable Long id,
            @RequestParam Integer status,
            @RequestParam(required = false) String paymentNo)
    {
        return toAjax(rechargeInfoService.updateRechargeStatus(id, status, null, paymentNo));
    }


    /**
     * 修改【请填写功能名称】
     */
    @Operation(summary = "修改【请填写功能名称】")
    @PreAuthorize("@ss.hasPermi('system:info:edit')")
    @Log(title = "【请填写功能名称】", businessType = BusinessType.UPDATE)
    @PutMapping
    public AjaxResult edit(@RequestBody RechargeInfo rechargeInfo)
    {
        return toAjax(rechargeInfoService.updateRechargeInfo(rechargeInfo));
    }

    /**
     * 删除【请填写功能名称】
     */
    @Operation(summary = "删除【请填写功能名称】")
    @PreAuthorize("@ss.hasPermi('system:info:remove')")
    @Log(title = "【请填写功能名称】", businessType = BusinessType.DELETE)
	@DeleteMapping("/{ids}")
    public AjaxResult remove(@PathVariable( name = "ids" ) Long[] ids) 
    {
        return toAjax(rechargeInfoService.deleteRechargeInfoByIds(ids));
    }

    /**
     * 获取充值统计信息（后台报表）
     */
    @Operation(summary = "获取充值统计信息")
    @PreAuthorize("@ss.hasPermi('system:rechargeInfo:statistic')")
    @GetMapping("/statistics")
    public AjaxResult getStatistics(
            @RequestParam(required = false) String beginDate,
            @RequestParam(required = false) String endDate)
    {
        try {
            LocalDate start = beginDate == null || beginDate.trim().isEmpty() ? null : parseDate(beginDate);
            LocalDate end = endDate == null || endDate.trim().isEmpty() ? null : parseDate(endDate);
            if (start != null && end != null && start.isAfter(end)) {
                return AjaxResult.error(400, "开始日期不能晚于结束日期");
            }
            return success(rechargeInfoService.selectRechargeStatistics(
                    start == null ? null : start.format(DateTimeFormatter.ISO_LOCAL_DATE),
                    end == null ? null : end.format(DateTimeFormatter.ISO_LOCAL_DATE)));
        } catch (DateTimeException exception) {
            return AjaxResult.error(400, "日期格式必须为 yyyy-MM-dd");
        }
    }

    private LocalDate parseDate(String value) {
        return LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE);
    }
}
