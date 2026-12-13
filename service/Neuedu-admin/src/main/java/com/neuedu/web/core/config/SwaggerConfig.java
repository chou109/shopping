package com.neuedu.web.core.config;

import java.util.Collections;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.neuedu.common.config.RuoYiConfig;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import springfox.documentation.builders.ApiInfoBuilder;
import springfox.documentation.builders.RequestHandlerSelectors;
import springfox.documentation.service.ApiInfo;
import springfox.documentation.service.Contact;
import springfox.documentation.service.Server;
import springfox.documentation.spi.DocumentationType;
import springfox.documentation.spring.web.plugins.Docket;

/**
 * Swagger2的接口配置
 * 
 * @author neuedu
 */
@Configuration
public class SwaggerConfig
{
    // 文档只收录已向未登录用户开放的商城查询。权限仍由 SecurityConfig 决定。
    private static final Set<String> CATALOG_PATHS = Set.of(
            "/system/category/front/tree", "/system/category/enabled/list", "/system/category/hot/list",
            "/system/shop/hot", "/system/shop/search", "/system/shop/public/{id}",
            "/system/product/hot", "/system/product/search", "/system/product/public/search-page",
            "/system/product/public/{id}", "/system/product/shop/{shopId}",
            "/system/product/category/{categoryId}", "/system/product/activity/{activityId}");

    /** 系统基础配置 */
    @Autowired
    private RuoYiConfig ruoyiConfig;

    /** 是否开启swagger */
    @Value("${swagger.enabled}")
    private boolean enabled;

    /** 设置请求的统一前缀 */
    @Value("${swagger.pathMapping}")
    private String pathMapping;

    /**
     * 创建API
     */
    @Bean
    public Docket createRestApi()
    {
        return new Docket(DocumentationType.OAS_30)
                // 是否启用Swagger
                .enable(enabled)
                // 用来创建该API的基本信息，展示在文档的页面中（自定义展示的信息）
                .apiInfo(apiInfo())
                // 设置哪些接口暴露给Swagger展示
                .select()
                .apis(RequestHandlerSelectors.withMethodAnnotation(Operation.class)
                        .and(RequestHandlerSelectors.withMethodAnnotation(GetMapping.class)))
                .paths(CATALOG_PATHS::contains)
                .build()
                .servers(new Server("catalog", pathMapping, "商城接口", Collections.emptyList(), Collections.emptyList()));
    }

    private ApiInfo apiInfo()
    {
        // 用ApiInfoBuilder进行定制
        return new ApiInfoBuilder()
                // 设置标题
                .title("商城公开查询接口")
                // 描述
                .description("供前台浏览类目、店铺与商品使用。以下查询无需登录，不包含账号和交易数据。")
                // 作者信息
                .contact(new Contact(ruoyiConfig.getName(), null, null))
                // 版本
                .version(ruoyiConfig.getVersion())
                .build();
    }
}
