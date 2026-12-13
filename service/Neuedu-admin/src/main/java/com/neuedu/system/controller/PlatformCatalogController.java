package com.neuedu.system.controller;

import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.page.TableDataInfo;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.domain.Product;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.mapper.ShopMapper;
import com.neuedu.system.service.impl.PlatformShopService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/platform")
@PreAuthorize("hasAuthority('admin')")
@RequiredArgsConstructor
public class PlatformCatalogController extends BaseController {
    private final ShopMapper shops;
    private final ProductMapper products;
    private final PlatformShopService shopService;

    @GetMapping("/shops")
    public TableDataInfo shops(@RequestParam(required = false) String name) {
        startPage();
        return getDataTable(shops.selectPlatformShops(name));
    }

    @GetMapping("/merchants")
    public AjaxResult merchants(@RequestParam(defaultValue = "") String keyword) {
        return success(shops.selectMerchantAccounts(keyword.trim()));
    }

    @PutMapping("/shops/{id}/owner")
    @Log(title = "平台店铺归属", businessType = BusinessType.UPDATE)
    public AjaxResult bind(@PathVariable Long id, @RequestBody OwnerBinding binding) {
        return success(shopService.bind(id, binding.getUserId(), binding.getPreviousOwnerId(), binding.getReason()));
    }

    @PutMapping("/shops/{id}/status")
    @Log(title = "平台店铺准入", businessType = BusinessType.UPDATE)
    public AjaxResult shopStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (status < 1 || status > 3) throw new ServiceException("请选择有效的店铺状态");
        return toAjax(shops.updateShopStatus(id, status, getUserId()));
    }

    @GetMapping("/recommendations/products")
    public TableDataInfo products(@RequestParam(required = false) String name,
                                  @RequestParam(required = false) Integer hotFlag,
                                  @RequestParam(required = false) Long categoryId) {
        Product query = new Product();
        query.setName(name);
        query.setHotFlag(hotFlag);
        query.setCategoryId(categoryId);
        startPage();
        return getDataTable(products.selectProductList(query));
    }

    @PutMapping("/recommendations/products/{id}")
    @Log(title = "平台商品推荐", businessType = BusinessType.UPDATE)
    public AjaxResult productRecommendation(@PathVariable Long id, @RequestParam boolean recommended,
                                            @RequestParam int rank) {
        validateRank(rank);
        return toAjax(products.updateRecommendation(id, recommended ? 1 : 0, recommended ? rank : 0, getUserId()));
    }

    @PutMapping("/recommendations/shops/{id}")
    @Log(title = "平台店铺推荐", businessType = BusinessType.UPDATE)
    public AjaxResult shopRecommendation(@PathVariable Long id, @RequestParam int rank) {
        validateRank(rank);
        return toAjax(shops.updateRecommendation(id, rank, getUserId()));
    }

    private void validateRank(int rank) {
        if (rank < 0 || rank > 9999) throw new ServiceException("推荐优先级须为 0 至 9999 的整数");
    }

    @Data
    public static class OwnerBinding {
        private Long userId;
        private Long previousOwnerId;
        private String reason;
    }
}
