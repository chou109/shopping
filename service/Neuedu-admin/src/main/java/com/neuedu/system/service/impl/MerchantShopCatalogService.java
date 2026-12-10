package com.neuedu.system.service.impl;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.domain.Product;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.domain.ShopStorefront;
import com.neuedu.system.domain.ShopStorefront.Category;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.mapper.ShopCatalogMapper;
import com.neuedu.system.mapper.ShopMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MerchantShopCatalogService {
    private final MerchantShopAccess shopAccess;
    private final ShopMapper shops;
    private final ShopCatalogMapper catalog;
    private final ProductMapper products;

    @Transactional(readOnly = true)
    public Catalog publicCatalog(Long id) {
        Shop shop = shops.selectShopById(id);
        if (shop == null || !shop.isNormal()) throw new ServiceException("店铺不存在或已停止营业");
        return loadCatalog(shop, false);
    }

    @Transactional(readOnly = true)
    public Catalog merchantCatalog() {
        return loadCatalog(shopAccess.requireShop(), true);
    }

    public List<Category> categories() {
        return catalog.selectCategories(shopAccess.requireShop().getId());
    }

    @Transactional
    public Category saveCategory(Long id, Category category) {
        Long shopId = shopAccess.lockShop().getId();
        if (id != null) requireCategory(shopId, id);
        category.setId(id);
        category.setName(text(category.getName(), 60, "分类名称"));
        if (category.getName().isEmpty()) throw new ServiceException("请输入分类名称");
        validateSortOrder(category.getSortOrder());
        Long sameName = catalog.selectCategoryIdByName(shopId, category.getName());
        if (sameName != null && !sameName.equals(id)) throw new ServiceException("本店已有同名分类");
        if (id == null) {
            if (catalog.selectCategories(shopId).size() >= 50) throw new ServiceException("每家店铺最多设置 50 个分类");
            catalog.insertCategory(shopId, category);
        } else {
            catalog.updateCategory(shopId, category);
        }
        return category;
    }

    @Transactional
    public void deleteCategory(Long id) {
        Long shopId = shopAccess.lockShop().getId();
        requireCategory(shopId, id);
        catalog.removeCategoryFromProducts(shopId, id);
        catalog.deleteCategory(shopId, id);
    }

    @Transactional
    public void saveProfile(Profile profile) {
        Shop existing = shopAccess.lockShop();
        Shop change = new Shop();
        change.setId(existing.getId());
        change.setShopName(text(profile.getShopName(), 100, "店铺名称"));
        if (change.getShopName().isEmpty()) throw new ServiceException("请输入店铺名称");
        change.setDescription(text(profile.getDescription(), 500, "店铺简介"));
        change.setShopLogo(shopImage(profile.getShopLogo(), existing.getShopLogo(), existing.getId()));
        change.setShopBanner(shopImage(profile.getShopBanner(), existing.getShopBanner(), existing.getId()));
        change.setUpdateUser(SecurityUtils.getUserId());
        ShopStorefront settings = validateSettings(profile.getSettings());

        shops.updateShop(change);
        catalog.saveSettings(change.getId(), settings);
    }

    public String upload(MultipartFile file) {
        return MerchantImages.upload(file, "shop/" + shopAccess.requireShop().getId());
    }

    static void validateSortOrder(Integer sortOrder) {
        if (sortOrder == null || sortOrder < 0 || sortOrder > 9999) {
            throw new ServiceException("展示顺序应为 0 至 9999 的整数");
        }
    }

    private Catalog loadCatalog(Shop shop, boolean includeDraft) {
        Long shopId = shop.getId();
        ShopStorefront settings = catalog.selectSettings(shopId);
        if (settings == null) settings = new ShopStorefront();
        if (!includeDraft && !settings.isMemberEnabled()) {
            settings.setMemberTitle("");
            settings.setMemberThreshold("");
            settings.setMemberBenefits("");
            settings.setMemberNotes("");
        }
        Product query = new Product();
        query.setShopId(shopId);
        query.setStatus(1);
        query.setIsBlindBox(0);
        List<ProductCard> cards = products.selectShopCatalogProducts(query).stream().map(ProductCard::new)
                .collect(Collectors.toList());
        return new Catalog(new ShopHeader(shop), settings, catalog.selectCategories(shopId), cards);
    }

    private void requireCategory(Long shopId, Long id) {
        if (catalog.selectCategory(shopId, id) == null) {
            throw new AccessDeniedException("分类不存在或不属于本店");
        }
    }

    private ShopStorefront validateSettings(ShopStorefront settings) {
        if (settings == null) throw new ServiceException("请填写店铺展示设置");
        if (!"auto".equals(settings.getHomeMode()) && !"manual".equals(settings.getHomeMode())) {
            throw new ServiceException("请选择首页商品显示方式");
        }
        settings.setHomeTitle(text(settings.getHomeTitle(), 80, "首页标题"));
        settings.setHomeNotice(text(settings.getHomeNotice(), 300, "首页公告"));
        settings.setMemberTitle(text(settings.getMemberTitle(), 80, "会员标题"));
        settings.setMemberThreshold(text(settings.getMemberThreshold(), 500, "入会门槛"));
        settings.setMemberBenefits(text(settings.getMemberBenefits(), 1000, "入会优惠"));
        settings.setMemberNotes(text(settings.getMemberNotes(), 500, "会员说明"));
        if (settings.isMemberEnabled() && (settings.getMemberThreshold().isEmpty() || settings.getMemberBenefits().isEmpty())) {
            throw new ServiceException("展示会员页前请填写入会门槛和入会优惠");
        }
        return settings;
    }

    private String shopImage(String value, String existing, Long shopId) {
        String path = text(value, 200, "图片地址");
        if (!path.isEmpty() && !path.equals(existing) && !MerchantImages.isUploadedImage(path, "shop/" + shopId)) {
            throw new ServiceException("请上传本店的图片");
        }
        return path;
    }

    private String text(String value, int max, String label) {
        String result = value == null ? "" : value.trim();
        if (result.length() > max) throw new ServiceException(label + "长度超出限制");
        return result;
    }

    @Data
    public static class Profile {
        private String shopName;
        private String shopLogo;
        private String shopBanner;
        private String description;
        private ShopStorefront settings;
    }

    @Value
    public static class Catalog {
        ShopHeader shop;
        ShopStorefront settings;
        List<Category> categories;
        List<ProductCard> products;
    }

    @Value
    public static class ShopHeader {
        Long id;
        String shopName;
        String shopLogo;
        String shopBanner;
        String description;
        BigDecimal shopScore;
        Long followerCount;

        ShopHeader(Shop shop) {
            id = shop.getId();
            shopName = shop.getShopName();
            shopLogo = shop.getShopLogo();
            shopBanner = shop.getShopBanner();
            description = shop.getDescription();
            shopScore = shop.getShopScore();
            followerCount = shop.getFollowerCount();
        }
    }

    @Value
    public static class ProductCard {
        Long id;
        String name;
        String subTitle;
        String mainImage;
        BigDecimal price;
        Long stock;
        Long shopCategoryId;
        Boolean shopHomeFeatured;

        ProductCard(Product product) {
            id = product.getId();
            name = product.getName();
            subTitle = product.getSubTitle();
            mainImage = product.getMainImage();
            price = product.getPrice();
            stock = product.getStock();
            shopCategoryId = product.getShopCategoryId();
            shopHomeFeatured = product.getShopHomeFeatured();
        }
    }
}
