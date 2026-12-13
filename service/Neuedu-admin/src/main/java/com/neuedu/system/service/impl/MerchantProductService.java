package com.neuedu.system.service.impl;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.common.utils.SecurityUtils;
import com.neuedu.system.domain.Category;
import com.neuedu.system.domain.Product;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.domain.ShopStorefront.ProductDisplay;
import com.neuedu.system.mapper.ProductMapper;
import com.neuedu.system.mapper.ShopCatalogMapper;
import com.neuedu.system.mapper.CategoryMapper;
import com.neuedu.system.service.IProductService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MerchantProductService {
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");
    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");

    private final MerchantShopAccess shopAccess;
    private final IProductService products;
    private final CategoryMapper categories;
    private final ProductMapper productMapper;
    private final ShopCatalogMapper catalog;

    public List<Product> list(Product query) {
        return productMapper.selectShopCatalogProducts(query);
    }

    public Product getProduct(Long id, Long shopId) {
        Product product = products.selectProductById(id);
        if (product == null || !shopId.equals(product.getShopId())) {
            throw new AccessDeniedException("商品不存在或不属于本店");
        }
        return product;
    }

    public Product detail(Long id) {
        Long shopId = shopAccess.requireShop().getId();
        Product product = getProduct(id, shopId);
        ProductDisplay display = catalog.selectProductDisplay(shopId, id);
        if (display != null) {
            product.setShopCategoryId(display.getCategoryId());
            product.setShopSort(display.getSortOrder());
            product.setShopHomeFeatured(display.isHomeFeatured());
        }
        return product;
    }

    @Transactional
    public Long save(Long id, Draft draft) {
        Long shopId = shopAccess.lockSellingShop().getId();
        Product existing = id == null ? null : getProduct(id, shopId);
        ProductDisplay display = draft.getDisplay();
        if (display != null) {
            MerchantShopCatalogService.validateSortOrder(display.getSortOrder());
            if (display.getCategoryId() != null && catalog.selectCategory(shopId, display.getCategoryId()) == null) {
                throw new ServiceException("请选择本店存在的分类");
            }
        }
        Product change = new Product();
        change.setName(text(draft.getName(), 60, "商品名称"));
        if (change.getName().isEmpty()) throw new ServiceException("请输入商品名称");
        change.setSubTitle(text(draft.getSubTitle(), 100, "商品描述"));
        change.setDescriptionText(text(draft.getDetail(), 4000, "详细说明"));
        change.setSpecificationsText(text(draft.getSpecifications(), 1500, "规格参数"));
        requireEnabledCategory(draft.getCategoryId());
        change.setCategoryId(draft.getCategoryId());
        BigDecimal price = draft.getPrice();
        if (price == null || price.compareTo(MIN_PRICE) < 0 || price.compareTo(MAX_PRICE) > 0
                || price.stripTrailingZeros().scale() > 2) {
            throw new ServiceException("价格应在 0.01 至 99999999.99 之间，最多两位小数");
        }
        change.setPrice(price);
        change.setMainImage(imagePaths(draft.getMainImage(), existing == null ? null : existing.getMainImage(), 100, 1, shopId));
        change.setSubImages(imagePaths(draft.getSubImages(), existing == null ? null : existing.getSubImages(), 2000, 8, shopId));
        if (existing == null) {
            Long stock = draft.getStock();
            if (stock == null || stock < 0 || stock > Integer.MAX_VALUE) {
                throw new ServiceException("初始库存必须为有效的非负整数");
            }
            change.setShopId(shopId);
            change.setCreateUser(SecurityUtils.getUserId());
            change.setStock(stock);
            change.setStatus(0);
            if (products.insertProduct(change) != 1) throw new ServiceException("创建商品失败");
        } else {
            change.setId(id);
            change.setUpdateUser(SecurityUtils.getUserId());
            products.updateProduct(change);
        }
        if (display != null) catalog.saveProductDisplay(shopId, change.getId(), display);
        return change.getId();
    }

    @Transactional
    public int changeStatus(Long id, Integer status) {
        Long shopId = shopAccess.lockSellingShop().getId();
        Product product = getProduct(id, shopId);
        if (!Integer.valueOf(0).equals(status) && !Integer.valueOf(1).equals(status)) {
            throw new ServiceException("商品状态无效");
        }
        if (Integer.valueOf(1).equals(status)
                && (product.getPrice() == null || product.getPrice().compareTo(MIN_PRICE) < 0)) {
            throw new ServiceException("上架前请将价格设为至少 0.01 元");
        }
        Product change = new Product();
        change.setId(id);
        change.setStatus(status);
        change.setUpdateUser(SecurityUtils.getUserId());
        return products.updateProduct(change);
    }

    @Transactional
    public StockChange adjustStock(Long id, Long quantity, Long expectedStock) {
        Long shopId = shopAccess.lockSellingShop().getId();
        if (quantity == null || quantity == 0 || quantity < -Integer.MAX_VALUE || quantity > Integer.MAX_VALUE) {
            throw new ServiceException("库存调整数量无效");
        }
        Long before = productMapper.lockShopProductStock(shopId, id);
        if (before == null) throw new AccessDeniedException("商品不存在或不属于本店");
        if (expectedStock != null && !expectedStock.equals(before)) {
            throw new ServiceException("库存已变化，当前剩余 " + before + " 件，请重新确认");
        }
        products.updateProductStock(id, quantity);
        return new StockChange(before, quantity, before + quantity);
    }

    @Value
    public static class StockChange {
        long before;
        long quantity;
        long after;
    }

    private void requireEnabledCategory(Long id) {
        Set<Long> seen = new HashSet<>();
        do {
            Category category = id != null && seen.add(id) ? categories.lockCategory(id) : null;
            if (category == null || !Integer.valueOf(1).equals(category.getStatus())) {
                throw new ServiceException("请选择已启用的平台类目");
            }
            id = category.getParentId();
        } while (id != null && id != 0);
    }

    @Transactional
    public int remove(Long[] ids) {
        Long shopId = shopAccess.lockSellingShop().getId();
        if (ids.length == 0 || ids.length > 100) throw new ServiceException("请选择 1 至 100 件商品");
        Arrays.stream(ids).distinct().forEach(id -> getProduct(id, shopId));
        return products.deleteProductByIds(ids);
    }

    public String upload(MultipartFile file) {
        Shop shop = shopAccess.requireShop();
        if (!Integer.valueOf(1).equals(shop.getStatus())) {
            throw new ServiceException("店铺未营业，暂时无法上传商品图");
        }
        return MerchantImages.upload(file, "merchant/" + shop.getId());
    }

    private String text(String value, int maxLength, String label) {
        String result = value == null ? "" : value.trim();
        if (result.length() > maxLength) throw new ServiceException(label + "长度超出限制");
        return result;
    }

    private String imagePaths(String value, String existing, int maxLength, int maxImages, Long shopId) {
        String paths = text(value, maxLength, "图片地址");
        if (paths.isEmpty() || paths.equals(existing)) return paths;
        List<String> oldPaths = existing == null ? java.util.Collections.emptyList() : Arrays.asList(existing.split(","));
        String[] images = paths.split(",", -1);
        if (images.length > maxImages) throw new ServiceException("图片数量超出限制");
        for (String image : images) {
            if (!oldPaths.contains(image) && !MerchantImages.isUploadedImage(image, "merchant/" + shopId)) {
                throw new ServiceException("新增商品图请通过上传选择");
            }
        }
        return paths;
    }

    @Data
    public static class Draft {
        private String name;
        private String subTitle;
        private Long categoryId;
        private String mainImage;
        private String subImages;
        private String detail;
        private String specifications;
        private BigDecimal price;
        private Long stock;
        private ProductDisplay display;
    }
}
