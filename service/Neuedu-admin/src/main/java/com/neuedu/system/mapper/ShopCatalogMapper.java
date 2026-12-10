package com.neuedu.system.mapper;

import com.neuedu.system.domain.ShopStorefront;
import com.neuedu.system.domain.ShopStorefront.Category;
import com.neuedu.system.domain.ShopStorefront.ProductDisplay;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ShopCatalogMapper {
    @Select("SELECT home_title AS homeTitle, home_notice AS homeNotice, home_mode AS homeMode, " +
            "member_enabled AS memberEnabled, member_title AS memberTitle, member_threshold AS memberThreshold, " +
            "member_benefits AS memberBenefits, member_notes AS memberNotes FROM shop_storefront WHERE shop_id = #{shopId}")
    ShopStorefront selectSettings(Long shopId);

    @Insert("INSERT INTO shop_storefront (shop_id, home_title, home_notice, home_mode, member_enabled, " +
            "member_title, member_threshold, member_benefits, member_notes) VALUES " +
            "(#{shopId}, #{settings.homeTitle}, #{settings.homeNotice}, #{settings.homeMode}, #{settings.memberEnabled}, " +
            "#{settings.memberTitle}, #{settings.memberThreshold}, #{settings.memberBenefits}, #{settings.memberNotes}) " +
            "ON DUPLICATE KEY UPDATE home_title = #{settings.homeTitle}, home_notice = #{settings.homeNotice}, " +
            "home_mode = #{settings.homeMode}, member_enabled = #{settings.memberEnabled}, member_title = #{settings.memberTitle}, " +
            "member_threshold = #{settings.memberThreshold}, member_benefits = #{settings.memberBenefits}, member_notes = #{settings.memberNotes}")
    void saveSettings(@Param("shopId") Long shopId, @Param("settings") ShopStorefront settings);

    @Select("SELECT id, name, sort_order AS sortOrder FROM shop_category WHERE shop_id = #{shopId} ORDER BY sort_order, id")
    List<Category> selectCategories(Long shopId);

    @Select("SELECT id, name, sort_order AS sortOrder FROM shop_category WHERE shop_id = #{shopId} AND id = #{id}")
    Category selectCategory(@Param("shopId") Long shopId, @Param("id") Long id);

    @Select("SELECT id FROM shop_category WHERE shop_id = #{shopId} AND name = #{name}")
    Long selectCategoryIdByName(@Param("shopId") Long shopId, @Param("name") String name);

    @Insert("INSERT INTO shop_category (shop_id, name, sort_order) VALUES (#{shopId}, #{category.name}, #{category.sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "category.id")
    void insertCategory(@Param("shopId") Long shopId, @Param("category") Category category);

    @Update("UPDATE shop_category SET name = #{category.name}, sort_order = #{category.sortOrder} " +
            "WHERE shop_id = #{shopId} AND id = #{category.id}")
    void updateCategory(@Param("shopId") Long shopId, @Param("category") Category category);

    @Update("UPDATE shop_product_display SET shop_category_id = NULL WHERE shop_id = #{shopId} AND shop_category_id = #{id}")
    void removeCategoryFromProducts(@Param("shopId") Long shopId, @Param("id") Long id);

    @Delete("DELETE FROM shop_category WHERE shop_id = #{shopId} AND id = #{id}")
    void deleteCategory(@Param("shopId") Long shopId, @Param("id") Long id);

    @Select("SELECT shop_category_id AS categoryId, sort_order AS sortOrder, home_featured AS homeFeatured " +
            "FROM shop_product_display WHERE shop_id = #{shopId} AND product_id = #{productId}")
    ProductDisplay selectProductDisplay(@Param("shopId") Long shopId, @Param("productId") Long productId);

    @Insert("INSERT INTO shop_product_display (product_id, shop_id, shop_category_id, sort_order, home_featured) " +
            "SELECT id, #{shopId}, #{display.categoryId}, #{display.sortOrder}, #{display.homeFeatured} FROM product " +
            "WHERE id = #{productId} AND shop_id = #{shopId} AND delete_flag = 0 " +
            "ON DUPLICATE KEY UPDATE shop_id = #{shopId}, shop_category_id = #{display.categoryId}, " +
            "sort_order = #{display.sortOrder}, home_featured = #{display.homeFeatured}")
    void saveProductDisplay(@Param("shopId") Long shopId, @Param("productId") Long productId,
                            @Param("display") ProductDisplay display);
}
