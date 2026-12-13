package com.neuedu.system.controller;

import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.controller.BaseController;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.page.TableDataInfo;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.Product;
import com.neuedu.system.service.impl.MerchantProductService;
import com.neuedu.system.service.impl.MerchantProductService.Draft;
import com.neuedu.system.service.impl.MerchantShopAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;

@RestController
@RequestMapping("/merchant")
@PreAuthorize("hasAuthority('merchant')")
@RequiredArgsConstructor
public class MerchantProductController extends BaseController {
    private final MerchantShopAccess shopAccess;
    private final MerchantProductService products;

    @GetMapping("/shop")
    public AjaxResult shop() {
        return success(shopAccess.currentShop());
    }

    @GetMapping("/products")
    public TableDataInfo list(@RequestParam(required = false) String name,
                              @RequestParam(required = false) Integer status,
                              @RequestParam(required = false) Long shopCategoryId) {
        Product query = new Product();
        query.setShopId(shopAccess.requireShop().getId());
        query.setName(name);
        query.setStatus(status);
        query.setShopCategoryId(shopCategoryId);
        startPage();
        return getDataTable(products.list(query));
    }

    @GetMapping("/products/{id}")
    public AjaxResult detail(@PathVariable Long id) {
        return success(products.detail(id));
    }

    @PostMapping("/products")
    @Log(title = "商家商品", businessType = BusinessType.INSERT, isSaveResponseData = false)
    public AjaxResult create(@RequestBody Draft draft) {
        return success(Collections.singletonMap("id", products.save(null, draft)));
    }

    @PutMapping("/products/{id}")
    @Log(title = "商家商品", businessType = BusinessType.UPDATE, isSaveResponseData = false)
    public AjaxResult edit(@PathVariable Long id, @RequestBody Draft draft) {
        products.save(id, draft);
        return success();
    }

    @PutMapping("/products/{id}/status")
    @Log(title = "商家商品上下架", businessType = BusinessType.UPDATE)
    public AjaxResult status(@PathVariable Long id, @RequestParam Integer status) {
        return toAjax(products.changeStatus(id, status));
    }

    @PutMapping("/products/{id}/stock")
    @Log(title = "商家商品库存", businessType = BusinessType.UPDATE)
    public AjaxResult stock(@PathVariable Long id, @RequestParam Long quantity,
                            @RequestParam(required = false) Long expectedStock) {
        return success(products.adjustStock(id, quantity, expectedStock));
    }

    @DeleteMapping("/products/{ids}")
    @Log(title = "商家商品", businessType = BusinessType.DELETE)
    public AjaxResult remove(@PathVariable Long[] ids) {
        return toAjax(products.remove(ids));
    }

    @PostMapping("/products/images")
    public AjaxResult upload(@RequestParam MultipartFile file) {
        return success(Collections.singletonMap("path", products.upload(file)));
    }
}
