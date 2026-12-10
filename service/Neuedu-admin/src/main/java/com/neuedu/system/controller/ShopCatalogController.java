package com.neuedu.system.controller;

import com.neuedu.common.annotation.Log;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.enums.BusinessType;
import com.neuedu.system.domain.ShopStorefront.Category;
import com.neuedu.system.service.impl.MerchantShopCatalogService;
import com.neuedu.system.service.impl.MerchantShopCatalogService.Profile;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Collections;

@RestController
@RequiredArgsConstructor
public class ShopCatalogController {
    private final MerchantShopCatalogService catalog;

    @GetMapping("/system/shop/public/{id}/catalog")
    public AjaxResult storefront(@PathVariable Long id) {
        return AjaxResult.success(catalog.publicCatalog(id));
    }

    @GetMapping("/merchant/shop/catalog")
    @PreAuthorize("hasAuthority('merchant')")
    public AjaxResult preview() {
        return AjaxResult.success(catalog.merchantCatalog());
    }

    @PutMapping("/merchant/shop/profile")
    @PreAuthorize("hasAuthority('merchant')")
    @Log(title = "商家店铺资料", businessType = BusinessType.UPDATE)
    public AjaxResult profile(@RequestBody Profile profile) {
        catalog.saveProfile(profile);
        return AjaxResult.success();
    }

    @PostMapping("/merchant/shop/images")
    @PreAuthorize("hasAuthority('merchant')")
    public AjaxResult upload(@RequestParam MultipartFile file) {
        return AjaxResult.success(Collections.singletonMap("path", catalog.upload(file)));
    }

    @GetMapping("/merchant/shop/categories")
    @PreAuthorize("hasAuthority('merchant')")
    public AjaxResult categories() {
        return AjaxResult.success(catalog.categories());
    }

    @PostMapping("/merchant/shop/categories")
    @PreAuthorize("hasAuthority('merchant')")
    @Log(title = "店内分类", businessType = BusinessType.INSERT)
    public AjaxResult addCategory(@RequestBody Category category) {
        return AjaxResult.success(catalog.saveCategory(null, category));
    }

    @PutMapping("/merchant/shop/categories/{id}")
    @PreAuthorize("hasAuthority('merchant')")
    @Log(title = "店内分类", businessType = BusinessType.UPDATE)
    public AjaxResult editCategory(@PathVariable Long id, @RequestBody Category category) {
        return AjaxResult.success(catalog.saveCategory(id, category));
    }

    @DeleteMapping("/merchant/shop/categories/{id}")
    @PreAuthorize("hasAuthority('merchant')")
    @Log(title = "店内分类", businessType = BusinessType.DELETE)
    public AjaxResult deleteCategory(@PathVariable Long id) {
        catalog.deleteCategory(id);
        return AjaxResult.success();
    }
}
